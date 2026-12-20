// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

// SPDX-FileCopyrightText: 2023 yuzu Emulator Project
// SPDX-License-Identifier: GPL-2.0-or-later

package org.yuzu.yuzu_emu

import android.app.Application
import android.app.LocaleManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import org.yuzu.yuzu_emu.features.input.NativeInput
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import com.switchos.switchui.SwitchLanguage
import org.yuzu.yuzu_emu.features.settings.model.IntSetting
import org.yuzu.yuzu_emu.features.settings.model.StringSetting
import org.yuzu.yuzu_emu.utils.DeviceProfileManager
import org.yuzu.yuzu_emu.utils.DirectoryInitialization
import org.yuzu.yuzu_emu.utils.DocumentsTree
import org.yuzu.yuzu_emu.utils.GpuDriverHelper
import org.yuzu.yuzu_emu.utils.Log
import org.yuzu.yuzu_emu.utils.NativeConfig
import org.yuzu.yuzu_emu.utils.PowerStateUpdater
import org.yuzu.yuzu_emu.utils.ControllerNavigationGlobalHook
import java.util.Locale

fun Context.getPublicFilesDir(): File = getExternalFilesDir(null) ?: filesDir

class YuzuApplication : Application() {
    private var localizedResources: Resources? = null

    override fun getResources(): Resources =
        localizedResources ?: super.getResources()

    /** Updates the resources used by [appContext] to match the selected app language. */
    fun updateLocalizedResources() {
        val langCode = languageCodeForIndex(IntSetting.APP_LANGUAGE.getInt())
        if (langCode == "system") {
            localizedResources = null
            return
        }
        val locale = localeForCode(langCode)
        Locale.setDefault(locale)
        val config = Configuration(super.getResources().configuration)
        config.setLocales(LocaleList(locale))
        localizedResources = createConfigurationContext(config).resources
    }

    private fun createNotificationChannels() {
        val name: CharSequence = getString(R.string.app_notification_channel_name)
        val description = getString(R.string.app_notification_channel_description)
        val foregroundService = NotificationChannel(
            getString(R.string.app_notification_channel_id),
            name,
            NotificationManager.IMPORTANCE_DEFAULT
        )
        foregroundService.description = description
        foregroundService.setSound(null, null)
        foregroundService.vibrationPattern = null

        val noticeChannel = NotificationChannel(
            getString(R.string.notice_notification_channel_id),
            getString(R.string.notice_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        )
        noticeChannel.description = getString(R.string.notice_notification_channel_description)
        noticeChannel.setSound(null, null)

        // Register the channel with the system; you can't change the importance
        // or other notification behaviors after this
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(noticeChannel)
        notificationManager.createNotificationChannel(foregroundService)
    }

    override fun onCreate() {
        super.onCreate()
        application = this
        val freshInstall = DeviceProfileManager.isFreshInstall(this)
        documentsTree = DocumentsTree()
        DirectoryInitialization.start()
        migrateKuroSettings(this)
        DeviceProfileManager.applyAutoIfNeeded(this, freshInstall)
        updateLocalizedResources()
        syncAndroidLocale(this)

        // Initialize Freedreno config BEFORE loading native library
        // This ensures GPU driver environment variables are set before adrenotools initializes
        GpuDriverHelper.initializeFreedrenoConfigEarly()

        NativeLibrary.playTimeManagerInit()
        migrateKuroProfile()
        GpuDriverHelper.initializeDriverParameters()
        NativeInput.reloadInputDevices()
        NativeLibrary.logDeviceInfo()
        PowerStateUpdater.start()
        Log.logDeviceInfo()
        ControllerNavigationGlobalHook.install(this)

        createNotificationChannels()
    }

    companion object {
        var documentsTree: DocumentsTree? = null
        lateinit var application: YuzuApplication

        val appContext: Context
            get() = application

        private const val KURO_PREFS = "switchui"
        private const val KURO_LANG = "lang"
        private const val KURO_THEME = "theme"
        private const val KURO_NATIVE_SYNCED = "native_settings_synced"
        private const val KURO_WEB_USERNAME_MIGRATED = "web_username_kuro_migrated"
        private const val KURO_PROFILE_MIGRATED = "profile_kuro_migrated"
        private const val KURO_LANGUAGE_CHOSEN = "language_chosen"
        private const val LEGACY_PROFILE_NAME = "Eden"
        private const val KURO_PROFILE_NAME = "Kuro"

        private fun localeForCode(langCode: String): Locale =
            SwitchLanguage.localeForPreferenceCode(langCode)

        private fun systemLocale(): Locale =
            Resources.getSystem().configuration.locales[0]

        /**
         * Keeps Android's per-app locale in step with Kuro's language setting so components
         * that read resources without an Activity context use the same language.
         */
        fun syncAndroidLocale(
            context: Context,
            langCode: String = languageCodeForIndex(IntSetting.APP_LANGUAGE.getInt())
        ): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                return false
            }
            val localeManager = context.getSystemService(LocaleManager::class.java) ?: return false
            val locales = if (langCode == "system") {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList(localeForCode(langCode))
            }
            if (localeManager.applicationLocales == locales) {
                return false
            }
            localeManager.applicationLocales = locales
            return true
        }

        fun applyLanguage(context: Context): Context {
            val languageIndex = IntSetting.APP_LANGUAGE.getInt()
            val langCode = languageCodeForIndex(languageIndex)

            if (langCode == "system") {
                Locale.setDefault(systemLocale())
                if (::application.isInitialized) {
                    application.updateLocalizedResources()
                }
                return context
            }

            val locale = localeForCode(langCode)
            Locale.setDefault(locale)

            val config = Configuration(context.resources.configuration)
            config.setLocales(LocaleList(locale))

            if (::application.isInitialized) {
                application.updateLocalizedResources()
            }
            return context.createConfigurationContext(config)
        }

        /**
         * Moves the language and theme that Kuro saved before native settings existed
         * into Eden's config. Runs once; after that Eden's settings are the source of truth.
         */
        fun migrateKuroSettings(context: Context) {
            val prefs = context.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KURO_NATIVE_SYNCED, false)) {
                var changed = false

                prefs.getString(KURO_LANG, null)?.takeIf { it.isNotBlank() }?.let { code ->
                    val index = languageIndexForCode(code)
                    if (IntSetting.APP_LANGUAGE.getInt() != index) {
                        IntSetting.APP_LANGUAGE.setInt(index)
                        changed = true
                    }
                }

                prefs.getString(KURO_THEME, null)?.let { theme ->
                    val mode = when (theme) {
                        "dark" -> 2
                        "light" -> 1
                        else -> null
                    }
                    if (mode != null && IntSetting.THEME_MODE.getInt() != mode) {
                        IntSetting.THEME_MODE.setInt(mode)
                        changed = true
                    }
                }

                if (changed) {
                    NativeConfig.saveGlobalConfig()
                }
                prefs.edit().putBoolean(KURO_NATIVE_SYNCED, true).apply()
            }

            if (!prefs.getBoolean(KURO_WEB_USERNAME_MIGRATED, false)) {
                if (StringSetting.WEB_USERNAME.getString() == "Eden") {
                    StringSetting.WEB_USERNAME.setString("Kuro")
                    NativeConfig.saveGlobalConfig()
                }
                prefs.edit().putBoolean(KURO_WEB_USERNAME_MIGRATED, true).apply()
            }

            syncKuroPrefsFromNative(context)
        }

        /** Ensures the default profile is named Kuro once, without touching custom names. */
        fun migrateKuroProfile() {
            val prefs = appContext.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KURO_PROFILE_MIGRATED, false)) {
                return
            }
            NativeLibrary.getAllUsers()?.forEach { uuid ->
                if (uuid.isNotEmpty() && NativeLibrary.getUserUsername(uuid) == LEGACY_PROFILE_NAME) {
                    NativeLibrary.updateUserUsername(uuid, KURO_PROFILE_NAME)
                }
            }
            prefs.edit().putBoolean(KURO_PROFILE_MIGRATED, true).apply()
        }

        /** Keeps Kuro's legacy theme preference in step with Eden's native value. */
        fun syncKuroPrefsFromNative(context: Context) {
            val prefs = context.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
            // Language lives only in IntSetting.APP_LANGUAGE; KURO_LANG is legacy.

            val dark = when (IntSetting.THEME_MODE.getInt()) {
                2 -> true
                1 -> false
                else -> (context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
            prefs.edit()
                .remove(KURO_LANG)
                .putString(KURO_THEME, if (dark) "dark" else "light")
                .apply()
        }

        fun hasChosenLanguage(context: Context): Boolean =
            context.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KURO_LANGUAGE_CHOSEN, false)

        fun markLanguageChosen(context: Context) {
            context.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KURO_LANGUAGE_CHOSEN, true)
                .apply()
        }

        fun setKuroLanguage(context: Context, code: String): Boolean {
            val index = languageIndexForCode(code)
            if (IntSetting.APP_LANGUAGE.getInt() != index) {
                IntSetting.APP_LANGUAGE.setInt(index)
                NativeConfig.saveGlobalConfig()
            }
            context.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KURO_LANG)
                .apply()
            if (::application.isInitialized) {
                application.updateLocalizedResources()
            }
            return syncAndroidLocale(context, code)
        }

        fun setKuroTheme(context: Context, dark: Boolean) {
            val mode = if (dark) 2 else 1
            if (IntSetting.THEME_MODE.getInt() != mode) {
                IntSetting.THEME_MODE.setInt(mode)
                NativeConfig.saveGlobalConfig()
            }
            context.getSharedPreferences(KURO_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KURO_THEME, if (dark) "dark" else "light")
                .apply()
        }

        fun languageIndexForCode(code: String?): Int =
            SwitchLanguage.preferenceIndexForCode(code)

        fun languageCodeForIndex(index: Int): String =
            SwitchLanguage.preferenceCodeForIndex(index)
    }
}

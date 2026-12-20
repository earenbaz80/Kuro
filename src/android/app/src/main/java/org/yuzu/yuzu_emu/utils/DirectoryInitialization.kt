// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.content.SharedPreferences
import android.content.res.Resources
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import java.io.IOException
import java.util.Locale
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.features.settings.model.BooleanSetting
import org.yuzu.yuzu_emu.features.settings.model.IntSetting
import org.yuzu.yuzu_emu.features.settings.model.Settings
import org.yuzu.yuzu_emu.features.settings.model.StringSetting
import org.yuzu.yuzu_emu.overlay.model.OverlayControlData
import org.yuzu.yuzu_emu.overlay.OverlayProfileManager
import org.yuzu.yuzu_emu.overlay.model.OverlayControl
import org.yuzu.yuzu_emu.overlay.model.OverlayLayout
import org.yuzu.yuzu_emu.utils.PreferenceUtil.migratePreference

object DirectoryInitialization {
    private var userPath: String? = null

    var areDirectoriesReady: Boolean = false

    fun start() {
        if (!areDirectoriesReady) {
            initializeInternalStorage()
            NativeConfig.initializeGlobalConfig()
            ensureEmulatedLocale()
            NativeLibrary.initializeSystem(false)
            NativeLibrary.reloadProfiles()
            migrateSettings()
            ensureDeviceName()
            areDirectoriesReady = true
        }
    }

    private const val PREF_AUTO_REGION = "kuro_emulated_region_auto"
    private const val PREF_AUTO_REGION_VALUE = "kuro_emulated_region_auto_value"
    private const val PREF_AUTO_LANGUAGE = "kuro_emulated_language_auto"
    private const val PREF_AUTO_LANGUAGE_VALUE = "kuro_emulated_language_auto_value"

    // Native defaults before the device locale is applied.
    private const val DEFAULT_REGION_USA = 1
    private const val DEFAULT_LANGUAGE_AMERICAN = 1

    // Settings::Region enum values from settings_enums.ixx.
    private const val REGION_JAPAN = 0
    private const val REGION_USA = 1
    private const val REGION_EUROPE = 2
    private const val REGION_AUSTRALIA = 3
    private const val REGION_CHINA = 4
    private const val REGION_KOREA = 5
    private const val REGION_TAIWAN = 6

    // Settings::Language enum values from settings_enums.ixx.
    private const val LANGUAGE_JAPANESE = 0
    private const val LANGUAGE_AMERICAN = 1
    private const val LANGUAGE_FRENCH = 2
    private const val LANGUAGE_GERMAN = 3
    private const val LANGUAGE_ITALIAN = 4
    private const val LANGUAGE_SPANISH = 5
    private const val LANGUAGE_KOREAN = 7
    private const val LANGUAGE_DUTCH = 8
    private const val LANGUAGE_PORTUGUESE = 9
    private const val LANGUAGE_RUSSIAN = 10
    private const val LANGUAGE_BRITISH = 12
    private const val LANGUAGE_CANADIAN_FRENCH = 13
    private const val LANGUAGE_LATIN_SPANISH = 14
    private const val LANGUAGE_SIMPLIFIED_CHINESE = 15
    private const val LANGUAGE_TRADITIONAL_CHINESE = 16
    private const val LANGUAGE_BRAZILIAN_PORTUGUESE = 17
    private const val LANGUAGE_POLISH = 18
    private const val LANGUAGE_THAI = 19

    private val AMERICAS_COUNTRIES = setOf(
        "419", "AG", "AI", "AR", "AS", "AW", "BB", "BL", "BM", "BO", "BQ", "BR", "BS",
        "BZ", "CA", "CL", "CO", "CR", "CU", "CW", "DM", "DO", "EC", "FK", "GD", "GF",
        "GL", "GP", "GT", "GU", "GY", "HN", "HT", "JM", "KN", "KY", "LC", "MF", "MP",
        "MQ", "MS", "MX", "NI", "PA", "PE", "PM", "PR", "PY", "SR", "SV", "SX", "TC",
        "TT", "UM", "US", "UY", "VC", "VE", "VG", "VI"
    )

    private val OCEANIA_COUNTRIES = setOf(
        "AU", "CC", "CK", "CX", "FJ", "FM", "KI", "MH", "NC", "NF", "NR", "NU", "NZ",
        "PF", "PG", "PN", "PW", "SB", "TK", "TO", "TV", "VU", "WF", "WS"
    )

    private val LATIN_SPANISH_COUNTRIES = setOf(
        "419", "AR", "BO", "CL", "CO", "CR", "CU", "DO", "EC", "GT", "HN", "MX", "NI",
        "PA", "PE", "PR", "PY", "SV", "US", "UY", "VE"
    )

    private val AMERICAN_ENGLISH_COUNTRIES = setOf(
        "AS", "BZ", "FM", "GU", "LR", "MH", "MP", "PH", "PR", "PW", "UM", "US", "VI"
    )

    /**
     * Starts the emulated console region and language from the device locale.
     * Each value keeps following the device until the user selects another value.
     */
    private fun ensureEmulatedLocale() {
        val locale = deviceLocale()
        val prefs = PreferenceManager.getDefaultSharedPreferences(YuzuApplication.appContext)
        var saveConfig = false

        val currentRegion = IntSetting.REGION_INDEX.getInt()
        val autoRegion = emulatedRegionFor(locale)
        if (applyAutoSetting(
                prefs,
                PREF_AUTO_REGION,
                PREF_AUTO_REGION_VALUE,
                currentRegion,
                autoRegion,
                DEFAULT_REGION_USA
            )
        ) {
            IntSetting.REGION_INDEX.setInt(autoRegion)
            saveConfig = true
        }

        val currentLanguage = IntSetting.LANGUAGE_INDEX.getInt()
        val autoLanguage = emulatedLanguageFor(locale, autoRegion)
        if (applyAutoSetting(
                prefs,
                PREF_AUTO_LANGUAGE,
                PREF_AUTO_LANGUAGE_VALUE,
                currentLanguage,
                autoLanguage,
                DEFAULT_LANGUAGE_AMERICAN
            )
        ) {
            IntSetting.LANGUAGE_INDEX.setInt(autoLanguage)
            saveConfig = true
        }

        if (saveConfig) {
            NativeConfig.saveGlobalConfig()
        }
    }

    /**
     * Returns true when the native value must change to [autoValue].
     * A value that no longer matches the last automatic value is a user choice and is kept.
     */
    private fun applyAutoSetting(
        prefs: SharedPreferences,
        flagKey: String,
        valueKey: String,
        current: Int,
        autoValue: Int,
        legacyDefault: Int
    ): Boolean {
        if (prefs.contains(flagKey)) {
            if (!prefs.getBoolean(flagKey, false)) {
                return false
            }
            if (current != prefs.getInt(valueKey, legacyDefault)) {
                prefs.edit {
                    putBoolean(flagKey, false)
                    putInt(valueKey, current)
                }
                return false
            }
        } else if (current != legacyDefault) {
            // Preserve a value the user chose on an older install.
            prefs.edit {
                putBoolean(flagKey, false)
                putInt(valueKey, current)
            }
            return false
        }

        prefs.edit {
            putBoolean(flagKey, true)
            putInt(valueKey, autoValue)
        }
        return current != autoValue
    }

    /**
     * Reads the device locale, not the app language. The app locale has no country, so the
     * system locale list is used first to keep the device region.
     */
    private fun deviceLocale(): Locale {
        val systemLocales = runCatching {
            AndroidSettings.System.getString(
                YuzuApplication.appContext.contentResolver,
                "system_locales"
            )
        }.getOrNull()
        if (!systemLocales.isNullOrBlank()) {
            val primary = systemLocales.substringBefore(',').trim()
            if (primary.isNotEmpty()) {
                val parsed = Locale.forLanguageTag(primary.replace('_', '-'))
                if (parsed.language.isNotEmpty()) {
                    return parsed
                }
            }
        }
        val locales = Resources.getSystem().configuration.locales
        if (locales.size() > 0) {
            return locales[0]
        }
        return Locale.getDefault()
    }

    private fun emulatedRegionFor(locale: Locale): Int {
        val country = locale.country.uppercase(Locale.ROOT)
        val language = locale.language.lowercase(Locale.ROOT)
        return when {
            country == "JP" -> REGION_JAPAN
            country == "KR" -> REGION_KOREA
            country == "CN" -> REGION_CHINA
            country == "TW" || country == "HK" || country == "MO" -> REGION_TAIWAN
            country.isEmpty() -> when (language) {
                "ja" -> REGION_JAPAN
                "ko" -> REGION_KOREA
                "zh" -> if (locale.script.equals("Hant", ignoreCase = true)) {
                    REGION_TAIWAN
                } else {
                    REGION_CHINA
                }
                "en", "es", "pt" -> REGION_USA
                else -> REGION_EUROPE
            }
            country in AMERICAS_COUNTRIES -> REGION_USA
            country in OCEANIA_COUNTRIES -> REGION_AUSTRALIA
            else -> REGION_EUROPE
        }
    }

    private fun emulatedLanguageFor(locale: Locale, region: Int): Int {
        val language = locale.language.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)
        val script = locale.script.lowercase(Locale.ROOT)
        return when (language) {
            "ja" -> LANGUAGE_JAPANESE
            "en" -> if (country.isEmpty() || country in AMERICAN_ENGLISH_COUNTRIES) {
                LANGUAGE_AMERICAN
            } else {
                LANGUAGE_BRITISH
            }
            "fr" -> if (country == "CA" || country in AMERICAS_COUNTRIES) {
                LANGUAGE_CANADIAN_FRENCH
            } else {
                LANGUAGE_FRENCH
            }
            "de" -> LANGUAGE_GERMAN
            "it" -> LANGUAGE_ITALIAN
            "es" -> if (country in LATIN_SPANISH_COUNTRIES ||
                (country.isEmpty() && region == REGION_USA)
            ) {
                LANGUAGE_LATIN_SPANISH
            } else {
                LANGUAGE_SPANISH
            }
            "zh" -> if (script == "hant" || country == "TW" || country == "HK" ||
                country == "MO"
            ) {
                LANGUAGE_TRADITIONAL_CHINESE
            } else {
                LANGUAGE_SIMPLIFIED_CHINESE
            }
            "ko" -> LANGUAGE_KOREAN
            "nl" -> LANGUAGE_DUTCH
            "pt" -> if (country == "BR" || country in AMERICAS_COUNTRIES) {
                LANGUAGE_BRAZILIAN_PORTUGUESE
            } else {
                LANGUAGE_PORTUGUESE
            }
            "ru" -> LANGUAGE_RUSSIAN
            "pl" -> LANGUAGE_POLISH
            "th" -> LANGUAGE_THAI
            else -> if (region == REGION_EUROPE || region == REGION_AUSTRALIA) {
                LANGUAGE_BRITISH
            } else {
                LANGUAGE_AMERICAN
            }
        }
    }

    private const val PREF_AUTO_DEVICE_NAME = "kuro_device_name_auto"
    private const val PREF_AUTO_DEVICE_NAME_VALUE = "kuro_device_name_auto_value"
    private val DEFAULT_DEVICE_NAMES = setOf("", "Eden", "Kuro")

    /**
     * The console name starts as the phone's name. Once the user edits it in
     * System settings, that custom name is kept.
     */
    private fun ensureDeviceName() {
        val phoneName = readPhoneName()
        if (phoneName.isEmpty()) {
            return
        }
        val prefs = PreferenceManager.getDefaultSharedPreferences(YuzuApplication.appContext)
        val current = StringSetting.DEVICE_NAME.getString(true).trim()
        val isLegacyDefault = current in DEFAULT_DEVICE_NAMES
        val hasFlag = prefs.contains(PREF_AUTO_DEVICE_NAME)
        val autoManaged = prefs.getBoolean(PREF_AUTO_DEVICE_NAME, false)
        val lastAuto = prefs.getString(PREF_AUTO_DEVICE_NAME_VALUE, null)

        if (hasFlag) {
            if (!autoManaged) {
                return
            }
            // The user changed the name by hand: stop following the phone name.
            if (!isLegacyDefault && current != lastAuto) {
                prefs.edit { putBoolean(PREF_AUTO_DEVICE_NAME, false) }
                return
            }
        } else if (!isLegacyDefault) {
            // An existing custom name from an older install is preserved.
            prefs.edit { putBoolean(PREF_AUTO_DEVICE_NAME, false) }
            return
        }

        if (current != phoneName) {
            StringSetting.DEVICE_NAME.setString(phoneName)
            NativeConfig.saveGlobalConfig()
        }
        prefs.edit {
            putBoolean(PREF_AUTO_DEVICE_NAME, true)
            putString(PREF_AUTO_DEVICE_NAME_VALUE, phoneName)
        }
    }

    fun markDeviceNameCustom() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(YuzuApplication.appContext)
        prefs.edit { putBoolean(PREF_AUTO_DEVICE_NAME, false) }
    }

    private fun readPhoneName(): String {
        val context = YuzuApplication.appContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = AndroidSettings.Global.getString(
                context.contentResolver,
                AndroidSettings.Global.DEVICE_NAME
            )
            if (!name.isNullOrBlank()) {
                return name.trim().take(64)
            }
        }
        return Build.MODEL.orEmpty().trim().take(64)
    }

    val userDirectory: String?
        get() {
            check(areDirectoriesReady) { "Directory initialization is not ready!" }
            return userPath
        }

    private fun initializeInternalStorage() {
        try {
            userPath = YuzuApplication.appContext.getExternalFilesDir(null)!!.canonicalPath
            NativeLibrary.setAppDirectory(userPath!!)
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun migrateSettings() {
        val preferences = PreferenceManager.getDefaultSharedPreferences(YuzuApplication.appContext)
        var saveConfig = false
        val theme = preferences.migratePreference<Int>(Settings.PREF_THEME)
        if (theme != null) {
            IntSetting.THEME.setInt(theme)
            saveConfig = true
        }

        val themeMode = preferences.migratePreference<Int>(Settings.PREF_THEME_MODE)
        if (themeMode != null) {
            IntSetting.THEME_MODE.setInt(themeMode)
            saveConfig = true
        }

        val staticThemeColor = preferences.migratePreference<Int>(Settings.PREF_STATIC_THEME_COLOR)
        if (staticThemeColor != null) {
            IntSetting.STATIC_THEME_COLOR.setInt(staticThemeColor)
            saveConfig = true
        }

        val blackBackgrounds =
            preferences.migratePreference<Boolean>(Settings.PREF_BLACK_BACKGROUNDS)
        if (blackBackgrounds != null) {
            BooleanSetting.BLACK_BACKGROUNDS.setBoolean(blackBackgrounds)
            saveConfig = true
        }

        val joystickRelCenter =
            preferences.migratePreference<Boolean>(Settings.PREF_MENU_SETTINGS_JOYSTICK_REL_CENTER)
        if (joystickRelCenter != null) {
            BooleanSetting.JOYSTICK_REL_CENTER.setBoolean(joystickRelCenter)
            saveConfig = true
        }

        val dpadSlide =
            preferences.migratePreference<Boolean>(Settings.PREF_MENU_SETTINGS_DPAD_SLIDE)
        if (dpadSlide != null) {
            BooleanSetting.DPAD_SLIDE.setBoolean(dpadSlide)
            saveConfig = true
        }

        val hapticFeedback =
            preferences.migratePreference<Boolean>(Settings.PREF_MENU_SETTINGS_HAPTICS)
        if (hapticFeedback != null) {
            BooleanSetting.HAPTIC_FEEDBACK.setBoolean(hapticFeedback)
            saveConfig = true
        }

        val showPerformanceOverlay =
            preferences.migratePreference<Boolean>(Settings.PREF_MENU_SETTINGS_SHOW_FPS)
        if (showPerformanceOverlay != null) {
            BooleanSetting.SHOW_PERFORMANCE_OVERLAY.setBoolean(showPerformanceOverlay)
            saveConfig = true
        }

        val showInputOverlay =
            preferences.migratePreference<Boolean>(Settings.PREF_MENU_SETTINGS_SHOW_OVERLAY)
        if (showInputOverlay != null) {
            BooleanSetting.SHOW_INPUT_OVERLAY.setBoolean(showInputOverlay)
            saveConfig = true
        }

        val overlayOpacity = preferences.migratePreference<Int>(Settings.PREF_CONTROL_OPACITY)
        if (overlayOpacity != null) {
            IntSetting.OVERLAY_OPACITY.setInt(overlayOpacity)
            saveConfig = true
        }

        val overlayScale = preferences.migratePreference<Int>(Settings.PREF_CONTROL_SCALE)
        if (overlayScale != null) {
            IntSetting.OVERLAY_SCALE.setInt(overlayScale)
            saveConfig = true
        }

        var setOverlayData = false
        val overlayControlData = NativeConfig.getOverlayControlData()
        if (overlayControlData.isEmpty()) {
            val overlayControlDataMap =
                NativeConfig.getOverlayControlData().associateBy { it.id }.toMutableMap()
            for (button in Settings.overlayPreferences) {
                val buttonId = convertButtonId(button)
                var buttonEnabled = preferences.migratePreference<Boolean>(button)
                if (buttonEnabled == null) {
                    buttonEnabled = OverlayProfileManager.defaultEnabled(buttonId)
                }

                var landscapeXPosition = preferences.migratePreference<Float>(
                    "$button-X${Settings.PREF_LANDSCAPE_SUFFIX}"
                )?.toDouble()
                var landscapeYPosition = preferences.migratePreference<Float>(
                    "$button-Y${Settings.PREF_LANDSCAPE_SUFFIX}"
                )?.toDouble()
                if (landscapeXPosition == null || landscapeYPosition == null) {
                    val landscapePosition = OverlayProfileManager.defaultPosition(
                        buttonId,
                        OverlayLayout.Landscape
                    )
                    landscapeXPosition = landscapePosition.first
                    landscapeYPosition = landscapePosition.second
                }

                var portraitXPosition = preferences.migratePreference<Float>(
                    "$button-X${Settings.PREF_PORTRAIT_SUFFIX}"
                )?.toDouble()
                var portraitYPosition = preferences.migratePreference<Float>(
                    "$button-Y${Settings.PREF_PORTRAIT_SUFFIX}"
                )?.toDouble()
                if (portraitXPosition == null || portraitYPosition == null) {
                    val portraitPosition = OverlayProfileManager.defaultPosition(
                        buttonId,
                        OverlayLayout.Portrait
                    )
                    portraitXPosition = portraitPosition.first
                    portraitYPosition = portraitPosition.second
                }

                var foldableXPosition = preferences.migratePreference<Float>(
                    "$button-X${Settings.PREF_FOLDABLE_SUFFIX}"
                )?.toDouble()
                var foldableYPosition = preferences.migratePreference<Float>(
                    "$button-Y${Settings.PREF_FOLDABLE_SUFFIX}"
                )?.toDouble()
                if (foldableXPosition == null || foldableYPosition == null) {
                    val foldablePosition = OverlayProfileManager.defaultPosition(
                        buttonId,
                        OverlayLayout.Foldable
                    )
                    foldableXPosition = foldablePosition.first
                    foldableYPosition = foldablePosition.second
                }

                val controlData = OverlayControlData(
                    buttonId,
                    buttonEnabled,
                    Pair(landscapeXPosition, landscapeYPosition),
                    Pair(portraitXPosition, portraitYPosition),
                    Pair(foldableXPosition, foldableYPosition),
                    OverlayProfileManager.defaultIndividualScale(buttonId)
                )
                overlayControlDataMap[buttonId] = controlData
                setOverlayData = true
            }

            if (setOverlayData) {
                NativeConfig.setOverlayControlData(
                    overlayControlDataMap.map { it.value }.toTypedArray()
                )
                saveConfig = true
            }
        }

        if (saveConfig) {
            NativeConfig.saveGlobalConfig()
        }
    }

    private fun convertButtonId(buttonId: String): String =
        when (buttonId) {
            Settings.PREF_BUTTON_A -> OverlayControl.BUTTON_A.id
            Settings.PREF_BUTTON_B -> OverlayControl.BUTTON_B.id
            Settings.PREF_BUTTON_X -> OverlayControl.BUTTON_X.id
            Settings.PREF_BUTTON_Y -> OverlayControl.BUTTON_Y.id
            Settings.PREF_BUTTON_L -> OverlayControl.BUTTON_L.id
            Settings.PREF_BUTTON_R -> OverlayControl.BUTTON_R.id
            Settings.PREF_BUTTON_ZL -> OverlayControl.BUTTON_ZL.id
            Settings.PREF_BUTTON_ZR -> OverlayControl.BUTTON_ZR.id
            Settings.PREF_BUTTON_PLUS -> OverlayControl.BUTTON_PLUS.id
            Settings.PREF_BUTTON_MINUS -> OverlayControl.BUTTON_MINUS.id
            Settings.PREF_BUTTON_DPAD -> OverlayControl.COMBINED_DPAD.id
            Settings.PREF_STICK_L -> OverlayControl.STICK_L.id
            Settings.PREF_STICK_R -> OverlayControl.STICK_R.id
            Settings.PREF_BUTTON_HOME -> OverlayControl.BUTTON_HOME.id
            Settings.PREF_BUTTON_SCREENSHOT -> OverlayControl.BUTTON_CAPTURE.id
            Settings.PREF_BUTTON_STICK_L -> OverlayControl.BUTTON_STICK_L.id
            Settings.PREF_BUTTON_STICK_R -> OverlayControl.BUTTON_STICK_R.id
            else -> ""
        }
}

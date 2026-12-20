// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings as AndroidSettings
import android.text.format.DateFormat
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.switchos.switchui.SwitchLanguage
import com.switchos.switchui.SwitchSettingsDetailScreen
import com.switchos.switchui.SwitchThemeMode
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.activities.EmulationActivity
import org.yuzu.yuzu_emu.features.input.NativeInput
import org.yuzu.yuzu_emu.features.input.model.AnalogDirection
import org.yuzu.yuzu_emu.features.settings.model.IntSetting
import org.yuzu.yuzu_emu.features.settings.model.LongSetting
import org.yuzu.yuzu_emu.features.settings.model.view.AnalogInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.ButtonInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.InputProfileSetting
import org.yuzu.yuzu_emu.features.settings.model.view.ModifierInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.PathSetting
import org.yuzu.yuzu_emu.features.settings.ui.InputDialogFragment
import org.yuzu.yuzu_emu.features.settings.ui.InputProfileDialogFragment
import org.yuzu.yuzu_emu.features.settings.ui.SettingsViewModel
import org.yuzu.yuzu_emu.features.settings.utils.SettingsFile
import org.yuzu.yuzu_emu.overlay.OverlayColorActivity
import org.yuzu.yuzu_emu.utils.FullscreenHelper
import org.yuzu.yuzu_emu.utils.NativeConfig
import org.yuzu.yuzu_emu.utils.ParamPackage
import org.yuzu.yuzu_emu.utils.PathUtil
import org.yuzu.yuzu_emu.utils.ThemeHelper
import org.yuzu.yuzu_emu.utils.collect
import java.io.File
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Native Compose host for the settings sections migrated out of Kuro's old fragments.
 * Values still live in Kuro's settings backend through [KuroNativeSettings].
 */
class KuroSettingsDetailActivity : AppCompatActivity() {
    private val sectionsState = mutableStateOf(emptyList<com.switchos.switchui.SwitchSettingsSection>())
    private val settingsViewModel: SettingsViewModel by viewModels()
    private var sectionId: String = KuroNativeSettings.SECTION_SYSTEM
    private lateinit var lang: SwitchLanguage
    private var themeMode: SwitchThemeMode = SwitchThemeMode.LIGHT
    private var pendingPathAction: String? = null

    private val directoryPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val action = pendingPathAction
        pendingPathAction = null
        if (uri == null || action == null) return@registerForActivityResult
        val setting = KuroNativeSettings.pathSettingForAction(action) ?: return@registerForActivityResult
        val rawPath = PathUtil.getPathFromUri(uri)
        if (rawPath != null) {
            handleSelectedPath(setting, rawPath)
        } else {
            Toast.makeText(this, R.string.invalid_directory, Toast.LENGTH_SHORT).show()
        }
    }

    private val allFilesPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (hasAllFilesPermission()) {
            pendingPathAction?.let { directoryPickerLauncher.launch(null) }
        } else {
            Toast.makeText(this, R.string.all_files_permission_required, Toast.LENGTH_LONG).show()
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(YuzuApplication.applyLanguage(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setTheme(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        sectionId = intent.getStringExtra(EXTRA_SECTION) ?: KuroNativeSettings.SECTION_SYSTEM
        lang = readLang()
        themeMode = readTheme()
        rebuildSections()
        settingsViewModel.adapterItemChanged.collect(
            this,
            resetState = { settingsViewModel.setAdapterItemChanged(-1) }
        ) { if (it != -1) { rebuildSections(); KuroNativeSettings.persist() } }
        settingsViewModel.reloadListAndNotifyDataset.collect(
            this,
            resetState = { settingsViewModel.setReloadListAndNotifyDataset(false) }
        ) { if (it) { rebuildSections(); KuroNativeSettings.persist() } }
        settingsViewModel.datasetChanged.collect(
            this,
            resetState = { settingsViewModel.setDatasetChanged(false) }
        ) { if (it) { rebuildSections(); KuroNativeSettings.persist() } }
        setContentView(ComposeView(this).apply {
            setContent {
                SwitchSettingsDetailScreen(
                    title = KuroNativeSettings.sectionTitle(this@KuroSettingsDetailActivity, sectionId),
                    sections = sectionsState.value,
                    themeMode = themeMode,
                    lang = lang,
                    onBack = { finish() },
                    onToggle = { key, checked ->
                        KuroNativeSettings.setToggle(this@KuroSettingsDetailActivity, key, checked)
                        afterChange()
                    },
                    onChoice = { key, value ->
                        if (key.startsWith(KuroNativeSettings.PREFIX_PLAYER_MAPPING_FILTER)) {
                            settingsViewModel.currentDevice = value
                            rebuildSections()
                        } else {
                            KuroNativeSettings.setChoice(this@KuroSettingsDetailActivity, key, value)
                            afterChange()
                        }
                    },
                    onSlider = { key, value ->
                        KuroNativeSettings.setSlider(key, value)
                        afterChange()
                    },
                    onText = { key, value ->
                        KuroNativeSettings.setText(key, value)
                        afterChange()
                    },
                    onValueClick = { key -> onValueClick(key) },
                    onOptionsClick = { key -> onOptionsClick(key) }
                )
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (::lang.isInitialized) {
            rebuildSections()
        }
        FullscreenHelper.applyToActivity(this)
    }

    private fun rebuildSections() {
        sectionsState.value = KuroNativeSettings.buildSections(
            this,
            sectionId,
            settingsViewModel.currentDevice
        )
    }

    override fun onStop() {
        super.onStop()
        if (isFinishing) {
            NativeInput.reloadInputDevices()
            NativeLibrary.applySettings()
            NativeConfig.saveGlobalConfig()
        }
    }

    private fun afterChange() {
        KuroNativeSettings.persist()
        if (KuroNativeSettings.consumeNeedsRecreate()) {
            YuzuApplication.syncKuroPrefsFromNative(this)
            recreate()
            return
        }
        rebuildSections()
    }

    private fun onValueClick(key: String) {
        if (KuroNativeSettings.handlePostProcessingAction(key)) {
            rebuildSections()
            return
        }
        val playerIndex = KuroNativeSettings.playerIndexForSection(sectionId)
        if (playerIndex != null) {
            when {
                key == KuroNativeSettings.PREFIX_PLAYER_PROFILE + playerIndex -> {
                    showInputProfiles(playerIndex)
                    return
                }
                key == KuroNativeSettings.playerResetKey(playerIndex) -> {
                    showResetInputDialog(playerIndex)
                    return
                }
                KuroNativeSettings.inputSettingFor(key) != null -> {
                    openInputMapping(key)
                    return
                }
            }
        }
        when {
            key == LongSetting.CUSTOM_RTC.key -> editDateTime(key)
            key == KuroNativeSettings.ACTION_OVERLAY_COLOR ->
                startActivity(OverlayColorActivity.createIntent(this))
            key == KuroNativeSettings.ACTION_EDIT_OVERLAY_LAYOUT ->
                startActivity(EmulationActivity.launchForOverlayEdit(this))
            key == KuroNativeSettings.ACTION_DEBUG ->
                startActivity(createIntent(this, KuroNativeSettings.SECTION_DEBUG))
            key == KuroNativeSettings.ACTION_CUSTOM_PATHS ->
                startActivity(createIntent(this, KuroNativeSettings.SECTION_CUSTOM_PATHS))
            key == KuroNativeSettings.ACTION_RESET_SETTINGS -> showResetDialog()
            key.startsWith(KuroNativeSettings.ACTION_PLAYER_PREFIX) -> {
                val playerNumber = key.removePrefix(KuroNativeSettings.ACTION_PLAYER_PREFIX).toIntOrNull()
                if (playerNumber != null && playerNumber in 1..8) {
                    startActivity(
                        createIntent(this, KuroNativeSettings.playerSectionId(playerNumber - 1))
                    )
                }
            }
            key == KuroNativeSettings.ACTION_PATH_SAVE ||
                key == KuroNativeSettings.ACTION_PATH_NAND ||
                key == KuroNativeSettings.ACTION_PATH_SDMC -> showPathActionDialog(key)
        }
    }

    private fun showInputProfiles(playerIndex: Int) {
        InputProfileDialogFragment.newInstance(
            settingsViewModel,
            InputProfileSetting(playerIndex),
            0
        ).show(supportFragmentManager, InputProfileDialogFragment.TAG)
    }

    private fun openInputMapping(key: String) {
        val setting = KuroNativeSettings.inputSettingFor(key) ?: return
        InputDialogFragment.newInstance(settingsViewModel, setting, 0)
            .show(supportFragmentManager, InputDialogFragment.TAG)
    }

    private fun showResetInputDialog(playerIndex: Int) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reset_mapping)
            .setMessage(R.string.reset_mapping_description)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                NativeInput.resetControllerMappings(playerIndex)
                rebuildSections()
                KuroNativeSettings.persist()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun onOptionsClick(key: String) {
        showInputOptions(key)
    }

    private fun showInputOptions(key: String) {
        val setting = KuroNativeSettings.inputSettingFor(key) ?: return
        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        fun addCheckbox(labelRes: Int, checked: Boolean, onChanged: (Boolean) -> Unit) {
            val checkbox = CheckBox(this).apply {
                text = getString(labelRes)
                isChecked = checked
                setOnCheckedChangeListener { _, value -> onChanged(value) }
            }
            container.addView(
                checkbox,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        lateinit var onApply: () -> Unit
        when (setting) {
            is AnalogInputSetting -> {
                val params = NativeInput.getStickParam(setting.playerIndex, setting.nativeAnalog)
                val isXAxis = setting.analogDirection == AnalogDirection.Left ||
                    setting.analogDirection == AnalogDirection.Right
                val keyName = if (isXAxis) "invert_x" else "invert_y"
                var inverted = params.get(keyName, "+") == "-"
                addCheckbox(R.string.invert_axis, inverted) { inverted = it }
                onApply = {
                    params.set(keyName, if (inverted) "-" else "+")
                    NativeInput.setStickParam(setting.playerIndex, setting.nativeAnalog, params)
                }
            }
            is ModifierInputSetting -> {
                val stickParams = NativeInput.getStickParam(setting.playerIndex, setting.nativeAnalog)
                val modifierParams = ParamPackage(stickParams.get("modifier", ""))
                var inverted = modifierParams.get("inverted", false)
                var toggle = modifierParams.get("toggle", false)
                addCheckbox(R.string.invert_button, inverted) { inverted = it }
                addCheckbox(R.string.toggle_button, toggle) { toggle = it }
                onApply = {
                    modifierParams.set("inverted", inverted)
                    modifierParams.set("toggle", toggle)
                    stickParams.set("modifier", modifierParams.serialize())
                    NativeInput.setStickParam(setting.playerIndex, setting.nativeAnalog, stickParams)
                }
            }
            is ButtonInputSetting -> {
                val params = NativeInput.getButtonParam(setting.playerIndex, setting.nativeButton)
                when {
                    params.has("code") || params.has("button") || params.has("hat") -> {
                        var inverted = params.get("inverted", false)
                        var toggle = params.get("toggle", false)
                        var turbo = params.get("turbo", false)
                        addCheckbox(R.string.invert_button, inverted) { inverted = it }
                        addCheckbox(R.string.toggle_button, toggle) { toggle = it }
                        addCheckbox(R.string.turbo_button, turbo) { turbo = it }
                        onApply = {
                            params.set("inverted", inverted)
                            params.set("toggle", toggle)
                            params.set("turbo", turbo)
                            NativeInput.setButtonParam(
                                setting.playerIndex,
                                setting.nativeButton,
                                params
                            )
                        }
                    }
                    params.has("axis") -> {
                        var invertAxis = params.get("invert", "+") == "-"
                        var inverted = params.get("inverted", false)
                        var toggleAxis = params.get("toggle", false)
                        var threshold = (params.get("threshold", 0.5f) * 100)
                            .toInt()
                            .coerceIn(0, 100)
                        addCheckbox(R.string.invert_axis, invertAxis) { invertAxis = it }
                        addCheckbox(R.string.invert_button, inverted) { inverted = it }
                        addCheckbox(R.string.toggle_axis, toggleAxis) { toggleAxis = it }
                        val thresholdLabel = TextView(this).apply {
                            text = getString(R.string.set_threshold) + ": " + threshold + "%"
                            setPadding(0, dp(8), 0, 0)
                        }
                        container.addView(thresholdLabel)
                        val seekBar = SeekBar(this).apply {
                            max = 100
                            progress = threshold
                            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                                override fun onProgressChanged(
                                    seekBar: SeekBar?,
                                    progress: Int,
                                    fromUser: Boolean
                                ) {
                                    threshold = progress
                                    thresholdLabel.text =
                                        getString(R.string.set_threshold) + ": " + threshold + "%"
                                }
                                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                            })
                        }
                        container.addView(seekBar)
                        onApply = {
                            params.set("invert", if (invertAxis) "-" else "+")
                            params.set("inverted", inverted)
                            params.set("toggle", toggleAxis)
                            params.set("threshold", threshold / 100f)
                            NativeInput.setButtonParam(
                                setting.playerIndex,
                                setting.nativeButton,
                                params
                            )
                        }
                    }
                    else -> return
                }
            }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(setting.title)
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                onApply()
                rebuildSections()
                KuroNativeSettings.persist()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showResetDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reset_all_settings)
            .setMessage(R.string.reset_all_settings_description)
            .setPositiveButton(android.R.string.ok) { _, _ -> resetAllSettings() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun resetAllSettings() {
        NativeConfig.unloadGlobalConfig()
        val settingsFile = SettingsFile.getSettingsFile(SettingsFile.FILE_NAME_CONFIG)
        if (!settingsFile.delete()) {
            throw IOException("Failed to delete $settingsFile")
        }
        NativeConfig.initializeGlobalConfig()
        Toast.makeText(this, R.string.settings_reset, Toast.LENGTH_LONG).show()
        finish()
    }

    private fun showPathActionDialog(action: String) {
        val setting = KuroNativeSettings.pathSettingForAction(action) ?: return
        if (setting.isUsingDefaultPath()) {
            choosePath(action)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(setting.title)
            .setItems(
                arrayOf(
                    getString(R.string.kuro_setup_choose_folder),
                    getString(R.string.reset_to_nand)
                )
            ) { _, which ->
                if (which == 0) {
                    choosePath(action)
                } else {
                    showPathResetDialog(setting)
                }
            }
            .show()
    }

    private fun choosePath(action: String) {
        pendingPathAction = action
        if (!hasAllFilesPermission()) {
            showAllFilesPermissionDialog()
        } else {
            directoryPickerLauncher.launch(null)
        }
    }

    private fun showAllFilesPermissionDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.all_files_permission_required)
            .setMessage(R.string.all_files_permission_required)
            .setPositiveButton(R.string.grant_permission) { _, _ -> requestAllFilesPermission() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun requestAllFilesPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
            intent.data = "package:$packageName".toUri()
            allFilesPermissionLauncher.launch(intent)
        }
    }

    private fun hasAllFilesPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }

    private fun handleSelectedPath(pathSetting: PathSetting, path: String) {
        if (!PathUtil.validateDirectory(path)) {
            Toast.makeText(this, R.string.invalid_directory, Toast.LENGTH_SHORT).show()
            return
        }
        if (pathSetting.pathType == PathSetting.PathType.SAVE_DATA) {
            val oldPath = pathSetting.getCurrentPath()
            if (oldPath != path) {
                promptSaveMigration(pathSetting, oldPath, path)
            }
        } else {
            setPathAndNotify(pathSetting, path)
        }
    }

    private fun promptSaveMigration(
        pathSetting: PathSetting,
        fromPath: String,
        toPath: String
    ) {
        val sourceSavePath = "$fromPath/user/save"
        val destSavePath = "$toPath/user/save"
        val sourceSaveDir = File(sourceSavePath)
        val destSaveDir = File(destSavePath)
        val sourceHasSaves = PathUtil.hasContent(sourceSavePath)
        val destHasSaves = PathUtil.hasContent(destSavePath)

        if (!sourceHasSaves) {
            setPathAndNotify(pathSetting, toPath)
            return
        }
        val message = if (destHasSaves) {
            R.string.destination_has_saves
        } else {
            R.string.migrate_save_data_question
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.migrate_save_data)
            .setMessage(message)
            .setPositiveButton(R.string.confirm) { _, _ ->
                migrateSaveData(pathSetting, sourceSaveDir, destSaveDir, toPath)
            }
            .setNegativeButton(R.string.skip_migration) { _, _ ->
                setPathAndNotify(pathSetting, toPath)
            }
            .setNeutralButton(R.string.cancel, null)
            .show()
    }

    private fun migrateSaveData(
        pathSetting: PathSetting,
        sourceDir: File,
        destDir: File,
        newPath: String
    ) {
        Thread {
            val success = PathUtil.copyDirectory(sourceDir, destDir, overwrite = true)
            runOnUiThread {
                if (success) {
                    setPathAndNotify(pathSetting, newPath)
                    Toast.makeText(
                        this,
                        R.string.save_migration_complete,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        R.string.save_migration_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }

    private fun setPathAndNotify(pathSetting: PathSetting, path: String) {
        pathSetting.setPath(path)
        NativeConfig.saveGlobalConfig()
        NativeConfig.reloadGlobalConfig()
        val messageResId = if (pathSetting.pathType == PathSetting.PathType.SAVE_DATA) {
            R.string.save_directory_set
        } else {
            R.string.path_set
        }
        Toast.makeText(this, messageResId, Toast.LENGTH_SHORT).show()
        sectionsState.value = KuroNativeSettings.buildSections(this, sectionId)
    }

    private fun showPathResetDialog(pathSetting: PathSetting) {
        if (pathSetting.isUsingDefaultPath()) return
        val currentPath = pathSetting.getCurrentPath()
        val defaultPath = pathSetting.getDefaultPath()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reset_to_nand)
            .setMessage(R.string.migrate_save_data_question)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val sourceSaveDir = File(currentPath, "user/save")
                val destSaveDir = File(defaultPath, "user/save")
                if (sourceSaveDir.exists() && sourceSaveDir.listFiles()?.isNotEmpty() == true) {
                    migrateSaveData(pathSetting, sourceSaveDir, destSaveDir, defaultPath)
                } else {
                    setPathAndNotify(pathSetting, defaultPath)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun editDateTime(key: String) {
        val zone = TimeZone.getTimeZone("UTC")
        val initial = Calendar.getInstance(zone).apply {
            timeInMillis = KuroNativeSettings.dateTimeValue(key) * 1000L
        }
        val datePicker = DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedDate = Calendar.getInstance(zone).apply {
                    clear()
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        val epochSeconds = selectedDate.timeInMillis / 1000L +
                            hour.toLong() * 3600L + minute.toLong() * 60L
                        KuroNativeSettings.setDateTime(key, epochSeconds)
                        afterChange()
                    },
                    initial.get(Calendar.HOUR_OF_DAY),
                    initial.get(Calendar.MINUTE),
                    DateFormat.is24HourFormat(this)
                ).show()
            },
            initial.get(Calendar.YEAR),
            initial.get(Calendar.MONTH),
            initial.get(Calendar.DAY_OF_MONTH)
        )
        datePicker.show()
    }

    private fun readTheme(): SwitchThemeMode {
        val dark = when (ThemeHelper.effectiveThemeMode()) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        return if (dark) SwitchThemeMode.DARK else SwitchThemeMode.LIGHT
    }

    private fun readLang(): SwitchLanguage {
        val code = YuzuApplication.languageCodeForIndex(IntSetting.APP_LANGUAGE.getInt(false))
        if (code == "system") {
            return SwitchLanguage.fromLocale(Locale.getDefault())
        }
        val languageCode = if (code == "pt") "pt-PT" else code
        return SwitchLanguage.fromCode(languageCode)
            ?: SwitchLanguage.fromLocale(Locale.getDefault())
    }

    companion object {
        private const val EXTRA_SECTION = "section"

        fun createIntent(context: Context, sectionId: String): Intent =
            Intent(context, KuroSettingsDetailActivity::class.java)
                .putExtra(EXTRA_SECTION, sectionId)
    }
}

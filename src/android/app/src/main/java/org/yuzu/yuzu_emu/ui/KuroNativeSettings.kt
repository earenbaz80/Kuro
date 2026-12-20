// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import android.os.Build
import android.widget.Toast
import com.switchos.switchui.SwitchSettingChoice
import com.switchos.switchui.SwitchSettingControl
import com.switchos.switchui.SwitchSettingEntry
import com.switchos.switchui.SwitchSettingsSection
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.features.input.NativeInput
import org.yuzu.yuzu_emu.features.input.model.AnalogDirection
import org.yuzu.yuzu_emu.features.input.model.NativeAnalog
import org.yuzu.yuzu_emu.features.input.model.NativeButton
import org.yuzu.yuzu_emu.features.input.model.NpadStyleIndex
import org.yuzu.yuzu_emu.features.input.model.PlayerInput
import org.yuzu.yuzu_emu.features.settings.model.AbstractSetting
import org.yuzu.yuzu_emu.features.settings.model.BooleanSetting
import org.yuzu.yuzu_emu.features.settings.model.ByteSetting
import org.yuzu.yuzu_emu.features.settings.model.FxUniformSliderSetting
import org.yuzu.yuzu_emu.features.settings.model.IntSetting
import org.yuzu.yuzu_emu.features.settings.model.LongSetting
import org.yuzu.yuzu_emu.features.settings.model.Settings
import org.yuzu.yuzu_emu.features.settings.model.ShortSetting
import org.yuzu.yuzu_emu.features.settings.model.StringSetting
import org.yuzu.yuzu_emu.features.settings.model.view.AnalogInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.ButtonInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.DateTimeSetting
import org.yuzu.yuzu_emu.features.settings.model.view.InputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.ModifierInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.PathSetting
import org.yuzu.yuzu_emu.features.settings.model.view.SettingsItem
import org.yuzu.yuzu_emu.features.settings.model.view.SingleChoiceSetting
import org.yuzu.yuzu_emu.features.settings.model.view.SliderSetting
import org.yuzu.yuzu_emu.features.settings.model.view.SpinBoxSetting
import org.yuzu.yuzu_emu.features.settings.model.view.StringInputSetting
import org.yuzu.yuzu_emu.features.settings.model.view.SwitchSetting
import org.yuzu.yuzu_emu.overlay.OverlayProfileManager
import org.yuzu.yuzu_emu.utils.DirectoryInitialization
import org.yuzu.yuzu_emu.utils.FullscreenHelper
import org.yuzu.yuzu_emu.utils.InputHandler
import org.yuzu.yuzu_emu.utils.LosslessScalingHelper
import org.yuzu.yuzu_emu.utils.NativeConfig
import org.yuzu.yuzu_emu.utils.NativePostProcessing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Bridge between the native Compose settings screens and Kuro's settings backend.
 *
 * Kuro keeps owning values, defaults, option lists and persistence. This object only
 * turns the existing [SettingsItem] metadata into Compose rows and writes changes back.
 */
object KuroNativeSettings {
    const val SECTION_SYSTEM = "emu_system"
    const val SECTION_GRAPHICS = "emu_graphics"
    const val SECTION_AUDIO = "emu_audio"
    const val SECTION_CONTROLS = "emu_controls"
    const val SECTION_CONTROLS_PLAYER_PREFIX = "emu_controls_player_"
    const val SECTION_INPUT_OVERLAY = "emu_input_overlay"
    const val SECTION_PERFORMANCE_OVERLAY = "emu_performance_overlay"
    const val SECTION_SOC_OVERLAY = "emu_device_overlay"
    const val SECTION_FRAME_GEN = "emu_frame_gen"
    const val SECTION_ADVANCED = "emu_advanced"
    const val SECTION_DEBUG = "emu_debug"
    const val SECTION_CUSTOM_PATHS = "emu_custom_paths"
    const val SECTION_APP_EXTRAS = "app_settings"
    const val SECTION_POST_PROCESSING = "emu_post_processing"

    const val ACTION_OVERLAY_COLOR = "action_overlay_color"
    const val ACTION_EDIT_OVERLAY_LAYOUT = "action_edit_overlay_layout"
    const val ACTION_DEBUG = "action_debug"
    const val ACTION_CUSTOM_PATHS = "action_custom_paths"
    const val ACTION_RESET_SETTINGS = "action_reset_settings"
    const val ACTION_PLAYER_PREFIX = "action_player_"
    const val PREFIX_PLAYER_CONNECTED = "player_connected:"
    const val PREFIX_PLAYER_TYPE = "player_controller_type:"
    const val PREFIX_PLAYER_AUTO_MAP = "player_auto_map:"
    const val PREFIX_PLAYER_MAPPING_FILTER = "player_mapping_filter:"
    const val PREFIX_PLAYER_PROFILE = "player_profile:"
    const val PREFIX_PLAYER_RESET = "player_reset:"
    const val PREFIX_PLAYER_VIBRATION = "player_vibration:"
    const val PREFIX_PLAYER_SYSTEM_VIBRATOR = "player_system_vibrator:"
    const val PREFIX_PLAYER_VIBRATION_STRENGTH = "player_vibration_strength:"
    const val PREFIX_PLAYER_BUTTON = "player_button:"
    const val PREFIX_PLAYER_ANALOG = "player_analog:"
    const val PREFIX_PLAYER_MODIFIER = "player_modifier:"
    const val PREFIX_PLAYER_RANGE = "player_range:"
    const val PREFIX_PLAYER_DEADZONE = "player_deadzone:"
    const val PREFIX_PLAYER_MODIFIER_RANGE = "player_modifier_range:"
    const val ACTION_PATH_SAVE = "action_path_save"
    const val ACTION_PATH_NAND = "action_path_nand"
    const val ACTION_PATH_SDMC = "action_path_sdmc"

    private const val KEY_BLACK_BACKGROUNDS = "kuro_black_backgrounds"
    private const val KEY_FULLSCREEN = "kuro_fullscreen"
    private const val ACTION_PP_TOGGLE_LIST = "action_pp_toggle_list"
    private const val ACTION_PP_PRESETS = "action_pp_presets"
    private const val ACTION_PP_REMOVE_ALL = "action_pp_remove_all"
    private const val ACTION_PP_PRESET_NONE = "action_pp_preset_none"
    private const val ACTION_PP_PRESET_RESET = "action_pp_preset_reset"
    private const val KEY_PP_NEW_PRESET = "action_pp_new_preset"
    private const val PREFIX_PP_EFFECT = "pp_effect_"
    private const val PREFIX_PP_PRESET_APPLY = "pp_preset_apply_"
    private const val PREFIX_PP_PRESET_DELETE = "pp_preset_delete_"
    private const val PREFIX_PP_SHADER_TOGGLE = "pp_shader_toggle_"
    private const val PREFIX_PP_SHADER_REMOVE = "pp_shader_remove_"
    private const val PREFIX_PP_SHADER_RESET = "pp_shader_reset_"
    private const val PREFIX_PP_UNIFORM = "pp_uniform_"

    private var needsRecreate = false
    private var postProcessingSynced = false
    private var shaderPickerOpen = false
    private var presetPickerOpen = false
    private val expandedShaderSlots = mutableSetOf<Int>()

    fun playerSectionId(playerIndex: Int): String = SECTION_CONTROLS_PLAYER_PREFIX + playerIndex

    fun playerIndexForSection(sectionId: String): Int? =
        if (sectionId.startsWith(SECTION_CONTROLS_PLAYER_PREFIX)) {
            sectionId.removePrefix(SECTION_CONTROLS_PLAYER_PREFIX).toIntOrNull()?.takeIf { it in 0 until 8 }
        } else {
            null
        }

    fun playerConnectedKey(playerIndex: Int): String = PREFIX_PLAYER_CONNECTED + playerIndex

    fun playerResetKey(playerIndex: Int): String = PREFIX_PLAYER_RESET + playerIndex

    fun sectionTitle(context: Context, sectionId: String): String {
        playerIndexForSection(sectionId)?.let { return Settings.getPlayerString(it + 1) }
        return context.getString(
            when (sectionId) {
                SECTION_SYSTEM -> R.string.preferences_system
                SECTION_GRAPHICS -> R.string.preferences_graphics
                SECTION_AUDIO -> R.string.preferences_audio
                SECTION_CONTROLS -> R.string.preferences_controls
                SECTION_INPUT_OVERLAY -> R.string.input_overlay_options
                SECTION_PERFORMANCE_OVERLAY -> R.string.stats_overlay_options
                SECTION_SOC_OVERLAY -> R.string.soc_overlay_options
                SECTION_FRAME_GEN -> R.string.frame_gen
                SECTION_ADVANCED -> R.string.advanced_settings
                SECTION_DEBUG -> R.string.preferences_debug
                SECTION_CUSTOM_PATHS -> R.string.preferences_custom_paths
                SECTION_APP_EXTRAS -> R.string.kuro_extra_app_settings
                SECTION_POST_PROCESSING -> R.string.post_processing
                else -> R.string.preferences_settings
            }
        )
    }

    fun buildSections(
        context: Context,
        sectionId: String,
        currentDevice: Int = 0
    ): List<SwitchSettingsSection> {
        playerIndexForSection(sectionId)?.let {
            return controlPlayerSections(context, it, currentDevice)
        }
        return when (sectionId) {
            SECTION_SYSTEM -> systemSections(context)
            SECTION_GRAPHICS -> graphicsSections(context)
            SECTION_AUDIO -> audioSections(context)
            SECTION_CONTROLS -> controlSections()
            SECTION_INPUT_OVERLAY -> inputOverlaySections(context)
            SECTION_PERFORMANCE_OVERLAY -> performanceOverlaySections(context)
            SECTION_SOC_OVERLAY -> socOverlaySections(context)
            SECTION_FRAME_GEN -> frameGenSections(context)
            SECTION_ADVANCED -> advancedSections(context)
            SECTION_DEBUG -> debugSections(context)
            SECTION_CUSTOM_PATHS -> customPathSections()
            SECTION_APP_EXTRAS -> appExtraSections(context)
            SECTION_POST_PROCESSING -> postProcessingSections(context)
            else -> emptyList()
        }
    }

    private fun systemSections(context: Context): List<SwitchSettingsSection> = buildList {
        add(
            SwitchSettingsSection(
                entries = entries(
                    context,
                    listOf(
                        StringSetting.DEVICE_NAME.key,
                        BooleanSetting.RENDERER_USE_SPEED_LIMIT.key,
                        ShortSetting.RENDERER_SPEED_LIMIT.key,
                        ShortSetting.RENDERER_TURBO_SPEED_LIMIT.key,
                        ShortSetting.RENDERER_SLOW_SPEED_LIMIT.key,
                        BooleanSetting.USE_DOCKED_MODE.key,
                        IntSetting.REGION_INDEX.key,
                        IntSetting.LANGUAGE_INDEX.key,
                        BooleanSetting.USE_CUSTOM_RTC.key,
                        LongSetting.CUSTOM_RTC.key
                    )
                )
            )
        )
        add(
            SwitchSettingsSection(
                title = context.getString(R.string.clocks),
                entries = entries(
                    context,
                    listOf(
                        IntSetting.FAST_CPU_TIME.key,
                        IntSetting.FAST_GPU_TIME.key,
                        BooleanSetting.CORE_SYNC_CORE_SPEED.key,
                        BooleanSetting.ENABLE_CHEATS_BY_DEFAULT.key,
                        IntSetting.MEMORY_LAYOUT.key,
                        BooleanSetting.USE_CUSTOM_CPU_TICKS.key,
                        IntSetting.CPU_TICKS.key
                    )
                )
            )
        )
        if (!NativeConfig.isPerGameConfigLoaded()) {
            add(
                SwitchSettingsSection(
                    title = context.getString(R.string.network),
                    entries = entries(context, listOf(StringSetting.WEB_USERNAME.key))
                )
            )
        }
    }

    private fun audioSections(context: Context): List<SwitchSettingsSection> = listOf(
        SwitchSettingsSection(
            entries = entries(
                context,
                listOf(
                    IntSetting.AUDIO_OUTPUT_ENGINE.key,
                    ByteSetting.AUDIO_VOLUME.key
                )
            )
        )
    )

    private fun graphicsSections(context: Context): List<SwitchSettingsSection> {
        val sharpness = if (isSharpnessScalingFilterSelected(context)) {
            listOf(IntSetting.FSR_SHARPENING_SLIDER.key)
        } else {
            emptyList()
        }
        val basicKeys = listOf(
            IntSetting.RENDERER_RESOLUTION.key,
            IntSetting.RENDERER_VSYNC.key,
            IntSetting.RENDERER_SCALING_FILTER.key
        ) + sharpness + listOf(
            IntSetting.RENDERER_ANTI_ALIASING.key
        )
        val advancedKeys = listOf(
            IntSetting.RENDERER_ACCURACY.key,
            IntSetting.DMA_ACCURACY.key,
            IntSetting.GPU_FENCE_BEHAVIOR.key,
            IntSetting.MAX_ANISOTROPY.key,
            IntSetting.RENDERER_VRAM_USAGE_MODE.key,
            IntSetting.RENDERER_ASTC_DECODE_METHOD.key,
            IntSetting.RENDERER_NVDEC_EMULATION.key,
            BooleanSetting.SYNC_MEMORY_OPERATIONS.key,
            BooleanSetting.RENDERER_USE_DISK_SHADER_CACHE.key,
            BooleanSetting.RENDERER_FORCE_MAX_CLOCK.key,
            BooleanSetting.RENDERER_REACTIVE_FLUSHING.key,
            BooleanSetting.ENABLE_BUFFER_HISTORY.key,
            BooleanSetting.USE_OPTIMIZED_VERTEX_BUFFERS.key
        )
        val hacksKeys = listOf(
            BooleanSetting.SKIP_CPU_INNER_INVALIDATION.key,
            BooleanSetting.FIX_BLOOM_EFFECTS.key,
            BooleanSetting.EMULATE_BGR565.key,
            BooleanSetting.RENDERER_ASYNCHRONOUS_SHADERS.key,
            IntSetting.ANDROID_PIPELINE_WORKERS.key,
            BooleanSetting.RENDERER_ASYNCHRONOUS_GPU_EMULATION.key
        )
        val extensionsKeys = listOf(
            IntSetting.RENDERER_DYNA_STATE.key,
            BooleanSetting.RENDERER_VERTEX_INPUT_DYNAMIC_STATE.key,
            IntSetting.RENDERER_SAMPLE_SHADING.key
        )
        val displayKeys = listOf(
            IntSetting.RENDERER_SCREEN_LAYOUT.key,
            IntSetting.RENDERER_ASPECT_RATIO.key,
            IntSetting.VERTICAL_ALIGNMENT.key,
            BooleanSetting.PICTURE_IN_PICTURE.key
        )
        return listOf(
            SwitchSettingsSection(entries = entries(context, basicKeys)),
            SwitchSettingsSection(
                title = context.getString(R.string.advanced),
                entries = entries(context, advancedKeys)
            ),
            SwitchSettingsSection(
                title = context.getString(R.string.hacks),
                entries = entries(context, hacksKeys) + gpuUnswizzleEntries(context)
            ),
            SwitchSettingsSection(
                title = context.getString(R.string.extensions),
                entries = entries(context, extensionsKeys)
            ),
            SwitchSettingsSection(
                title = context.getString(R.string.display),
                entries = entries(context, displayKeys)
            )
        )
    }

    private fun controlSections(): List<SwitchSettingsSection> {
        val inputSettings = NativeConfig.getInputSettings(true)
        val entries = (0 until 8).map { index ->
            actionEntry(
                id = ACTION_PLAYER_PREFIX + (index + 1),
                title = Settings.getPlayerString(index + 1),
                description = inputSettings.getOrNull(index)?.profileName.orEmpty()
            )
        }
        return listOf(SwitchSettingsSection(entries = entries))
    }

    private fun controlPlayerSections(
        context: Context,
        playerIndex: Int,
        currentDevice: Int
    ): List<SwitchSettingsSection> {
        InputHandler.updateControllerData()
        val playerSettings = NativeConfig.getInputSettings(true).getOrNull(playerIndex)
        val connected = NativeInput.getIsConnected(playerIndex)
        val unknown = context.getString(R.string.unknown)
        val styleIndex = NativeInput.getStyleIndex(playerIndex)

        val general = mutableListOf<SwitchSettingEntry>()
        general.add(
            SwitchSettingEntry(
                id = PREFIX_PLAYER_CONNECTED + playerIndex,
                title = context.getString(R.string.connected),
                control = SwitchSettingControl.Toggle(connected)
            )
        )
        if (connected) {
            val styleTags = NativeInput.getSupportedStyleTags(playerIndex)
            general.add(
                SwitchSettingEntry(
                    id = PREFIX_PLAYER_TYPE + playerIndex,
                    title = context.getString(R.string.controller_type),
                    control = SwitchSettingControl.Choice(
                        value = styleTags.indexOfFirst { it == styleIndex },
                        choices = styleTags.mapIndexed { index, tag ->
                            SwitchSettingChoice(index, context.getString(tag.nameId))
                        }
                    )
                )
            )
        }
        val autoChoices = InputHandler.registeredControllers.mapNotNull { controller ->
            val port = controller.get("port", -1)
            if (port == 100 || port == -1) null else controller.get("display", unknown)
        }.mapIndexed { index, label -> SwitchSettingChoice(index, label) }
        general.add(
            SwitchSettingEntry(
                id = PREFIX_PLAYER_AUTO_MAP + playerIndex,
                title = context.getString(R.string.auto_map),
                description = context.getString(R.string.auto_map_description),
                control = SwitchSettingControl.Choice(value = -1, choices = autoChoices)
            )
        )
        val filterChoices = InputHandler.registeredControllers.mapNotNull { controller ->
            if (controller.get("port", 0) == 100) null else controller.get("display", unknown)
        }.mapIndexed { index, label -> SwitchSettingChoice(index, label) }
        general.add(
            SwitchSettingEntry(
                id = PREFIX_PLAYER_MAPPING_FILTER + playerIndex,
                title = context.getString(R.string.input_mapping_filter),
                description = context.getString(R.string.input_mapping_filter_description),
                control = SwitchSettingControl.Choice(value = currentDevice, choices = filterChoices)
            )
        )
        general.add(
            actionEntry(
                id = PREFIX_PLAYER_PROFILE + playerIndex,
                title = context.getString(R.string.profile),
                label = playerSettings?.profileName.orEmpty().ifEmpty {
                    context.getString(R.string.not_set)
                }
            )
        )
        general.add(
            actionEntry(
                id = PREFIX_PLAYER_RESET + playerIndex,
                title = context.getString(R.string.reset_to_default)
            )
        )
        val sections = mutableListOf(SwitchSettingsSection(entries = general))

        fun button(nativeButton: NativeButton, titleRes: Int): SwitchSettingEntry {
            val key = "$PREFIX_PLAYER_BUTTON$playerIndex:${nativeButton.int}"
            return inputEntry(key, ButtonInputSetting(playerIndex, nativeButton, titleId = titleRes))
        }

        fun analogEntry(stick: NativeAnalog, direction: AnalogDirection): SwitchSettingEntry {
            val titleRes = when (direction) {
                AnalogDirection.Up -> R.string.up
                AnalogDirection.Down -> R.string.down
                AnalogDirection.Left -> R.string.left
                AnalogDirection.Right -> R.string.right
            }
            val key = "$PREFIX_PLAYER_ANALOG$playerIndex:${stick.int}:${direction.int}"
            return inputEntry(
                key,
                AnalogInputSetting(playerIndex, stick, direction, titleId = titleRes)
            )
        }

        fun stickSlider(
            prefix: String,
            stick: NativeAnalog,
            param: String,
            labelRes: Int,
            defaultValue: Float,
            min: Int = 0,
            max: Int = 100
        ): SwitchSettingEntry {
            val params = NativeInput.getStickParam(playerIndex, stick)
            return SwitchSettingEntry(
                id = "$prefix$playerIndex:${stick.int}",
                title = context.getString(labelRes),
                control = SwitchSettingControl.Slider(
                    value = (params.get(param, defaultValue) * 100).toInt(),
                    min = min,
                    max = max
                )
            )
        }

        fun extraStickEntries(stick: NativeAnalog): List<SwitchSettingEntry> {
            val params = NativeInput.getStickParam(playerIndex, stick)
            return if (NativeInput.isController(params)) {
                listOf(
                    stickSlider(
                        PREFIX_PLAYER_RANGE,
                        stick,
                        "range",
                        R.string.range,
                        0.95f,
                        min = 25,
                        max = 150
                    ),
                    stickSlider(
                        PREFIX_PLAYER_DEADZONE,
                        stick,
                        "deadzone",
                        R.string.deadzone,
                        0.15f
                    )
                )
            } else {
                listOf(
                    inputEntry(
                        "$PREFIX_PLAYER_MODIFIER$playerIndex:${stick.int}",
                        ModifierInputSetting(playerIndex, stick, titleId = R.string.modifier)
                    ),
                    stickSlider(
                        PREFIX_PLAYER_MODIFIER_RANGE,
                        stick,
                        "modifier_scale",
                        R.string.modifier_range,
                        0.5f
                    )
                )
            }
        }

        val buttonEntries = when (styleIndex) {
            NpadStyleIndex.Fullkey,
            NpadStyleIndex.Handheld,
            NpadStyleIndex.JoyconDual -> listOf(
                button(NativeButton.A, R.string.button_a),
                button(NativeButton.B, R.string.button_b),
                button(NativeButton.X, R.string.button_x),
                button(NativeButton.Y, R.string.button_y),
                button(NativeButton.Plus, R.string.button_plus),
                button(NativeButton.Minus, R.string.button_minus),
                button(NativeButton.Home, R.string.button_home),
                button(NativeButton.Capture, R.string.button_capture)
            )
            NpadStyleIndex.JoyconLeft -> listOf(
                button(NativeButton.Minus, R.string.button_minus),
                button(NativeButton.Capture, R.string.button_capture)
            )
            NpadStyleIndex.JoyconRight -> listOf(
                button(NativeButton.A, R.string.button_a),
                button(NativeButton.B, R.string.button_b),
                button(NativeButton.X, R.string.button_x),
                button(NativeButton.Y, R.string.button_y),
                button(NativeButton.Plus, R.string.button_plus),
                button(NativeButton.Home, R.string.button_home)
            )
            NpadStyleIndex.GameCube -> listOf(
                button(NativeButton.A, R.string.button_a),
                button(NativeButton.B, R.string.button_b),
                button(NativeButton.X, R.string.button_x),
                button(NativeButton.Y, R.string.button_y),
                button(NativeButton.Plus, R.string.start_pause)
            )
            else -> emptyList()
        }
        if (buttonEntries.isNotEmpty()) {
            sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.buttons),
                    entries = buttonEntries
                )
            )
        }

        when (styleIndex) {
            NpadStyleIndex.Fullkey,
            NpadStyleIndex.Handheld,
            NpadStyleIndex.JoyconDual,
            NpadStyleIndex.JoyconLeft -> sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.dpad),
                    entries = listOf(
                        button(NativeButton.DUp, R.string.up),
                        button(NativeButton.DDown, R.string.down),
                        button(NativeButton.DLeft, R.string.left),
                        button(NativeButton.DRight, R.string.right)
                    )
                )
            )
            else -> Unit
        }

        when (styleIndex) {
            NpadStyleIndex.Fullkey,
            NpadStyleIndex.Handheld,
            NpadStyleIndex.JoyconDual,
            NpadStyleIndex.JoyconLeft -> sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.left_stick),
                    entries = buildList {
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Up))
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Down))
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Left))
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Right))
                        add(button(NativeButton.LStick, R.string.pressed))
                        addAll(extraStickEntries(NativeAnalog.LStick))
                    }
                )
            )
            NpadStyleIndex.GameCube -> sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.control_stick),
                    entries = buildList {
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Up))
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Down))
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Left))
                        add(analogEntry(NativeAnalog.LStick, AnalogDirection.Right))
                        addAll(extraStickEntries(NativeAnalog.LStick))
                    }
                )
            )
            else -> Unit
        }

        when (styleIndex) {
            NpadStyleIndex.Fullkey,
            NpadStyleIndex.Handheld,
            NpadStyleIndex.JoyconDual,
            NpadStyleIndex.JoyconRight -> sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.right_stick),
                    entries = buildList {
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Up))
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Down))
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Left))
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Right))
                        add(button(NativeButton.RStick, R.string.pressed))
                        addAll(extraStickEntries(NativeAnalog.RStick))
                    }
                )
            )
            NpadStyleIndex.GameCube -> sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.c_stick),
                    entries = buildList {
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Up))
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Down))
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Left))
                        add(analogEntry(NativeAnalog.RStick, AnalogDirection.Right))
                        addAll(extraStickEntries(NativeAnalog.RStick))
                    }
                )
            )
            else -> Unit
        }

        val triggerEntries = when (styleIndex) {
            NpadStyleIndex.Fullkey,
            NpadStyleIndex.Handheld -> listOf(
                button(NativeButton.L, R.string.button_l),
                button(NativeButton.R, R.string.button_r),
                button(NativeButton.ZL, R.string.button_zl),
                button(NativeButton.ZR, R.string.button_zr)
            )
            NpadStyleIndex.JoyconDual -> listOf(
                button(NativeButton.L, R.string.button_l),
                button(NativeButton.R, R.string.button_r),
                button(NativeButton.ZL, R.string.button_zl),
                button(NativeButton.ZR, R.string.button_zr),
                button(NativeButton.SLLeft, R.string.button_sl_left),
                button(NativeButton.SRLeft, R.string.button_sr_left),
                button(NativeButton.SLRight, R.string.button_sl_right),
                button(NativeButton.SRRight, R.string.button_sr_right)
            )
            NpadStyleIndex.JoyconLeft -> listOf(
                button(NativeButton.L, R.string.button_l),
                button(NativeButton.ZL, R.string.button_zl),
                button(NativeButton.SLLeft, R.string.button_sl_left),
                button(NativeButton.SRLeft, R.string.button_sr_left)
            )
            NpadStyleIndex.JoyconRight -> listOf(
                button(NativeButton.R, R.string.button_r),
                button(NativeButton.ZR, R.string.button_zr),
                button(NativeButton.SLRight, R.string.button_sl_right),
                button(NativeButton.SRRight, R.string.button_sr_right)
            )
            NpadStyleIndex.GameCube -> listOf(
                button(NativeButton.R, R.string.button_z),
                button(NativeButton.ZL, R.string.button_l),
                button(NativeButton.ZR, R.string.button_r)
            )
            else -> emptyList()
        }
        if (triggerEntries.isNotEmpty()) {
            sections.add(
                SwitchSettingsSection(
                    title = context.getString(R.string.triggers),
                    entries = triggerEntries
                )
            )
        }

        val vibrationEnabled = playerSettings?.vibrationEnabled ?: true
        val vibrationEntries = mutableListOf<SwitchSettingEntry>()
        vibrationEntries.add(
            SwitchSettingEntry(
                id = PREFIX_PLAYER_VIBRATION + playerIndex,
                title = context.getString(R.string.vibration),
                control = SwitchSettingControl.Toggle(vibrationEnabled)
            )
        )
        if (vibrationEnabled) {
            vibrationEntries.add(
                SwitchSettingEntry(
                    id = PREFIX_PLAYER_SYSTEM_VIBRATOR + playerIndex,
                    title = context.getString(R.string.use_system_vibrator),
                    control = SwitchSettingControl.Toggle(
                        playerSettings?.useSystemVibrator ?: (playerIndex == 0)
                    )
                )
            )
            vibrationEntries.add(
                SwitchSettingEntry(
                    id = PREFIX_PLAYER_VIBRATION_STRENGTH + playerIndex,
                    title = context.getString(R.string.vibration_strength),
                    control = SwitchSettingControl.Slider(
                        value = playerSettings?.vibrationStrength ?: 100,
                        min = 0,
                        max = 100,
                        unit = "%"
                    )
                )
            )
        }
        sections.add(
            SwitchSettingsSection(
                title = context.getString(R.string.vibration),
                entries = vibrationEntries
            )
        )
        return sections
    }

    private fun inputEntry(key: String, setting: InputSetting): SwitchSettingEntry {
        val hasOptions = when (setting) {
            is AnalogInputSetting -> {
                val params = NativeInput.getStickParam(setting.playerIndex, setting.nativeAnalog)
                params.get("engine", "") == "analog_from_button" ||
                    params.has("axis_x") || params.has("axis_y")
            }
            is ButtonInputSetting -> {
                val params = NativeInput.getButtonParam(setting.playerIndex, setting.nativeButton)
                params.has("code") || params.has("button") || params.has("hat") || params.has("axis")
            }
            is ModifierInputSetting -> NativeInput.getStickParam(
                setting.playerIndex,
                setting.nativeAnalog
            ).has("modifier")
        }
        return SwitchSettingEntry(
            id = key,
            title = setting.title,
            control = SwitchSettingControl.Action(setting.getSelectedValue()),
            hasOptions = hasOptions
        )
    }

    fun inputSettingFor(key: String): InputSetting? {
        parsePlayerKey(key, PREFIX_PLAYER_BUTTON)?.takeIf { it.size == 2 }?.let {
            val playerIndex = it[0]
            val button = NativeButton.from(it[1])
            val gameCube = NativeInput.getStyleIndex(playerIndex) == NpadStyleIndex.GameCube
            val titleRes = when {
                gameCube && button == NativeButton.Plus -> R.string.start_pause
                gameCube && button == NativeButton.R -> R.string.button_z
                gameCube && button == NativeButton.ZL -> R.string.button_l
                gameCube && button == NativeButton.ZR -> R.string.button_r
                button == NativeButton.A -> R.string.button_a
                button == NativeButton.B -> R.string.button_b
                button == NativeButton.X -> R.string.button_x
                button == NativeButton.Y -> R.string.button_y
                button == NativeButton.LStick || button == NativeButton.RStick -> R.string.pressed
                button == NativeButton.L -> R.string.button_l
                button == NativeButton.R -> R.string.button_r
                button == NativeButton.ZL -> R.string.button_zl
                button == NativeButton.ZR -> R.string.button_zr
                button == NativeButton.Plus -> R.string.button_plus
                button == NativeButton.Minus -> R.string.button_minus
                button == NativeButton.DLeft -> R.string.left
                button == NativeButton.DUp -> R.string.up
                button == NativeButton.DRight -> R.string.right
                button == NativeButton.DDown -> R.string.down
                button == NativeButton.SLLeft -> R.string.button_sl_left
                button == NativeButton.SRLeft -> R.string.button_sr_left
                button == NativeButton.Home -> R.string.button_home
                button == NativeButton.Capture -> R.string.button_capture
                button == NativeButton.SLRight -> R.string.button_sl_right
                button == NativeButton.SRRight -> R.string.button_sr_right
                else -> R.string.button_a
            }
            return ButtonInputSetting(playerIndex, button, titleId = titleRes)
        }
        parsePlayerKey(key, PREFIX_PLAYER_ANALOG)?.takeIf { it.size == 3 }?.let {
            val direction = AnalogDirection.entries.firstOrNull { dir -> dir.int == it[2] } ?: return@let
            val titleRes = when (direction) {
                AnalogDirection.Up -> R.string.up
                AnalogDirection.Down -> R.string.down
                AnalogDirection.Left -> R.string.left
                AnalogDirection.Right -> R.string.right
            }
            return AnalogInputSetting(
                it[0],
                NativeAnalog.from(it[1]),
                direction,
                titleId = titleRes
            )
        }
        parsePlayerKey(key, PREFIX_PLAYER_MODIFIER)?.takeIf { it.size == 2 }?.let {
            return ModifierInputSetting(it[0], NativeAnalog.from(it[1]), titleId = R.string.modifier)
        }
        return null
    }

    private fun parsePlayerKey(key: String, prefix: String): List<Int>? {
        if (!key.startsWith(prefix)) return null
        val raw = key.removePrefix(prefix)
        if (raw.isEmpty()) return null
        return raw.split(':').map { it.toIntOrNull() ?: return null }
    }

    private fun updatePlayerInputSettings(playerIndex: Int, mutate: (PlayerInput) -> Unit) {
        val settings = NativeConfig.getInputSettings(true)
        val player = settings.getOrNull(playerIndex) ?: return
        mutate(player)
        NativeConfig.setInputSettings(settings, true)
    }

    private fun setStickParamValue(
        playerIndex: Int,
        stick: NativeAnalog,
        paramName: String,
        value: Float
    ) {
        val params = NativeInput.getStickParam(playerIndex, stick)
        params.set(paramName, value)
        NativeInput.setStickParam(playerIndex, stick, params)
    }

    private fun inputOverlaySections(context: Context): List<SwitchSettingsSection> {
        val profileChoices = choiceControl(
            context,
            selected = OverlayProfileManager.profileSetting.getInt(false),
            choicesId = R.array.overlayProfileEntries,
            valuesId = R.array.overlayProfileValues
        )
        val volumeChoices = choiceControl(
            context,
            selected = OverlayProfileManager.volumeKeysSetting.getInt(false),
            choicesId = R.array.overlayVolumeKeysEntries,
            valuesId = R.array.overlayVolumeKeysValues
        )
        return listOf(
            SwitchSettingsSection(
                entries = buildList {
                    entries(
                        context,
                        listOf(BooleanSetting.SHOW_INPUT_OVERLAY.key)
                    ).let(::addAll)
                    add(
                        SwitchSettingEntry(
                            id = OverlayProfileManager.profileSetting.key,
                            title = context.getString(R.string.overlay_profile),
                            description = context.getString(R.string.overlay_profile_description),
                            control = profileChoices
                        )
                    )
                    add(
                        SwitchSettingEntry(
                            id = OverlayProfileManager.volumeKeysSetting.key,
                            title = context.getString(R.string.overlay_volume_keys),
                            description = context.getString(R.string.overlay_volume_keys_description),
                            control = volumeChoices
                        )
                    )
                    addAll(
                        entries(
                            context,
                            listOf(
                                BooleanSetting.OVERLAY_SNAP_TO_GRID.key,
                                IntSetting.OVERLAY_GRID_SIZE.key
                            )
                        )
                    )
                    add(
                        actionEntry(
                            ACTION_OVERLAY_COLOR,
                            context.getString(R.string.overlay_color_customize),
                            context.getString(R.string.overlay_color_customize_summary)
                        )
                    )
                    add(
                        actionEntry(
                            ACTION_EDIT_OVERLAY_LAYOUT,
                            context.getString(R.string.edit_overlay_layout),
                            context.getString(R.string.edit_overlay_layout_description)
                        )
                    )
                }
            ),
            SwitchSettingsSection(
                title = context.getString(R.string.input_overlay_behavior),
                entries = entries(
                    context,
                    listOf(
                        BooleanSetting.ENABLE_INPUT_OVERLAY_AUTO_HIDE.key,
                        IntSetting.INPUT_OVERLAY_AUTO_HIDE.key,
                        BooleanSetting.HIDE_OVERLAY_ON_CONTROLLER_INPUT.key
                    )
                )
            )
        )
    }

    private fun performanceOverlaySections(context: Context): List<SwitchSettingsSection> = listOf(
        SwitchSettingsSection(
            title = context.getString(R.string.stats_overlay_customization),
            entries = entries(
                context,
                listOf(
                    BooleanSetting.SHOW_PERFORMANCE_OVERLAY.key,
                    BooleanSetting.PERF_OVERLAY_BACKGROUND.key,
                    IntSetting.PERF_OVERLAY_POSITION.key
                )
            )
        ),
        SwitchSettingsSection(
            title = context.getString(R.string.stats_overlay_items),
            entries = entries(
                context,
                listOf(
                    BooleanSetting.SHOW_FPS.key,
                    BooleanSetting.SHOW_FRAMETIME.key,
                    BooleanSetting.SHOW_APP_RAM_USAGE.key,
                    BooleanSetting.SHOW_SYSTEM_RAM_USAGE.key,
                    BooleanSetting.SHOW_BAT_TEMPERATURE.key,
                    IntSetting.BAT_TEMPERATURE_UNIT.key,
                    BooleanSetting.SHOW_POWER_INFO.key,
                    BooleanSetting.SHOW_SHADERS_BUILDING.key
                )
            )
        )
    )

    private fun socOverlaySections(context: Context): List<SwitchSettingsSection> {
        val itemKeys = mutableListOf(
            BooleanSetting.SHOW_BUILD_ID.key,
            BooleanSetting.SHOW_DRIVER_VERSION.key,
            BooleanSetting.SHOW_DEVICE_MODEL.key,
            BooleanSetting.SHOW_GPU_MODEL.key
        )
        if (Build.VERSION.SDK_INT >= 31) {
            itemKeys.add(BooleanSetting.SHOW_SOC_MODEL.key)
        }
        itemKeys.add(BooleanSetting.SHOW_FW_VERSION.key)
        return listOf(
            SwitchSettingsSection(
                title = context.getString(R.string.stats_overlay_customization),
                entries = entries(
                    context,
                    listOf(
                        BooleanSetting.SHOW_SOC_OVERLAY.key,
                        BooleanSetting.SOC_OVERLAY_BACKGROUND.key,
                        IntSetting.SOC_OVERLAY_POSITION.key
                    )
                )
            ),
            SwitchSettingsSection(
                title = context.getString(R.string.stats_overlay_items),
                entries = entries(context, itemKeys)
            )
        )
    }

    private fun frameGenSections(context: Context): List<SwitchSettingsSection> {
        val entries = mutableListOf<SwitchSettingEntry>()
        if (!LosslessScalingHelper.isSupportedByGpu()) {
            entries.add(
                infoEntry(
                    "frame_gen_unsupported",
                    context.getString(R.string.frame_gen_unsupported),
                    context.getString(R.string.frame_gen_unsupported_description)
                )
            )
        } else if (!LosslessScalingHelper.isInstalled()) {
            entries.add(
                infoEntry(
                    "lossless_scaling_missing",
                    context.getString(R.string.lossless_scaling_missing),
                    context.getString(R.string.lossless_scaling_missing_description)
                )
            )
        }

        val targetRate = IntSetting.RENDERER_FRAME_GEN_TARGET_RATE
        applyGlobal(targetRate)
        val flowAuto = BooleanSetting.RENDERER_FRAME_GEN_FLOW_SCALE_AUTO
        applyGlobal(flowAuto)
        val keys = mutableListOf(
            BooleanSetting.RENDERER_FRAME_GEN.key,
            targetRate.key
        )
        if (targetRate.getInt(false) == 0) {
            keys.add(IntSetting.RENDERER_FRAME_GEN_MULTIPLIER.key)
        }
        keys.add(IntSetting.RENDERER_FRAME_GEN_QUEUE_TARGET.key)
        keys.add(flowAuto.key)
        if (!flowAuto.getBoolean(false)) {
            keys.add(IntSetting.RENDERER_FRAME_GEN_FLOW_SCALE.key)
        }
        entries.addAll(entries(context, keys))
        return listOf(SwitchSettingsSection(entries = entries))
    }

    private fun advancedSections(context: Context): List<SwitchSettingsSection> {
        val entries = mutableListOf(
            actionEntry(
                ACTION_DEBUG,
                context.getString(R.string.preferences_debug),
                context.getString(R.string.preferences_debug_description)
            )
        )
        if (!NativeConfig.isPerGameConfigLoaded()) {
            entries.add(
                actionEntry(
                    ACTION_CUSTOM_PATHS,
                    context.getString(R.string.preferences_custom_paths),
                    context.getString(R.string.preferences_custom_paths_description)
                )
            )
        }
        entries.add(
            actionEntry(
                ACTION_RESET_SETTINGS,
                context.getString(R.string.reset_to_default),
                context.getString(R.string.reset_to_default_description),
                enabled = !NativeLibrary.isRunning()
            )
        )
        return listOf(SwitchSettingsSection(entries = entries))
    }

    private fun debugSections(context: Context): List<SwitchSettingsSection> = buildList {
        add(
            SwitchSettingsSection(
                title = context.getString(R.string.gpu),
                entries = entries(
                    context,
                    listOf(
                        IntSetting.RENDERER_BACKEND.key,
                        BooleanSetting.RENDERER_DEBUG.key,
                        BooleanSetting.RENDERER_PATCH_OLD_QCOM_DRIVERS.key,
                        BooleanSetting.BUFFER_REORDER_DISABLE.key
                    )
                )
            )
        )
        add(
            SwitchSettingsSection(
                title = context.getString(R.string.cpu),
                entries = entries(
                    context,
                    listOf(
                        IntSetting.CPU_BACKEND.key,
                        IntSetting.CPU_ACCURACY.key,
                        BooleanSetting.USE_AUTO_STUB.key,
                        SettingsItem.FASTMEM_COMBINED,
                        BooleanSetting.CPUOPT_UNSAFE_HOST_MMU.key
                    )
                )
            )
        )
        if (!NativeConfig.isPerGameConfigLoaded()) {
            add(
                SwitchSettingsSection(
                    title = context.getString(R.string.log),
                    entries = entries(
                        context,
                        listOf(
                            BooleanSetting.DEBUG_FLUSH_BY_LINE.key,
                            BooleanSetting.EXTENDED_LOGGING.key,
                            StringSetting.LOG_FILTER.key
                        )
                    )
                )
            )
        }
        add(
            SwitchSettingsSection(
                title = context.getString(R.string.general),
                entries = entries(
                    context,
                    listOf(
                        org.yuzu.yuzu_emu.features.settings.model.UShortSetting.DEBUG_KNOBS.key,
                        StringSetting.PROGRAM_ARGS.key
                    )
                )
            )
        )
        if (!NativeConfig.isPerGameConfigLoaded()) {
            add(
                SwitchSettingsSection(
                    title = context.getString(R.string.gpu_logging_header),
                    entries = entries(
                        context,
                        listOf(
                            ByteSetting.GPU_LOG_LEVEL.key,
                            BooleanSetting.GPU_LOG_VULKAN_CALLS.key,
                            BooleanSetting.DUMP_GUEST_SHADERS.key,
                            BooleanSetting.GPU_LOG_SHADER_DUMPS.key,
                            BooleanSetting.DUMP_MACROS.key,
                            BooleanSetting.GPU_LOG_MEMORY_TRACKING.key,
                            BooleanSetting.GPU_LOG_DRIVER_DEBUG.key,
                            IntSetting.GPU_LOG_RING_BUFFER_SIZE.key
                        )
                    )
                )
            )
        }
    }

    private fun customPathSections(): List<SwitchSettingsSection> = listOf(
        SwitchSettingsSection(
            entries = listOf(
                ACTION_PATH_SAVE,
                ACTION_PATH_NAND,
                ACTION_PATH_SDMC
            ).mapNotNull { key -> pathEntry(key) }
        )
    )

    private fun pathEntry(key: String): SwitchSettingEntry? {
        val setting = pathSetting(key) ?: return null
        return SwitchSettingEntry(
            id = key,
            title = setting.title,
            description = setting.description,
            control = SwitchSettingControl.Action(setting.getCurrentPath()),
            enabled = true
        )
    }

    private fun pathSetting(key: String): PathSetting? = when (key) {
        ACTION_PATH_SAVE -> PathSetting(
            titleId = R.string.custom_save_directory,
            descriptionId = R.string.custom_save_directory_description,
            pathType = PathSetting.PathType.SAVE_DATA,
            defaultPathGetter = { NativeConfig.getDefaultSaveDir() },
            currentPathGetter = { NativeConfig.getSaveDir() },
            pathSetter = { path -> NativeConfig.setSaveDir(path) }
        )
        ACTION_PATH_NAND -> PathSetting(
            titleId = R.string.custom_nand_directory,
            descriptionId = R.string.custom_nand_directory_description,
            pathType = PathSetting.PathType.NAND,
            defaultPathGetter = { DirectoryInitialization.userDirectory + "/nand" },
            currentPathGetter = { NativeConfig.getNandDir() },
            pathSetter = { path -> NativeConfig.setNandDir(path) }
        )
        ACTION_PATH_SDMC -> PathSetting(
            titleId = R.string.custom_sdmc_directory,
            descriptionId = R.string.custom_sdmc_directory_description,
            pathType = PathSetting.PathType.SDMC,
            defaultPathGetter = { DirectoryInitialization.userDirectory + "/sdmc" },
            currentPathGetter = { NativeConfig.getSdmcDir() },
            pathSetter = { path -> NativeConfig.setSdmcDir(path) }
        )
        else -> null
    }

    fun pathSettingForAction(actionId: String): PathSetting? = pathSetting(actionId)

    private fun appExtraSections(context: Context): List<SwitchSettingsSection> {
        val entries = mutableListOf<SwitchSettingEntry>()
        if (NativeLibrary.isUpdateCheckerEnabled()) {
            entries.addAll(entries(context, listOf(BooleanSetting.ENABLE_UPDATE_CHECKS.key)))
        }
        entries.addAll(
            entries(
                context,
                listOf(
                    BooleanSetting.ENABLE_QUICK_SETTINGS.key,
                    BooleanSetting.INVERT_CONFIRM_BACK_CONTROLLER_BUTTONS.key
                )
            )
        )
        return listOf(
            SwitchSettingsSection(entries = entries),
            SwitchSettingsSection(
                title = context.getString(R.string.theme_and_color),
                entries = appThemeEntries(context)
            ),
            SwitchSettingsSection(
                title = context.getString(R.string.buttons),
                entries = entries(context, listOf(BooleanSetting.ENABLE_FOLDER_BUTTON.key))
            )
        )
    }

    private fun appThemeEntries(context: Context): List<SwitchSettingEntry> {
        applyGlobal(IntSetting.THEME)
        applyGlobal(IntSetting.STATIC_THEME_COLOR)
        applyGlobal(BooleanSetting.BLACK_BACKGROUNDS)
        val entries = mutableListOf<SwitchSettingEntry>()
        val themeChoicesId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            R.array.themeEntriesA12
        } else {
            R.array.themeEntries
        }
        val themeValuesId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            R.array.themeValuesA12
        } else {
            R.array.themeValues
        }
        entries.add(
            SwitchSettingEntry(
                id = IntSetting.THEME.key,
                title = context.getString(R.string.change_app_theme),
                control = choiceControl(
                    context,
                    IntSetting.THEME.getInt(false),
                    themeChoicesId,
                    themeValuesId
                )
            )
        )
        if (IntSetting.THEME.getInt(false) != 1) {
            entries.add(
                SwitchSettingEntry(
                    id = IntSetting.STATIC_THEME_COLOR.key,
                    title = context.getString(R.string.static_theme_color),
                    control = choiceControl(
                        context,
                        IntSetting.STATIC_THEME_COLOR.getInt(false),
                        R.array.staticThemeNames,
                        R.array.staticThemeValues
                    )
                )
            )
        }
        entries.add(
            SwitchSettingEntry(
                id = KEY_BLACK_BACKGROUNDS,
                title = context.getString(R.string.use_black_backgrounds),
                description = context.getString(R.string.use_black_backgrounds_description),
                control = SwitchSettingControl.Toggle(
                    BooleanSetting.BLACK_BACKGROUNDS.getBoolean(false)
                )
            )
        )
        entries.add(
            SwitchSettingEntry(
                id = KEY_FULLSCREEN,
                title = context.getString(R.string.fullscreen_mode),
                description = context.getString(R.string.fullscreen_mode_description),
                control = SwitchSettingControl.Toggle(
                    FullscreenHelper.isFullscreenEnabled(context)
                )
            )
        )
        return entries
    }

    private fun postProcessingChoices(): List<Pair<NativePostProcessing.Effect, String>> {
        val choices = mutableListOf<Pair<NativePostProcessing.Effect, String>>()
        for (effect in NativePostProcessing.catalog().filter { it.valid }) {
            for (technique in effect.techniques) {
                choices.add(effect to technique)
            }
        }
        return choices
    }

    private fun postProcessingSections(context: Context): List<SwitchSettingsSection> {
        if (!postProcessingSynced) {
            postProcessingSynced = true
            NativePostProcessing.reload()
        }
        val usable = NativePostProcessing.catalog().filter { it.valid }
        if (usable.isEmpty()) {
            return listOf(
                SwitchSettingsSection(
                    entries = listOf(
                        infoEntry(
                            "post_processing_empty",
                            context.getString(R.string.post_processing_empty),
                            NativePostProcessing.getShaderDirectory()
                        )
                    )
                )
            )
        }

        val chain = NativePostProcessing.chain()
        val active = NativePostProcessing.getActivePreset()
        val entries = mutableListOf<SwitchSettingEntry>()
        val addLabel = when {
            shaderPickerOpen -> R.string.post_processing_close_list
            chain.isNotEmpty() -> R.string.post_processing_open_list
            else -> R.string.post_processing_add
        }
        entries.add(actionEntry(ACTION_PP_TOGGLE_LIST, context.getString(addLabel)))
        entries.add(
            actionEntry(
                ACTION_PP_PRESETS,
                if (active.isNotEmpty()) active else context.getString(R.string.post_processing_presets)
            )
        )
        entries.add(
            SwitchSettingEntry(
                id = KEY_PP_NEW_PRESET,
                title = context.getString(R.string.post_processing_preset_new),
                description = context.getString(R.string.post_processing_preset_new_description),
                control = SwitchSettingControl.Text(
                    value = "",
                    validate = { it.isNotBlank() && !it.contains('=') },
                    error = context.getString(R.string.post_processing_preset_name_invalid)
                ),
                enabled = chain.isNotEmpty()
            )
        )
        entries.add(
            actionEntry(
                ACTION_PP_REMOVE_ALL,
                context.getString(R.string.post_processing_remove_all),
                enabled = chain.isNotEmpty()
            )
        )

        if (shaderPickerOpen) {
            postProcessingChoices().forEachIndexed { index, (effect, technique) ->
                val label = if (effect.techniques.size == 1) {
                    effect.label
                } else {
                    effect.label + " \u00b7 " + technique
                }
                entries.add(actionEntry(PREFIX_PP_EFFECT + index, label, effect.description))
            }
        }

        if (presetPickerOpen) {
            entries.add(
                actionEntry(
                    ACTION_PP_PRESET_NONE,
                    context.getString(R.string.post_processing_preset_none)
                )
            )
            for (preset in NativePostProcessing.presets()) {
                entries.add(
                    actionEntry(
                        PREFIX_PP_PRESET_APPLY + preset.name,
                        preset.name,
                        preset.description
                    )
                )
                if (!preset.bundled) {
                    entries.add(
                        actionEntry(
                            PREFIX_PP_PRESET_DELETE + preset.name,
                            context.getString(R.string.post_processing_preset_delete),
                            preset.name
                        )
                    )
                }
            }
        }

        if (active.isNotEmpty()) {
            entries.add(
                actionEntry(
                    ACTION_PP_PRESET_RESET,
                    context.getString(R.string.post_processing_preset_reset)
                )
            )
        }

        for ((index, entry) in chain.withIndex()) {
            val effect = usable.firstOrNull { it.file == entry.file }
            var header = entry.file
            var summary = ""
            if (effect != null) {
                header = if (effect.techniques.size > 1) {
                    effect.label + " \u00b7 " + entry.technique
                } else {
                    effect.label
                }
                summary = effect.description
            }
            val expanded = index in expandedShaderSlots
            entries.add(
                actionEntry(
                    PREFIX_PP_SHADER_TOGGLE + index,
                    header,
                    summary,
                    label = if (expanded) "\u2212" else "+"
                )
            )
            if (expanded) {
                entries.add(
                    actionEntry(
                        PREFIX_PP_SHADER_REMOVE + index,
                        context.getString(R.string.post_processing_remove),
                        header
                    )
                )
                effect?.uniforms?.forEach { uniform ->
                    if (uniform.uiType == NativePostProcessing.UI_HIDDEN) return@forEach
                    for (component in 0 until uniform.components) {
                        val setting = FxUniformSliderSetting(index, uniform, component)
                        val title = if (uniform.components > 1) {
                            uniform.label + " [" + component + "]"
                        } else {
                            uniform.label
                        }
                        val key = PREFIX_PP_UNIFORM + index + "|" + uniform.name + "|" + component
                        entries.add(
                            SwitchSettingEntry(
                                id = key,
                                title = title,
                                description = uniform.tooltip,
                                control = SwitchSettingControl.Slider(
                                    value = setting.getInt(false),
                                    min = 0,
                                    max = uniform.steps,
                                    format = { position -> uniform.describe(position) }
                                )
                            )
                        )
                    }
                }
                entries.add(
                    actionEntry(
                        PREFIX_PP_SHADER_RESET + index,
                        context.getString(R.string.post_processing_reset),
                        header
                    )
                )
            }
        }
        return listOf(SwitchSettingsSection(entries = entries))
    }

    fun handlePostProcessingAction(key: String): Boolean {
        if (key == KEY_PP_NEW_PRESET) return false
        return when {
            key == ACTION_PP_TOGGLE_LIST -> {
                shaderPickerOpen = !shaderPickerOpen
                presetPickerOpen = false
                true
            }
            key == ACTION_PP_PRESETS -> {
                presetPickerOpen = !presetPickerOpen
                shaderPickerOpen = false
                true
            }
            key == ACTION_PP_REMOVE_ALL -> {
                NativePostProcessing.clearChain()
                NativePostProcessing.clearPreset()
                NativePostProcessing.store()
                expandedShaderSlots.clear()
                shaderPickerOpen = false
                true
            }
            key == ACTION_PP_PRESET_NONE -> {
                NativePostProcessing.clearPreset()
                NativePostProcessing.store()
                presetPickerOpen = false
                true
            }
            key == ACTION_PP_PRESET_RESET -> {
                val active = NativePostProcessing.getActivePreset()
                if (active.isNotEmpty()) {
                    NativePostProcessing.applyPreset(active)
                    NativePostProcessing.store()
                    expandedShaderSlots.clear()
                }
                true
            }
            key.startsWith(PREFIX_PP_EFFECT) -> {
                val index = key.removePrefix(PREFIX_PP_EFFECT).toIntOrNull()
                val choice = index?.let { postProcessingChoices().getOrNull(it) }
                if (choice != null) {
                    NativePostProcessing.append(choice.first.file, choice.second)
                    NativePostProcessing.store()
                    shaderPickerOpen = false
                }
                choice != null
            }
            key.startsWith(PREFIX_PP_PRESET_APPLY) -> {
                val name = key.removePrefix(PREFIX_PP_PRESET_APPLY)
                val applied = NativePostProcessing.applyPreset(name)
                if (applied) {
                    NativePostProcessing.store()
                    presetPickerOpen = false
                    expandedShaderSlots.clear()
                }
                applied
            }
            key.startsWith(PREFIX_PP_PRESET_DELETE) -> {
                if (NativePostProcessing.deletePreset(key.removePrefix(PREFIX_PP_PRESET_DELETE))) {
                    NativePostProcessing.store()
                }
                true
            }
            key.startsWith(PREFIX_PP_SHADER_TOGGLE) -> {
                val index = key.removePrefix(PREFIX_PP_SHADER_TOGGLE).toIntOrNull()
                if (index != null) {
                    if (index in expandedShaderSlots) {
                        expandedShaderSlots.remove(index)
                    } else {
                        expandedShaderSlots.add(index)
                    }
                }
                index != null
            }
            key.startsWith(PREFIX_PP_SHADER_REMOVE) -> {
                val index = key.removePrefix(PREFIX_PP_SHADER_REMOVE).toIntOrNull()
                if (index != null) {
                    NativePostProcessing.remove(index)
                    NativePostProcessing.store()
                    expandedShaderSlots.clear()
                }
                index != null
            }
            key.startsWith(PREFIX_PP_SHADER_RESET) -> {
                val index = key.removePrefix(PREFIX_PP_SHADER_RESET).toIntOrNull()
                if (index != null) {
                    NativePostProcessing.resetValues(index)
                    NativePostProcessing.store()
                }
                index != null
            }
            else -> false
        }
    }

    private fun gpuUnswizzleEntries(context: Context): List<SwitchSettingEntry> {
        val combined = SettingsItem.settingsItems[SettingsItem.GPU_UNSWIZZLE_COMBINED]
        combined?.let { applyGlobal(it.setting) }
        val enabled = BooleanSetting.GPU_UNSWIZZLE_ENABLED.getBoolean(false)
        val result = mutableListOf(
            SwitchSettingEntry(
                id = BooleanSetting.GPU_UNSWIZZLE_ENABLED.key,
                title = combined?.title ?: context.getString(R.string.gpu_unswizzle_settings),
                description = combined?.description.orEmpty(),
                control = SwitchSettingControl.Toggle(enabled),
                enabled = combined?.isEditable ?: true
            )
        )
        if (enabled) {
            result += entries(
                context,
                listOf(
                    IntSetting.GPU_UNSWIZZLE_TEXTURE_SIZE.key,
                    IntSetting.GPU_UNSWIZZLE_STREAM_SIZE.key,
                    IntSetting.GPU_UNSWIZZLE_CHUNK_SIZE.key
                )
            )
        }
        return result
    }

    private fun isSharpnessScalingFilterSelected(context: Context): Boolean {
        applyGlobal(IntSetting.RENDERER_SCALING_FILTER)
        val names = context.resources.getStringArray(R.array.rendererScalingFilterNames)
        val values = context.resources.getIntArray(R.array.rendererScalingFilterValues)
        val sharpnessNames = setOf(
            context.getString(R.string.scaling_filter_fsr),
            context.getString(R.string.scaling_filter_sgsr),
            context.getString(R.string.scaling_filter_sgsr_edge)
        )
        val selected = IntSetting.RENDERER_SCALING_FILTER.getInt(false)
        return names.indices.any { index ->
            names[index] in sharpnessNames && values.getOrNull(index) == selected
        }
    }

    private fun entries(context: Context, keys: List<String>): List<SwitchSettingEntry> =
        keys.mapNotNull { entry(context, it) }

    private fun entry(context: Context, key: String): SwitchSettingEntry? {
        val item = SettingsItem.settingsItems[key] ?: return null
        applyGlobal(item.setting)
        if (!isVisible(key, item)) return null
        val control = when (item) {
            is SwitchSetting -> SwitchSettingControl.Toggle(item.getIsChecked(false))
            is SingleChoiceSetting -> choiceControl(
                context,
                item.getSelectedValue(false),
                item.choicesId,
                item.valuesId,
                item.warnChoices,
                item.warningMessage
            )
            is SliderSetting -> SwitchSettingControl.Slider(
                value = item.getSelectedValue(false),
                min = item.min,
                max = item.max,
                unit = item.units
            )
            is StringInputSetting -> SwitchSettingControl.Text(
                value = item.getSelectedValue(false),
                validate = { item.validator?.invoke(it) ?: true },
                error = if (item.errorId != 0) context.getString(item.errorId) else ""
            )
            is SpinBoxSetting -> SwitchSettingControl.Text(
                value = item.getSelectedValue(false).toString(),
                numeric = true,
                hint = context.getString(item.valueHint),
                min = item.min,
                max = item.max
            )
            is DateTimeSetting -> SwitchSettingControl.Value(formatDateTime(item.getValue(false)))
            else -> return null
        }
        return SwitchSettingEntry(
            id = key,
            title = item.title,
            description = item.description,
            control = control,
            enabled = item.isEditable
        )
    }

    private fun choiceControl(
        context: Context,
        selected: Int,
        choicesId: Int,
        valuesId: Int,
        warnChoices: List<Int> = emptyList(),
        warningMessage: Int = 0
    ): SwitchSettingControl.Choice {
        val names = if (choicesId != 0) {
            context.resources.getStringArray(choicesId)
        } else {
            emptyArray()
        }
        val values = if (valuesId != 0) {
            context.resources.getIntArray(valuesId)
        } else {
            IntArray(0)
        }
        val choices = if (values.isEmpty()) {
            names.mapIndexed { index, name -> SwitchSettingChoice(index, name) }
        } else {
            names.mapIndexedNotNull { index, name ->
                values.getOrNull(index)?.let { value -> SwitchSettingChoice(value, name) }
            }
        }
        return SwitchSettingControl.Choice(
            value = selected,
            choices = choices,
            warningValues = warnChoices.toSet(),
            warning = if (warningMessage != 0) context.getString(warningMessage) else ""
        )
    }

    private fun actionEntry(
        id: String,
        title: String,
        description: String = "",
        label: String = "",
        enabled: Boolean = true
    ): SwitchSettingEntry = SwitchSettingEntry(
        id = id,
        title = title,
        description = description,
        control = SwitchSettingControl.Action(label),
        enabled = enabled
    )

    private fun infoEntry(id: String, title: String, description: String): SwitchSettingEntry =
        SwitchSettingEntry(
            id = id,
            title = title,
            description = description,
            control = SwitchSettingControl.Info
        )

    private fun isVisible(key: String, item: SettingsItem): Boolean {
        val forcedPair = when (key) {
            ShortSetting.RENDERER_SPEED_LIMIT.key,
            ShortSetting.RENDERER_TURBO_SPEED_LIMIT.key,
            ShortSetting.RENDERER_SLOW_SPEED_LIMIT.key ->
                BooleanSetting.RENDERER_USE_SPEED_LIMIT
            LongSetting.CUSTOM_RTC.key -> BooleanSetting.USE_CUSTOM_RTC
            IntSetting.CPU_TICKS.key -> BooleanSetting.USE_CUSTOM_CPU_TICKS
            else -> null
        }
        if (forcedPair != null && !isSettingEnabled(forcedPair)) return false
        val paired = item.setting.pairedSettingKey
        if (paired.isNotEmpty()) {
            val pairedSetting = SettingsItem.settingsItems[paired]?.setting
            val enabled = if (pairedSetting != null) {
                isSettingEnabled(pairedSetting)
            } else {
                NativeConfig.getBoolean(paired, false)
            }
            if (!enabled) return false
        }
        return true
    }

    private fun applyGlobal(setting: AbstractSetting) {
        if (!NativeConfig.isPerGameConfigLoaded() && !NativeLibrary.isRunning()) {
            setting.global = true
        }
    }

    private fun isSettingEnabled(setting: AbstractSetting): Boolean {
        applyGlobal(setting)
        val needsGlobal = if (NativeLibrary.isRunning() && !NativeConfig.isPerGameConfigLoaded()) {
            !NativeConfig.usingGlobal(setting.key)
        } else {
            false
        }
        return NativeConfig.getBoolean(setting.key, needsGlobal)
    }

    fun setToggle(context: Context, key: String, checked: Boolean) {
        parsePlayerKey(key, PREFIX_PLAYER_CONNECTED)?.takeIf { it.size == 1 }?.let {
            NativeInput.connectControllers(it[0], checked)
            return
        }
        parsePlayerKey(key, PREFIX_PLAYER_VIBRATION)?.takeIf { it.size == 1 }?.let {
            updatePlayerInputSettings(it[0]) { player -> player.vibrationEnabled = checked }
            return
        }
        parsePlayerKey(key, PREFIX_PLAYER_SYSTEM_VIBRATOR)?.takeIf { it.size == 1 }?.let {
            updatePlayerInputSettings(it[0]) { player -> player.useSystemVibrator = checked }
            return
        }
        when (key) {
            KEY_BLACK_BACKGROUNDS -> {
                BooleanSetting.BLACK_BACKGROUNDS.setBoolean(checked)
                needsRecreate = true
            }
            KEY_FULLSCREEN -> {
                FullscreenHelper.setFullscreenEnabled(context, checked)
                needsRecreate = true
            }
            BooleanSetting.GPU_UNSWIZZLE_ENABLED.key ->
                BooleanSetting.GPU_UNSWIZZLE_ENABLED.setBoolean(checked)
            else -> (SettingsItem.settingsItems[key] as? SwitchSetting)?.setChecked(checked)
        }
    }

    fun setChoice(context: Context, key: String, value: Int) {
        parsePlayerKey(key, PREFIX_PLAYER_TYPE)?.takeIf { it.size == 1 }?.let {
            val playerIndex = it[0]
            NativeInput.getSupportedStyleTags(playerIndex).getOrNull(value)?.let { style ->
                NativeInput.setStyleIndex(playerIndex, style)
                InputHandler.updateControllerData()
            }
            return
        }
        parsePlayerKey(key, PREFIX_PLAYER_AUTO_MAP)?.takeIf { it.size == 1 }?.let {
            val playerIndex = it[0]
            val controller = InputHandler.registeredControllers.getOrNull(value + 1) ?: return
            val displayName = controller.get("display", context.getString(R.string.unknown))
            NativeInput.updateMappingsWithDefault(playerIndex, controller, displayName)
            Toast.makeText(
                context,
                context.getString(R.string.attempted_auto_map, displayName),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        when (key) {
            OverlayProfileManager.profileSetting.key ->
                OverlayProfileManager.profileSetting.setInt(value)
            OverlayProfileManager.volumeKeysSetting.key ->
                OverlayProfileManager.volumeKeysSetting.setInt(value)
            IntSetting.THEME.key -> {
                IntSetting.THEME.setInt(value)
                needsRecreate = true
            }
            IntSetting.STATIC_THEME_COLOR.key -> {
                IntSetting.STATIC_THEME_COLOR.setInt(value)
                needsRecreate = true
            }
            IntSetting.THEME_MODE.key -> {
                IntSetting.THEME_MODE.setInt(value)
                needsRecreate = true
            }
            else -> (SettingsItem.settingsItems[key] as? SingleChoiceSetting)?.setSelectedValue(value)
        }
    }

    fun setSlider(key: String, value: Int) {
        parsePlayerKey(key, PREFIX_PLAYER_RANGE)?.takeIf { it.size == 2 }?.let {
            setStickParamValue(it[0], NativeAnalog.from(it[1]), "range", value / 100f)
            return
        }
        parsePlayerKey(key, PREFIX_PLAYER_DEADZONE)?.takeIf { it.size == 2 }?.let {
            setStickParamValue(it[0], NativeAnalog.from(it[1]), "deadzone", value / 100f)
            return
        }
        parsePlayerKey(key, PREFIX_PLAYER_MODIFIER_RANGE)?.takeIf { it.size == 2 }?.let {
            setStickParamValue(it[0], NativeAnalog.from(it[1]), "modifier_scale", value / 100f)
            return
        }
        parsePlayerKey(key, PREFIX_PLAYER_VIBRATION_STRENGTH)?.takeIf { it.size == 1 }?.let {
            updatePlayerInputSettings(it[0]) { player -> player.vibrationStrength = value }
            return
        }
        if (key.startsWith(PREFIX_PP_UNIFORM)) {
            val parts = key.removePrefix(PREFIX_PP_UNIFORM).split("|")
            val index = parts.getOrNull(0)?.toIntOrNull()
            val uniformName = parts.getOrNull(1)
            val component = parts.getOrNull(2)?.toIntOrNull()
            if (index != null && uniformName != null && component != null) {
                val chain = NativePostProcessing.chain()
                val entry = chain.getOrNull(index)
                val uniform = entry?.let { chainEntry ->
                    NativePostProcessing.findEffect(chainEntry.file)?.uniforms
                        ?.firstOrNull { it.name == uniformName }
                }
                if (uniform != null) {
                    FxUniformSliderSetting(index, uniform, component).setInt(value)
                }
            }
            return
        }
        (SettingsItem.settingsItems[key] as? SliderSetting)?.setSelectedValue(value)
    }

    fun setText(key: String, value: String) {
        if (key == KEY_PP_NEW_PRESET) {
            if (value.isNotEmpty() && !value.contains('=')) {
                NativePostProcessing.savePreset(value, "")
            }
            return
        }
        when (val item = SettingsItem.settingsItems[key]) {
            is StringInputSetting -> {
                item.setSelectedValue(value)
                if (key == StringSetting.DEVICE_NAME.key) {
                    DirectoryInitialization.markDeviceNameCustom()
                }
            }
            is SpinBoxSetting -> {
                val number = value.toIntOrNull()
                if (number != null && number in item.min..item.max) {
                    item.setSelectedValue(number)
                }
            }
        }
    }

    fun dateTimeValue(key: String): Long =
        (SettingsItem.settingsItems[key] as? DateTimeSetting)?.getValue(false) ?: 0L

    fun setDateTime(key: String, epochSeconds: Long) {
        (SettingsItem.settingsItems[key] as? DateTimeSetting)?.setValue(epochSeconds)
    }

    fun persist() {
        NativeConfig.saveGlobalConfig()
    }

    fun consumeNeedsRecreate(): Boolean {
        val result = needsRecreate
        needsRecreate = false
        return result
    }

    private fun formatDateTime(epochSeconds: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(epochSeconds * 1000L))
    }
}

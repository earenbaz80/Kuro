// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import com.switchos.switchui.SwitchSettingsAction
import com.switchos.switchui.SwitchSettingsGroup
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.utils.GpuDriverHelper

/** Builds the Settings groups shown by Kuro's Compose settings screen. */
object KuroSettingsCatalog {
    fun buildGroups(context: Context): List<SwitchSettingsGroup> {
        fun action(id: String, titleRes: Int, descriptionRes: Int): SwitchSettingsAction =
            SwitchSettingsAction(
                id = id,
                title = context.getString(titleRes),
                description = context.getString(descriptionRes)
            )

        val controls = SwitchSettingsGroup(
            title = context.getString(R.string.settings_section_controls),
            category = "controls",
            actions = listOf(
                action(
                    "controls",
                    R.string.preferences_controls,
                    R.string.preferences_controls_description
                ),
                action(
                    "emu_input_overlay",
                    R.string.input_overlay_options,
                    R.string.input_overlay_options_description
                ),
                action(
                    "emu_overlay_color",
                    R.string.overlay_color_customize,
                    R.string.overlay_color_customize_summary
                ),
                action(
                    "controls_test",
                    R.string.controller_test,
                    R.string.controller_test_description
                )
            )
        )

        val emulationActions = mutableListOf(
            action(
                "emu_system",
                R.string.preferences_system,
                R.string.preferences_system_description
            ),
            action(
                "emu_device_profile",
                R.string.device_profile,
                R.string.device_profile_description
            ),
            action(
                "emu_graphics",
                R.string.preferences_graphics,
                R.string.preferences_graphics_description
            ),
            action(
                "emu_audio",
                R.string.preferences_audio,
                R.string.preferences_audio_description
            ),
            action(
                "emu_gpu_driver",
                R.string.gpu_driver_manager,
                R.string.install_gpu_driver_description
            )
        )
        if (GpuDriverHelper.isAdrenoGpu()) {
            emulationActions.add(
                action(
                    "emu_freedreno",
                    R.string.freedreno_settings_title,
                    R.string.gpu_driver_settings
                )
            )
        }

        val extras = SwitchSettingsGroup(
            title = context.getString(R.string.settings_section_extras),
            category = "extras",
            actions = listOf(
                action(
                    "emu_performance_overlay",
                    R.string.stats_overlay_options,
                    R.string.stats_overlay_options_description
                ),
                action(
                    "emu_device_overlay",
                    R.string.soc_overlay_options,
                    R.string.soc_overlay_options_description
                ),
                action(
                    "emu_post_processing",
                    R.string.post_processing,
                    R.string.post_processing_description
                ),
                action(
                    "emu_frame_gen",
                    R.string.frame_gen,
                    R.string.frame_gen_description
                ),
                action(
                    "emu_lossless",
                    R.string.lossless_scaling,
                    R.string.lossless_scaling_description
                ),
                action(
                    "emu_advanced",
                    R.string.advanced_settings,
                    R.string.settings_description
                )
            )
        )

        val data = SwitchSettingsGroup(
            title = context.getString(R.string.settings_section_data),
            category = "data",
            actions = listOf(
                action(
                    "data_homebrew",
                    R.string.homebrew_title,
                    R.string.homebrew_description
                ),
                action(
                    "data_game_folders",
                    R.string.manage_game_folders,
                    R.string.select_games_folder_description
                ),
                action(
                    "data_setup_check",
                    R.string.kuro_setup_check_repeat_title,
                    R.string.kuro_setup_check_repeat_description
                ),
                action(
                    "data_backup",
                    R.string.kuro_backup_title,
                    R.string.kuro_backup_description_short
                ),
                action(
                    "data_manage",
                    R.string.manage_yuzu_data,
                    R.string.manage_yuzu_data_description
                ),
                action(
                    "data_verify",
                    R.string.verify_installed_content,
                    R.string.verify_installed_content_description
                ),
                action(
                    "data_user_folder",
                    R.string.open_user_folder,
                    R.string.open_user_folder_description
                ),
                action(
                    "data_share_log",
                    R.string.share_log,
                    R.string.share_log_description
                ),
                action(
                    "data_share_gpu_log",
                    R.string.share_gpu_log,
                    R.string.share_gpu_log_description
                )
            )
        )

        return listOf(
            controls,
            SwitchSettingsGroup(
                title = context.getString(R.string.settings_section_emulation),
                category = "emulation",
                actions = emulationActions
            ),
            extras,
            data
        )
    }
}

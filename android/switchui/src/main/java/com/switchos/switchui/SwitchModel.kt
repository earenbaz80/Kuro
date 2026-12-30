// SPDX-FileCopyrightText: Copyright 2026 SwitchOS UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.ui.graphics.ImageBitmap

/** One entry of the Home Menu. The app fills it from Kuro's game list. */
data class SwitchGame(
    val id: String,
    val title: String,
    val format: String = "",
    val titleId: String? = null,
    val lastPlayed: Long = 0L,
    val icon: ImageBitmap? = null,
    val isHomebrew: Boolean = false,
    val hasCustomSettings: Boolean = false
)

/** Filters of the game library on the Home Menu. */
enum class SwitchLibraryFilter {
    ALL,
    CUSTOM_SETTINGS,
    SWITCH2,
    HOMEBREW;

    fun next(): SwitchLibraryFilter = values()[(ordinal + 1) % values().size]

    fun label(lang: SwitchLanguage): String = when (this) {
        ALL -> t(lang, "Todos", "All")
        CUSTOM_SETTINGS -> t(lang, "Ajustes propios", "Custom settings")
        SWITCH2 -> "Switch 2"
        HOMEBREW -> "Homebrew"
    }
}

enum class SwitchControllerKind {
    JOYCON_LEFT,
    JOYCON_RIGHT,
    PRO,
    OTHER
}

/** One controller connected to the phone, shown at the top of the Home Menu. */
data class SwitchController(
    val kind: SwitchControllerKind = SwitchControllerKind.OTHER,
    val name: String = "",
    val batteryPercent: Int = -1,
    val charging: Boolean = false
)

/** Values shown in the top bar. The app refreshes them; the module does not read sensors. */
data class SwitchStatus(
    val time: String = "--:--",
    val batteryPercent: Int = -1,
    val charging: Boolean = false,
    val online: Boolean = true,
    val controllerCount: Int = 0,
    val controllers: List<SwitchController> = emptyList()
)

/** Read-only facts about the emulator, shown in Ajustes. */
data class SwitchSystemInfo(
    val coreName: String = "Kuro",
    val coreVersion: String = "",
    val firmware: String = ""
)

/** One action inside a Settings group. The app owns the text and the destination. */
data class SwitchSettingsAction(
    val id: String,
    val title: String,
    val description: String = "",
    val detail: String? = null,
    val enabled: Boolean = true
)

/** A titled group of Settings actions, supplied by the app with localized text. */
data class SwitchSettingsGroup(
    val title: String,
    val actions: List<SwitchSettingsAction>,
    val category: String = ""
)

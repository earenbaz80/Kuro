// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.min

enum class SwitchUiScreen { HOME, SETTINGS }

/**
 * Entry point of the module. Kuro's activity calls this one composable and gives it
 * the game list plus the actions it must run.
 *
 * ```
 * setContent {
 *     SwitchUiHost(
 *         games = games,
 *         onLaunchGame = { game -> launchEmulation(game.id) },
 *         ...
 *     )
 * }
 * ```
 */
@Composable
fun SwitchUiHost(
    games: List<SwitchGame>,
    status: SwitchStatus,
    themeMode: SwitchThemeMode,
    lang: SwitchLanguage,
    followSystemLang: Boolean = false,
    onSetFollowSystemLang: (() -> Unit)? = null,
    system: SwitchSystemInfo,
    onLaunchGame: (SwitchGame) -> Unit,
    onSetTheme: (SwitchThemeMode) -> Unit,
    onSetLang: (SwitchLanguage) -> Unit,
    onOpenControllers: () -> Unit,
    onExit: () -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onOpenGameOptions: (SwitchGame) -> Unit = {},
    profileAvatar: ImageBitmap? = null,
    profileName: String = "",
    onRequestGames: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenMultiplayer: (() -> Unit)? = null,
    onOpenCast: (() -> Unit)? = null,
    onOpenHomebrew: (() -> Unit)? = null,
    onOpenEmulationSettings: (() -> Unit)? = null,
    systemActions: List<SwitchSettingsAction> = emptyList(),
    settingsGroups: List<SwitchSettingsGroup> = emptyList(),
    onSettingsAction: (String) -> Unit = {},
    closeSettingsKey: Int = 0,
    homeBackground: (@Composable () -> Unit)? = null,
    loadGameIcon: (suspend (SwitchGame) -> ImageBitmap?)? = null,
    homeBackgroundMode: String = "video",
    homeBackgroundVideo: String = "aurora",
    onSetHomeBackgroundMode: (String) -> Unit = {},
    onSetHomeBackgroundVideo: (String) -> Unit = {},
    onPickHomeBackgroundImage: () -> Unit = {},
    coverMode: String = "normal",
    onSetCoverMode: (String) -> Unit = {},
    initialLibraryQuery: String = "",
    initialLibrarySort: SwitchSortOrder = SwitchSortOrder.NAME_ASC,
    initialLibraryFilter: SwitchLibraryFilter = SwitchLibraryFilter.ALL,
    onLibraryQueryChange: (String) -> Unit = {},
    onLibrarySortChange: (SwitchSortOrder) -> Unit = {},
    onLibraryFilterChange: (SwitchLibraryFilter) -> Unit = {},
    barStyle: String = "translucent",
    onSetBarStyle: (String) -> Unit = {},
    invertConfirmBack: Boolean = false,
    modifier: Modifier = Modifier
) {
    var screen by rememberSaveable { mutableStateOf(SwitchUiScreen.HOME) }
    LaunchedEffect(closeSettingsKey) {
        if (closeSettingsKey > 0) {
            screen = SwitchUiScreen.HOME
        }
    }
    val controllerBus = remember { SwitchControllerBus() }
    HandleControllerInput(
        enabled = screen == SwitchUiScreen.HOME,
        invertConfirmBack = invertConfirmBack,
        onDirection = { direction ->
            if (screen == SwitchUiScreen.HOME) {
                controllerBus.send(
                    when (direction) {
                        SwitchNavDirection.UP -> SwitchControllerAction.UP
                        SwitchNavDirection.DOWN -> SwitchControllerAction.DOWN
                        SwitchNavDirection.LEFT -> SwitchControllerAction.LEFT
                        SwitchNavDirection.RIGHT -> SwitchControllerAction.RIGHT
                    }
                )
            }
        },
        onConfirm = {
            if (screen == SwitchUiScreen.HOME) {
                controllerBus.send(SwitchControllerAction.CONFIRM)
            }
        },
        onBack = {
            if (screen == SwitchUiScreen.SETTINGS) {
                screen = SwitchUiScreen.HOME
            } else {
                controllerBus.send(SwitchControllerAction.BACK)
            }
        },
        onOptions = {
            if (screen == SwitchUiScreen.HOME) {
                controllerBus.send(SwitchControllerAction.OPTIONS)
            }
        },
        onHome = {
            if (screen == SwitchUiScreen.SETTINGS) {
                screen = SwitchUiScreen.HOME
            } else {
                controllerBus.send(SwitchControllerAction.HOME)
            }
        }
    )

    // The phone's back gesture returns from Settings to the Home Menu.
    BackHandler(enabled = screen == SwitchUiScreen.SETTINGS) {
        screen = SwitchUiScreen.HOME
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Scale the whole console UI uniformly so it fits phones, foldables and TV projection.
        val baseDensity = LocalDensity.current
        val widthScale = maxWidth.value / 800f
        val heightScale = maxHeight.value / 480f
        val uiScale = min(widthScale, heightScale).coerceIn(0.55f, 1.75f)
        val scaledDensity = Density(
            density = baseDensity.density * uiScale,
            fontScale = 1f
        )
        CompositionLocalProvider(
            LocalSwitchControllerBus provides controllerBus,
            LocalDensity provides scaledDensity
        ) {
        ProvideUiFeedback {
            SwitchUiScreenSounds(screen)
            when (screen) {
                SwitchUiScreen.HOME -> SwitchHomeScreen(
                    games = games,
                    status = status,
                    themeMode = themeMode,
                    lang = lang,
                    onLaunchGame = onLaunchGame,
                    onOpenControllers = onOpenControllers,
                    onExit = onExit,
                    onOpenProfiles = onOpenProfiles,
                    onOpenGameOptions = onOpenGameOptions,
                    profileAvatar = profileAvatar,
                    profileName = profileName,
                    onOpenSettings = { screen = SwitchUiScreen.SETTINGS },
                    onRequestGames = onRequestGames,
                    onOpenAlbum = onOpenAlbum,
                    onOpenMultiplayer = onOpenMultiplayer,
                    onOpenCast = onOpenCast,
                    onOpenHomebrew = onOpenHomebrew,
                    coverMode = coverMode,
                    barStyle = barStyle,
                    background = homeBackground,
                    loadGameIcon = loadGameIcon,
                    initialQuery = initialLibraryQuery,
                    initialSort = initialLibrarySort,
                    initialFilter = initialLibraryFilter,
                    onQueryChange = onLibraryQueryChange,
                    onSortChange = onLibrarySortChange,
                    onFilterChange = onLibraryFilterChange,
                    modifier = Modifier.fillMaxSize()
                )

                SwitchUiScreen.SETTINGS -> CompositionLocalProvider(
                    LocalDensity provides baseDensity
                ) {
                    SwitchSettingsScreen(
                        themeMode = themeMode,
                        lang = lang,
                        followSystemLang = followSystemLang,
                        onSetFollowSystemLang = onSetFollowSystemLang,
                        system = system,
                        onSetTheme = onSetTheme,
                        onSetLang = onSetLang,
                        onBack = { screen = SwitchUiScreen.HOME },
                        onOpenEmulationSettings = onOpenEmulationSettings,
                        systemActions = systemActions,
                        settingsGroups = settingsGroups,
                        onSettingsAction = onSettingsAction,
                        homeBackgroundMode = homeBackgroundMode,
                        homeBackgroundVideo = homeBackgroundVideo,
                        onSetHomeBackgroundMode = onSetHomeBackgroundMode,
                        onSetHomeBackgroundVideo = onSetHomeBackgroundVideo,
                        onPickHomeBackgroundImage = onPickHomeBackgroundImage,
                        coverMode = coverMode,
                        onSetCoverMode = onSetCoverMode,
                        barStyle = barStyle,
                        onSetBarStyle = onSetBarStyle,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        }
    }
}

/** Plays the Wii U Home Menu sound when the UI returns to the Home Menu. */
@Composable
private fun SwitchUiScreenSounds(screen: SwitchUiScreen) {
    val feedback = LocalUiFeedback.current
    var previous by remember { mutableStateOf(screen) }
    LaunchedEffect(screen) {
        if (screen != previous) {
            if (screen == SwitchUiScreen.HOME) {
                feedback.home()
            }
            previous = screen
        }
    }
}

// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collect
import kotlin.math.abs
import kotlin.math.pow

/** Text in the language the user picked. */
internal fun t(lang: SwitchLanguage, es: String, en: String): String = when (lang) {
    SwitchLanguage.ES -> es
    SwitchLanguage.EN -> en
    else -> SwitchStrings.translate(lang, en) ?: en
}

internal data class DockItem(
    val icon: ImageVector,
    val label: String,
    val accent: Color,
    val filled: Boolean = false,
    val launch: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Home Menu: one row of big covers, the console dock below, button hints at the bottom.
 * The screen keeps the selection itself; it reports only the final actions.
 */
@Composable
fun SwitchHomeScreen(
    games: List<SwitchGame>,
    status: SwitchStatus,
    themeMode: SwitchThemeMode,
    lang: SwitchLanguage,
    onLaunchGame: (SwitchGame) -> Unit,
    onOpenControllers: () -> Unit,
    onExit: () -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onOpenGameOptions: (SwitchGame) -> Unit = {},
    profileAvatar: ImageBitmap? = null,
    profileName: String = "",
    onOpenSettings: () -> Unit,
    onRequestGames: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenMultiplayer: (() -> Unit)? = null,
    onOpenCast: (() -> Unit)? = null,
    onOpenHomebrew: (() -> Unit)? = null,
    coverMode: String = "normal",
    barStyle: String = "translucent",
    initialQuery: String = "",
    initialSort: SwitchSortOrder = SwitchSortOrder.NAME_ASC,
    initialFilter: SwitchLibraryFilter = SwitchLibraryFilter.ALL,
    onQueryChange: (String) -> Unit = {},
    onSortChange: (SwitchSortOrder) -> Unit = {},
    onFilterChange: (SwitchLibraryFilter) -> Unit = {},
    background: (@Composable () -> Unit)? = null,
    loadGameIcon: (suspend (SwitchGame) -> ImageBitmap?)? = null,
    modifier: Modifier = Modifier
) {
    val palette = paletteFor(if (background != null) SwitchThemeMode.DARK else themeMode)
    val feedback = LocalUiFeedback.current
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var sort by rememberSaveable { mutableStateOf(initialSort) }
    var filter by rememberSaveable { mutableStateOf(initialFilter) }
    var showOptions by rememberSaveable { mutableStateOf(false) }
    var dockFocus by rememberSaveable { mutableIntStateOf(0) }
    var dockFocused by rememberSaveable { mutableStateOf(false) }

    // The phone's back gesture closes the options panel.
    BackHandler(enabled = showOptions) { showOptions = false }

    // Search, filter and sort stay behind the dock buttons and are saved by the app.
    val visible = remember(games, query, sort, filter) {
        val matching = games.filter { game ->
            val matchesQuery = query.isBlank() ||
                game.title.contains(query.trim(), ignoreCase = true)
            val matchesFilter = when (filter) {
                SwitchLibraryFilter.ALL -> true
                SwitchLibraryFilter.CUSTOM_SETTINGS -> game.hasCustomSettings
                SwitchLibraryFilter.SWITCH2 -> game.format == "NX2"
                SwitchLibraryFilter.HOMEBREW -> game.isHomebrew
            }
            matchesQuery && matchesFilter
        }
        when (sort) {
            SwitchSortOrder.NAME_ASC -> matching.sortedBy { it.title.lowercase() }
            SwitchSortOrder.NAME_DESC -> matching.sortedByDescending { it.title.lowercase() }
            SwitchSortOrder.TITLE_ID -> matching.sortedWith(
                compareBy<SwitchGame> { it.titleId == null }
                    .thenBy { it.titleId ?: "" }
                    .thenBy { it.title.lowercase() }
            )
            SwitchSortOrder.LAST_PLAYED -> matching.sortedWith(
                compareByDescending<SwitchGame> { it.lastPlayed }.thenBy { it.title.lowercase() }
            )
        }
    }

    val index = visible.indexOfFirst { it.id == selectedId }.let { found ->
        if (found >= 0) found else 0
    }
    val current = visible.getOrNull(index)

    // Keep the selected game by ID when sorting or filtering changes the order.
    LaunchedEffect(current?.id) {
        if (current != null && selectedId != current.id) {
            selectedId = current.id
        }
    }

    val dock = buildList {
        add(
            DockItem(
                icon = SwitchIcons.Play,
                label = t(lang, "Iniciar juego", "Start game"),
                accent = palette.accentRed,
                filled = true,
                launch = true,
                onClick = { current?.let(onLaunchGame) }
            )
        )
        add(
            DockItem(
                icon = SwitchIcons.AddGames,
                label = t(lang, "Agregar juegos", "Add games"),
                accent = SwitchAccents.Amber,
                onClick = { if (onRequestGames != null) onRequestGames() else showOptions = true }
            )
        )
        add(
            DockItem(
                icon = SwitchIcons.Search,
                label = t(lang, "Buscar", "Search"),
                accent = SwitchAccents.Mint,
                onClick = { showOptions = true }
            )
        )
        add(
            DockItem(
                icon = SwitchIcons.Sort,
                label = t(lang, "Orden: ", "Order: ") + sort.label(lang),
                accent = palette.selectionCyan,
                onClick = { sort = sort.next() }
            )
        )
        if (onOpenAlbum != null) {
            add(
                DockItem(
                    icon = SwitchIcons.Album,
                    label = t(lang, "Álbum", "Album"),
                    accent = SwitchAccents.Pink,
                    onClick = onOpenAlbum
                )
            )
        }
        if (onOpenMultiplayer != null) {
            add(
                DockItem(
                    icon = SwitchIcons.Multiplayer,
                    label = t(lang, "Multijugador", "Multiplayer"),
                    accent = SwitchAccents.Violet,
                    onClick = onOpenMultiplayer
                )
            )
        }
        add(
            DockItem(
                icon = SwitchIcons.JoyConPair,
                label = t(lang, "Mandos", "Controllers") + " (${status.controllerCount})",
                accent = SwitchAccents.Azure,
                onClick = onOpenControllers
            )
        )
        if (onOpenCast != null) {
            add(
                DockItem(
                    icon = SwitchIcons.Cast,
                    label = t(lang, "Proyectar", "Cast"),
                    accent = SwitchAccents.Teal,
                    onClick = onOpenCast
                )
            )
        }
        if (onOpenHomebrew != null) {
            add(
                DockItem(
                    icon = SwitchIcons.Homebrew,
                    label = t(lang, "Homebrew", "Homebrew"),
                    accent = SwitchAccents.Mint,
                    onClick = onOpenHomebrew
                )
            )
        }
        add(
            DockItem(
                icon = SwitchIcons.Settings,
                label = t(lang, "Ajustes", "Settings"),
                accent = palette.textPrimary,
                onClick = onOpenSettings
            )
        )
        add(
            DockItem(
                icon = SwitchIcons.Power,
                label = t(lang, "Apagar", "Power off"),
                accent = palette.accentRed,
                onClick = onExit
            )
        )
    }

    val controllerBus = LocalSwitchControllerBus.current
    val latestDock by rememberUpdatedState(dock)
    val latestVisible by rememberUpdatedState(visible)
    val latestIndex by rememberUpdatedState(index)
    val latestCurrent by rememberUpdatedState(current)
    val latestOnLaunchGame by rememberUpdatedState(onLaunchGame)
    val latestOnOpenGameOptions by rememberUpdatedState(onOpenGameOptions)

    LaunchedEffect(controllerBus) {
        val bus = controllerBus ?: return@LaunchedEffect
        bus.actions.collect { action ->
            if (action == SwitchControllerAction.HOME) {
                showOptions = false
                dockFocused = false
                feedback.click()
                return@collect
            }
            if (showOptions) {
                if (action == SwitchControllerAction.BACK) {
                    feedback.click()
                    showOptions = false
                }
                return@collect
            }
            if (dockFocused) {
                when (action) {
                    SwitchControllerAction.LEFT -> if (latestDock.isNotEmpty()) {
                        dockFocus = (dockFocus - 1 + latestDock.size) % latestDock.size
                        feedback.click()
                    }
                    SwitchControllerAction.RIGHT -> if (latestDock.isNotEmpty()) {
                        dockFocus = (dockFocus + 1) % latestDock.size
                        feedback.click()
                    }
                    SwitchControllerAction.UP -> {
                        dockFocused = false
                        feedback.click()
                    }
                    SwitchControllerAction.DOWN -> Unit
                    SwitchControllerAction.CONFIRM -> if (latestDock.isNotEmpty()) {
                        val item = latestDock[dockFocus.coerceIn(0, latestDock.lastIndex)]
                        if (item.launch) feedback.launch() else feedback.click()
                        item.onClick()
                    }
                    SwitchControllerAction.OPTIONS -> latestCurrent?.let {
                        feedback.click()
                        latestOnOpenGameOptions(it)
                    }
                    SwitchControllerAction.BACK -> {
                        dockFocused = false
                        feedback.click()
                    }
                    SwitchControllerAction.HOME -> Unit
                }
            } else {
                when (action) {
                    SwitchControllerAction.LEFT -> if (latestVisible.isNotEmpty()) {
                        val next = (latestIndex - 1 + latestVisible.size) % latestVisible.size
                        selectedId = latestVisible[next].id
                        feedback.click()
                    }
                    SwitchControllerAction.RIGHT -> if (latestVisible.isNotEmpty()) {
                        val next = (latestIndex + 1) % latestVisible.size
                        selectedId = latestVisible[next].id
                        feedback.click()
                    }
                    SwitchControllerAction.DOWN -> if (latestDock.isNotEmpty()) {
                        dockFocused = true
                        feedback.click()
                    }
                    SwitchControllerAction.UP -> Unit
                    SwitchControllerAction.CONFIRM -> latestCurrent?.let {
                        feedback.launch()
                        latestOnLaunchGame(it)
                    }
                    SwitchControllerAction.OPTIONS -> latestCurrent?.let {
                        feedback.click()
                        latestOnOpenGameOptions(it)
                    }
                    SwitchControllerAction.BACK -> Unit
                    SwitchControllerAction.HOME -> Unit
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (background == null) Modifier.background(palette.background) else Modifier)
    ) {
        if (background != null) {
            background()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x40000000))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
        SwitchHeaderBar(
            palette = palette,
            status = status,
            lang = lang,
            profileAvatar = profileAvatar,
            profileName = profileName,
            onOpenProfiles = onOpenProfiles
        )

        if (status.controllers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                status.controllers.forEach { controller ->
                    ControllerBadge(
                        palette = palette,
                        lang = lang,
                        controller = controller,
                        barStyle = barStyle
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (visible.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (games.isEmpty()) {
                            t(lang, "No hay juegos en la biblioteca", "No games in the library")
                        } else {
                            t(lang, "Ningún juego coincide", "No games match")
                        },
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (games.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = t(
                                lang,
                                "Usá el botón naranja para agregar una carpeta",
                                "Use the orange button to add a folder"
                            ),
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                CartridgeRow(
                    palette = palette,
                    lang = lang,
                    games = visible,
                    selected = index,
                    coverMode = coverMode,
                    loadGameIcon = loadGameIcon,
                    onSelect = { next -> selectedId = visible.getOrNull(next)?.id ?: selectedId },
                    onLaunch = onLaunchGame,
                    onOpenOptions = onOpenGameOptions
                )
            }

            if (showOptions) {
                OptionsPanel(
                    palette = palette,
                    lang = lang,
                    query = query,
                    sort = sort,
                    filter = filter,
                    onQuery = {
                        query = it
                        onQueryChange(it)
                    },
                    onSort = {
                        val next = sort.next()
                        sort = next
                        onSortChange(next)
                    },
                    onFilter = {
                        filter = it
                        onFilterChange(it)
                    },
                    onClear = {
                        query = ""
                        onQueryChange("")
                        filter = SwitchLibraryFilter.ALL
                        onFilterChange(SwitchLibraryFilter.ALL)
                    },
                    onAddGames = onRequestGames,
                    onClose = { showOptions = false },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val dockShape = RoundedCornerShape(50.dp)
            val dockModifier = when (barStyle) {
                "transparent" -> Modifier
                    .clip(dockShape)
                    .border(1.dp, palette.border.copy(alpha = 0.65f), dockShape)
                    .padding(horizontal = 11.dp, vertical = 9.dp)
                "icons" -> Modifier.padding(horizontal = 4.dp)
                else -> Modifier
                    .shadow(8.dp, dockShape)
                    .clip(dockShape)
                    .background(palette.surface.copy(alpha = 0.60f))
                    .border(1.dp, palette.border.copy(alpha = 0.65f), dockShape)
                    .padding(horizontal = 11.dp, vertical = 9.dp)
            }
            Row(
                modifier = dockModifier,
                horizontalArrangement = Arrangement.spacedBy(if (barStyle == "icons") 16.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dock.forEachIndexed { i, item ->
                    DockButton(
                        palette = palette,
                        item = item,
                        barStyle = barStyle,
                        focused = dockFocused && dockFocus == i,
                        onClick = {
                            dockFocus = i
                            item.onClick()
                        }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = dock[dockFocus.coerceIn(0, dock.lastIndex)].label,
                color = if (dockFocused) palette.selectionCyan else palette.labelBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(21.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JoyConPairGlyph(
                    tint = palette.textPrimary,
                    modifier = Modifier
                        .width(38.dp)
                        .height(26.dp)
                )
                Text(
                    text = status.controllerCount.toString(),
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HintButton(
                    palette = palette,
                    glyph = "B",
                    label = t(lang, "Atrás", "Back"),
                    onClick = {
                        when {
                            showOptions -> showOptions = false
                            dockFocused -> dockFocused = false
                        }
                    }
                )
                HintButton(
                    palette = palette,
                    glyph = "− / +",
                    label = t(lang, "Opciones", "Options"),
                    onClick = { current?.let(onOpenGameOptions) }
                )
                HintButton(
                    palette = palette,
                    glyph = "A",
                    label = "OK",
                    launch = true,
                    onClick = { current?.let(onLaunchGame) }
                )
            }
        }
        }
    }
}

/** Sort orders of the Home Menu. The button walks through them in this order. */
enum class SwitchSortOrder {
    NAME_ASC,
    NAME_DESC,
    TITLE_ID,
    LAST_PLAYED;

    fun next(): SwitchSortOrder = values()[(ordinal + 1) % values().size]

    fun label(lang: SwitchLanguage): String = when (this) {
        NAME_ASC -> "A-Z"
        NAME_DESC -> "Z-A"
        TITLE_ID -> "ID"
        LAST_PLAYED -> t(lang, "Último", "Recent")
    }
}

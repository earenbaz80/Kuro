// SPDX-FileCopyrightText: Copyright 2026 SwitchOS UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Ajustes: one screen for the whole app. Each category sits in a card that can be
 * folded. On wide screens the cards flow in two columns so the space is used well.
 * Every value is owned by the app; this screen only reports the new value or action.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SwitchSettingsScreen(
    themeMode: SwitchThemeMode,
    lang: SwitchLanguage,
    followSystemLang: Boolean = false,
    onSetFollowSystemLang: (() -> Unit)? = null,
    system: SwitchSystemInfo,
    onSetTheme: (SwitchThemeMode) -> Unit,
    onSetLang: (SwitchLanguage) -> Unit,
    onBack: () -> Unit,
    onOpenEmulationSettings: (() -> Unit)? = null,
    systemActions: List<SwitchSettingsAction> = emptyList(),
    settingsGroups: List<SwitchSettingsGroup> = emptyList(),
    onSettingsAction: (String) -> Unit = {},
    homeBackgroundMode: String = "video",
    homeBackgroundVideo: String = "aurora",
    onSetHomeBackgroundMode: (String) -> Unit = {},
    onSetHomeBackgroundVideo: (String) -> Unit = {},
    onPickHomeBackgroundImage: () -> Unit = {},
    coverMode: String = "normal",
    onSetCoverMode: (String) -> Unit = {},
    barStyle: String = "translucent",
    onSetBarStyle: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = paletteFor(themeMode)
    val feedback = LocalUiFeedback.current
    val firstFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(10) {
            delay(60)
            val requested = runCatching { firstFocusRequester.requestFocus() }.isSuccess
            if (requested) {
                return@LaunchedEffect
            }
        }
    }

    val themeLabel = if (themeMode == SwitchThemeMode.LIGHT) {
        t(lang, "Blanco sencillo", "Basic White")
    } else {
        t(lang, "Negro sencillo", "Basic Black")
    }
    val barsLabel = when (barStyle) {
        "transparent" -> t(lang, "Transparente", "Transparent")
        "icons" -> t(lang, "Solo iconos", "Icons only")
        else -> t(lang, "Translúcido", "Translucent")
    }
    val coversLabel = when (coverMode) {
        "small" -> t(lang, "Pequeñas", "Small")
        "carousel" -> t(lang, "Carrusel", "Carousel")
        else -> t(lang, "Actual", "Current")
    }
    val backgroundLabel = when (homeBackgroundMode) {
        "image" -> t(lang, "Imagen", "Image")
        "off" -> t(lang, "Desactivado", "Off")
        else -> t(lang, "Animado", "Animated")
    }
    val backgroundVideoLabel = when (homeBackgroundVideo) {
        "hex" -> t(lang, "Hexágonos", "Hexagons")
        "neon" -> t(lang, "Neón", "Neon")
        "rain" -> t(lang, "Lluvia", "Rain")
        else -> "Aurora"
    }
    val langLabel = if (followSystemLang) {
        t(lang, "Sistema", "Follow system")
    } else {
        lang.nativeName
    }

    val sections = buildList {
        add(
            SettingsSectionSpec(
                key = "appearance",
                icon = Icons.Default.Palette,
                title = t(lang, "Apariencia", "Appearance"),
                summary = "$themeLabel · $barsLabel · $coversLabel",
                accent = palette.selectionCyan
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingLabel(palette, t(lang, "Tema", "Theme"))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Blanco sencillo", "Basic White"),
                            selected = themeMode == SwitchThemeMode.LIGHT,
                            onClick = { onSetTheme(SwitchThemeMode.LIGHT) }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Negro sencillo", "Basic Black"),
                            selected = themeMode == SwitchThemeMode.DARK,
                            onClick = { onSetTheme(SwitchThemeMode.DARK) }
                        )
                    }
                    SettingLabel(palette, t(lang, "Barra inferior", "Bottom bar"))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Translúcido", "Translucent"),
                            selected = barStyle == "translucent",
                            onClick = { onSetBarStyle("translucent") }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Transparente", "Transparent"),
                            selected = barStyle == "transparent",
                            onClick = { onSetBarStyle("transparent") }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Solo iconos", "Icons only"),
                            selected = barStyle == "icons",
                            onClick = { onSetBarStyle("icons") }
                        )
                    }
                    SettingLabel(palette, t(lang, "Portadas de juegos", "Game covers"))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Actual", "Current"),
                            selected = coverMode == "normal",
                            onClick = { onSetCoverMode("normal") }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Pequeñas", "Small"),
                            selected = coverMode == "small",
                            onClick = { onSetCoverMode("small") }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Carrusel", "Carousel"),
                            selected = coverMode == "carousel",
                            onClick = { onSetCoverMode("carousel") }
                        )
                    }
                }
            }
        )

        add(
            SettingsSectionSpec(
                key = "background",
                icon = Icons.Default.Wallpaper,
                title = t(lang, "Fondo del home", "Home background"),
                summary = if (homeBackgroundMode == "video") {
                    "$backgroundLabel · $backgroundVideoLabel"
                } else {
                    backgroundLabel
                },
                accent = Color(0xFFEC4899)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingLabel(palette, t(lang, "Fondo", "Background"))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Animado", "Animated"),
                            selected = homeBackgroundMode == "video",
                            onClick = { onSetHomeBackgroundMode("video") }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Imagen", "Image"),
                            selected = homeBackgroundMode == "image",
                            onClick = { onSetHomeBackgroundMode("image") }
                        )
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Desactivado", "Off"),
                            selected = homeBackgroundMode == "off",
                            onClick = { onSetHomeBackgroundMode("off") }
                        )
                    }
                    if (homeBackgroundMode == "video") {
                        SettingLabel(palette, t(lang, "Animación", "Animation"))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChoiceButton(
                                palette = palette,
                                label = "Aurora",
                                selected = homeBackgroundVideo == "aurora",
                                onClick = { onSetHomeBackgroundVideo("aurora") }
                            )
                            ChoiceButton(
                                palette = palette,
                                label = t(lang, "Hexágonos", "Hexagons"),
                                selected = homeBackgroundVideo == "hex",
                                onClick = { onSetHomeBackgroundVideo("hex") }
                            )
                            ChoiceButton(
                                palette = palette,
                                label = t(lang, "Neón", "Neon"),
                                selected = homeBackgroundVideo == "neon",
                                onClick = { onSetHomeBackgroundVideo("neon") }
                            )
                            ChoiceButton(
                                palette = palette,
                                label = t(lang, "Lluvia", "Rain"),
                                selected = homeBackgroundVideo == "rain",
                                onClick = { onSetHomeBackgroundVideo("rain") }
                            )
                        }
                    }
                    if (homeBackgroundMode == "image") {
                        Button(
                            onClick = { feedback.click(); onPickHomeBackgroundImage() },
                            modifier = Modifier.controllerFocusBorder(
                                palette,
                                RoundedCornerShape(12.dp)
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.selectionCyan
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                t(lang, "Elegir imagen de fondo", "Choose background image"),
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        )

        add(
            SettingsSectionSpec(
                key = "language",
                icon = Icons.Default.Language,
                title = t(lang, "Idioma", "Language"),
                summary = langLabel,
                accent = Color(0xFF3B82F6)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onSetFollowSystemLang != null) {
                        ChoiceButton(
                            palette = palette,
                            label = t(lang, "Sistema", "Follow system"),
                            selected = followSystemLang,
                            compact = true,
                            onClick = onSetFollowSystemLang
                        )
                    }
                    SwitchLanguage.entries.forEach { option ->
                        ChoiceButton(
                            palette = palette,
                            label = option.nativeName,
                            selected = !followSystemLang && lang == option,
                            compact = true,
                            onClick = { onSetLang(option) }
                        )
                    }
                }
            }
        )

        val profiles = settingsGroups.firstOrNull { it.category == "profiles" }
        if (profiles != null) {
            add(
                SettingsSectionSpec(
                    key = "group_profiles",
                    icon = Icons.Default.Person,
                    title = t(lang, "Perfiles", "Profiles"),
                    summary = profiles.actions.joinToString(" · ") { it.title },
                    accent = Color(0xFF14B8A6)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        profiles.actions.forEach { action ->
                            SettingActionRow(palette, action, "profiles") {
                                onSettingsAction(action.id)
                            }
                        }
                    }
                }
            )
        }

        val controls = settingsGroups.firstOrNull { it.category == "controls" }
        if (controls != null) {
            add(
                SettingsSectionSpec(
                    key = "group_controls",
                    icon = Icons.Default.Gamepad,
                    title = t(lang, "Controles", "Controls"),
                    summary = controls.actions.joinToString(" · ") { it.title },
                    accent = Color(0xFF3B82F6)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        controls.actions.forEach { action ->
                            SettingActionRow(palette, action, "controls") {
                                onSettingsAction(action.id)
                            }
                        }
                    }
                }
            )
        }

        val emulation = settingsGroups.firstOrNull { it.category == "emulation" }
        if (emulation != null || onOpenEmulationSettings != null) {
            add(
                SettingsSectionSpec(
                    key = "group_emulation",
                    icon = Icons.Default.Memory,
                    title = t(lang, "Emulación", "Emulation"),
                    summary = emulation?.actions?.take(3)
                        ?.joinToString(" · ") { it.title }
                        .orEmpty(),
                    accent = Color(0xFF8B5CF6)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        emulation?.actions?.forEach { action ->
                            SettingActionRow(palette, action, "emulation") {
                                onSettingsAction(action.id)
                            }
                        }
                        if (emulation == null && onOpenEmulationSettings != null) {
                            Button(
                                onClick = { feedback.click(); onOpenEmulationSettings() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.selectionCyan
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    t(
                                        lang,
                                        "Ajustes gráficos y de juego",
                                        "Graphics and game settings"
                                    ),
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            )
        }

        val data = settingsGroups.firstOrNull { it.category == "data" }
        if (data != null) {
            add(
                SettingsSectionSpec(
                    key = "group_data",
                    icon = Icons.Default.Folder,
                    title = t(lang, "Datos", "Data"),
                    summary = data.actions.firstOrNull()?.title.orEmpty(),
                    accent = Color(0xFFF59E0B)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.actions.forEach { action ->
                            SettingActionRow(palette, action, "data") {
                                onSettingsAction(action.id)
                            }
                        }
                    }
                }
            )
        }

        settingsGroups.filter { it.category.isBlank() }.forEach { group ->
            add(
                SettingsSectionSpec(
                    key = "group_" + group.title,
                    icon = Icons.Default.Settings,
                    title = group.title,
                    summary = "",
                    accent = palette.selectionCyan
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.actions.forEach { action ->
                            SettingActionRow(palette, action, "") {
                                onSettingsAction(action.id)
                            }
                        }
                    }
                }
            )
        }

        add(
            SettingsSectionSpec(
                key = "system",
                icon = Icons.Default.Settings,
                title = t(lang, "Sistema", "System"),
                summary = systemActions.take(2).joinToString(" · ") { it.title },
                accent = palette.textPrimary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    systemActions.forEach { action ->
                        SettingActionRow(palette, action, "system") {
                            onSettingsAction(action.id)
                        }
                    }
                    InfoRow(palette, t(lang, "Núcleo", "Core"), system.coreName)
                    if (system.coreVersion.isNotEmpty()) {
                        InfoRow(palette, t(lang, "Versión", "Version"), system.coreVersion)
                    }
                    if (system.firmware.isNotEmpty()) {
                        InfoRow(palette, t(lang, "Firmware", "Firmware"), system.firmware)
                    }
                }
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        val twoColumns = maxWidth >= 1000.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = { feedback.click(); onBack() },
                    modifier = Modifier
                        .shadow(4.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surface)
                        .controllerFocusBorder(palette, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = t(lang, "Atrás", "Back"),
                        tint = palette.textPrimary
                    )
                }
                Text(
                    t(lang, "Ajustes", "Settings"),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp
                )
            }

            Spacer(Modifier.height(12.dp))

            val footer: @Composable () -> Unit = {
                Text(
                    text = listOf("Kuro", system.coreVersion)
                        .filter { it.isNotBlank() }
                        .joinToString(" "),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }

            if (twoColumns) {
                val split = (sections.size + 1) / 2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        sections.take(split).forEachIndexed { index, section ->
                            SettingsSectionCard(
                                palette,
                                section,
                                lang,
                                focusRequester = if (index == 0) firstFocusRequester else null
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        sections.drop(split).forEach { section ->
                            SettingsSectionCard(palette, section, lang)
                        }
                        footer()
                        Spacer(Modifier.height(8.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    sections.forEachIndexed { index, section ->
                        SettingsSectionCard(
                            palette,
                            section,
                            lang,
                            focusRequester = if (index == 0) firstFocusRequester else null
                        )
                    }
                    footer()
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private data class SettingsSectionSpec(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val accent: Color,
    val content: @Composable () -> Unit
)

@Composable
private fun SettingsSectionCard(
    palette: SwitchPalette,
    section: SettingsSectionSpec,
    lang: SwitchLanguage,
    focusRequester: FocusRequester? = null
) {
    val feedback = LocalUiFeedback.current
    var expanded by rememberSaveable(section.key) { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (focusRequester != null) {
                        Modifier.focusRequester(focusRequester)
                    } else {
                        Modifier
                    }
                )
                .controllerFocusBorder(palette, RoundedCornerShape(12.dp))
                .clickable {
                    feedback.click()
                    expanded = !expanded
                }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(section.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    section.icon,
                    contentDescription = null,
                    tint = section.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    section.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                if (section.summary.isNotBlank()) {
                    Text(
                        section.summary,
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) {
                    t(lang, "Plegar", "Collapse")
                } else {
                    t(lang, "Desplegar", "Expand")
                },
                tint = palette.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                section.content()
            }
        }
    }
}

internal fun actionIcon(actionId: String, category: String): ImageVector = when (actionId) {
    "controls" -> Icons.Default.Gamepad
    "profiles" -> Icons.Default.Person
    "app_settings" -> Icons.Default.Settings
    "emu_system" -> Icons.Default.Settings
    "emu_graphics" -> Icons.Default.Palette
    "emu_audio" -> Icons.Default.VolumeUp
    "emu_input_overlay" -> Icons.Default.TouchApp
    "emu_overlay_color" -> Icons.Default.ColorLens
    "emu_performance_overlay" -> Icons.Default.Speed
    "emu_device_overlay" -> Icons.Default.Memory
    "emu_gpu_driver", "emu_freedreno" -> Icons.Default.DeveloperBoard
    "emu_post_processing" -> Icons.Default.AutoAwesome
    "emu_frame_gen" -> Icons.Default.SlowMotionVideo
    "emu_lossless" -> Icons.Default.PhotoSizeSelectLarge
    "emu_advanced" -> Icons.Default.Tune
    "data_manage", "data_user_folder" -> Icons.Default.Folder
    "data_game_folders" -> Icons.Default.FolderOpen
    "data_verify" -> Icons.Default.Verified
    "data_multiplayer" -> Icons.Default.Groups
    "data_applets" -> Icons.Default.Apps
    "data_share_log", "data_share_gpu_log" -> Icons.Default.BugReport
    "data_system_info", "data_about" -> Icons.Default.Info
    else -> when (category) {
        "controls" -> Icons.Default.Gamepad
        "emulation" -> Icons.Default.Memory
        "data" -> Icons.Default.Folder
        else -> Icons.Default.Tune
    }
}


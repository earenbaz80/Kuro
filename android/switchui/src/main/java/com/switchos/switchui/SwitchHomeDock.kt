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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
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

@Composable
internal fun DockButton(
    palette: SwitchPalette,
    item: DockItem,
    barStyle: String,
    focused: Boolean = false,
    onClick: () -> Unit
) {
    val feedback = LocalUiFeedback.current
    if (barStyle == "icons") {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .then(
                    if (focused) {
                        Modifier.border(3.dp, palette.selectionCyan, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable {
                    if (item.launch) feedback.launch() else feedback.click()
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = item.accent,
                modifier = Modifier.size(27.dp)
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(if (item.filled) item.accent else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = when {
                    focused -> palette.selectionCyan
                    item.filled -> item.accent
                    else -> palette.border
                },
                shape = CircleShape
            )
            .clickable {
                if (item.launch) feedback.launch() else feedback.click()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (item.filled) Color.White else item.accent,
            modifier = Modifier.size(27.dp)
        )
    }
}

/** Search, filter, order and folder picker for the Home screen. */
@Composable
internal fun OptionsPanel(
    palette: SwitchPalette,
    lang: SwitchLanguage,
    query: String,
    sort: SwitchSortOrder,
    filter: SwitchLibraryFilter = SwitchLibraryFilter.ALL,
    onQuery: (String) -> Unit,
    onSort: () -> Unit,
    onFilter: (SwitchLibraryFilter) -> Unit = {},
    onClear: (() -> Unit)? = null,
    onAddGames: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val feedback = LocalUiFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceAlt)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = SwitchIcons.Search,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = t(lang, "Buscar juegos", "Search games"),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQuery,
                        singleLine = true,
                        cursorBrush = SolidColor(palette.selectionCyan),
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 12.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable { feedback.click(); onQuery("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SwitchIcons.Close,
                            contentDescription = t(lang, "Limpiar búsqueda", "Clear search"),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            ActionChip(
                palette = palette,
                icon = SwitchIcons.Sort,
                label = sort.label(lang),
                accent = palette.selectionCyan,
                onClick = onSort
            )

            if (onAddGames != null) {
                ActionChip(
                    palette = palette,
                    icon = SwitchIcons.AddGames,
                    label = t(lang, "Carpeta", "Folder"),
                    accent = SwitchAccents.Amber,
                    onClick = onAddGames
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceAlt)
                    .clickable { feedback.click(); onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SwitchIcons.Close,
                    contentDescription = t(lang, "Cerrar", "Close"),
                    tint = palette.textSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SwitchLibraryFilter.values()) { entry ->
                LibraryFilterChip(
                    label = entry.label(lang),
                    selected = filter == entry,
                    palette = palette,
                    onClick = { feedback.click(); onFilter(entry) }
                )
            }
            if (onClear != null && (filter != SwitchLibraryFilter.ALL || query.isNotEmpty())) {
                item {
                    LibraryFilterChip(
                        label = t(lang, "Limpiar", "Clear"),
                        selected = false,
                        palette = palette,
                        onClick = { feedback.click(); onClear() }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryFilterChip(
    label: String,
    selected: Boolean,
    palette: SwitchPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) palette.selectionCyan else palette.surfaceAlt)
            .border(
                1.dp,
                if (selected) palette.selectionCyan else palette.border,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}


// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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

/** The row of covers. A tap selects the game and starts it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CartridgeRow(
    palette: SwitchPalette,
    lang: SwitchLanguage = SwitchLanguage.EN,
    games: List<SwitchGame>,
    selected: Int,
    coverMode: String,
    loadGameIcon: (suspend (SwitchGame) -> ImageBitmap?)?,
    onSelect: (Int) -> Unit,
    onLaunch: (SwitchGame) -> Unit,
    onOpenOptions: ((SwitchGame) -> Unit)? = null
) {
    val carousel = coverMode == "carousel"
    val feedback = LocalUiFeedback.current
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (carousel) Alignment.Center else Alignment.CenterStart
    ) {
        val baseTile: Dp = (minOf(maxHeight, maxWidth * 0.6f) * 0.84f).coerceAtMost(320.dp)
        val tile: Dp = when (coverMode) {
            "small" -> (baseTile * 0.62f).coerceAtLeast(120.dp)
            "carousel" -> (baseTile * 0.82f).coerceAtMost(270.dp)
            else -> baseTile
        }
        val state = rememberLazyListState()
        val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = state)

        val centeredIndex by remember(state, carousel, games.size, selected) {
            derivedStateOf {
                if (!carousel || games.isEmpty()) {
                    selected
                } else {
                    val layout = state.layoutInfo
                    val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                    layout.visibleItemsInfo.minByOrNull {
                        abs(it.offset + it.size / 2f - center)
                    }?.index ?: selected
                }
            }
        }

        LaunchedEffect(selected, coverMode) {
            state.animateScrollToItem(selected.coerceAtLeast(0))
        }

        if (carousel) {
            LaunchedEffect(state) {
                snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
                    if (!scrolling) {
                        val layout = state.layoutInfo
                        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
                        val centered = layout.visibleItemsInfo.minByOrNull {
                            abs(it.offset + it.size / 2 - center)
                        }?.index
                        if (centered != null) onSelect(centered)
                    }
                }
            }
        }

        LazyRow(
            state = state,
            flingBehavior = if (carousel) snapFlingBehavior else ScrollableDefaults.flingBehavior(),
            contentPadding = PaddingValues(
                horizontal = if (carousel) {
                    ((maxWidth - tile) / 2).coerceAtLeast(0.dp)
                } else {
                    32.dp
                }
            ),
            horizontalArrangement = Arrangement.spacedBy(if (carousel) 18.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(games) { idx, game ->
                val isSelected = if (carousel) idx == centeredIndex else idx == selected
                val fallbackOffset = (idx - selected).toFloat()
                GameTile(
                    palette = palette,
                    lang = lang,
                    game = game,
                    isSelected = isSelected,
                    size = tile,
                    loadGameIcon = loadGameIcon,
                    onClick = {
                        if (carousel && !isSelected) {
                            feedback.click()
                            onSelect(idx)
                        } else {
                            if (!carousel && idx != selected) onSelect(idx)
                            feedback.launch()
                            onLaunch(game)
                        }
                    },
                    onLongClick = onOpenOptions?.let { callback ->
                        {
                            onSelect(idx)
                            feedback.click()
                            callback(game)
                        }
                    },
                    modifier = Modifier.graphicsLayer {
                        if (!carousel) {
                            scaleX = 1f
                            scaleY = 1f
                            alpha = 1f
                            rotationY = 0f
                            translationY = 0f
                            return@graphicsLayer
                        }
                        val layout = state.layoutInfo
                        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                        val info = layout.visibleItemsInfo.firstOrNull { it.index == idx }
                        val tilePx = tile.toPx().coerceAtLeast(1f)
                        val offset = (if (info != null) {
                            (info.offset + info.size / 2f - center) / tilePx
                        } else {
                            fallbackOffset
                        }).coerceIn(-2.5f, 2.5f)
                        val distance = abs(offset)
                        val nearScale = 1f - 0.22f * distance.coerceAtMost(1f)
                        val scale = (nearScale -
                            0.18f * (distance - 1f).coerceAtLeast(0f))
                            .coerceIn(0.45f, 1f)
                        scaleX = scale
                        scaleY = scale
                        alpha = (1f -
                            0.45f * distance.coerceAtMost(1f) -
                            0.16f * (distance - 1f).coerceAtLeast(0f))
                            .coerceIn(0.15f, 1f)
                        rotationY = (offset * 26f).coerceIn(-42f, 42f)
                        translationY = distance.pow(1.5f).coerceAtMost(2.5f) * 18.dp.toPx()
                        cameraDistance = 10f * density
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GameTile(
    palette: SwitchPalette,
    lang: SwitchLanguage = SwitchLanguage.EN,
    game: SwitchGame,
    isSelected: Boolean,
    size: Dp,
    loadGameIcon: (suspend (SwitchGame) -> ImageBitmap?)?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var loadedIcon by remember(game.id, game.icon) { mutableStateOf(game.icon) }
    LaunchedEffect(game.id, game.icon, loadGameIcon) {
        if (loadedIcon == null) {
            loadedIcon = loadGameIcon?.invoke(game)
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isSelected) 24.dp else 12.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) palette.selectionCyan else palette.border,
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(onClick = { onClick() }, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        val art: ImageBitmap? = loadedIcon
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = SwitchIcons.GameCard,
                    contentDescription = null,
                    tint = palette.border,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = game.title,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (game.format.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = game.format,
                        color = palette.textSecondary.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                }
            }
        }
        // NX2 covers keep their icon, so show the format as a badge over the art.
        if (art != null && game.format == "NX2") {
            Text(
                text = game.format,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        // A game with its own settings shows a small badge over the cover.
        if (game.hasCustomSettings) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = SwitchIcons.Settings,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = t(lang, "Ajustes", "Custom"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
        }
    }
}


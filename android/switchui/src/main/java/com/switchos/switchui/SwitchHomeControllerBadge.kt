// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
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

/** Controller pill at the top of the home: glyph, type and battery. */
@Composable
internal fun ControllerBadge(
    palette: SwitchPalette,
    lang: SwitchLanguage,
    controller: SwitchController,
    barStyle: String
) {
    val battery = controller.batteryPercent
    val batteryColor = when {
        controller.charging -> Color(0xFF22C55E)
        battery < 0 -> palette.textSecondary
        battery <= 20 -> Color(0xFFEF4444)
        battery <= 50 -> Color(0xFFF59E0B)
        else -> palette.textSecondary
    }
    val badgeShape = RoundedCornerShape(50)
    val badgeModifier = when (barStyle) {
        "transparent" -> Modifier
            .clip(badgeShape)
            .border(1.dp, palette.border.copy(alpha = 0.65f), badgeShape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
        "icons" -> Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        else -> Modifier
            .shadow(2.dp, badgeShape)
            .clip(badgeShape)
            .background(palette.surface.copy(alpha = 0.60f))
            .border(1.dp, palette.border.copy(alpha = 0.65f), badgeShape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    }
    Row(
        modifier = badgeModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ControllerGlyph(
            kind = controller.kind,
            tint = when (controller.kind) {
                SwitchControllerKind.JOYCON_LEFT -> Color(0xFFFF8C1A)
                SwitchControllerKind.JOYCON_RIGHT -> Color(0xFF3B82F6)
                SwitchControllerKind.PRO -> Color(0xFFA78BFA)
                SwitchControllerKind.OTHER -> palette.textSecondary
            },
            cutout = palette.surface,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = when (controller.kind) {
                SwitchControllerKind.JOYCON_LEFT -> t(lang, "Joy-Con izq.", "Left Joy-Con")
                SwitchControllerKind.JOYCON_RIGHT -> t(lang, "Joy-Con der.", "Right Joy-Con")
                SwitchControllerKind.PRO -> "Pro Controller"
                SwitchControllerKind.OTHER -> controller.name.ifBlank {
                    t(lang, "Mando", "Controller")
                }
            },
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = if (controller.charging) {
                Icons.Default.BatteryChargingFull
            } else {
                Icons.Default.BatteryStd
            },
            contentDescription = null,
            tint = batteryColor,
            modifier = Modifier.size(15.dp)
        )
        val batteryText = if (battery >= 0) "$battery%" else ""
        if (controller.charging || battery >= 0) {
            Text(
                text = when {
                    controller.charging && battery >= 0 ->
                        batteryText + " · " + t(lang, "Cargando", "Charging")
                    controller.charging -> t(lang, "Cargando", "Charging")
                    else -> batteryText
                },
                color = batteryColor,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

/** Pair of Joy-Con, like the controller icon on the Switch Home Menu. */
@Composable
internal fun JoyConPairGlyph(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun dot(x: Float, y: Float, r: Float) = Offset(w * x, h * y) to w * r

        fun drawJoyCon(
            left: Float,
            right: Float,
            holes: List<Pair<Offset, Float>>,
            joystick: Offset,
            joystickRadius: Float
        ) {
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(
                    RoundRect(
                        rect = Rect(
                            left = w * left,
                            top = h * 0.05f,
                            right = w * right,
                            bottom = h * 0.95f
                        ),
                        cornerRadius = CornerRadius(w * 0.19f, w * 0.19f)
                    )
                )
                holes.forEach { (center, radius) ->
                    addOval(Rect(center = center, radius = radius))
                }
            }
            drawPath(path = path, color = tint)
            drawCircle(color = tint, radius = joystickRadius, center = joystick)
        }

        val leftStick = dot(0.235f, 0.30f, 0.065f)
        drawJoyCon(
            left = 0.03f,
            right = 0.465f,
            holes = listOf(
                leftStick,
                dot(0.19f, 0.66f, 0.028f),
                dot(0.28f, 0.66f, 0.028f),
                dot(0.235f, 0.575f, 0.028f),
                dot(0.235f, 0.745f, 0.028f)
            ),
            joystick = Offset(w * 0.235f, h * 0.30f),
            joystickRadius = w * 0.029f
        )

        val rightStick = dot(0.765f, 0.69f, 0.065f)
        drawJoyCon(
            left = 0.535f,
            right = 0.97f,
            holes = listOf(
                rightStick,
                dot(0.70f, 0.335f, 0.028f),
                dot(0.80f, 0.335f, 0.028f),
                dot(0.75f, 0.25f, 0.028f),
                dot(0.75f, 0.42f, 0.028f)
            ),
            joystick = Offset(w * 0.765f, h * 0.69f),
            joystickRadius = w * 0.029f
        )
    }
}

/** Simple drawn glyphs for each controller type. */
@Composable
internal fun ControllerGlyph(
    kind: SwitchControllerKind,
    tint: Color,
    cutout: Color,
    modifier: Modifier = Modifier
) {
    if (kind == SwitchControllerKind.OTHER) {
        Icon(
            imageVector = Icons.Default.Gamepad,
            contentDescription = null,
            tint = tint,
            modifier = modifier
        )
        return
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun dot(x: Float, y: Float, r: Float, color: Color) {
            drawCircle(color = color, radius = w * r, center = Offset(w * x, h * y))
        }
        when (kind) {
            SwitchControllerKind.JOYCON_LEFT -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.20f, h * 0.04f),
                    size = Size(w * 0.58f, h * 0.92f),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                dot(0.44f, 0.28f, 0.16f, cutout)
                dot(0.44f, 0.28f, 0.07f, tint)
                dot(0.42f, 0.66f, 0.06f, cutout)
                dot(0.55f, 0.66f, 0.06f, cutout)
                dot(0.48f, 0.59f, 0.06f, cutout)
                dot(0.48f, 0.73f, 0.06f, cutout)
            }
            SwitchControllerKind.JOYCON_RIGHT -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.22f, h * 0.04f),
                    size = Size(w * 0.58f, h * 0.92f),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                dot(0.45f, 0.34f, 0.06f, cutout)
                dot(0.58f, 0.34f, 0.06f, cutout)
                dot(0.51f, 0.27f, 0.06f, cutout)
                dot(0.51f, 0.41f, 0.06f, cutout)
                dot(0.56f, 0.72f, 0.16f, cutout)
                dot(0.56f, 0.72f, 0.07f, tint)
            }
            SwitchControllerKind.PRO -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.05f, h * 0.17f),
                    size = Size(w * 0.90f, h * 0.54f),
                    cornerRadius = CornerRadius(w * 0.22f, w * 0.22f)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.09f, h * 0.40f),
                    size = Size(w * 0.26f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.13f, w * 0.13f)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.65f, h * 0.40f),
                    size = Size(w * 0.26f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.13f, w * 0.13f)
                )
                dot(0.31f, 0.34f, 0.10f, cutout)
                dot(0.31f, 0.34f, 0.045f, tint)
                dot(0.69f, 0.58f, 0.10f, cutout)
                dot(0.69f, 0.58f, 0.045f, tint)
                dot(0.25f, 0.63f, 0.04f, cutout)
                dot(0.34f, 0.63f, 0.04f, cutout)
                dot(0.24f, 0.55f, 0.04f, cutout)
                dot(0.24f, 0.71f, 0.04f, cutout)
                dot(0.70f, 0.30f, 0.04f, cutout)
                dot(0.79f, 0.30f, 0.04f, cutout)
                dot(0.69f, 0.22f, 0.04f, cutout)
                dot(0.69f, 0.38f, 0.04f, cutout)
            }
            else -> {}
        }
    }
}


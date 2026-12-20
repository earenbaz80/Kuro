// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Coarse battery level reported for a controller. */
internal enum class SwitchBatteryLevel { UNKNOWN, CRITICAL, LOW, MEDIUM, HIGH, FULL }

/**
 * Android reports Joy-Con charge only in coarse steps (Full, High, Normal, Low, Critical),
 * which reach the app as 100, 70, 55, 10 and 5 %. Map any percentage to that level instead
 * of showing a fake exact number.
 */
internal fun controllerBatteryLevel(percent: Int): SwitchBatteryLevel = when {
    percent < 0 -> SwitchBatteryLevel.UNKNOWN
    percent >= 90 -> SwitchBatteryLevel.FULL
    percent >= 60 -> SwitchBatteryLevel.HIGH
    percent >= 35 -> SwitchBatteryLevel.MEDIUM
    percent >= 15 -> SwitchBatteryLevel.LOW
    else -> SwitchBatteryLevel.CRITICAL
}

/** Controller pill at the top of the home: glyph, type and battery. */
@Composable
internal fun ControllerBadge(
    palette: SwitchPalette,
    lang: SwitchLanguage,
    controller: SwitchController,
    barStyle: String
) {
    val level = controllerBatteryLevel(controller.batteryPercent)
    val batteryColor = when {
        controller.charging -> Color(0xFF22C55E)
        level == SwitchBatteryLevel.UNKNOWN -> palette.textSecondary
        level == SwitchBatteryLevel.LOW || level == SwitchBatteryLevel.CRITICAL -> Color(0xFFEF4444)
        level == SwitchBatteryLevel.MEDIUM -> Color(0xFFF59E0B)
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
                SwitchControllerKind.JOYCON_LEFT -> SwitchAccents.JoyConLeft
                SwitchControllerKind.JOYCON_RIGHT -> SwitchAccents.JoyConRight
                SwitchControllerKind.PRO -> SwitchAccents.Pro
                SwitchControllerKind.OTHER -> palette.textSecondary
            },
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
                SwitchIcons.BatteryCharging
            } else {
                SwitchIcons.Battery
            },
            contentDescription = null,
            tint = batteryColor,
            modifier = Modifier.size(16.dp)
        )
        val batteryText = when (level) {
            SwitchBatteryLevel.FULL -> t(lang, "Llena", "Full")
            SwitchBatteryLevel.HIGH -> t(lang, "Alta", "High")
            SwitchBatteryLevel.MEDIUM -> t(lang, "Media", "Medium")
            SwitchBatteryLevel.LOW -> t(lang, "Baja", "Low")
            SwitchBatteryLevel.CRITICAL -> t(lang, "Crítica", "Critical")
            SwitchBatteryLevel.UNKNOWN -> ""
        }
        if (controller.charging || level != SwitchBatteryLevel.UNKNOWN) {
            Text(
                text = when {
                    controller.charging && level != SwitchBatteryLevel.UNKNOWN ->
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

/** Original Joy-Con pair used beside the controller count. */
@Composable
internal fun JoyConPairGlyph(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = SwitchIcons.JoyConPair,
        contentDescription = null,
        tint = tint,
        modifier = modifier
    )
}

/** Original glyph for each controller type, from [SwitchIcons]. */
@Composable
internal fun ControllerGlyph(
    kind: SwitchControllerKind,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val icon = when (kind) {
        SwitchControllerKind.JOYCON_LEFT -> SwitchIcons.JoyConLeft
        SwitchControllerKind.JOYCON_RIGHT -> SwitchIcons.JoyConRight
        SwitchControllerKind.PRO -> SwitchIcons.ProController
        SwitchControllerKind.OTHER -> SwitchIcons.ProController
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = modifier
    )
}

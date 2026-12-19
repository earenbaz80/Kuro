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

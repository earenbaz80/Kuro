// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Original accents of the Kuro UI.
 *
 * The coral and azure pair evokes a split controller without using Nintendo artwork.
 * The remaining accents are shared by the dock and the Settings cards so each area
 * keeps one consistent, small set of colours.
 */
object SwitchAccents {
    val JoyConLeft = Color(0xFFFF5A5F)
    val JoyConRight = Color(0xFF2F8CFF)
    val Pro = Color(0xFF9B7BFF)
    val ControllerOther = Color(0xFF9AA4B2)

    val Red = Color(0xFFFF4655)
    val Amber = Color(0xFFFFB020)
    val Mint = Color(0xFF2ED3A5)
    val Teal = Color(0xFF20C7D9)
    val Azure = Color(0xFF2F8CFF)
    val Violet = Color(0xFF9B7BFF)
    val Pink = Color(0xFFFF6FAE)
}

/** Shared proportions of the Switch-style components. */
object SwitchVisuals {
    val IconTileCorner = 11.dp
    val IconTileAlpha = 0.15f
    val ActionIconTileSize = 36.dp
    val ActionIconSize = 21.dp
    val SectionIconTileSize = 40.dp
    val SectionIconSize = 23.dp
}

/** Rounded icon tile used by Settings rows and section headers. */
@Composable
internal fun SwitchIconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    tileSize: Dp = SwitchVisuals.ActionIconTileSize,
    iconSize: Dp = SwitchVisuals.ActionIconSize,
    alpha: Float = 1f
) {
    Box(
        modifier = modifier
            .size(tileSize)
            .clip(RoundedCornerShape(SwitchVisuals.IconTileCorner))
            .background(tint.copy(alpha = SwitchVisuals.IconTileAlpha * alpha)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = alpha),
            modifier = Modifier.size(iconSize)
        )
    }
}

// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ActionChip(
    palette: SwitchPalette,
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    val feedback = LocalUiFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceAlt)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable { feedback.click(); onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        Text(label, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}

/** Bottom hint: a button glyph and what that button does. */
@Composable
internal fun HintButton(
    palette: SwitchPalette,
    glyph: String,
    label: String,
    launch: Boolean = false,
    onClick: () -> Unit
) {
    val feedback = LocalUiFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable {
                if (launch) feedback.launch() else feedback.click()
                onClick()
            }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        val wideGlyph = glyph.length > 1
        Box(
            modifier = Modifier
                .height(26.dp)
                .then(
                    if (wideGlyph) {
                        Modifier.widthIn(min = 40.dp)
                    } else {
                        Modifier.width(26.dp)
                    }
                )
                .clip(RoundedCornerShape(13.dp))
                .background(palette.textPrimary)
                .padding(horizontal = if (wideGlyph) 8.dp else 0.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = glyph,
                color = palette.surface,
                fontWeight = FontWeight.Black,
                fontSize = if (wideGlyph) 11.sp else 14.sp
            )
        }
        Text(
            text = label,
            color = palette.textSecondary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp
        )
    }
}

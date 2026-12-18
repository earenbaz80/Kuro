// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingActionRow(
    palette: SwitchPalette,
    action: SwitchSettingsAction,
    category: String = "",
    onClick: () -> Unit
) {
    val feedback = LocalUiFeedback.current
    val alpha = if (action.enabled) 1f else 0.45f
    val iconTint = palette.selectionCyan.copy(alpha = alpha)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceAlt)
            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
            .controllerFocusBorder(palette, RoundedCornerShape(12.dp))
            .clickable(enabled = action.enabled) {
                feedback.click()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f * alpha)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                actionIcon(action.id, category),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = action.title,
                color = palette.textPrimary.copy(alpha = alpha),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            if (action.description.isNotBlank()) {
                Text(
                    text = action.description,
                    color = palette.textSecondary.copy(alpha = alpha),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (!action.detail.isNullOrBlank()) {
                Text(
                    text = action.detail,
                    color = palette.selectionCyan.copy(alpha = alpha),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = palette.textSecondary.copy(alpha = alpha),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
internal fun ChoiceButton(
    palette: SwitchPalette,
    label: String,
    selected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val feedback = LocalUiFeedback.current
    Button(
        onClick = { feedback.click(); onClick() },
        modifier = Modifier.controllerFocusBorder(palette, RoundedCornerShape(12.dp)),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) palette.selectionCyan else palette.surfaceAlt
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = if (compact) {
            PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        } else {
            PaddingValues(horizontal = 18.dp, vertical = 10.dp)
        }
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else palette.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 14.sp else 15.sp
        )
    }
}

@Composable
internal fun Modifier.controllerFocusBorder(palette: SwitchPalette, shape: Shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(2.dp, palette.selectionCyan, shape) else Modifier)
}

@Composable
internal fun SettingLabel(palette: SwitchPalette, text: String) {
    Text(
        text = text,
        color = palette.textSecondary,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
internal fun InfoRow(palette: SwitchPalette, label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceAlt)
            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        Text(
            label,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(
            value,
            color = palette.textSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.End,
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f)
        )
    }
}

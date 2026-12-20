// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchos.switchui.SwitchLanguage
import com.switchos.switchui.SwitchThemeMode
import com.switchos.switchui.paletteFor
import org.yuzu.yuzu_emu.R

/**
 * First-run language step shown over the white splash. The language detected
 * from the device starts selected; the user can confirm it or pick another one
 * from the collapsible language menu.
 */
@Composable
fun SplashLanguagePicker(
    initialCode: String,
    detectedName: String,
    onConfirm: (String) -> Unit
) {
    val palette = paletteFor(SwitchThemeMode.LIGHT)
    var selected by rememberSaveable { mutableStateOf(initialCode) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedLanguage = SwitchLanguage.entries.firstOrNull { it.code == selected }
        ?: SwitchLanguage.entries.first()
    val languageListScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val logoSize = minOf(maxWidth * 0.82f, 300.dp)
            Image(
                painter = painterResource(R.drawable.ic_yuzu_splash),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(logoSize)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.language_picker_title),
            color = palette.textPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.language_picker_detected, detectedName),
            color = palette.textSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.height(20.dp))

        Button(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.surfaceAlt,
                contentColor = palette.textPrimary
            )
        ) {
            Text(
                text = selectedLanguage.nativeName,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (expanded) "▴" else "▾",
                color = palette.textSecondary,
                fontSize = 16.sp
            )
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceAlt)
                    .verticalScroll(languageListScroll)
            ) {
                SwitchLanguage.entries.forEach { language ->
                    val isSelected = selected == language.code
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = language.code
                                expanded = false
                            }
                            .background(if (isSelected) palette.selectionCyan else Color.Transparent)
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = language.nativeName,
                            color = if (isSelected) Color.Black else palette.textPrimary,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onConfirm(selected) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.selectionCyan)
        ) {
            Text(
                text = stringResource(R.string.language_picker_continue),
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

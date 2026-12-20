// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchos.switchui.rememberSwitchUiFeedback
import kotlinx.coroutines.delay
import org.yuzu.yuzu_emu.R

internal enum class FirstRunStep { KEYS, FIRMWARE, ROMS }

@Composable
internal fun FirstRunOnboarding(
    step: FirstRunStep,
    onAddKeys: () -> Unit,
    onAddFirmware: () -> Unit,
    onChooseRoms: () -> Unit,
    onOpenDownloadLink: () -> Unit,
    onSkip: () -> Unit,
    autoScanning: Boolean = false,
    autoScanProgress: String? = null,
    autoScanMessage: String? = null,
    showAutoPermission: Boolean = false,
    onAutoScan: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = rememberSwitchPalette(context)
    val feedback = rememberSwitchUiFeedback()
    val stepNumber = step.ordinal + 1
    val textRes = when (step) {
        FirstRunStep.KEYS -> R.string.kuro_setup_keys_text
        FirstRunStep.FIRMWARE -> R.string.kuro_setup_firmware_text
        FirstRunStep.ROMS -> R.string.kuro_setup_roms_text
    }
    val downloadRes = when (step) {
        FirstRunStep.KEYS -> R.string.kuro_setup_keys_download
        FirstRunStep.FIRMWARE -> R.string.kuro_setup_firmware_download
        FirstRunStep.ROMS -> null
    }
    val buttonRes = if (step == FirstRunStep.ROMS) {
        R.string.kuro_setup_choose_folder
    } else {
        R.string.kuro_setup_add
    }
    val onAction = when (step) {
        FirstRunStep.KEYS -> onAddKeys
        FirstRunStep.FIRMWARE -> onAddFirmware
        FirstRunStep.ROMS -> onChooseRoms
    }
    val fullText = stringResource(textRes)

    var visibleChars by remember(step) { mutableIntStateOf(0) }
    LaunchedEffect(step, fullText) {
        visibleChars = 0
        while (visibleChars < fullText.length) {
            delay(24L)
            visibleChars += 1
        }
    }
    val cursorTransition = rememberInfiniteTransition(label = "typewriter cursor")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "typewriter cursor alpha"
    )
    val shownText = fullText.take(visibleChars)
    val cursor = if (visibleChars >= fullText.length && cursorAlpha < 0.5f) "" else "▌"
    val scrimInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.kuro_setup_title),
                        color = palette.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.kuro_setup_step, stepNumber),
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(
                    onClick = { feedback.click(); onSkip() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.kuro_setup_skip),
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = shownText + cursor,
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                LedActionButton(
                    label = stringResource(buttonRes),
                    onClick = { feedback.click(); onAction() }
                )
            }

            Spacer(Modifier.height(12.dp))
            if (autoScanning) {
                Text(
                    text = autoScanProgress ?: stringResource(R.string.kuro_setup_auto_scanning),
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (autoScanMessage != null) {
                Text(
                    text = autoScanMessage,
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (showAutoPermission && onAutoScan != null) {
                Text(
                    text = stringResource(R.string.kuro_setup_auto_permission),
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.kuro_setup_auto_grant),
                    color = palette.selectionCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { feedback.click(); onAutoScan() }
                )
            }

            if (downloadRes != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(downloadRes),
                    color = palette.selectionCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { feedback.click(); onOpenDownloadLink() }
                )
            }
        }
    }
}

@Composable
private fun LedActionButton(
    label: String,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = rememberSwitchPalette(context)
    val transition = rememberInfiniteTransition(label = "setup led")
    val ledAlpha by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "setup led alpha"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "setup led glow"
    )
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.selectionCyan
        ),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xFF07182B))
                .border(1.dp, Color(0xFFFFD23F).copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFD23F).copy(alpha = glowAlpha * 0.35f))
            )
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFF3B0).copy(alpha = ledAlpha))
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
    }
}

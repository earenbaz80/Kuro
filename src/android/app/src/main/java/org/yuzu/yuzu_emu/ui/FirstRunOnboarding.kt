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
import com.switchos.switchui.SwitchPalette
import com.switchos.switchui.rememberSwitchUiFeedback
import kotlinx.coroutines.delay
import org.yuzu.yuzu_emu.R

internal enum class FirstRunStep { CHECK, KEYS, FIRMWARE, ROMS }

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
    checkFileAccess: Boolean = true,
    checkDataFolderOk: Boolean = true,
    checkDataFolderPath: String = "",
    checkGameFolderCount: Int = 0,
    onGrantPermission: () -> Unit = {},
    onContinue: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = rememberSwitchPalette(context)
    val feedback = rememberSwitchUiFeedback()
    val stepNumber = when (step) {
        FirstRunStep.CHECK -> 0
        FirstRunStep.KEYS -> 1
        FirstRunStep.FIRMWARE -> 2
        FirstRunStep.ROMS -> 3
    }
    val textRes = when (step) {
        FirstRunStep.CHECK -> R.string.kuro_setup_check_text
        FirstRunStep.KEYS -> R.string.kuro_setup_keys_text
        FirstRunStep.FIRMWARE -> R.string.kuro_setup_firmware_text
        FirstRunStep.ROMS -> R.string.kuro_setup_roms_text_where
    }
    val downloadRes = when (step) {
        FirstRunStep.KEYS -> R.string.kuro_setup_keys_download
        FirstRunStep.FIRMWARE -> R.string.kuro_setup_firmware_download
        FirstRunStep.CHECK, FirstRunStep.ROMS -> null
    }
    val buttonRes = if (step == FirstRunStep.ROMS) {
        R.string.kuro_setup_choose_folder
    } else {
        R.string.kuro_setup_add
    }
    val onAction: () -> Unit = when (step) {
        FirstRunStep.CHECK -> onContinue
        FirstRunStep.KEYS -> onAddKeys
        FirstRunStep.FIRMWARE -> onAddFirmware
        FirstRunStep.ROMS -> onChooseRoms
    }
    val fullText = stringResource(textRes)
    val subtitle = if (step == FirstRunStep.CHECK) {
        stringResource(R.string.kuro_setup_check_step)
    } else {
        stringResource(R.string.kuro_setup_step, stepNumber)
    }

    var visibleChars by remember(step) { mutableIntStateOf(0) }
    LaunchedEffect(step, fullText) {
        if (step == FirstRunStep.CHECK) {
            visibleChars = fullText.length
            return@LaunchedEffect
        }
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
    val shownText = if (step == FirstRunStep.CHECK) fullText else fullText.take(visibleChars)
    val cursor = if (step == FirstRunStep.CHECK ||
        (visibleChars >= fullText.length && cursorAlpha < 0.5f)
    ) "" else "▌"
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
                        text = subtitle,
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

            if (step == FirstRunStep.CHECK) {
                Text(
                    text = shownText,
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                SetupCheckRow(
                    palette = palette,
                    label = stringResource(R.string.kuro_setup_check_access),
                    detail = if (checkFileAccess) {
                        stringResource(R.string.kuro_setup_check_access_ok)
                    } else {
                        stringResource(R.string.kuro_setup_check_access_missing)
                    },
                    ok = checkFileAccess,
                    actionLabel = if (checkFileAccess) null else {
                        stringResource(R.string.kuro_setup_check_grant)
                    },
                    onAction = onGrantPermission
                )
                Spacer(Modifier.height(10.dp))
                SetupCheckRow(
                    palette = palette,
                    label = stringResource(R.string.kuro_setup_check_data),
                    detail = if (checkDataFolderOk) {
                        checkDataFolderPath.ifEmpty {
                            stringResource(R.string.kuro_setup_check_data_ok)
                        }
                    } else {
                        stringResource(R.string.kuro_setup_check_data_failed)
                    },
                    ok = checkDataFolderOk
                )
                Spacer(Modifier.height(10.dp))
                SetupCheckRow(
                    palette = palette,
                    label = stringResource(R.string.kuro_setup_check_games),
                    detail = if (checkGameFolderCount > 0) {
                        stringResource(R.string.kuro_setup_check_games_ok, checkGameFolderCount)
                    } else {
                        stringResource(R.string.kuro_setup_check_games_missing)
                    },
                    ok = checkGameFolderCount > 0,
                    actionLabel = stringResource(R.string.kuro_setup_check_choose_games),
                    onAction = onChooseRoms
                )
                Spacer(Modifier.height(16.dp))
                LedActionButton(
                    label = stringResource(R.string.kuro_setup_continue),
                    onClick = { feedback.click(); onContinue() },
                    modifier = Modifier.align(Alignment.End)
                )
            } else {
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
            } else if (showAutoPermission && onAutoScan != null && step != FirstRunStep.CHECK) {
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
private fun SetupCheckRow(
    palette: SwitchPalette,
    label: String,
    detail: String,
    ok: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val feedback = rememberSwitchUiFeedback()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (ok) Color(0xFF22C55E) else Color(0xFFFFB020))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                color = if (ok) palette.textSecondary else Color(0xFFFFB020),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = { feedback.click(); onAction() },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = palette.selectionCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline
                )
            }
        }
    }
}

@Composable
private fun LedActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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
        modifier = modifier,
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

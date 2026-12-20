// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.switchos.switchui.SwitchPalette
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.utils.DeviceProfile
import org.yuzu.yuzu_emu.utils.DeviceProfileManager
import org.yuzu.yuzu_emu.utils.DeviceProfileMode
import org.yuzu.yuzu_emu.utils.MemoryUtil
import org.yuzu.yuzu_emu.utils.ThemeHelper

class DeviceProfileActivity : AppCompatActivity() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(YuzuApplication.applyLanguage(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setTheme(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val content = ComposeView(this).apply {
            setContent {
                DeviceProfileScreen(onBack = { finish() })
            }
        }
        setContentView(content)
    }
}

@Composable
private fun DeviceProfileScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = rememberSwitchPalette(context)
    val autoProfile = remember { DeviceProfileManager.detectProfile() }
    var mode by remember { mutableStateOf(DeviceProfileManager.currentMode(context)) }
    var appliedProfile by remember {
        mutableStateOf(mode?.let { it.toProfile() ?: autoProfile })
    }
    val ram = remember { MemoryUtil.getDeviceRAM() }
    val soc = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL.isNotBlank()) {
            Build.SOC_MODEL
        } else {
            Build.HARDWARE
        }
    }
    val model = remember { "${Build.MANUFACTURER} ${Build.MODEL}".trim() }
    val autoLabel = deviceProfileLabel(autoProfile)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onBack,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "← " + stringResource(R.string.device_profile_back),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.device_profile),
                        color = palette.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.device_profile_description),
                        color = palette.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.device_profile_device_info),
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.device_profile_model, model),
                    color = palette.textPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = stringResource(R.string.device_profile_soc, soc),
                    color = palette.textPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = stringResource(R.string.device_profile_ram, ram),
                    color = palette.textPrimary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.device_profile_recommended, autoLabel),
                    color = palette.selectionCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = stringResource(R.string.device_profile_detected),
                    color = palette.textSecondary,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(14.dp))

            val options = listOf(
                DeviceProfileMode.AUTO to R.string.device_profile_mode_auto_description,
                DeviceProfileMode.PERFORMANCE to R.string.device_profile_mode_performance_description,
                DeviceProfileMode.BALANCED to R.string.device_profile_mode_balanced_description,
                DeviceProfileMode.QUALITY to R.string.device_profile_mode_quality_description
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { (option, descriptionRes) ->
                    ProfileOptionCard(
                        palette = palette,
                        title = stringResource(deviceProfileModeTitle(option)),
                        description = stringResource(descriptionRes),
                        selected = mode == option,
                        onClick = {
                            val applied = DeviceProfileManager.selectMode(context, option)
                            mode = option
                            appliedProfile = applied
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val currentProfile = appliedProfile
            Text(
                text = if (currentProfile != null) {
                    stringResource(
                        R.string.device_profile_applied,
                        deviceProfileLabel(currentProfile)
                    )
                } else {
                    stringResource(R.string.device_profile_keep_current)
                },
                color = if (currentProfile != null) palette.selectionCyan else palette.textSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.device_profile_note),
                color = palette.textSecondary,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

private fun deviceProfileModeTitle(mode: DeviceProfileMode): Int = when (mode) {
    DeviceProfileMode.AUTO -> R.string.device_profile_mode_auto
    DeviceProfileMode.PERFORMANCE -> R.string.device_profile_mode_performance
    DeviceProfileMode.BALANCED -> R.string.device_profile_mode_balanced
    DeviceProfileMode.QUALITY -> R.string.device_profile_mode_quality
}

@Composable
private fun deviceProfileLabel(profile: DeviceProfile): String = stringResource(
    when (profile) {
        DeviceProfile.PERFORMANCE -> R.string.device_profile_mode_performance
        DeviceProfile.BALANCED -> R.string.device_profile_mode_balanced
        DeviceProfile.QUALITY -> R.string.device_profile_mode_quality
    }
)

@Composable
private fun ProfileOptionCard(
    palette: SwitchPalette,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.selectionCyan.copy(alpha = 0.14f) else palette.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.selectionCyan else palette.border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = description,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (selected) {
                Text(
                    text = "✓",
                    color = palette.selectionCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp
                )
            }
        }
    }
}

// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchos.switchui.SwitchPalette
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.features.input.YuzuVibrator

private val SuccessGreen = Color(0xFF22C55E)

@Composable
internal fun ControllerTestScreen(
    active: Boolean,
    bluetoothPermissionGranted: Boolean,
    onRequestBluetoothPermission: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = rememberSwitchPalette(context)
    val inputManager = remember(context) {
        context.getSystemService(Context.INPUT_SERVICE) as InputManager
    }
    val controllers = rememberControllers(inputManager)
    var selectedId by rememberSaveable { mutableIntStateOf(-1) }
    val selected = controllers.firstOrNull { it.id == selectedId } ?: controllers.firstOrNull()

    LaunchedEffect(controllers.map { it.id }, bluetoothPermissionGranted) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !bluetoothPermissionGranted &&
            controllers.any { YuzuVibrator.isJoyCon(it) }
        ) {
            onRequestBluetoothPermission()
        }
    }

    LaunchedEffect(controllers.map { it.id }) {
        if (controllers.none { it.id == selectedId }) {
            selectedId = controllers.firstOrNull()?.id ?: -1
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val wide = maxWidth >= 700.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 14.dp)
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
                        text = "← " + stringResource(R.string.controller_test_back),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.controller_test),
                        color = palette.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.controller_test_description),
                        color = palette.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            if (controllers.isEmpty()) {
                EmptyControllersCard(palette)
            } else {
                ControllerSelector(
                    controllers = controllers,
                    selectedId = selected?.id ?: -1,
                    palette = palette,
                    onSelect = { selectedId = it }
                )
                Spacer(Modifier.height(14.dp))
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GyroCard(
                            device = selected,
                            palette = palette,
                            active = active,
                            modifier = Modifier.weight(1.15f)
                        )
                        VibrationCard(
                            device = selected,
                            bluetoothPermissionGranted = bluetoothPermissionGranted,
                            palette = palette,
                            modifier = Modifier.weight(0.85f)
                        )
                    }
                } else {
                    GyroCard(
                        device = selected,
                        palette = palette,
                        active = active,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    VibrationCard(
                        device = selected,
                        bluetoothPermissionGranted = bluetoothPermissionGranted,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            CompatibilityCard(palette)
        }
    }
}

@Composable
private fun ControllerSelector(
    controllers: List<InputDevice>,
    selectedId: Int,
    palette: SwitchPalette,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        controllers.forEach { device ->
            val selected = device.id == selectedId
            val shape = RoundedCornerShape(12.dp)
            val background = if (selected) {
                palette.selectionCyan.copy(alpha = 0.16f)
            } else {
                palette.surface
            }
            Column(
                modifier = Modifier
                    .clip(shape)
                    .background(background)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) palette.selectionCyan else palette.border,
                        shape = shape
                    )
                    .selectable(
                        selected = selected,
                        role = Role.Tab
                    ) { onSelect(device.id) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = device.name.orEmpty().ifBlank {
                        stringResource(R.string.controller_test_unknown_controller)
                    },
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "VID %04X · PID %04X",
                        device.vendorId,
                        device.productId
                    ),
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun EmptyControllersCard(palette: SwitchPalette) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(22.dp)
    ) {
        Text(
            text = stringResource(R.string.controller_test_no_controllers),
            color = palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.controller_test_no_controllers_description),
            color = palette.textSecondary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun GyroCard(
    device: InputDevice?,
    palette: SwitchPalette,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val gyro = rememberGyroState(device, active)

    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(18.dp)
    ) {
        Text(
            text = stringResource(R.string.controller_test_gyro),
            color = palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(
                text = stringResource(R.string.controller_test_gyro_requires_android12),
                color = palette.accentRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            GyroStatusLine(status = gyro.status, palette = palette)
        }
        if (gyro.hasGyro) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GyroPad(
                    palette = palette,
                    x = gyro.x,
                    y = gyro.y,
                    active = gyro.status == GyroStatus.ACTIVE,
                    description = stringResource(R.string.controller_test_gyro_pad)
                )
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    AxisBar(
                        label = stringResource(R.string.controller_test_gyro_x),
                        value = gyro.x,
                        palette = palette
                    )
                    AxisBar(
                        label = stringResource(R.string.controller_test_gyro_y),
                        value = gyro.y,
                        palette = palette
                    )
                    AxisBar(
                        label = stringResource(R.string.controller_test_gyro_z),
                        value = gyro.z,
                        palette = palette
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.controller_test_gyro_hint),
                color = palette.textSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    when {
                        gyro.manualCalibrating -> R.string.controller_test_gyro_recalibrating
                        gyro.calibrated -> R.string.controller_test_gyro_calibrated
                        else -> R.string.controller_test_gyro_calibrating
                    }
                ),
                color = if (gyro.calibrated && !gyro.manualCalibrating) {
                    SuccessGreen
                } else {
                    palette.labelBlue
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = gyro.recalibrate,
                enabled = gyro.status == GyroStatus.ACTIVE && !gyro.manualCalibrating,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.surfaceAlt,
                    contentColor = palette.textPrimary,
                    disabledContainerColor = palette.surfaceAlt,
                    disabledContentColor = palette.textSecondary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(
                        if (gyro.manualCalibrating) {
                            R.string.controller_test_gyro_recalibrating_button
                        } else {
                            R.string.gyro_recalibrate
                        }
                    ),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun GyroStatusLine(status: GyroStatus, palette: SwitchPalette) {
    val textRes = when (status) {
        GyroStatus.MISSING -> R.string.controller_test_gyro_missing
        GyroStatus.WAITING -> R.string.controller_test_gyro_waiting
        GyroStatus.NO_DATA -> R.string.controller_test_gyro_no_data
        GyroStatus.STOPPED -> R.string.controller_test_gyro_stopped
        GyroStatus.ACTIVE -> R.string.controller_test_gyro_active
    }
    val color = when (status) {
        GyroStatus.ACTIVE -> SuccessGreen
        GyroStatus.WAITING -> palette.labelBlue
        GyroStatus.MISSING, GyroStatus.NO_DATA, GyroStatus.STOPPED -> palette.accentRed
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = stringResource(textRes),
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GyroPad(
    palette: SwitchPalette,
    x: Float,
    y: Float,
    active: Boolean,
    description: String
) {
    val dotColor = if (active) palette.selectionCyan else palette.textSecondary
    Canvas(
        modifier = Modifier
            .size(138.dp)
            .semantics { contentDescription = description }
    ) {
        val radius = size.minDimension / 2f
        val centerPoint = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = palette.surfaceAlt, radius = radius, center = centerPoint)
        drawCircle(
            color = palette.border,
            radius = radius,
            center = centerPoint,
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawLine(
            color = palette.border,
            start = Offset(centerPoint.x - radius, centerPoint.y),
            end = Offset(centerPoint.x + radius, centerPoint.y),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = palette.border,
            start = Offset(centerPoint.x, centerPoint.y - radius),
            end = Offset(centerPoint.x, centerPoint.y + radius),
            strokeWidth = 1.dp.toPx()
        )
        drawCircle(
            color = palette.border.copy(alpha = 0.6f),
            radius = radius * 0.5f,
            center = centerPoint,
            style = Stroke(width = 1.dp.toPx())
        )
        val nx = (x / GYRO_SCALE).coerceIn(-1f, 1f)
        val ny = (y / GYRO_SCALE).coerceIn(-1f, 1f)
        val dot = Offset(
            centerPoint.x + nx * radius * 0.78f,
            centerPoint.y + ny * radius * 0.78f
        )
        drawCircle(
            color = dotColor.copy(alpha = 0.22f),
            radius = 15.dp.toPx(),
            center = dot
        )
        drawCircle(color = dotColor, radius = 7.dp.toPx(), center = dot)
    }
}

@Composable
private fun AxisBar(
    label: String,
    value: Float,
    palette: SwitchPalette
) {
    val fraction = (value / GYRO_SCALE).coerceIn(-1f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(46.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(16.dp)
        ) {
            val corner = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = palette.surfaceAlt,
                size = size,
                cornerRadius = corner
            )
            val mid = size.width / 2f
            drawLine(
                color = palette.border,
                start = Offset(mid, 0f),
                end = Offset(mid, size.height),
                strokeWidth = 1.dp.toPx()
            )
            if (abs(fraction) > 0.005f) {
                val half = size.width / 2f
                val barWidth = abs(fraction) * half
                val left = if (fraction >= 0f) mid else mid - barWidth
                val inset = 2.dp.toPx()
                drawRoundRect(
                    color = palette.selectionCyan,
                    topLeft = Offset(left, inset),
                    size = Size(barWidth, size.height - inset * 2f),
                    cornerRadius = CornerRadius(
                        (size.height - inset * 2f) / 2f,
                        (size.height - inset * 2f) / 2f
                    )
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = String.format(Locale.US, "%+.2f rad/s", value),
            color = palette.textPrimary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
    }
}

@Composable
private fun VibrationCard(
    device: InputDevice?,
    bluetoothPermissionGranted: Boolean,
    palette: SwitchPalette,
    modifier: Modifier = Modifier
) {
    val vibrators = rememberVibratorState(device, bluetoothPermissionGranted)
    val controllerSupports = vibrators.controllerSupports
    val phoneSupports = vibrators.phoneSupports
    val scope = rememberCoroutineScope()
    var pulsing by remember { mutableStateOf<String?>(null) }

    fun startPulse(key: String, vibrator: YuzuVibrator) {
        if (pulsing != null) {
            return
        }
        pulsing = key
        scope.launch {
            try {
                vibratePulse(vibrator)
            } finally {
                pulsing = null
            }
        }
    }

    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(18.dp)
    ) {
        Text(
            text = stringResource(R.string.controller_test_vibrator),
            color = palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        val joyConNeedsSupport = device != null &&
            YuzuVibrator.isJoyCon(device) && !controllerSupports
        val statusTextRes = when {
            controllerSupports -> R.string.controller_test_vibration_available
            joyConNeedsSupport -> R.string.controller_test_joycon_vibration_requires
            else -> R.string.controller_test_vibration_unavailable
        }
        val statusColor = when {
            controllerSupports -> SuccessGreen
            joyConNeedsSupport -> palette.accentRed
            else -> palette.textSecondary
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(statusTextRes),
            color = statusColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { vibrators.controller?.let { startPulse("controller", it) } },
            enabled = controllerSupports && pulsing == null,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accentRed,
                contentColor = Color.White,
                disabledContainerColor = palette.surfaceAlt,
                disabledContentColor = palette.textSecondary
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(
                    if (pulsing == "controller") {
                        R.string.controller_test_vibrating
                    } else {
                        R.string.controller_test_vibrate
                    }
                ),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        if (controllerSupports) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.controller_test_vibration_hint),
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
        if (phoneSupports) {
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { vibrators.phone?.let { startPulse("phone", it) } },
                enabled = pulsing == null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.surfaceAlt,
                    contentColor = palette.textPrimary,
                    disabledContainerColor = palette.surfaceAlt,
                    disabledContentColor = palette.textSecondary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(
                        if (pulsing == "phone") {
                            R.string.controller_test_vibrating
                        } else {
                            R.string.controller_test_phone_vibrate
                        }
                    ),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CompatibilityCard(palette: SwitchPalette) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(18.dp)
    ) {
        Text(
            text = stringResource(R.string.controller_test_compatibility_title),
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        CompatibilityLine(
            text = stringResource(R.string.controller_test_compatibility_gyro),
            palette = palette
        )
        Spacer(Modifier.height(6.dp))
        CompatibilityLine(
            text = stringResource(R.string.controller_test_compatibility_vibration),
            palette = palette
        )
        Spacer(Modifier.height(6.dp))
        CompatibilityLine(
            text = stringResource(R.string.controller_test_compatibility_joycon),
            palette = palette
        )
        Spacer(Modifier.height(6.dp))
        CompatibilityLine(
            text = stringResource(R.string.controller_test_compatibility_phone),
            palette = palette
        )
    }
}

@Composable
private fun CompatibilityLine(text: String, palette: SwitchPalette) {
    Text(
        text = "• $text",
        color = palette.textSecondary,
        fontSize = 12.sp
    )
}

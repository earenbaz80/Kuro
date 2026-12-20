// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.yuzu.yuzu_emu.features.input.YuzuVibrator
import org.yuzu.yuzu_emu.utils.InputHandler

internal const val GYRO_SCALE = 8f
internal const val VIBRATION_PULSE_MS = 700L

internal enum class GyroStatus {
    MISSING,
    WAITING,
    NO_DATA,
    STOPPED,
    ACTIVE
}

private class GyroRaw {
    @Volatile var x: Float = 0f
    @Volatile var y: Float = 0f
    @Volatile var z: Float = 0f
    @Volatile var lastEventNanos: Long = 0L
    @Volatile var samples: Int = 0
}

internal data class GyroUiState(
    val hasGyro: Boolean,
    val x: Float,
    val y: Float,
    val z: Float,
    val status: GyroStatus
)

internal data class VibratorUiState(
    val controller: YuzuVibrator?,
    val controllerSupports: Boolean,
    val phone: YuzuVibrator?,
    val phoneSupports: Boolean
)

internal fun readControllers(inputManager: InputManager): List<InputDevice> {
    val devices = mutableListOf<InputDevice>()
    for (id in inputManager.inputDeviceIds) {
        val device = inputManager.getInputDevice(id) ?: continue
        if (InputHandler.isPhysicalGameController(device)) {
            devices.add(device)
        }
    }
    return devices.sortedWith(
        compareBy<InputDevice> { controllerSortKey(it) }
            .thenBy { it.name.orEmpty().lowercase(Locale.ROOT) }
            .thenBy { it.id }
    )
}

private fun controllerSortKey(device: InputDevice): Int = when {
    device.vendorId == 0x057E && device.productId == 0x2006 -> 0
    device.vendorId == 0x057E && device.productId == 0x2007 -> 1
    device.vendorId == 0x057E && device.productId == 0x2009 -> 2
    else -> 3
}

@Composable
internal fun rememberControllers(inputManager: InputManager): List<InputDevice> {
    var controllers by remember { mutableStateOf(readControllers(inputManager)) }

    DisposableEffect(inputManager) {
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                controllers = readControllers(inputManager)
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                controllers = readControllers(inputManager)
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                controllers = readControllers(inputManager)
            }
        }
        inputManager.registerInputDeviceListener(listener, null)
        onDispose { inputManager.unregisterInputDeviceListener(listener) }
    }

    return controllers
}

@Composable
internal fun rememberGyroState(device: InputDevice?, active: Boolean): GyroUiState {
    val raw = remember(device?.id) { GyroRaw() }
    val sensorManager = remember(device) {
        if (device != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { device.sensorManager }.getOrNull()
        } else {
            null
        }
    }
    val gyroSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }
    val hasGyro = gyroSensor != null
    var gyroX by remember(device?.id) { mutableStateOf(0f) }
    var gyroY by remember(device?.id) { mutableStateOf(0f) }
    var gyroZ by remember(device?.id) { mutableStateOf(0f) }
    var status by remember(device?.id) {
        mutableStateOf(if (hasGyro) GyroStatus.WAITING else GyroStatus.MISSING)
    }

    DisposableEffect(sensorManager, gyroSensor, active) {
        if (active && sensorManager != null && gyroSensor != null) {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.values.size >= 3) {
                        raw.x = event.values[0]
                        raw.y = event.values[1]
                        raw.z = event.values[2]
                        raw.lastEventNanos = System.nanoTime()
                        raw.samples += 1
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            onDispose { sensorManager.unregisterListener(listener) }
        } else {
            onDispose {}
        }
    }

    LaunchedEffect(device, hasGyro, active) {
        if (!hasGyro) {
            status = GyroStatus.MISSING
            return@LaunchedEffect
        }
        if (!active) {
            return@LaunchedEffect
        }
        val startNanos = System.nanoTime()
        while (isActive) {
            gyroX = raw.x
            gyroY = raw.y
            gyroZ = raw.z
            val now = System.nanoTime()
            val received = raw.samples > 0
            status = when {
                received && now - raw.lastEventNanos < 1_500_000_000L -> GyroStatus.ACTIVE
                received -> GyroStatus.STOPPED
                now - startNanos > 2_000_000_000L -> GyroStatus.NO_DATA
                else -> GyroStatus.WAITING
            }
            delay(40L)
        }
    }

    return GyroUiState(
        hasGyro = hasGyro,
        x = gyroX,
        y = gyroY,
        z = gyroZ,
        status = status
    )
}

@Composable
internal fun rememberVibratorState(
    device: InputDevice?,
    bluetoothPermissionGranted: Boolean
): VibratorUiState {
    val controllerVibrator = remember(device, bluetoothPermissionGranted) {
        device?.let {
            runCatching { YuzuVibrator.getControllerVibrator(it) }.getOrNull()
        }
    }
    val controllerSupports = remember(controllerVibrator) {
        controllerVibrator?.let {
            runCatching { it.supportsVibration() }.getOrDefault(false)
        } ?: false
    }
    val phoneVibrator = remember {
        runCatching { YuzuVibrator.getSystemVibrator() }.getOrNull()
    }
    val phoneSupports = remember(phoneVibrator) {
        phoneVibrator?.let {
            runCatching { it.supportsVibration() }.getOrDefault(false)
        } ?: false
    }
    return VibratorUiState(
        controller = controllerVibrator,
        controllerSupports = controllerSupports,
        phone = phoneVibrator,
        phoneSupports = phoneSupports
    )
}

internal suspend fun vibratePulse(vibrator: YuzuVibrator) {
    vibrator.vibrate(0.85f, VIBRATION_PULSE_MS)
    delay(VIBRATION_PULSE_MS)
}

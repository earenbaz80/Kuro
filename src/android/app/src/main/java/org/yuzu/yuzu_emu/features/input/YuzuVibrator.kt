// SPDX-FileCopyrightText: 2024 yuzu Emulator Project
// SPDX-License-Identifier: GPL-2.0-or-later

package org.yuzu.yuzu_emu.features.input

import android.content.Context
import android.os.Build
import android.os.CombinedVibration
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import org.yuzu.yuzu_emu.YuzuApplication

@Keep
@Suppress("DEPRECATION")
interface YuzuVibrator {
    fun supportsVibration(): Boolean

    fun vibrate(intensity: Float)

    fun vibrate(intensity: Float, durationMs: Long) {
        vibrate(intensity)
    }

    companion object {
        const val NINTENDO_VENDOR_ID = 0x057E
        const val JOYCON_LEFT_PRODUCT_ID = 0x2006
        const val JOYCON_RIGHT_PRODUCT_ID = 0x2007

        fun isJoyCon(device: InputDevice): Boolean =
            device.vendorId == NINTENDO_VENDOR_ID &&
                (device.productId == JOYCON_LEFT_PRODUCT_ID ||
                    device.productId == JOYCON_RIGHT_PRODUCT_ID)

        fun getControllerVibrator(device: InputDevice): YuzuVibrator = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
                YuzuVibratorManagerCompat(device.vibrator)
            isJoyCon(device) -> YuzuJoyConVibrator(device)
            else -> YuzuVibratorManager(device.vibratorManager)
        }

        fun getSystemVibrator(): YuzuVibrator =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = YuzuApplication.appContext
                    .getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                YuzuVibratorManager(vibratorManager)
            } else {
                val vibrator = YuzuApplication.appContext
                    .getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                YuzuVibratorManagerCompat(vibrator)
            }

        fun getVibrationEffect(intensity: Float): VibrationEffect? =
            getVibrationEffect(intensity, 50L)

        fun getVibrationEffect(intensity: Float, durationMs: Long): VibrationEffect? {
            if (intensity > 0f && durationMs > 0L) {
                return VibrationEffect.createOneShot(
                    durationMs,
                    (255.0 * intensity).toInt().coerceIn(1, 255)
                )
            }
            return null
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
class YuzuVibratorManager(private val vibratorManager: VibratorManager) : YuzuVibrator {
    override fun supportsVibration(): Boolean {
        return vibratorManager.vibratorIds.isNotEmpty()
    }

    override fun vibrate(intensity: Float) {
        val vibration = YuzuVibrator.getVibrationEffect(intensity) ?: return
        vibratorManager.vibrate(CombinedVibration.createParallel(vibration))
    }

    override fun vibrate(intensity: Float, durationMs: Long) {
        val vibration = YuzuVibrator.getVibrationEffect(intensity, durationMs) ?: return
        vibratorManager.vibrate(CombinedVibration.createParallel(vibration))
    }
}

class YuzuVibratorManagerCompat(private val vibrator: Vibrator) : YuzuVibrator {
    override fun supportsVibration(): Boolean {
        return vibrator.hasVibrator()
    }

    override fun vibrate(intensity: Float) {
        val vibration = YuzuVibrator.getVibrationEffect(intensity) ?: return
        vibrator.vibrate(vibration)
    }

    override fun vibrate(intensity: Float, durationMs: Long) {
        val vibration = YuzuVibrator.getVibrationEffect(intensity, durationMs) ?: return
        vibrator.vibrate(vibration)
    }
}

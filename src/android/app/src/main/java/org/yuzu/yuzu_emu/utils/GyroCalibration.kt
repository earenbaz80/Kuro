// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import kotlin.math.max
import kotlin.math.min

/**
 * Removes the gyroscope zero-rate bias.
 *
 * Android gyroscopes report a small non-zero rate while they are still. The
 * bias is averaged while the device is at rest (gyroscope quiet and gravity
 * near 1 g). Once calibrated, the bias follows slow temperature drift and is
 * cleared when the sensors stop.
 *
 * A manual recalibration can also be requested from the UI. It replaces the
 * bias after a still interval. This works even when the current bias is large
 * enough that the automatic rest check would never accept a sample.
 */
class GyroCalibration {
    private val bias = FloatArray(3)
    private val sum = FloatArray(3)
    private var sampleCount = 0
    private var calibrated = false

    private val manualSum = FloatArray(3)
    private val manualMin = FloatArray(3)
    private val manualMax = FloatArray(3)
    private var manualCount = 0
    private var manualPending = false

    val isCalibrated: Boolean
        get() = synchronized(this) { calibrated }

    /** True while a manual recalibration is collecting still samples. */
    val isRecalibrating: Boolean
        get() = synchronized(this) { manualPending }

    fun reset() {
        synchronized(this) {
            bias.fill(0f)
            sum.fill(0f)
            sampleCount = 0
            calibrated = false
            clearManual()
        }
    }

    /** Starts a manual recalibration; the bias is replaced after a still interval. */
    fun requestRecalibration() {
        synchronized(this) {
            clearManual()
            manualPending = true
        }
    }

    private fun clearManual() {
        manualSum.fill(0f)
        manualMin.fill(0f)
        manualMax.fill(0f)
        manualCount = 0
        manualPending = false
    }

    /**
     * Subtracts the current bias from [sample] in place. [sample] and the
     * returned values are in rad/s, in the raw sensor axes.
     * [atRest] must be true only when the device is not rotating.
     */
    fun apply(sample: FloatArray, atRest: Boolean) {
        synchronized(this) {
            if (manualPending) {
                trackManual(sample)
            } else if (atRest) {
                if (!calibrated) {
                    sum[0] += sample[0]
                    sum[1] += sample[1]
                    sum[2] += sample[2]
                    sampleCount++
                    if (sampleCount >= CALIBRATION_SAMPLES) {
                        bias[0] = sum[0] / sampleCount
                        bias[1] = sum[1] / sampleCount
                        bias[2] = sum[2] / sampleCount
                        calibrated = true
                        sum.fill(0f)
                        sampleCount = 0
                    }
                } else {
                    bias[0] += (sample[0] - bias[0]) * DRIFT_RATE
                    bias[1] += (sample[1] - bias[1]) * DRIFT_RATE
                    bias[2] += (sample[2] - bias[2]) * DRIFT_RATE
                }
            }
            sample[0] -= bias[0]
            sample[1] -= bias[1]
            sample[2] -= bias[2]
        }
    }

    private fun trackManual(sample: FloatArray) {
        var moved = false
        if (manualCount > 0) {
            for (axis in 0..2) {
                val lo = min(manualMin[axis], sample[axis])
                val hi = max(manualMax[axis], sample[axis])
                if (hi - lo > MANUAL_STILL_SPREAD) {
                    moved = true
                    break
                }
            }
        }
        if (manualCount == 0 || moved) {
            for (axis in 0..2) {
                manualSum[axis] = sample[axis]
                manualMin[axis] = sample[axis]
                manualMax[axis] = sample[axis]
            }
            manualCount = 1
            return
        }
        for (axis in 0..2) {
            manualSum[axis] += sample[axis]
            manualMin[axis] = min(manualMin[axis], sample[axis])
            manualMax[axis] = max(manualMax[axis], sample[axis])
        }
        manualCount++
        if (manualCount >= CALIBRATION_SAMPLES) {
            for (axis in 0..2) {
                bias[axis] = manualSum[axis] / manualCount
            }
            calibrated = true
            sum.fill(0f)
            sampleCount = 0
            clearManual()
        }
    }

    companion object {
        /** Samples averaged for one calibration (~1 s at 100 Hz). */
        private const val CALIBRATION_SAMPLES = 100

        /** Slow bias tracking while still, to follow temperature drift. */
        private const val DRIFT_RATE = 0.002f

        /** Maximum raw gyro rate, in rad/s, for a sample to count as at rest. */
        private const val REST_GYRO_RATE = 0.08f

        /** Allowed gravity magnitude range, in g, for a sample to count as at rest. */
        private const val REST_ACCEL_MIN = 0.85f
        private const val REST_ACCEL_MAX = 1.15f

        /** Maximum gyro spread, in rad/s, for a manual calibration sample to count as still. */
        private const val MANUAL_STILL_SPREAD = 0.12f

        fun isAtRest(gyroX: Float, gyroY: Float, gyroZ: Float, accelG: Float): Boolean {
            val gyroSq = gyroX * gyroX + gyroY * gyroY + gyroZ * gyroZ
            return gyroSq < REST_GYRO_RATE * REST_GYRO_RATE &&
                accelG in REST_ACCEL_MIN..REST_ACCEL_MAX
        }
    }
}

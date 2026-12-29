// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GyroCalibrationTest {
    private val gap = 0.0005f

    private fun applyIfAtRest(
        calibration: GyroCalibration,
        sample: FloatArray,
        accelG: Float = 1f
    ): Boolean {
        val atRest = GyroCalibration.isAtRest(
            sample[0],
            sample[1],
            sample[2],
            accelG
        )
        calibration.apply(sample, atRest)
        return atRest
    }

    @Test
    fun estimatesAndSubtractsBiasWhenStill() {
        val calibration = GyroCalibration()
        val bias = floatArrayOf(0.03f, -0.02f, 0.015f)
        val sample = FloatArray(3)

        // 100 still samples with zero-mean noise. The average is the bias.
        for (i in 0 until 100) {
            val noise = if (i % 2 == 0) gap else -gap
            sample[0] = bias[0] + noise
            sample[1] = bias[1] - noise
            sample[2] = bias[2]
            assertTrue(applyIfAtRest(calibration, sample))
            if (i < 99) {
                assertFalse(calibration.isCalibrated)
            }
        }
        assertTrue(calibration.isCalibrated)

        // A still reading now comes out without the bias.
        sample[0] = bias[0]
        sample[1] = bias[1]
        sample[2] = bias[2]
        calibration.apply(sample, false)
        assertEquals(0f, sample[0], 1e-4f)
        assertEquals(0f, sample[1], 1e-4f)
        assertEquals(0f, sample[2], 1e-4f)

        // Real rotation keeps its value after the bias is removed.
        sample[0] = bias[0] + 0.5f
        sample[1] = bias[1] - 0.25f
        sample[2] = bias[2]
        calibration.apply(sample, false)
        assertEquals(0.5f, sample[0], 1e-4f)
        assertEquals(-0.25f, sample[1], 1e-4f)
        assertEquals(0f, sample[2], 1e-4f)
    }

    @Test
    fun doesNotCalibrateWhenMoving() {
        val calibration = GyroCalibration()
        val sample = floatArrayOf(0.5f, -0.3f, 0.2f)

        for (i in 0 until 300) {
            sample[0] = 0.5f
            sample[1] = -0.3f
            sample[2] = 0.2f
            assertFalse(applyIfAtRest(calibration, sample))
            // No bias was learned, so the readings pass through unchanged.
            assertEquals(0.5f, sample[0], 0f)
            assertEquals(-0.3f, sample[1], 0f)
            assertEquals(0.2f, sample[2], 0f)
        }
        assertFalse(calibration.isCalibrated)
    }
}

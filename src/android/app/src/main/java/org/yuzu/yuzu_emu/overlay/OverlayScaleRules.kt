// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.overlay

import android.content.Context
import org.yuzu.yuzu_emu.overlay.model.OverlayControl
import kotlin.math.min

internal object OverlayScaleRules {
    fun defaultIndividualScale(id: String): Float =
        OverlayControl.from(id)?.defaultIndividualScaleResource ?: 1.0f

    /**
     * Keeps touch targets usable on small screens and prevents them from becoming
     * oversized on large screens, independently of the screen resolution.
     */
    fun clampScale(context: Context, id: String, scale: Float): Float {
        val dm = context.resources.displayMetrics
        val minScreenPx = min(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
        val screenMinDp = minScreenPx / dm.density.coerceAtLeast(0.1f)
        val (minDp, maxDp) = when (id) {
            OverlayControl.BUTTON_A.id,
            OverlayControl.BUTTON_B.id,
            OverlayControl.BUTTON_X.id,
            OverlayControl.BUTTON_Y.id -> 42f to 72f

            OverlayControl.BUTTON_L.id,
            OverlayControl.BUTTON_R.id,
            OverlayControl.BUTTON_ZL.id,
            OverlayControl.BUTTON_ZR.id -> 58f to 112f

            OverlayControl.STICK_L.id,
            OverlayControl.STICK_R.id -> 86f to 160f

            OverlayControl.COMBINED_DPAD.id -> 76f to 150f

            OverlayControl.BUTTON_STICK_L.id,
            OverlayControl.BUTTON_STICK_R.id -> 36f to 56f

            else -> 34f to 60f
        }
        return scale.coerceIn(minDp / screenMinDp, maxDp / screenMinDp)
    }
}

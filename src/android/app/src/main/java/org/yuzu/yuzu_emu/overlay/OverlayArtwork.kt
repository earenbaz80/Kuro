// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.overlay

import android.graphics.Color
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.overlay.model.OverlayControl

/** Vector drawable ids and layout scales for overlay controls (in-game and list icons). */
object OverlayArtwork {
    private fun neonStyle(): Boolean =
        OverlayProfileManager.currentProfile() == OverlayProfileManager.Profile.NEON

    /** Swaps stock artwork for the neon LED set while the Neon profile is active. */
    fun styleDrawable(standardDrawableId: Int): Int {
        if (!neonStyle()) {
            return standardDrawableId
        }
        return when (standardDrawableId) {
            R.drawable.facebutton_a -> R.drawable.neon_facebutton_a
            R.drawable.facebutton_b -> R.drawable.neon_facebutton_b
            R.drawable.facebutton_x -> R.drawable.neon_facebutton_x
            R.drawable.facebutton_y -> R.drawable.neon_facebutton_y
            R.drawable.facebutton_plus -> R.drawable.neon_facebutton_plus
            R.drawable.facebutton_minus -> R.drawable.neon_facebutton_minus
            R.drawable.facebutton_home -> R.drawable.neon_facebutton_home
            R.drawable.facebutton_screenshot -> R.drawable.neon_facebutton_screenshot
            R.drawable.l_shoulder -> R.drawable.neon_l_shoulder
            R.drawable.r_shoulder -> R.drawable.neon_r_shoulder
            R.drawable.zl_trigger -> R.drawable.neon_zl_trigger
            R.drawable.zr_trigger -> R.drawable.neon_zr_trigger
            R.drawable.button_l3 -> R.drawable.neon_button_l3
            R.drawable.button_r3 -> R.drawable.neon_button_r3
            R.drawable.joystick_range -> R.drawable.neon_joystick_range
            R.drawable.joystick -> R.drawable.neon_joystick
            R.drawable.dpad_standard -> R.drawable.neon_dpad
            else -> standardDrawableId
        }
    }

    /** Whether the Neon profile artwork is active. */
    fun isNeonProfile(): Boolean = neonStyle()

    /**
     * Pressed-state artwork. The Neon profile reuses its neon outline for the controls and has
     * two neon dpad variants that light the pressed direction, so the stock pressed art never
     * shows. Other profiles keep their stock pressed drawables.
     */
    fun pressedDrawable(standardPressedDrawableId: Int): Int {
        if (!neonStyle()) {
            return standardPressedDrawableId
        }
        return when (standardPressedDrawableId) {
            R.drawable.facebutton_a_depressed -> R.drawable.neon_facebutton_a
            R.drawable.facebutton_b_depressed -> R.drawable.neon_facebutton_b
            R.drawable.facebutton_x_depressed -> R.drawable.neon_facebutton_x
            R.drawable.facebutton_y_depressed -> R.drawable.neon_facebutton_y
            R.drawable.facebutton_plus_depressed -> R.drawable.neon_facebutton_plus
            R.drawable.facebutton_minus_depressed -> R.drawable.neon_facebutton_minus
            R.drawable.facebutton_home_depressed -> R.drawable.neon_facebutton_home
            R.drawable.facebutton_screenshot_depressed -> R.drawable.neon_facebutton_screenshot
            R.drawable.l_shoulder_depressed -> R.drawable.neon_l_shoulder
            R.drawable.r_shoulder_depressed -> R.drawable.neon_r_shoulder
            R.drawable.zl_trigger_depressed -> R.drawable.neon_zl_trigger
            R.drawable.zr_trigger_depressed -> R.drawable.neon_zr_trigger
            R.drawable.button_l3_depressed -> R.drawable.neon_button_l3
            R.drawable.button_r3_depressed -> R.drawable.neon_button_r3
            R.drawable.joystick_depressed -> R.drawable.neon_joystick
            R.drawable.dpad_standard_cardinal_depressed -> R.drawable.neon_dpad_cardinal_pressed
            R.drawable.dpad_standard_diagonal_depressed -> R.drawable.neon_dpad_diagonal_pressed
            else -> standardPressedDrawableId
        }
    }

    /** Pressed Neon tint: the control color mixed 35% towards white so the outline lights up. */
    fun pressedTint(tint: Int): Int {
        val red = Color.red(tint)
        val green = Color.green(tint)
        val blue = Color.blue(tint)
        return Color.rgb(
            red + ((255 - red) * 0.35f).toInt(),
            green + ((255 - green) * 0.35f).toInt(),
            blue + ((255 - blue) * 0.35f).toInt()
        )
    }

    fun drawableFor(controlId: String): Int? =
        when (controlId) {
            OverlayControl.BUTTON_A.id -> styleDrawable(R.drawable.facebutton_a)
            OverlayControl.BUTTON_B.id -> styleDrawable(R.drawable.facebutton_b)
            OverlayControl.BUTTON_X.id -> styleDrawable(R.drawable.facebutton_x)
            OverlayControl.BUTTON_Y.id -> styleDrawable(R.drawable.facebutton_y)
            OverlayControl.BUTTON_PLUS.id -> styleDrawable(R.drawable.facebutton_plus)
            OverlayControl.BUTTON_MINUS.id -> styleDrawable(R.drawable.facebutton_minus)
            OverlayControl.BUTTON_HOME.id -> styleDrawable(R.drawable.facebutton_home)
            OverlayControl.BUTTON_CAPTURE.id -> styleDrawable(R.drawable.facebutton_screenshot)
            OverlayControl.BUTTON_L.id -> styleDrawable(R.drawable.l_shoulder)
            OverlayControl.BUTTON_R.id -> styleDrawable(R.drawable.r_shoulder)
            OverlayControl.BUTTON_ZL.id -> styleDrawable(R.drawable.zl_trigger)
            OverlayControl.BUTTON_ZR.id -> styleDrawable(R.drawable.zr_trigger)
            OverlayControl.BUTTON_STICK_L.id -> styleDrawable(R.drawable.button_l3)
            OverlayControl.BUTTON_STICK_R.id -> styleDrawable(R.drawable.button_r3)
            OverlayControl.STICK_L.id,
            OverlayControl.STICK_R.id -> styleDrawable(R.drawable.joystick)
            OverlayControl.COMBINED_DPAD.id -> styleDrawable(R.drawable.dpad_standard)
            else -> null
        }

    fun scaleForDrawable(drawableId: Int): Float =
        when (drawableId) {
            R.drawable.facebutton_home,
            R.drawable.facebutton_screenshot,
            R.drawable.facebutton_plus,
            R.drawable.facebutton_minus,
            R.drawable.neon_facebutton_home,
            R.drawable.neon_facebutton_screenshot,
            R.drawable.neon_facebutton_plus,
            R.drawable.neon_facebutton_minus -> 0.07f
            R.drawable.l_shoulder,
            R.drawable.r_shoulder,
            R.drawable.zl_trigger,
            R.drawable.zr_trigger,
            R.drawable.neon_l_shoulder,
            R.drawable.neon_r_shoulder,
            R.drawable.neon_zl_trigger,
            R.drawable.neon_zr_trigger -> 0.26f
            R.drawable.button_l3,
            R.drawable.button_r3,
            R.drawable.neon_button_l3,
            R.drawable.neon_button_r3 -> 0.155f
            R.drawable.dpad_standard,
            R.drawable.neon_dpad -> 0.25f
            R.drawable.joystick_range,
            R.drawable.joystick,
            R.drawable.neon_joystick_range,
            R.drawable.neon_joystick -> 0.3f
            R.drawable.overlay_base_color_bar -> 0.11f
            else -> 0.11f
        }

    fun scaleForControl(controlId: String): Float =
        when (controlId) {
            OverlayControl.BUTTON_HOME.id,
            OverlayControl.BUTTON_CAPTURE.id,
            OverlayControl.BUTTON_PLUS.id,
            OverlayControl.BUTTON_MINUS.id -> 0.07f
            OverlayControl.BUTTON_L.id,
            OverlayControl.BUTTON_R.id,
            OverlayControl.BUTTON_ZL.id,
            OverlayControl.BUTTON_ZR.id -> 0.26f
            OverlayControl.BUTTON_STICK_L.id,
            OverlayControl.BUTTON_STICK_R.id -> 0.155f
            OverlayControl.COMBINED_DPAD.id -> 0.25f
            OverlayControl.STICK_L.id,
            OverlayControl.STICK_R.id -> 0.3f
            else -> 0.11f
        }
}

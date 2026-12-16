// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

enum class SwitchStickDirection { UP, DOWN, LEFT, RIGHT }

enum class SwitchControllerKeyAction { CONFIRM, BACK, OPTIONS, HOME }

/**
 * Single source of truth for controller button and stick mapping. Both the Compose
 * Home/Settings input handler and the native-window global hook use these rules.
 */
object SwitchControllerMapping {
    const val STICK_DEADZONE = 0.5f

    fun isDpadKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT -> true
        else -> false
    }

    fun isFocusNavigationKey(keyCode: Int): Boolean =
        isDpadKey(keyCode) ||
            keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER

    fun dpadDirection(keyCode: Int): SwitchStickDirection? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> SwitchStickDirection.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> SwitchStickDirection.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> SwitchStickDirection.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> SwitchStickDirection.RIGHT
        else -> null
    }

    /** Android swaps A/B for Nintendo controllers; undo it once. */
    fun confirmBackSwapped(nintendo: Boolean, invertConfirmBack: Boolean): Boolean =
        nintendo || invertConfirmBack

    fun mapKeyAction(
        keyCode: Int,
        nintendo: Boolean,
        invertConfirmBack: Boolean
    ): SwitchControllerKeyAction? {
        val swapped = confirmBackSwapped(nintendo, invertConfirmBack)
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER -> SwitchControllerKeyAction.CONFIRM
            KeyEvent.KEYCODE_BACK -> SwitchControllerKeyAction.BACK
            KeyEvent.KEYCODE_HOME -> SwitchControllerKeyAction.HOME
            KeyEvent.KEYCODE_BUTTON_A ->
                if (swapped) SwitchControllerKeyAction.BACK else SwitchControllerKeyAction.CONFIRM
            KeyEvent.KEYCODE_BUTTON_B ->
                if (swapped) SwitchControllerKeyAction.CONFIRM else SwitchControllerKeyAction.BACK
            KeyEvent.KEYCODE_BUTTON_X ->
                if (nintendo) null else SwitchControllerKeyAction.OPTIONS
            KeyEvent.KEYCODE_BUTTON_Y ->
                if (nintendo) SwitchControllerKeyAction.OPTIONS else null
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_PLUS,
            KeyEvent.KEYCODE_MINUS -> SwitchControllerKeyAction.OPTIONS
            else -> null
        }
    }

    fun isFaceButton(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_BUTTON_X || keyCode == KeyEvent.KEYCODE_BUTTON_Y

    fun readStickDirection(
        event: MotionEvent,
        deadzone: Float = STICK_DEADZONE
    ): SwitchStickDirection? {
        var bestDirection: SwitchStickDirection? = null
        var bestAmount = 0f
        fun checkPair(xAxis: Int, yAxis: Int) {
            val x = readAxis(event, xAxis)
            val y = readAxis(event, yAxis)
            val absX = abs(x)
            val absY = abs(y)
            val amount = maxOf(absX, absY)
            if (amount < deadzone || amount <= bestAmount) {
                return
            }
            bestAmount = amount
            bestDirection = if (absX >= absY) {
                if (x > 0f) SwitchStickDirection.RIGHT else SwitchStickDirection.LEFT
            } else {
                if (y > 0f) SwitchStickDirection.DOWN else SwitchStickDirection.UP
            }
        }
        checkPair(MotionEvent.AXIS_X, MotionEvent.AXIS_Y)
        checkPair(MotionEvent.AXIS_RX, MotionEvent.AXIS_RY)
        checkPair(MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ)
        checkPair(MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y)
        return bestDirection
    }

    fun readAxis(event: MotionEvent, axis: Int): Float {
        val value = event.getAxisValue(axis)
        if (value == 0f) {
            return 0f
        }
        val range = SwitchControllerDetection.deviceFor(event)
            ?.getMotionRange(axis, event.source)
        if (range != null) {
            val maxAbs = maxOf(abs(range.min), abs(range.max))
            if (maxAbs > 1.5f && abs(value) > 1f) {
                return (value / maxAbs).coerceIn(-1f, 1f)
            }
        }
        return value.coerceIn(-1f, 1f)
    }
}

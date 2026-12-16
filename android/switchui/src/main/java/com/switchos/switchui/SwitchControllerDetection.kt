// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Detects Nintendo controllers so the app can undo Android's A/B swap for
 * Joy-Con and Switch controllers. Uses several signals because some events
 * do not carry the device object and some third-party controllers only expose
 * a name.
 */
object SwitchControllerDetection {
    private const val NINTENDO_VENDOR_ID = 0x057E
    private val NINTENDO_PRODUCT_IDS = setOf(
        0x2006, // Joy-Con (L)
        0x2007, // Joy-Con (R)
        0x2008, // Combined Joy-Con
        0x2009, // Pro Controller
        0x200E  // Joy-Con charging grip
    )

    fun deviceFor(event: KeyEvent): InputDevice? =
        event.device ?: InputDevice.getDevice(event.deviceId)

    fun deviceFor(event: MotionEvent): InputDevice? =
        event.device ?: InputDevice.getDevice(event.deviceId)

    fun isNintendoController(device: InputDevice?): Boolean {
        if (device == null) {
            return false
        }
        if (device.vendorId == NINTENDO_VENDOR_ID) {
            return true
        }
        if (device.productId in NINTENDO_PRODUCT_IDS) {
            return true
        }
        val name = normalizeName(device.name.orEmpty())
        if (name.isEmpty()) {
            return false
        }
        return name.contains("nintendo") ||
            name.contains("joycon") ||
            name.contains("switchcontroller") ||
            name.contains("switchpro") ||
            name.contains("switch")
    }

    fun hasControllerSource(source: Int, device: InputDevice?): Boolean {
        return isControllerSource(source) || isControllerSource(device?.sources ?: 0)
    }

    private fun isControllerSource(source: Int): Boolean {
        return source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            source and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD
    }

    private fun normalizeName(name: String): String =
        name.lowercase().filter { it.isLetterOrDigit() }
}

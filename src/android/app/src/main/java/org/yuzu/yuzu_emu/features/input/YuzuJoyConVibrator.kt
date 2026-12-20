// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.features.input

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.InputDevice
import java.lang.reflect.Method
import java.util.Locale
import org.lsposed.hiddenapibypass.HiddenApiBypass
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.utils.BluetoothConnectPermission

class YuzuJoyConVibrator(private val device: InputDevice) : YuzuVibrator {
    private val handler = Handler(Looper.getMainLooper())
    private val stopRumble = Runnable { BluetoothHidRumble.sendVibration(device, 0f) }

    init {
        BluetoothHidRumble.reset()
        BluetoothHidRumble.start()
    }

    override fun supportsVibration(): Boolean = BluetoothHidRumble.isSupported()

    override fun vibrate(intensity: Float) {
        handler.removeCallbacks(stopRumble)
        BluetoothHidRumble.sendVibration(device, intensity)
    }

    override fun vibrate(intensity: Float, durationMs: Long) {
        handler.removeCallbacks(stopRumble)
        if (intensity <= 0f || durationMs <= 0L) {
            BluetoothHidRumble.sendVibration(device, 0f)
            return
        }
        BluetoothHidRumble.sendVibration(device, intensity)
        handler.postDelayed(stopRumble, durationMs)
    }
}

private object BluetoothHidRumble {
    private const val TAG = "BluetoothHidRumble"
    private const val HID_HOST_PROFILE = 4 // BluetoothProfile.HID_HOST
    private const val MAX_HIGH_AMPLITUDE = 0xC8

    private data class DeviceState(
        var counter: Int = 0,
        var rumbleEnabled: Boolean = false
    )

    private val lock = Any()
    private val deviceStates = mutableMapOf<String, DeviceState>()
    private var proxy: BluetoothProfile? = null
    private var requesting = false
    private var bypassReady = false
    private var sendDataMethod: Method? = null

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != HID_HOST_PROFILE) return
            synchronized(lock) {
                this@BluetoothHidRumble.proxy = proxy
                requesting = false
                sendDataMethod = runCatching {
                    proxy.javaClass
                        .getMethod("sendData", BluetoothDevice::class.java, String::class.java)
                        .apply { isAccessible = true }
                }.onFailure {
                    Log.w(TAG, "HID host sendData unavailable", it)
                }.getOrNull()
                deviceStates.clear()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != HID_HOST_PROFILE) return
            synchronized(lock) {
                proxy = null
                requesting = false
                sendDataMethod = null
                deviceStates.clear()
            }
        }
    }

    fun reset() {
        synchronized(lock) {
            deviceStates.clear()
        }
    }

    fun isSupported(): Boolean {
        val context = YuzuApplication.appContext
        if (!BluetoothConnectPermission.isGranted(context)) return false
        return bluetoothAdapter(context)?.isEnabled == true
    }

    fun start() {
        if (!isSupported()) return
        synchronized(lock) {
            if (proxy != null || requesting) return
            if (!ensureHiddenApiAccess()) return
            val context = YuzuApplication.appContext
            val adapter = bluetoothAdapter(context) ?: return
            requesting = runCatching {
                adapter.getProfileProxy(context, serviceListener, HID_HOST_PROFILE)
            }.onFailure {
                Log.w(TAG, "HID host proxy request failed", it)
            }.getOrDefault(false)
        }
    }

    fun sendVibration(device: InputDevice, intensity: Float): Boolean {
        if (!isSupported()) return false
        start()
        val currentProxy: BluetoothProfile
        val sendData: Method
        synchronized(lock) {
            currentProxy = proxy ?: return false
            sendData = sendDataMethod ?: return false
        }
        val target = findDevice(currentProxy, device) ?: return false
        val key = runCatching { target.address }.getOrNull() ?: return false
        val state = synchronized(lock) {
            deviceStates.getOrPut(key) { DeviceState() }
        }
        synchronized(state) {
            if (intensity <= 0.01f) {
                state.rumbleEnabled = false
                return sendRaw(sendData, currentProxy, target, rumblePacket(state, 0f))
            }
            if (!state.rumbleEnabled) {
                if (!sendRaw(sendData, currentProxy, target, enablePacket(state))) {
                    return false
                }
                state.rumbleEnabled = true
                Log.i(TAG, "HID rumble enabled for ${target.name}")
            }
            val sent = sendRaw(sendData, currentProxy, target, rumblePacket(state, intensity))
            if (!sent) {
                state.rumbleEnabled = false
            }
            return sent
        }
    }

    private fun ensureHiddenApiAccess(): Boolean {
        if (bypassReady) return true
        bypassReady = runCatching {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/bluetooth/BluetoothHidHost;",
                "Landroid/bluetooth/BluetoothAdapter;",
                "Landroid/bluetooth/BluetoothDevice;"
            )
        }.onFailure {
            Log.w(TAG, "Hidden API exemption failed", it)
        }.getOrDefault(false)
        return bypassReady
    }

    private fun bluetoothAdapter(context: Context): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private fun findDevice(proxy: BluetoothProfile, inputDevice: InputDevice): BluetoothDevice? {
        val connected = runCatching { proxy.connectedDevices }.getOrDefault(emptyList())
        val right = inputDevice.productId == YuzuVibrator.JOYCON_RIGHT_PRODUCT_ID
        val hints = if (right) listOf("(R)", "Right") else listOf("(L)", "Left")
        val candidates = connected.map { device ->
            device to runCatching { device.name }.getOrNull().orEmpty()
        }
        return candidates.firstOrNull { (_, name) ->
            hints.any { name.contains(it, ignoreCase = true) }
        }?.first ?: candidates.singleOrNull { (_, name) ->
            name.contains("Joy-Con", ignoreCase = true) ||
                name.contains("Nintendo", ignoreCase = true)
        }?.first
    }

    private fun enablePacket(state: DeviceState): String =
        "01${hexByte(nextCounter(state))}00000000000000004801" + "00".repeat(37)

    private fun rumblePacket(state: DeviceState, intensity: Float): String {
        // High frequency 320 Hz sets bit 8, so byte 0 is 00 and byte 1 bit 0 is 1.
        val highByte = ((intensity.coerceIn(0f, 1f) * MAX_HIGH_AMPLITUDE).toInt() and 0xFE) or 0x01
        val pattern = "00${hexByte(highByte)}4040"
        return "10${hexByte(nextCounter(state))}$pattern$pattern"
    }

    private fun nextCounter(state: DeviceState): Int {
        state.counter = (state.counter + 1) and 0x0F
        return state.counter
    }

    private fun hexByte(value: Int): String =
        String.format(Locale.US, "%02X", value and 0xFF)

    private fun sendRaw(
        method: Method,
        proxy: BluetoothProfile,
        device: BluetoothDevice,
        hex: String
    ): Boolean = runCatching {
        method.invoke(proxy, device, hex) == true
    }.onFailure {
        Log.w(TAG, "HID host sendData failed", it.cause ?: it)
    }.getOrDefault(false)
}

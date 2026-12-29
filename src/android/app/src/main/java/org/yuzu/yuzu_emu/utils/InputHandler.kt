// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

// SPDX-FileCopyrightText: 2023 yuzu Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.features.input.NativeInput
import org.yuzu.yuzu_emu.features.input.YuzuInputOverlayDevice
import org.yuzu.yuzu_emu.features.input.YuzuPhysicalDevice
import org.yuzu.yuzu_emu.features.input.model.NpadStyleIndex
import kotlin.math.sqrt

object InputHandler {
    var androidControllers = mapOf<Int, YuzuPhysicalDevice>()
    var registeredControllers = mutableListOf<ParamPackage>()

    private val controllerButtons = intArrayOf(
        KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_L1,
        KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_BUTTON_L2,
        KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_THUMBL,
        KeyEvent.KEYCODE_BUTTON_THUMBR,
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT
    )

    private val controllerAxes = intArrayOf(
        MotionEvent.AXIS_X,
        MotionEvent.AXIS_Y,
        MotionEvent.AXIS_Z,
        MotionEvent.AXIS_RX,
        MotionEvent.AXIS_RY,
        MotionEvent.AXIS_RZ,
        MotionEvent.AXIS_HAT_X,
        MotionEvent.AXIS_HAT_Y,
        MotionEvent.AXIS_LTRIGGER,
        MotionEvent.AXIS_RTRIGGER
    )

    // Currently, Android doesn't support Joy-Con D-pad buttons. We fall back to the scan code
    private const val LINUX_BUTTON_DPAD_UP = 0x220
    private const val LINUX_BUTTON_DPAD_DOWN = 0x221
    private const val LINUX_BUTTON_DPAD_LEFT = 0x222
    private const val LINUX_BUTTON_DPAD_RIGHT = 0x223

    fun isPhysicalGameController(device: InputDevice?): Boolean {
        device ?: return false

        if (device.isVirtual) {
            return false
        }

        val sources = device.sources
        val hasControllerSource =
            sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!hasControllerSource) {
            return false
        }

        val hasControllerButtons = device.hasKeys(*controllerButtons).any { it }
        val hasControllerAxes = device.motionRanges.any { range ->
            controllerAxes.contains(range.axis)
        }
        return hasControllerButtons || hasControllerAxes
    }

    fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = when (event.action) {
            KeyEvent.ACTION_DOWN -> NativeInput.ButtonState.PRESSED
            KeyEvent.ACTION_UP -> NativeInput.ButtonState.RELEASED
            else -> return false
        }

        var controllerData = androidControllers[event.device.controllerNumber]
        if (controllerData == null) {
            updateControllerData()
            controllerData = androidControllers[event.device.controllerNumber] ?: return false
        }

        NativeInput.onGamePadButtonEvent(
            controllerData.getGUID(),
            controllerData.getPort(),
            getButtonIdFromEvent(event),
            action
        )
        return true
    }

    fun getButtonIdFromEvent(event: KeyEvent): Int {
        if (event.keyCode == 0) {
            return when (event.scanCode) {
                LINUX_BUTTON_DPAD_UP -> KeyEvent.KEYCODE_DPAD_UP
                LINUX_BUTTON_DPAD_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
                LINUX_BUTTON_DPAD_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
                LINUX_BUTTON_DPAD_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
                else -> return 0
            }
        }
        return event.keyCode
    }

    fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val controllerData =
            androidControllers[event.device.controllerNumber] ?: return false
        event.device.motionRanges.forEach {
            NativeInput.onGamePadAxisEvent(
                controllerData.getGUID(),
                controllerData.getPort(),
                it.axis,
                event.getAxisValue(it.axis)
            )
        }
        return true
    }

    fun getDevices(): Map<Int, YuzuPhysicalDevice> {
        val gameControllerDeviceIds = mutableMapOf<Int, YuzuPhysicalDevice>()
        val deviceIds = InputDevice.getDeviceIds()
        val inputSettings = NativeConfig.getInputSettings(true)
        val devices = ArrayList<InputDevice>()
        for (deviceId in deviceIds) {
            val device = InputDevice.getDevice(deviceId) ?: continue
            if (isPhysicalGameController(device)) {
                devices.add(device)
            }
        }
        val usedPorts = mutableSetOf<Int>()
        devices.forEach { device ->
            // Reserve the fixed Joy-Con ports before other controllers get a port.
            if (device.vendorId == 0x057E && device.productId == 0x2006) usedPorts.add(0)
            if (device.vendorId == 0x057E && device.productId == 0x2007) usedPorts.add(1)
        }
        var nextPort = 0
        devices.forEach { device ->
            // Keep Joy-Con halves on fixed ports so saved mappings keep working when
            // only one half is connected or the connection order changes.
            val port = when {
                device.vendorId == 0x057E && device.productId == 0x2006 -> 0
                device.vendorId == 0x057E && device.productId == 0x2007 -> 1
                else -> {
                    while (nextPort in usedPorts) nextPort++
                    usedPorts.add(nextPort)
                    nextPort++
                }
            }
            if (!gameControllerDeviceIds.contains(device.controllerNumber)) {
                gameControllerDeviceIds[device.controllerNumber] = YuzuPhysicalDevice(
                    device,
                    port,
                    inputSettings.getOrNull(port)?.useSystemVibrator ?: false
                )
            }
        }
        return gameControllerDeviceIds
    }

    private const val NINTENDO_VENDOR_ID = 0x057E
    private const val JOYCON_LEFT_GUID = "0000000000002006000000000000057e"
    private const val JOYCON_RIGHT_GUID = "0000000000002007000000000000057e"
    private const val PLAYER_COUNT = 10
    private const val MOTION_STYLE_CHECK_MILLIS = 500L

    /** Controllers often expose only the uncalibrated gyroscope; accept both. */
    fun findGyroSensor(sensorManager: SensorManager): Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE_UNCALIBRATED)

    fun findAccelSensor(sensorManager: SensorManager): Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER_UNCALIBRATED)

    private data class ControllerSensorRegistration(
        val sensorManager: SensorManager,
        val listener: ControllerMotionListener,
        val guid: String,
        val port: Int,
        val nintendoAxes: Boolean
    )

    private val controllerSensorRegistrations = mutableMapOf<Int, ControllerSensorRegistration>()
    private var controllerMotionThread: HandlerThread? = null
    private var controllerMotionHandler: Handler? = null
    private var controllerMotionActive = false
    private var lastMotionStyles: List<Int>? = null

    private val motionStyleCheckRunnable = object : Runnable {
        override fun run() {
            if (!controllerMotionActive) {
                return
            }
            syncMotionMappingsIfStyleChanged()
            controllerMotionHandler?.postDelayed(this, MOTION_STYLE_CHECK_MILLIS)
        }
    }

    /**
     * The phone's sensors feed Player 1/Handheld through the virtual gamepad. When a
     * physical controller with motion sensors is mapped there, its samples must win.
     */
    @Volatile
    var isPhoneMotionShadowed: Boolean = false
        private set

    fun updateControllerData() {
        androidControllers = getDevices()
        androidControllers.forEach {
            NativeInput.registerController(it.value)
        }

        // Register the input overlay on a dedicated port for all player 1 vibrations
        NativeInput.registerController(YuzuInputOverlayDevice(androidControllers.isEmpty(), 100))
        registeredControllers.clear()
        NativeInput.getInputDevices().forEach {
            registeredControllers.add(ParamPackage(it))
        }
        registeredControllers.sortBy { it.get("port", 0) }
        ensureMotionMappings()
        syncControllerSensors()
    }

    private fun ParamPackage.isAndroidController(): Boolean =
        get("engine", "") == "android" && has("guid") && has("port")

    private fun ParamPackage.toMotionParam(): String {
        val guid = get("guid", "")
        val port = get("port", 0)
        return ParamPackage().apply {
            set("engine", "android")
            set("guid", guid)
            set("port", port)
            set("motion", 0)
        }.serialize()
    }

    private fun ParamPackage.toDeviceKey(): Pair<String, Int> =
        get("guid", "").lowercase() to get("port", 0)

    /**
     * Android has no UI to assign motion sensors to a player. Mirror the physical
     * Android controllers used by each player into its motion mappings (gyro + accel).
     */
    fun ensureMotionMappings() {
        val players = NativeConfig.getInputSettings(true)
        val connectedKeys = androidControllers.values
            .map { it.getGUID().lowercase() to it.getPort() }
            .toSet()
        var changed = false
        players.forEachIndexed { playerIndex, player ->
            val devices = (player.buttons.asList() + player.analogs.asList())
                .asSequence()
                .filter { it.isNotEmpty() && it != "[empty]" }
                .map { ParamPackage(it) }
                .filter { it.isAndroidController() && it.get("port", 100) != 100 }
                .distinctBy { it.toDeviceKey() }
                .toList()
            if (devices.isEmpty()) {
                return@forEachIndexed
            }

            val hasCustomMotion = player.motions.any { motion ->
                if (motion.isEmpty() || motion == "[empty]") {
                    return@any false
                }
                ParamPackage(motion).get("engine", "") != "android"
            }
            if (hasCustomMotion) {
                return@forEachIndexed
            }

            // Ignore stale mappings for disconnected controllers so a single connected
            // Joy-Con is used even if the other half is still present in the settings.
            val connectedDevices = devices.filter { it.toDeviceKey() in connectedKeys }
            val availableDevices = connectedDevices.ifEmpty { devices }
            // A connected Joy-Con half always feeds its motion slot, even when the
            // player's button mappings only use the other half (for example after
            // auto-mapping while the style was a single Joy-Con).
            val leftJoyCon =
                availableDevices.firstOrNull { it.toDeviceKey().first == JOYCON_LEFT_GUID }
                    ?: connectedJoyConParam(JOYCON_LEFT_GUID)
            val rightJoyCon =
                availableDevices.firstOrNull { it.toDeviceKey().first == JOYCON_RIGHT_GUID }
                    ?: connectedJoyConParam(JOYCON_RIGHT_GUID)
            val fallback = availableDevices.first()
            val style = NativeInput.getStyleIndex(playerIndex)
            if (style == NpadStyleIndex.None) {
                // HIDCore has not loaded the configured style yet (for example before the game
                // starts); leave the motion slots untouched until onEmulationStarted refreshes us.
                return@forEachIndexed
            }
            val motions = when (style) {
                // Dual Joy-Con exposes both IMUs: slot 0 is left and slot 1 is right.
                NpadStyleIndex.JoyconDual -> arrayOf(
                    (leftJoyCon ?: rightJoyCon ?: fallback).toMotionParam(),
                    (rightJoyCon ?: leftJoyCon ?: fallback).toMotionParam()
                )
                // Joy-Con Left/Right use slot 0/1 respectively in six_axis.cpp. Mirror the
                // active half into both slots so the game always receives its IMU.
                NpadStyleIndex.JoyconLeft -> {
                    val device = leftJoyCon ?: rightJoyCon ?: fallback
                    arrayOf(device.toMotionParam(), device.toMotionParam())
                }
                NpadStyleIndex.JoyconRight -> {
                    val device = rightJoyCon ?: leftJoyCon ?: fallback
                    arrayOf(device.toMotionParam(), device.toMotionParam())
                }
                // Pro Controller, Handheld and other single-IMU styles read slot 0 only.
                // A combined Joy-Con pair presents the right Joy-Con IMU as its primary
                // sensor (same as SDL HIDAPI), so prefer right over left here.
                else -> {
                    val device = rightJoyCon ?: leftJoyCon ?: fallback
                    arrayOf(device.toMotionParam(), device.toMotionParam())
                }
            }
            if (player.motions.contentEquals(motions)) {
                return@forEachIndexed
            }
            player.motions = motions
            changed = true
        }
        if (changed) {
            NativeConfig.setInputSettings(players, true)
            NativeConfig.saveGlobalConfig()
            NativeInput.reloadInputDevices()
        }
        lastMotionStyles = currentMotionStyles()
        refreshPhoneMotionShadowed()
    }

    private fun connectedJoyConParam(guid: String): ParamPackage? =
        androidControllers.values
            .firstOrNull { it.getGUID().lowercase() == guid }
            ?.let { device ->
                ParamPackage().apply {
                    set("engine", "android")
                    set("guid", device.getGUID())
                    set("port", device.getPort())
                }
            }

    private fun currentMotionStyles(): List<Int> =
        (0 until PLAYER_COUNT).map { NativeInput.getStyleIndex(it).int }

    /**
     * HIDCore can pick another Npad style while the game runs (for example when the
     * game's controller applet switches a player to Dual Joy-Con). Re-map the motion
     * sensors when that happens so each Joy-Con half feeds its own slot.
     */
    fun syncMotionMappingsIfStyleChanged() {
        val styles = currentMotionStyles()
        if (styles == lastMotionStyles) {
            return
        }
        lastMotionStyles = styles
        ensureMotionMappings()
    }

    fun startControllerMotion() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return
        }
        controllerMotionActive = true
        if (controllerMotionThread == null) {
            val thread = HandlerThread("KuroControllerMotion").apply { start() }
            controllerMotionThread = thread
            controllerMotionHandler = Handler(thread.looper)
        }
        controllerMotionHandler?.removeCallbacks(motionStyleCheckRunnable)
        controllerMotionHandler?.postDelayed(motionStyleCheckRunnable, MOTION_STYLE_CHECK_MILLIS)
        syncControllerSensors()
    }

    fun stopControllerMotion() {
        controllerMotionActive = false
        controllerMotionHandler?.removeCallbacks(motionStyleCheckRunnable)
        controllerSensorRegistrations.keys.toList().forEach { unregisterControllerSensor(it) }
        controllerMotionThread?.quitSafely()
        controllerMotionThread = null
        controllerMotionHandler = null
        refreshPhoneMotionShadowed()
    }

    /** Restarts manual gyro calibration for every controller with motion sensors. */
    fun recalibrateControllerMotion() {
        controllerSensorRegistrations.values.forEach { it.listener.recalibrateGyro() }
    }

    private fun unregisterControllerSensor(deviceId: Int) {
        controllerSensorRegistrations.remove(deviceId)?.let {
            it.listener.active = false
            it.sensorManager.unregisterListener(it.listener)
        }
    }

    private fun syncControllerSensors() {
        if (!controllerMotionActive) {
            refreshPhoneMotionShadowed()
            return
        }
        val handler = controllerMotionHandler ?: return
        val desired = androidControllers.values
            .filter { it.hasMotionSensors() }
            .associateBy { it.getDeviceId() }

        val staleIds = controllerSensorRegistrations.keys.filter { it !in desired.keys }
        for (deviceId in staleIds) {
            unregisterControllerSensor(deviceId)
        }

        for ((deviceId, controller) in desired) {
            val guid = controller.getGUID()
            val port = controller.getPort()
            val nintendoAxes = controller.getVendorId() == NINTENDO_VENDOR_ID
            val existing = controllerSensorRegistrations[deviceId]
            if (existing != null) {
                if (existing.guid == guid && existing.port == port &&
                    existing.nintendoAxes == nintendoAxes) {
                    continue
                }
                unregisterControllerSensor(deviceId)
            }

            val device = InputDevice.getDevice(deviceId) ?: continue
            val sensorManager = device.sensorManager
            val gyroSensor = findGyroSensor(sensorManager) ?: continue
            val accelSensor = findAccelSensor(sensorManager)
            val listener = ControllerMotionListener(guid, port, nintendoAxes)
            val registered = sensorManager.registerListener(
                listener,
                gyroSensor,
                SensorManager.SENSOR_DELAY_FASTEST,
                0,
                handler
            )
            if (!registered) {
                Log.warning(
                    "[InputHandler] Could not register gyroscope for ${controller.getName()}"
                )
                continue
            }
            if (accelSensor != null) {
                sensorManager.registerListener(
                    listener,
                    accelSensor,
                    SensorManager.SENSOR_DELAY_FASTEST,
                    0,
                    handler
                )
            }
            controllerSensorRegistrations[deviceId] = ControllerSensorRegistration(
                sensorManager,
                listener,
                guid,
                port,
                nintendoAxes
            )
            Log.info(
                "[InputHandler] Motion sensors enabled for ${controller.getName()} " +
                    "(port $port)"
            )
        }
        refreshPhoneMotionShadowed()
    }

    private fun refreshPhoneMotionShadowed() {
        val activeDevices = controllerSensorRegistrations.values
            .map { it.guid.lowercase() to it.port }
            .toSet()
        if (activeDevices.isEmpty()) {
            isPhoneMotionShadowed = false
            return
        }
        val players = NativeConfig.getInputSettings(true)
        isPhoneMotionShadowed = listOf(0, 8).any playerLoop@{ index ->
            val player = players.getOrNull(index) ?: return@playerLoop false
            player.motions.any { motion ->
                if (motion.isEmpty() || motion == "[empty]") {
                    false
                } else {
                    val param = ParamPackage(motion)
                    val engine = param.get("engine", "")
                    if (engine == "android") {
                        (param.get("guid", "").lowercase() to param.get("port", 0)) in
                            activeDevices
                    } else {
                        engine.isNotEmpty()
                    }
                }
            }
        }
    }

    private class ControllerMotionListener(
        private val guid: String,
        private val port: Int,
        private val nintendoAxes: Boolean
    ) : SensorEventListener {
        @Volatile
        var active = true
        private val gyroScale = 1f / (2f * Math.PI.toFloat())
        private val accelScale = 1f / SensorManager.GRAVITY_EARTH
        private val accel = floatArrayOf(0f, 0f, SensorManager.GRAVITY_EARTH)
        private val gyro = FloatArray(3)
        private val gyroRaw = FloatArray(3)
        private val gyroCalibration = GyroCalibration()
        private var lastTimestamp = 0L

        fun recalibrateGyro() {
            gyroCalibration.requestRecalibration()
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (!active) {
                return
            }
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER,
                Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> {
                    if (event.values.size < 3) {
                        return
                    }
                    accel[0] = event.values[0]
                    accel[1] = event.values[1]
                    accel[2] = event.values[2]
                }
                Sensor.TYPE_GYROSCOPE,
                Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> updateGyro(event)
            }
        }

        private fun updateGyro(event: SensorEvent) {
            if (event.values.size < 3) {
                return
            }
            gyroRaw[0] = event.values[0]
            gyroRaw[1] = event.values[1]
            gyroRaw[2] = event.values[2]

            if (!NativeLibrary.isRunning() || NativeLibrary.isPaused()) {
                lastTimestamp = 0L
                if (gyroCalibration.isRecalibrating) {
                    gyroCalibration.apply(gyroRaw, false)
                }
                return
            }
            val accelG = sqrt(
                accel[0] * accel[0] + accel[1] * accel[1] + accel[2] * accel[2]
            ) / SensorManager.GRAVITY_EARTH
            gyroCalibration.apply(
                gyroRaw,
                GyroCalibration.isAtRest(gyroRaw[0], gyroRaw[1], gyroRaw[2], accelG)
            )
            gyro[0] = gyroRaw[0]
            gyro[1] = gyroRaw[1]
            gyro[2] = gyroRaw[2]

            val now = event.timestamp
            if (lastTimestamp == 0L) {
                lastTimestamp = now
                return
            }
            if (now <= lastTimestamp) {
                return
            }
            val deltaTimestamp = ((now - lastTimestamp) / 1000L).coerceIn(1_000L, 100_000L)
            lastTimestamp = now

            // Android reports sensor events in m/s^2 and rad/s. Linux's hid-nintendo driver
            // normalizes the right Joy-Con IMU to the same axes as the left Joy-Con and Pro
            // Controller, and uses a different axis order than generic controllers. Mirror
            // SDL's Android remap before converting to yuzu's g and revolutions/s.
            val gyroX: Float
            val gyroY: Float
            val gyroZ: Float
            val accelX: Float
            val accelY: Float
            val accelZ: Float
            if (nintendoAxes) {
                gyroX = -gyro[1] * gyroScale
                gyroY = gyro[0] * gyroScale
                gyroZ = gyro[2] * gyroScale
                accelX = accel[1] * accelScale
                accelY = -accel[0] * accelScale
                accelZ = -accel[2] * accelScale
            } else {
                gyroX = gyro[0] * gyroScale
                gyroY = -gyro[2] * gyroScale
                gyroZ = gyro[1] * gyroScale
                accelX = -accel[0] * accelScale
                accelY = accel[2] * accelScale
                accelZ = -accel[1] * accelScale
            }

            NativeInput.onGamePadMotionEvent(
                guid,
                port,
                deltaTimestamp,
                gyroX,
                gyroY,
                gyroZ,
                accelX,
                accelY,
                accelZ
            )
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun InputDevice.getGUID(): String = String.format("%016x%016x", productId, vendorId)
}

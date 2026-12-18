package com.switchos.emulator

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.input.InputManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

data class ConnectedControllerInfo(
    val id: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int
)

class ControllerSensorManager(private val context: Context) :
    SensorEventListener,
    InputManager.InputDeviceListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val gyroSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val connectedControllers = mutableStateListOf<ConnectedControllerInfo>()

    var hasGyroHardware by mutableStateOf(gyroSensor != null)
        private set
    var gyroActive by mutableStateOf(false)
        private set
    var gyroX by mutableFloatStateOf(0f)
        private set
    var gyroY by mutableFloatStateOf(0f)
        private set
    var gyroZ by mutableFloatStateOf(0f)
        private set

    private var offsetX = 0f
    private var offsetY = 0f
    private var offsetZ = 0f
    private var rawX = 0f
    private var rawY = 0f
    private var rawZ = 0f

    var hardwareKeyMask by mutableIntStateOf(0)
        private set

    var lastButtonLabel by mutableStateOf("")
        private set

    fun start() {
        refreshControllers()
        inputManager.registerInputDeviceListener(this, null)
        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        inputManager.unregisterInputDeviceListener(this)
        sensorManager.unregisterListener(this)
    }

    fun calibrateGyro() {
        offsetX = rawX
        offsetY = rawY
        offsetZ = rawZ
        gyroX = 0f
        gyroY = 0f
        gyroZ = 0f
    }

    fun refreshControllers() {
        connectedControllers.clear()
        for (deviceId in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(deviceId) ?: continue
            val sources = dev.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isGamepad) {
                connectedControllers.add(
                    ConnectedControllerInfo(
                        id = dev.id,
                        name = dev.name ?: "Mando Inalambrico",
                        vendorId = dev.vendorId,
                        productId = dev.productId
                    )
                )
            }
        }
    }

    fun vibrateTest() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(140, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun readBatteryInfo(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    fun isNetworkOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val sources = event.source
        val fromController = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (sources and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD ||
            (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        if (!fromController) return false

        val chip8Bit = mapKeyCodeToChip8Bit(event.keyCode) ?: return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            hardwareKeyMask = hardwareKeyMask or (1 shl chip8Bit)
            lastButtonLabel = KeyEvent.keyCodeToString(event.keyCode)
        } else if (event.action == KeyEvent.ACTION_UP) {
            hardwareKeyMask = hardwareKeyMask and (1 shl chip8Bit).inv()
        }
        return true
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK) {
            return false
        }
        val axisX = event.getAxisValue(MotionEvent.AXIS_X)
        val axisY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)

        val x = if (abs(hatX) > 0.4f) hatX else axisX
        val y = if (abs(hatY) > 0.4f) hatY else axisY

        var mask = hardwareKeyMask
        val dirBits = (1 shl 2) or (1 shl 4) or (1 shl 6) or (1 shl 8)
        mask = mask and dirBits.inv()
        if (y < -0.45f) mask = mask or (1 shl 2)
        if (y > 0.45f) mask = mask or (1 shl 8)
        if (x < -0.45f) mask = mask or (1 shl 4)
        if (x > 0.45f) mask = mask or (1 shl 6)
        hardwareKeyMask = mask
        return true
    }

    private fun mapKeyCodeToChip8Bit(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x2
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x4
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x6
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x8
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> 0x5
        KeyEvent.KEYCODE_BUTTON_B -> 0x0
        KeyEvent.KEYCODE_BUTTON_X -> 0xA
        KeyEvent.KEYCODE_BUTTON_Y -> 0xB
        KeyEvent.KEYCODE_BUTTON_L1 -> 0x1
        KeyEvent.KEYCODE_BUTTON_R1 -> 0x3
        else -> null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            rawX = event.values[0]
            rawY = event.values[1]
            rawZ = event.values[2]
            gyroX = rawX - offsetX
            gyroY = rawY - offsetY
            gyroZ = rawZ - offsetZ
            gyroActive = true
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onInputDeviceAdded(deviceId: Int) = refreshControllers()
    override fun onInputDeviceRemoved(deviceId: Int) = refreshControllers()
    override fun onInputDeviceChanged(deviceId: Int) = refreshControllers()
}

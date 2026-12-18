// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.kuro.hidprobe

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.OutcomeReceiver
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Minimal, isolated probe for Android 17 QPR1 (API 37.1) HID support.
 *
 * The build SDK does not contain android.hardware.hid.* yet, so all HidManager/HidDevice/Report
 * access is done through reflection. Nothing from Kuro is used or changed.
 */
class MainActivity : Activity() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()

    private lateinit var statusView: TextView
    private lateinit var logView: TextView
    private lateinit var deviceButtonsContainer: LinearLayout
    private val logBuilder = StringBuilder()
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private var hidManager: Any? = null
    private var hidDeviceClass: Class<*>? = null
    private var reportClass: Class<*>? = null
    private var openDevice: Any? = null
    private var openDeviceLabel: String = ""
    private val counterLock = Any()
    private var packetCounter = 0

    private var rumbleActive = false
    private var rumbleEndAt = 0L

    private val rumbleTicker = object : Runnable {
        override fun run() {
            if (!rumbleActive) return
            val device = openDevice
            if (device == null) {
                rumbleActive = false
                logLine("Rumble: dispositivo ya no está abierto; detengo el pulso")
                return
            }
            if (SystemClock.uptimeMillis() >= rumbleEndAt) {
                rumbleActive = false
                logLine("Rumble: fin del pulso (1 s); envío paquete neutral 0x10")
                sendRumbleOnly(device, RUMBLE_NEUTRAL, "0x10 neutral (fin de pulso)")
                return
            }
            sendRumbleOnly(device, RUMBLE_STRONG, "0x10 rumble")
            mainHandler.postDelayed(this, RUMBLE_PERIOD_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        refreshSupport()
    }

    override fun onPause() {
        // Joy-Con rumble packets stop arriving when this Activity pauses. Leave the motor safe.
        if (rumbleActive) {
            rumbleActive = false
            mainHandler.removeCallbacks(rumbleTicker)
            openDevice?.let { sendRumbleOnly(it, RUMBLE_NEUTRAL, "0x10 neutral (onPause)") }
        }
        super.onPause()
    }

    override fun onDestroy() {
        rumbleActive = false
        mainHandler.removeCallbacks(rumbleTicker)
        closeOpenDevice()
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun buildUi() {
        val rootScroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(16, 18, 22))
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
        }
        rootScroll.addView(root, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        root.addView(TextView(this).apply {
            text = "Kuro HID probe"
            textSize = 24f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Sonda aislada para Android 17 QPR1 (API 37.1): HidManager, ACCESS_HID y rumble Joy-Con."
            textSize = 13f
            setTextColor(Color.rgb(190, 198, 210))
            setPadding(0, 4, 0, 14)
        })

        statusView = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(210, 230, 255))
            setBackgroundColor(Color.rgb(28, 32, 40))
            setPadding(16, 12, 16, 12)
            text = "Revisando soporte..."
        }
        root.addView(statusView, matchWidthWithBottomMargin(12))

        root.addView(makeButton("Validar HidManager + ACCESS_HID + Joy-Con") { runValidation() })
        root.addView(makeButton("1. Revisar soporte / permiso") { refreshSupport() })
        root.addView(makeButton("2. Pedir permiso ACCESS_HID") { requestHidPermission() })
        root.addView(makeButton("3. Enumerar HID") { enumerateDevices() })

        deviceButtonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(deviceButtonsContainer, matchWidthWithBottomMargin(8))

        root.addView(makeButton("Probar rumble (0x01 + 0x10, 1 s)") { testRumble() })
        root.addView(makeButton("Enviar neutral (0x10)") { sendNeutralNow() })
        root.addView(makeButton("Cerrar dispositivo") { closeOpenDevice() })

        root.addView(TextView(this).apply {
            text = "Log (también en logcat -s KuroHidProbe)"
            textSize = 13f
            setTextColor(Color.rgb(160, 170, 185))
            setPadding(0, 16, 0, 6)
        })

        logView = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(215, 220, 225))
            setBackgroundColor(Color.rgb(8, 10, 14))
            setPadding(14, 12, 14, 14)
            setTextIsSelectable(true)
            movementMethod = android.text.method.ScrollingMovementMethod()
            minHeight = dp(260)
            text = ""
        }
        root.addView(logView, matchWidthWithBottomMargin(24))

        setContentView(rootScroll)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWidthWithBottomMargin(bottomDp: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply {
        bottomMargin = dp(bottomDp)
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        setOnClickListener { action() }
        layoutParams = matchWidthWithBottomMargin(8)
    }

    private fun refreshSupport() {
        worker.execute {
            val report = StringBuilder()
            report.appendLine("SDK_INT=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE}")
            report.appendLine("display=${Build.DISPLAY}")
            report.appendLine("fingerprint=${Build.FINGERPRINT}")

            val mgrClass = runCatching { Class.forName("android.hardware.hid.HidManager") }.getOrNull()
            val devClass = runCatching { Class.forName("android.hardware.hid.HidDevice") }.getOrNull()
            val repClass = runCatching { Class.forName("android.hardware.hid.Report") }.getOrNull()
            report.appendLine(
                "clases: HidManager=${mgrClass != null} HidDevice=${devClass != null} Report=${repClass != null}"
            )

            val service = runCatching { getSystemService("hid") }.getOrNull()
            report.appendLine("servicio hid=${service?.javaClass?.name ?: "null"}")
            hidManager = service
            hidDeviceClass = devClass
            reportClass = repClass

            val declared = runCatching {
                packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
                    .requestedPermissions?.contains(ACCESS_HID) == true
            }.getOrDefault(false)
            val runtimeGranted = runCatching {
                checkSelfPermission(ACCESS_HID) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            report.appendLine("ACCESS_HID declarado=$declared otorgado=$runtimeGranted")

            if (service != null && mgrClass != null) {
                val canEnumerate = runCatching {
                    val method = mgrClass.getMethod("canEnumerateDevices")
                    invokeMethod(service, method) as? Boolean
                }.getOrElse { error ->
                    report.appendLine("canEnumerateDevices() error: ${describeError(error)}")
                    null
                }
                if (canEnumerate != null) {
                    report.appendLine("canEnumerateDevices()=$canEnumerate")
                }
                val hasGetDevices = mgrClass.methods.any { it.name == "getDevices" }
                report.appendLine("método getDevices presente=$hasGetDevices")
            } else if (service == null) {
                report.appendLine("HidManager no disponible: getSystemService(\"hid\") devolvió null")
            }

            runOnUiThread { statusView.text = report.toString().trimEnd() }
            report.toString().trimEnd().lines().forEach { Log.i(TAG, it) }
        }
    }

    private fun runValidation() {
        worker.execute {
            val lines = mutableListOf<String>()
            var allOk = true

            fun record(ok: Boolean, label: String, detail: String = "") {
                if (!ok) allOk = false
                val suffix = if (detail.isNotBlank()) " -> $detail" else ""
                val line = "[${if (ok) "PASS" else "FAIL"}] $label$suffix"
                lines += line
                logLine("Validación: $line")
            }

            fun info(label: String) {
                val line = "[INFO] $label"
                lines += line
                logLine("Validación: $line")
            }

            val mgrClass = runCatching { Class.forName("android.hardware.hid.HidManager") }.getOrNull()
            val devClass = runCatching { Class.forName("android.hardware.hid.HidDevice") }.getOrNull()
            val repClass = runCatching { Class.forName("android.hardware.hid.Report") }.getOrNull()
            hidDeviceClass = devClass
            reportClass = repClass
            info("SDK_INT=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE} display=${Build.DISPLAY}")
            record(
                mgrClass != null && devClass != null && repClass != null,
                "clases API 37.1",
                "HidManager=${mgrClass != null} HidDevice=${devClass != null} Report=${repClass != null}"
            )

            val service = runCatching { getSystemService("hid") }.getOrNull()
            hidManager = service
            record(
                service != null,
                "servicio HID",
                service?.javaClass?.name ?: "getSystemService(\"hid\")=null"
            )

            val declared = runCatching {
                packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
                    .requestedPermissions?.contains(ACCESS_HID) == true
            }.getOrDefault(false)
            record(declared, "ACCESS_HID declarado en el manifiesto")
            val runtimeGranted = runCatching {
                checkSelfPermission(ACCESS_HID) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            info(
                "ACCESS_HID runtime=${if (runtimeGranted) "GRANTED" else "DENIED"} " +
                    "(con internal|appop puede requerir diálogo o appops)"
            )

            if (service == null || mgrClass == null) {
                finishValidation(lines, false, "faltan servicio o clases HID; no se puede seguir")
                return@execute
            }

            val canEnumerate = runCatching {
                invokeMethod(service, mgrClass.getMethod("canEnumerateDevices")) as? Boolean
            }
            val canEnumerateValue = canEnumerate.getOrNull()
            record(
                canEnumerateValue == true,
                "canEnumerateDevices()==true",
                canEnumerate.exceptionOrNull()?.let { describeError(it) } ?: "resultado=$canEnumerateValue"
            )
            if (canEnumerateValue != true) {
                finishValidation(
                    lines,
                    false,
                    "sin permiso efectivo; tocá 2. Pedir permiso ACCESS_HID o usá ADB y reintentá"
                )
                return@execute
            }

            val devicesResult = runCatching {
                val method = findMethod(service.javaClass, "getDevices", 0)
                    ?: error("método getDevices() no encontrado")
                invokeMethod(service, method) as? List<*>
                    ?: error("getDevices() no devolvió List")
            }
            val devices = devicesResult.getOrNull()
            record(
                devices != null,
                "getDevices() en hilo trabajador",
                devices?.let { "${it.size} dispositivo(s) HID" }
                    ?: describeError(devicesResult.exceptionOrNull()!!)
            )
            if (devices == null) {
                finishValidation(lines, false, "getDevices() falló; ver el error arriba")
                return@execute
            }

            devices.forEachIndexed { index, device ->
                if (device == null) {
                    logLine("Validación: HID[$index] null")
                } else {
                    logLine("Validación: ${describeDevice(index, device).trimStart()}")
                }
            }

            val joycons = devices.filterNotNull().filter { device ->
                val vendor = getInt(device, "getVendorId")
                val product = getInt(device, "getProductId")
                vendor == 0x057E && (product == 0x2006 || product == 0x2007)
            }
            record(
                joycons.isNotEmpty(),
                "Joy-Con 0x057E:0x2006/0x2007 detectado",
                "encontrados=${joycons.size}"
            )
            if (joycons.isNotEmpty()) {
                val bluetoothJoycons = joycons.filter { getInt(it, "getTransport") == 5 }
                record(
                    bluetoothJoycons.isNotEmpty(),
                    "Joy-Con por Bluetooth (transport=5)",
                    "bluetooth=${bluetoothJoycons.size}/${joycons.size}"
                )
                runOnUiThread { showDeviceButtons(joycons) }
            }

            finishValidation(
                lines,
                allOk,
                if (allOk) "listo; ya se pueden abrir los Joy-Con con los botones de abajo"
                else "revisá los FAIL; corregí permiso o conexión y reintentá"
            )
        }
    }

    private fun finishValidation(lines: List<String>, ok: Boolean, note: String) {
        val summary = buildString {
            appendLine("RESULTADO VALIDACIÓN: ${if (ok) "PASS" else "FAIL"}")
            appendLine(note)
            lines.forEach { appendLine(it) }
        }.trimEnd()
        runOnUiThread { statusView.text = summary }
        logLine("Validación: RESULTADO ${if (ok) "PASS" else "FAIL"} ($note)")
    }

    private fun requestHidPermission() {
        logLine("Solicitando permiso runtime $ACCESS_HID...")
        runCatching {
            requestPermissions(arrayOf(ACCESS_HID), REQUEST_HID_PERMISSION)
        }.onFailure { error ->
            logLine("requestPermissions falló: ${describeError(error)}")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_HID_PERMISSION) {
            val result = grantResults.firstOrNull()
            val text = when (result) {
                PackageManager.PERMISSION_GRANTED -> "GRANTED"
                PackageManager.PERMISSION_DENIED -> "DENIED"
                else -> "sin resultado ($result)"
            }
            logLine("Resultado ACCESS_HID: $text")
            refreshSupport()
        }
    }

    private fun enumerateDevices() {
        worker.execute {
            val service = hidManager ?: runCatching { getSystemService("hid") }.getOrNull()
            if (service == null) {
                logLine("Enumerar: getSystemService(\"hid\") es null")
                return@execute
            }
            hidManager = service

            val canEnumerate = runCatching {
                invokeMethod(service, service.javaClass.getMethod("canEnumerateDevices")) as? Boolean
            }.getOrEarlier { error ->
                logLine("Enumerar: canEnumerateDevices() falló: ${describeError(error)}")
                return@execute
            }
            logLine("Enumerar: canEnumerateDevices()=$canEnumerate")
            if (canEnumerate != true) {
                logLine("Enumerar: sin permiso o sin implementación HID completa; probá Pedir permiso / ADB")
                return@execute
            }

            val devices = runCatching {
                val method = findMethod(service.javaClass, "getDevices", 0)
                    ?: error("método getDevices() no encontrado")
                invokeMethod(service, method) as? List<*>
                    ?: error("getDevices() no devolvió List")
            }.getOrElse { error ->
                logLine("Enumerar: getDevices() falló en hilo trabajador: ${describeError(error)}")
                return@execute
            }

            logLine("Enumerar: ${devices.size} dispositivo(s) HID")
            devices.forEachIndexed { index, device ->
                if (device == null) {
                    logLine("  [$index] null")
                } else {
                    val line = describeDevice(index, device)
                    logLine(line)
                }
            }

            val nintendoDevices = devices.filterNotNull().filter { isNintendo(it) }
            if (nintendoDevices.isEmpty()) {
                logLine("Enumerar: no hay dispositivos Nintendo vendor 0x057E (Joy-Con 0x2006/0x2007)")
            } else {
                nintendoDevices.forEach { device ->
                    val product = getInt(device, "getProductId")
                    val kind = when (product) {
                        0x2006 -> "Joy-Con izquierdo"
                        0x2007 -> "Joy-Con derecho"
                        0x2009 -> "Pro Controller"
                        else -> "Nintendo"
                    }
                    logLine("  -> $kind listo para abrir (product=0x%04X)".format((product ?: -1) and 0xFFFF))
                }
            }
            runOnUiThread { showDeviceButtons(nintendoDevices) }
        }
    }

    private fun showDeviceButtons(devices: List<Any>) {
        deviceButtonsContainer.removeAllViews()
        if (devices.isEmpty()) {
            deviceButtonsContainer.addView(TextView(this).apply {
                text = "Sin dispositivos Nintendo 0x057E visibles. Emparejá un Joy-Con y reintentá."
                textSize = 13f
                setTextColor(Color.rgb(255, 190, 140))
                setPadding(0, 4, 0, 4)
            })
            return
        }
        devices.forEach { device ->
            val vendor = getInt(device, "getVendorId") ?: -1
            val product = getInt(device, "getProductId") ?: -1
            val name = getString(device, "getName") ?: "HID"
            val label = "Abrir $name (0x%04X:0x%04X)".format(
                (vendor and 0xFFFF), (product and 0xFFFF)
            )
            deviceButtonsContainer.addView(makeButton(label) {
                openHidDevice(device, label)
            })
        }
    }

    private fun openHidDevice(device: Any, label: String) {
        if (openDevice != null) {
            logLine("Ya hay un dispositivo abierto: $openDeviceLabel; cerralo primero")
            return
        }
        val method = findMethod(device.javaClass, "open", 2)
        if (method == null) {
            logLine("Abrir: método open(Executor, OutcomeReceiver) no encontrado en ${device.javaClass.name}")
            return
        }
        logLine("Abriendo $label ...")
        val callback = object : OutcomeReceiver<Any?, Exception> {
            override fun onResult(result: Any?) {
                openDevice = result ?: device
                openDeviceLabel = label
                val isOpen = runCatching {
                    invokeMethod(openDevice!!, openDevice!!.javaClass.getMethod("isOpen")) as? Boolean
                }.getOrNull()
                logLine("open() OK: $label isOpen=$isOpen")
                runOnUiThread {
                    // Nothing else to toggle: buttons validate state themselves.
                }
            }

            override fun onError(error: Exception) {
                logLine("open() ERROR: ${describeError(error)}")
            }
        }
        runCatching {
            invokeMethod(device, method, mainExecutor, callback)
        }.onFailure { error ->
            logLine("open() invocación falló: ${describeError(error)}")
        }
    }

    private fun sendEnableRumble(device: Any, onDone: (Boolean) -> Unit) {
        // OutputReport::RUMBLE_AND_SUBCMD = 0x01.
        // Wire packet: [id=0x01][counter][rumble 8B][subcmd=0x48][data=0x01][rest zeros] = 49 B.
        // Report(int reportId, ByteBuffer data) carries the 48 bytes after the report ID.
        val payload = ByteArray(48)
        payload[0] = nextCounter().toByte()
        RUMBLE_NEUTRAL.copyInto(payload, destinationOffset = 1)
        payload[9] = 0x48 // SubCommand::ENABLE_VIBRATION
        payload[10] = 0x01 // enable
        sendOutputReport(device, 0x01, payload, "ENABLE_VIBRATION 0x01 (0x48 0x01)") { ok ->
            onDone(ok)
        }
    }

    private fun sendRumbleOnly(device: Any, rumble: ByteArray, label: String) {
        // OutputReport::RUMBLE_ONLY = 0x10.
        // Wire packet: [id=0x10][counter][rumble 8B] = 10 B.
        val payload = ByteArray(9)
        payload[0] = nextCounter().toByte()
        rumble.copyInto(payload, destinationOffset = 1)
        sendOutputReport(device, 0x10, payload, label)
    }

    private fun sendOutputReport(
        device: Any,
        reportId: Int,
        payload: ByteArray,
        label: String,
        onDone: ((Boolean) -> Unit)? = null
    ) {
        val repClass = reportClass
            ?: runCatching { Class.forName("android.hardware.hid.Report") }.getOrNull()?.also {
                reportClass = it
            }
        if (repClass == null) {
            logLine("$label: clase android.hardware.hid.Report no disponible")
            onDone?.invoke(false)
            return
        }
        val report = runCatching {
            val ctor = repClass.getConstructor(Int::class.javaPrimitiveType!!, ByteBuffer::class.java)
            ctor.newInstance(reportId, ByteBuffer.wrap(payload))
        }.getOrElse { error ->
            logLine("$label: no se pudo construir Report: ${describeError(error)}")
            onDone?.invoke(false)
            return
        }
        val method = device.javaClass.methods.firstOrNull {
            it.name == "sendOutputReport" && it.parameterTypes.size == 3
        }
        if (method == null) {
            logLine("$label: método sendOutputReport(Report, Executor, OutcomeReceiver) no encontrado")
            onDone?.invoke(false)
            return
        }
        val hex = payload.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        val callback = object : OutcomeReceiver<Void?, Exception> {
            override fun onResult(result: Void?) {
                logLine("$label OK -> reportId=0x%02X data=[%s]".format(reportId, hex))
                onDone?.invoke(true)
            }

            override fun onError(error: Exception) {
                logLine("$label ERROR reportId=0x%02X data=[%s] -> ${describeError(error)}".format(reportId, hex))
                onDone?.invoke(false)
            }
        }
        runCatching {
            invokeMethod(device, method, report, mainExecutor, callback)
        }.onFailure { error ->
            logLine("$label invocación falló: ${describeError(error)}")
            onDone?.invoke(false)
        }
    }

    private fun testRumble() {
        val device = openDevice
        if (device == null) {
            logLine("Rumble: no hay dispositivo abierto; primero enumerá y abrí un Joy-Con")
            return
        }
        rumbleActive = false
        mainHandler.removeCallbacks(rumbleTicker)
        logLine("Rumble: enviando habilitación 0x01 (subcmd 0x48 0x01)...")
        sendEnableRumble(device) { ok ->
            if (!ok) {
                logLine("Rumble: habilitación falló; no inicio el pulso")
                return@sendEnableRumble
            }
            if (openDevice !== device) {
                logLine("Rumble: el dispositivo cambió durante la habilitación; no inicio el pulso")
                return@sendEnableRumble
            }
            rumbleActive = true
            rumbleEndAt = SystemClock.uptimeMillis() + 1000L
            logLine(
                "Rumble: pulso de 1 s a ${(1000L / RUMBLE_PERIOD_MS)} Hz con data=[%s]".format(
                    RUMBLE_STRONG.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
                )
            )
            mainHandler.removeCallbacks(rumbleTicker)
            mainHandler.post(rumbleTicker)
        }
    }

    private fun sendNeutralNow() {
        rumbleActive = false
        mainHandler.removeCallbacks(rumbleTicker)
        val device = openDevice
        if (device == null) {
            logLine("Neutral: no hay dispositivo abierto")
            return
        }
        sendRumbleOnly(device, RUMBLE_NEUTRAL, "0x10 neutral")
    }

    private fun closeOpenDevice() {
        rumbleActive = false
        mainHandler.removeCallbacks(rumbleTicker)
        val device = openDevice ?: return
        openDevice = null
        val label = openDeviceLabel
        openDeviceLabel = ""
        runCatching {
            device.javaClass.getMethod("close").invoke(device)
        }.onSuccess {
            logLine("close(): OK ($label)")
        }.onFailure { error ->
            logLine("close(): ERROR (${describeError(error)})")
        }
    }

    private fun nextCounter(): Int = synchronized(counterLock) {
        packetCounter = (packetCounter + 1) and 0x0F
        packetCounter
    }

    private fun describeDevice(index: Int, device: Any): String {
        val vendor = getInt(device, "getVendorId")
        val product = getInt(device, "getProductId")
        val transport = getInt(device, "getTransport")
        val name = getString(device, "getName") ?: "?"
        val uniqueId = getString(device, "getUniqueId") ?: "?"
        val physicalAddress = getString(device, "getPhysicalAddress") ?: "?"
        val isOpen = getBool(device, "isOpen")
        val descriptorSize = runCatching {
            val descriptor = invokeMethod(device, device.javaClass.getMethod("getReportDescriptor"))
            (descriptor as? ByteArray)?.size ?: (descriptor as? ByteBuffer)?.remaining()
        }.getOrNull()
        val kind = when {
            vendor == 0x057E && product == 0x2006 -> "JOYCON_L"
            vendor == 0x057E && product == 0x2007 -> "JOYCON_R"
            vendor == 0x057E -> "NINTENDO"
            else -> "HID"
        }
        return ("  [$index] $kind name=\"$name\" vendor=0x%04X product=0x%04X transport=%d(%s) " +
                "uniqueId=$uniqueId phys=$physicalAddress descriptor=%sB open=%s").format(
            (vendor ?: -1) and 0xFFFF,
            (product ?: -1) and 0xFFFF,
            transport ?: -1,
            transportName(transport),
            descriptorSize?.toString() ?: "?",
            isOpen?.toString() ?: "?"
        )
    }

    private fun transportName(transport: Int?): String = when (transport) {
        3 -> "USB"
        5 -> "Bluetooth"
        else -> "otro"
    }

    private fun isNintendo(device: Any): Boolean = getInt(device, "getVendorId") == 0x057E

    private fun getInt(device: Any, methodName: String): Int? = runCatching {
        val method = device.javaClass.getMethod(methodName)
        (invokeMethod(device, method) as? Number)?.toInt()
    }.getOrNull()

    private fun getString(device: Any, methodName: String): String? = runCatching {
        val method = device.javaClass.getMethod(methodName)
        invokeMethod(device, method) as? String
    }.getOrNull()

    private fun getBool(device: Any, methodName: String): Boolean? = runCatching {
        val method = device.javaClass.getMethod(methodName)
        invokeMethod(device, method) as? Boolean
    }.getOrNull()

    private fun findMethod(cls: Class<*>, name: String, parameterCount: Int): Method? =
        cls.methods.firstOrNull { it.name == name && it.parameterTypes.size == parameterCount }

    private fun invokeMethod(target: Any, method: Method, vararg args: Any?): Any? {
        return try {
            method.invoke(target, *args)
        } catch (error: InvocationTargetException) {
            throw error.targetException
        }
    }

    private fun describeError(error: Throwable): String {
        val cause = if (error is InvocationTargetException) error.targetException else error
        val message = cause.message?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""
        return "${cause.javaClass.name}$message"
    }

    private fun logLine(message: String) {
        Log.i(TAG, message)
        val line = "${timeFormat.format(Date())} $message\n"
        if (Looper.myLooper() == Looper.getMainLooper()) {
            appendLog(line)
        } else {
            runOnUiThread { appendLog(line) }
        }
    }

    private fun appendLog(line: String) {
        logBuilder.append(line)
        if (::logView.isInitialized) {
            logView.text = logBuilder.toString()
        }
    }

    // Kotlin's Result has no getOrElse-with-early-return that logs while preserving type; this
    // small helper keeps enumeration failures non-fatal.
    private inline fun <T> Result<T>.getOrEarlier(onFailure: (Throwable) -> Unit): T? {
        return if (isSuccess) getOrThrow() else {
            onFailure(exceptionOrNull()!!)
            null
        }
    }

    companion object {
        private const val TAG = "KuroHidProbe"
        private const val ACCESS_HID = "android.permission.ACCESS_HID"
        private const val REQUEST_HID_PERMISSION = 0x4849
        private const val RUMBLE_PERIOD_MS = 50L

        // Same neutral packet as Kuro's joycon_types.h DefaultVibrationBuffer.
        private val RUMBLE_NEUTRAL = byteArrayOf(
            0x00, 0x01, 0x40, 0x40, 0x00, 0x01, 0x40, 0x40
        )

        // 160 Hz high band + 80 Hz low band, amplitude 0.5 each, duplicated for both Joy-Con halves.
        // Derived from vendor/eden/src/input_common/helpers/joycon_protocol/rumble.cpp.
        private val RUMBLE_STRONG = byteArrayOf(
            0x80.toByte(), 0x88.toByte(), 0x20, 0x62,
            0x80.toByte(), 0x88.toByte(), 0x20, 0x62
        )
    }
}

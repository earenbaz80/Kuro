// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.Manifest
import android.content.Context
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.utils.BluetoothConnectPermission
import org.yuzu.yuzu_emu.utils.ThemeHelper

class ControllerTestActivity : AppCompatActivity() {
    private val activityStarted = mutableStateOf(false)
    private val bluetoothPermissionGranted = mutableStateOf(false)
    private val bluetoothPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            bluetoothPermissionGranted.value = granted
        }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(YuzuApplication.applyLanguage(base))
    }

    override fun onStart() {
        super.onStart()
        activityStarted.value = true
    }

    override fun onStop() {
        activityStarted.value = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        bluetoothPermissionGranted.value = BluetoothConnectPermission.isGranted(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setTheme(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val content = ComposeView(this).apply {
            setContent {
                ControllerTestScreen(
                    active = activityStarted.value,
                    bluetoothPermissionGranted = bluetoothPermissionGranted.value,
                    onRequestBluetoothPermission = {
                        if (!bluetoothPermissionGranted.value) {
                            bluetoothPermissionLauncher.launch(
                                Manifest.permission.BLUETOOTH_CONNECT
                            )
                        }
                    },
                    onBack = { finish() }
                )
            }
        }
        setContentView(content)
    }
}

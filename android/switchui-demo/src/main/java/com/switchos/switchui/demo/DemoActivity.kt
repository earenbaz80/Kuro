// SPDX-FileCopyrightText: Copyright 2026 SwitchOS UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui.demo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.switchos.switchui.SwitchGame
import com.switchos.switchui.SwitchHomeScreen
import com.switchos.switchui.SwitchLanguage
import com.switchos.switchui.SwitchSettingsScreen
import com.switchos.switchui.SwitchStatus
import com.switchos.switchui.SwitchSystemInfo
import com.switchos.switchui.SwitchThemeMode
import com.switchos.switchui.paletteFor
import java.io.File
import java.io.FileOutputStream

/**
 * Host for the screenshots. It mounts the real screens from `:switchui` with sample data.
 *
 * Extras:
 * - `theme`: "light" or "dark"
 * - `screen`: "home" or "settings"
 * - `lang`: "es" or "en"
 */
class DemoActivity : ComponentActivity() {

    private val sampleGames = listOf(
        SwitchGame(
            id = "1",
            title = "Aurora Drift",
            format = "NSP",
            titleId = "0100A1B2C3D40000",
            lastPlayed = 3
        ),
        SwitchGame(
            id = "2",
            title = "Pixel Raid II",
            format = "XCI",
            titleId = "0100B2C3D4E50000",
            lastPlayed = 5
        ),
        SwitchGame(
            id = "3",
            title = "Hollow Peak",
            format = "NSP",
            titleId = "0100C3D4E5F60000",
            lastPlayed = 1
        ),
        SwitchGame(id = "4", title = "Star Forge", format = "NRO", lastPlayed = 4),
        SwitchGame(id = "5", title = "Neon Snake", format = "NRO", lastPlayed = 2)
    )

    private val sampleStatus = SwitchStatus(
        time = "21:47",
        batteryPercent = 87,
        charging = false,
        online = true,
        controllerCount = 2
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The emulator's screencap fails on this host (DMA readback assertion), so the app
        // draws its own window into a PNG when the caller asks for it.
        val savePng = intent.getBooleanExtra("save", false)
        val pngName = intent.getStringExtra("name") ?: "switchui.png"
        if (savePng) {
            window.decorView.postDelayed({
                runCatching {
                    val view = window.decorView
                    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    val file = File(filesDir, pngName)
                    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    Log.i("switchui", "saved ${file.absolutePath} ${view.width}x${view.height}")
                }.onFailure { Log.e("switchui", "save failed", it) }
            }, 2000)
        }

        val startDark = intent.getStringExtra("theme") == "dark"
        val startSettings = intent.getStringExtra("screen") == "settings"
        val lang = if (intent.getStringExtra("lang") == "en") SwitchLanguage.EN else SwitchLanguage.ES

        setContent {
            var themeMode by remember {
                mutableStateOf(if (startDark) SwitchThemeMode.DARK else SwitchThemeMode.LIGHT)
            }
            var showSettings by remember { mutableStateOf(startSettings) }

            // Keep the screens clear of the system bars, and paint the inset area with the
            // same palette so the capture has no stray strip.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(paletteFor(themeMode).background)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
            if (showSettings) {
                SwitchSettingsScreen(
                    themeMode = themeMode,
                    lang = lang,
                    system = SwitchSystemInfo(
                        coreName = "Kuro",
                        coreVersion = "0.2.1",
                        firmware = "22.1.0"
                    ),
                    onSetTheme = { themeMode = it },
                    onSetLang = { },
                    onBack = { showSettings = false },
                    onOpenEmulationSettings = { }
                )
            } else {
                SwitchHomeScreen(
                    games = sampleGames,
                    status = sampleStatus,
                    themeMode = themeMode,
                    lang = lang,
                    onLaunchGame = { },
                    onOpenControllers = { },
                    onOpenSettings = { showSettings = true },
                    onRequestGames = { }
                )
            }
            }
        }
    }
}

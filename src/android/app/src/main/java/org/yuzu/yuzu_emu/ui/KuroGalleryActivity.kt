// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.utils.ThemeHelper

class KuroGalleryActivity : AppCompatActivity() {
    private val images = mutableStateOf<List<KuroGalleryImage>>(emptyList())
    private val loading = mutableStateOf(true)
    private val permissionGranted = mutableStateOf(true)

    private val galleryPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted.value = granted
            refresh()
        }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(YuzuApplication.applyLanguage(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setTheme(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val granted = hasGalleryPermission()
        permissionGranted.value = granted
        setContentView(ComposeView(this).apply {
            setContent {
                KuroGalleryScreen(
                    images = images.value,
                    loading = loading.value,
                    permissionGranted = permissionGranted.value,
                    onRequestPermission = { requestGalleryPermission() },
                    onRefresh = { refresh() },
                    onBack = { finish() }
                )
            }
        })
        if (!granted) {
            requestGalleryPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        permissionGranted.value = hasGalleryPermission()
        refresh()
    }

    private fun hasGalleryPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, galleryPermission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestGalleryPermission() {
        if (hasGalleryPermission()) {
            permissionGranted.value = true
            refresh()
            return
        }
        permissionLauncher.launch(galleryPermission)
    }

    private fun refresh() {
        loading.value = true
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                loadKuroGalleryImages(applicationContext)
            }
            images.value = loaded
            loading.value = false
        }
    }
}

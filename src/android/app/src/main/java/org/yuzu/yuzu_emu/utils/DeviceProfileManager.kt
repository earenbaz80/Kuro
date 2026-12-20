// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.content.Context
import android.os.Build
import org.yuzu.yuzu_emu.features.settings.model.BooleanSetting
import org.yuzu.yuzu_emu.features.settings.model.IntSetting
import java.io.File
import java.util.Locale
import kotlin.math.ceil

enum class DeviceProfile(val prefValue: String) {
    PERFORMANCE("performance"),
    BALANCED("balanced"),
    QUALITY("quality");
}

enum class DeviceProfileMode(val prefValue: String) {
    AUTO("auto"),
    PERFORMANCE("performance"),
    BALANCED("balanced"),
    QUALITY("quality");

    fun toProfile(): DeviceProfile? = when (this) {
        AUTO -> null
        PERFORMANCE -> DeviceProfile.PERFORMANCE
        BALANCED -> DeviceProfile.BALANCED
        QUALITY -> DeviceProfile.QUALITY
    }

    companion object {
        fun fromPref(value: String?): DeviceProfileMode? =
            entries.firstOrNull { it.prefValue == value }
    }
}

data class DeviceProfilePreset(
    val profile: DeviceProfile,
    val resolution: Int,
    val gpuAccuracy: Int,
    val antiAliasing: Int,
    val scalingFilter: Int,
    val vsync: Int,
    val asyncShaders: Boolean,
    val asyncGpuEmulation: Boolean,
    val diskShaderCache: Boolean,
    val handheldMode: Boolean
)

/**
 * Picks safe graphics settings from the device hardware and applies them to the
 * global config. Automatic mode applies one profile per device, so manual tweaks
 * made later in the graphics settings are not overwritten on every launch.
 */
object DeviceProfileManager {
    private const val PREFS = "switchui"
    private const val KEY_MODE = "device_profile_mode"
    private const val KEY_AUTO_DEVICE = "device_profile_auto_device"
    private const val KEY_AUTO_PROFILE = "device_profile_auto_profile"

    private val FLAGSHIP_SOC_PATTERNS = listOf(
        Regex("SM8\\d{3}"),
        Regex("MT69\\d{2}"),
        Regex("S5E99\\d{2}"),
        Regex("TENSOR\\s+G[3-9]"),
        Regex("KIRIN\\s*9\\d{3}"),
        Regex("XRING\\s*O?1")
    )

    fun currentMode(context: Context): DeviceProfileMode? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return DeviceProfileMode.fromPref(prefs.getString(KEY_MODE, null))
    }

    private fun roundedRamGb(): Int =
        ceil(MemoryUtil.totalMemory / MemoryUtil.Gb).toInt()

    fun detectProfile(): DeviceProfile {
        val ramGb = roundedRamGb()
        val soc = buildString {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                append(Build.SOC_MANUFACTURER).append(' ').append(Build.SOC_MODEL).append(' ')
            }
            append(Build.HARDWARE).append(' ').append(Build.BOARD).append(' ').append(Build.DEVICE)
        }.uppercase(Locale.ROOT)
        val flagship = FLAGSHIP_SOC_PATTERNS.any { it.containsMatchIn(soc) }
        return when {
            ramGb < 8 -> DeviceProfile.PERFORMANCE
            ramGb >= 12 && flagship -> DeviceProfile.QUALITY
            else -> DeviceProfile.BALANCED
        }
    }

    fun deviceSignature(): String {
        val ramGb = roundedRamGb()
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL
        } else {
            Build.HARDWARE
        }
        return listOf(
            Build.MANUFACTURER,
            Build.MODEL,
            Build.DEVICE,
            soc,
            String.format(Locale.ROOT, "%.1f", ramGb.toFloat())
        ).joinToString("|")
    }

    fun presetFor(profile: DeviceProfile): DeviceProfilePreset = when (profile) {
        DeviceProfile.PERFORMANCE -> DeviceProfilePreset(
            profile = profile,
            resolution = 2, // 0.75X
            gpuAccuracy = 0, // Fast
            antiAliasing = 0, // None
            scalingFilter = 0, // Nearest neighbor
            vsync = 2, // FIFO
            asyncShaders = true,
            asyncGpuEmulation = true,
            diskShaderCache = true,
            handheldMode = true
        )
        DeviceProfile.BALANCED -> DeviceProfilePreset(
            profile = profile,
            resolution = 3, // 1X
            gpuAccuracy = 0, // Fast
            antiAliasing = 0, // None
            scalingFilter = 1, // Bilinear
            vsync = 2, // FIFO
            asyncShaders = true,
            asyncGpuEmulation = true,
            diskShaderCache = true,
            handheldMode = true
        )
        DeviceProfile.QUALITY -> DeviceProfilePreset(
            profile = profile,
            resolution = 5, // 1.5X
            gpuAccuracy = 1, // Accurate
            antiAliasing = 1, // FXAA
            scalingFilter = 6, // FSR
            vsync = 2, // FIFO
            asyncShaders = false,
            asyncGpuEmulation = true,
            diskShaderCache = true,
            handheldMode = true
        )
    }

    fun applyProfile(profile: DeviceProfile) {
        val preset = presetFor(profile)
        IntSetting.RENDERER_RESOLUTION.setInt(preset.resolution)
        IntSetting.RENDERER_ACCURACY.setInt(preset.gpuAccuracy)
        IntSetting.RENDERER_ANTI_ALIASING.setInt(preset.antiAliasing)
        IntSetting.RENDERER_SCALING_FILTER.setInt(preset.scalingFilter)
        IntSetting.RENDERER_VSYNC.setInt(preset.vsync)
        BooleanSetting.RENDERER_ASYNCHRONOUS_SHADERS.setBoolean(preset.asyncShaders)
        BooleanSetting.RENDERER_ASYNCHRONOUS_GPU_EMULATION.setBoolean(preset.asyncGpuEmulation)
        BooleanSetting.RENDERER_USE_DISK_SHADER_CACHE.setBoolean(preset.diskShaderCache)
        BooleanSetting.USE_DOCKED_MODE.setBoolean(!preset.handheldMode)
        NativeConfig.saveGlobalConfig()
        Log.info("[DeviceProfile] Applied ${profile.prefValue}: resolution=${preset.resolution}, " +
            "gpu=${preset.gpuAccuracy}, aa=${preset.antiAliasing}, " +
            "filter=${preset.scalingFilter}, asyncShaders=${preset.asyncShaders}, " +
            "asyncGpu=${preset.asyncGpuEmulation}")
    }

    /** Applies the selected mode now and saves it for later launches. */
    fun selectMode(context: Context, mode: DeviceProfileMode): DeviceProfile {
        val profile = mode.toProfile() ?: detectProfile()
        applyProfile(profile)
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, mode.prefValue)
        if (mode == DeviceProfileMode.AUTO) {
            editor.putString(KEY_AUTO_DEVICE, deviceSignature())
            editor.putString(KEY_AUTO_PROFILE, profile.prefValue)
        }
        editor.apply()
        return profile
    }

    /**
     * True only before this install has saved any Kuro preferences or a native config.
     * Must be called before YuzuApplication initializes directories and migrations.
     */
    fun isFreshInstall(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.all.isNotEmpty()) {
            return false
        }
        val configFile = context.getExternalFilesDir(null)?.let {
            File(it, "config/config.ini")
        }
        return configFile?.exists() != true
    }

    /**
     * Applies the automatic profile only on a fresh install. Existing installs keep their
     * current graphics settings until the user explicitly chooses Automatic in the UI.
     */
    fun applyAutoIfNeeded(context: Context, isFreshInstall: Boolean): DeviceProfile? {
        if (!isFreshInstall) {
            return null
        }
        val mode = currentMode(context)
        if (mode != null && mode != DeviceProfileMode.AUTO) {
            return null
        }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val signature = deviceSignature()
        if (prefs.getString(KEY_AUTO_DEVICE, null) == signature) {
            return null
        }
        val profile = detectProfile()
        applyProfile(profile)
        prefs.edit()
            .putString(KEY_MODE, DeviceProfileMode.AUTO.prefValue)
            .putString(KEY_AUTO_DEVICE, signature)
            .putString(KEY_AUTO_PROFILE, profile.prefValue)
            .apply()
        return profile
    }
}

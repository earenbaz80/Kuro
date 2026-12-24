// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.overlay

import android.content.Context
import kotlin.math.min
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.features.settings.model.AbstractIntSetting
import org.yuzu.yuzu_emu.overlay.model.OverlayControl
import org.yuzu.yuzu_emu.overlay.model.OverlayControlData
import org.yuzu.yuzu_emu.overlay.model.OverlayLayout
import org.yuzu.yuzu_emu.utils.NativeConfig

/**
 * Manages on-screen controller layout profiles, their default control sizes and
 * optional mapping of the phone volume keys to shoulder buttons.
 */
object OverlayProfileManager {
    enum class Profile(val value: Int, val labelRes: Int) {
        JOYCON(0, R.string.overlay_profile_joycon),
        PRO(1, R.string.overlay_profile_pro),
        XBOX(2, R.string.overlay_profile_xbox),
        NEON(3, R.string.overlay_profile_neon);

        companion object {
            fun fromValue(value: Int): Profile =
                entries.firstOrNull { it.value == value } ?: JOYCON
        }
    }

    enum class VolumeKeys(val value: Int) {
        OFF(0),
        LR(1),
        ZLZR(2);

        companion object {
            fun fromValue(value: Int): VolumeKeys =
                entries.firstOrNull { it.value == value } ?: OFF
        }
    }

    private const val PREFS_NAME = "kuro_overlay_preferences"
    private const val KEY_PROFILE = "profile"
    private const val KEY_VOLUME_KEYS = "volume_keys"
    private const val KEY_LAYOUT_MIGRATED = "layout_migrated_v2"
    private const val KEY_PROFILE_SETTING = "kuro_overlay_profile"
    private const val KEY_VOLUME_KEYS_SETTING = "kuro_overlay_volume_keys"

    private data class Spec(
        val enabled: Boolean,
        val baseScale: Float,
        val landscape: Pair<Double, Double>,
        val portrait: Pair<Double, Double>,
        val foldable: Pair<Double, Double> = landscape
    )

    private fun p(x: Double, y: Double): Pair<Double, Double> = Pair(x, y)

    private fun spec(
        enabled: Boolean,
        baseScale: Float,
        landscape: Pair<Double, Double>,
        portrait: Pair<Double, Double>,
        foldable: Pair<Double, Double> = landscape
    ): Spec = Spec(enabled, baseScale, landscape, portrait, foldable)

    private val joyconSpecs: Map<String, Spec> = mapOf(
        OverlayControl.BUTTON_A.id to
            spec(true, 0.13f, p(0.90, 0.31), p(0.91, 0.62)),
        OverlayControl.BUTTON_B.id to
            spec(true, 0.13f, p(0.84, 0.41), p(0.79, 0.75)),
        OverlayControl.BUTTON_X.id to
            spec(true, 0.13f, p(0.84, 0.21), p(0.79, 0.49)),
        OverlayControl.BUTTON_Y.id to
            spec(true, 0.13f, p(0.78, 0.31), p(0.67, 0.62)),
        OverlayControl.BUTTON_PLUS.id to
            spec(true, 0.10f, p(0.56, 0.11), p(0.56, 0.10)),
        OverlayControl.BUTTON_MINUS.id to
            spec(true, 0.10f, p(0.44, 0.11), p(0.44, 0.10)),
        OverlayControl.BUTTON_HOME.id to
            spec(false, 0.10f, p(0.60, 0.11), p(0.60, 0.10)),
        OverlayControl.BUTTON_CAPTURE.id to
            spec(false, 0.10f, p(0.40, 0.11), p(0.40, 0.10)),
        OverlayControl.BUTTON_L.id to
            spec(true, 0.25f, p(0.09, 0.27), p(0.17, 0.24)),
        OverlayControl.BUTTON_R.id to
            spec(true, 0.25f, p(0.91, 0.27), p(0.83, 0.24)),
        OverlayControl.BUTTON_ZL.id to
            spec(true, 0.25f, p(0.09, 0.11), p(0.17, 0.13)),
        OverlayControl.BUTTON_ZR.id to
            spec(true, 0.25f, p(0.91, 0.11), p(0.83, 0.13)),
        OverlayControl.STICK_L.id to
            spec(true, 0.30f, p(0.17, 0.38), p(0.20, 0.62)),
        OverlayControl.STICK_R.id to
            spec(true, 0.30f, p(0.83, 0.72), p(0.80, 0.86)),
        OverlayControl.BUTTON_STICK_L.id to
            spec(true, 0.11f, p(0.30, 0.55), p(0.42, 0.62)),
        OverlayControl.BUTTON_STICK_R.id to
            spec(true, 0.11f, p(0.94, 0.54), p(0.56, 0.88)),
        OverlayControl.COMBINED_DPAD.id to
            spec(true, 0.25f, p(0.17, 0.72), p(0.20, 0.81))
    )

    private val proSpecs: Map<String, Spec> = mapOf(
        OverlayControl.BUTTON_A.id to
            spec(true, 0.135f, p(0.90, 0.36), p(0.91, 0.56)),
        OverlayControl.BUTTON_B.id to
            spec(true, 0.135f, p(0.84, 0.46), p(0.79, 0.68)),
        OverlayControl.BUTTON_X.id to
            spec(true, 0.135f, p(0.84, 0.26), p(0.79, 0.44)),
        OverlayControl.BUTTON_Y.id to
            spec(true, 0.135f, p(0.78, 0.36), p(0.67, 0.56)),
        OverlayControl.BUTTON_PLUS.id to
            spec(true, 0.10f, p(0.56, 0.11), p(0.56, 0.10)),
        OverlayControl.BUTTON_MINUS.id to
            spec(true, 0.10f, p(0.44, 0.11), p(0.44, 0.10)),
        OverlayControl.BUTTON_HOME.id to
            spec(false, 0.10f, p(0.60, 0.11), p(0.62, 0.10)),
        OverlayControl.BUTTON_CAPTURE.id to
            spec(false, 0.10f, p(0.40, 0.11), p(0.38, 0.10)),
        OverlayControl.BUTTON_L.id to
            spec(true, 0.25f, p(0.10, 0.27), p(0.18, 0.24)),
        OverlayControl.BUTTON_R.id to
            spec(true, 0.25f, p(0.90, 0.27), p(0.82, 0.24)),
        OverlayControl.BUTTON_ZL.id to
            spec(true, 0.25f, p(0.10, 0.11), p(0.18, 0.13)),
        OverlayControl.BUTTON_ZR.id to
            spec(true, 0.25f, p(0.90, 0.11), p(0.82, 0.13)),
        OverlayControl.STICK_L.id to
            spec(true, 0.31f, p(0.15, 0.36), p(0.20, 0.56)),
        OverlayControl.STICK_R.id to
            spec(true, 0.31f, p(0.84, 0.72), p(0.80, 0.86)),
        OverlayControl.BUTTON_STICK_L.id to
            spec(true, 0.11f, p(0.30, 0.50), p(0.42, 0.56)),
        OverlayControl.BUTTON_STICK_R.id to
            spec(true, 0.11f, p(0.94, 0.54), p(0.56, 0.88)),
        OverlayControl.COMBINED_DPAD.id to
            spec(true, 0.26f, p(0.20, 0.72), p(0.20, 0.81))
    )

    private val xboxSpecs: Map<String, Spec> = mapOf(
        OverlayControl.BUTTON_A.id to
            spec(true, 0.14f, p(0.84, 0.47), p(0.80, 0.68)),
        OverlayControl.BUTTON_B.id to
            spec(true, 0.14f, p(0.91, 0.38), p(0.92, 0.56)),
        OverlayControl.BUTTON_X.id to
            spec(true, 0.14f, p(0.77, 0.38), p(0.68, 0.56)),
        OverlayControl.BUTTON_Y.id to
            spec(true, 0.14f, p(0.84, 0.29), p(0.80, 0.44)),
        OverlayControl.BUTTON_PLUS.id to
            spec(true, 0.10f, p(0.56, 0.11), p(0.56, 0.10)),
        OverlayControl.BUTTON_MINUS.id to
            spec(true, 0.10f, p(0.44, 0.11), p(0.44, 0.10)),
        OverlayControl.BUTTON_HOME.id to
            spec(false, 0.10f, p(0.60, 0.11), p(0.62, 0.10)),
        OverlayControl.BUTTON_CAPTURE.id to
            spec(false, 0.10f, p(0.40, 0.11), p(0.38, 0.10)),
        OverlayControl.BUTTON_L.id to
            spec(true, 0.26f, p(0.10, 0.27), p(0.18, 0.24)),
        OverlayControl.BUTTON_R.id to
            spec(true, 0.26f, p(0.90, 0.27), p(0.82, 0.24)),
        OverlayControl.BUTTON_ZL.id to
            spec(true, 0.26f, p(0.10, 0.11), p(0.18, 0.13)),
        OverlayControl.BUTTON_ZR.id to
            spec(true, 0.26f, p(0.90, 0.11), p(0.82, 0.13)),
        OverlayControl.STICK_L.id to
            spec(true, 0.32f, p(0.15, 0.36), p(0.20, 0.56)),
        OverlayControl.STICK_R.id to
            spec(true, 0.32f, p(0.84, 0.72), p(0.80, 0.86)),
        OverlayControl.BUTTON_STICK_L.id to
            spec(true, 0.11f, p(0.30, 0.50), p(0.42, 0.56)),
        OverlayControl.BUTTON_STICK_R.id to
            spec(true, 0.11f, p(0.94, 0.54), p(0.56, 0.88)),
        OverlayControl.COMBINED_DPAD.id to
            spec(true, 0.27f, p(0.20, 0.72), p(0.20, 0.81))
    )

    // Compact frame layout: shoulder pairs in the top corners, thumb controls in the bottom
    // corners with a clear gap in the middle band, smaller and thumb-friendly.
    private val neonSpecs: Map<String, Spec> = mapOf(
        OverlayControl.BUTTON_A.id to
            spec(true, 0.112f, p(0.846, 0.60), p(0.902, 0.71)),
        OverlayControl.BUTTON_B.id to
            spec(true, 0.112f, p(0.78, 0.716), p(0.79, 0.773)),
        OverlayControl.BUTTON_X.id to
            spec(true, 0.112f, p(0.78, 0.484), p(0.79, 0.647)),
        OverlayControl.BUTTON_Y.id to
            spec(true, 0.112f, p(0.714, 0.60), p(0.678, 0.71)),
        OverlayControl.BUTTON_PLUS.id to
            spec(true, 0.085f, p(0.56, 0.07), p(0.56, 0.06)),
        OverlayControl.BUTTON_MINUS.id to
            spec(true, 0.085f, p(0.44, 0.07), p(0.44, 0.06)),
        OverlayControl.BUTTON_HOME.id to
            spec(false, 0.085f, p(0.60, 0.07), p(0.60, 0.06)),
        OverlayControl.BUTTON_CAPTURE.id to
            spec(false, 0.085f, p(0.40, 0.07), p(0.40, 0.06)),
        OverlayControl.BUTTON_L.id to
            spec(true, 0.19f, p(0.075, 0.215), p(0.14, 0.14)),
        OverlayControl.BUTTON_R.id to
            spec(true, 0.19f, p(0.925, 0.215), p(0.86, 0.14)),
        OverlayControl.BUTTON_ZL.id to
            spec(true, 0.19f, p(0.075, 0.09), p(0.14, 0.075)),
        OverlayControl.BUTTON_ZR.id to
            spec(true, 0.19f, p(0.925, 0.09), p(0.86, 0.075)),
        OverlayControl.STICK_L.id to
            spec(true, 0.24f, p(0.13, 0.62), p(0.21, 0.74)),
        OverlayControl.STICK_R.id to
            spec(true, 0.24f, p(0.895, 0.85), p(0.81, 0.88)),
        OverlayControl.BUTTON_STICK_L.id to
            spec(true, 0.085f, p(0.235, 0.91), p(0.385, 0.90)),
        OverlayControl.BUTTON_STICK_R.id to
            spec(true, 0.085f, p(0.775, 0.90), p(0.605, 0.90)),
        OverlayControl.COMBINED_DPAD.id to
            spec(true, 0.21f, p(0.105, 0.855), p(0.185, 0.90))
    )

    // Near-square inner screens need wider spacing than the wide landscape layout.
    private val joyconFoldable: Map<String, Pair<Double, Double>> = mapOf(
        OverlayControl.BUTTON_A.id to p(0.92, 0.42),
        OverlayControl.BUTTON_B.id to p(0.80, 0.55),
        OverlayControl.BUTTON_X.id to p(0.80, 0.29),
        OverlayControl.BUTTON_Y.id to p(0.68, 0.42),
        OverlayControl.BUTTON_PLUS.id to p(0.56, 0.10),
        OverlayControl.BUTTON_MINUS.id to p(0.44, 0.10),
        OverlayControl.BUTTON_HOME.id to p(0.60, 0.10),
        OverlayControl.BUTTON_CAPTURE.id to p(0.40, 0.10),
        OverlayControl.BUTTON_L.id to p(0.15, 0.17),
        OverlayControl.BUTTON_R.id to p(0.85, 0.17),
        OverlayControl.BUTTON_ZL.id to p(0.15, 0.07),
        OverlayControl.BUTTON_ZR.id to p(0.85, 0.07),
        OverlayControl.STICK_L.id to p(0.22, 0.38),
        OverlayControl.STICK_R.id to p(0.80, 0.80),
        OverlayControl.BUTTON_STICK_L.id to p(0.45, 0.46),
        OverlayControl.BUTTON_STICK_R.id to p(0.50, 0.76),
        OverlayControl.COMBINED_DPAD.id to p(0.22, 0.72)
    )

    private val proFoldable: Map<String, Pair<Double, Double>> = mapOf(
        OverlayControl.BUTTON_A.id to p(0.92, 0.42),
        OverlayControl.BUTTON_B.id to p(0.80, 0.55),
        OverlayControl.BUTTON_X.id to p(0.80, 0.29),
        OverlayControl.BUTTON_Y.id to p(0.68, 0.42),
        OverlayControl.BUTTON_PLUS.id to p(0.56, 0.10),
        OverlayControl.BUTTON_MINUS.id to p(0.44, 0.10),
        OverlayControl.BUTTON_HOME.id to p(0.60, 0.10),
        OverlayControl.BUTTON_CAPTURE.id to p(0.40, 0.10),
        OverlayControl.BUTTON_L.id to p(0.15, 0.17),
        OverlayControl.BUTTON_R.id to p(0.85, 0.17),
        OverlayControl.BUTTON_ZL.id to p(0.15, 0.07),
        OverlayControl.BUTTON_ZR.id to p(0.85, 0.07),
        OverlayControl.STICK_L.id to p(0.22, 0.38),
        OverlayControl.STICK_R.id to p(0.80, 0.80),
        OverlayControl.BUTTON_STICK_L.id to p(0.44, 0.44),
        OverlayControl.BUTTON_STICK_R.id to p(0.50, 0.76),
        OverlayControl.COMBINED_DPAD.id to p(0.22, 0.74)
    )

    private val xboxFoldable: Map<String, Pair<Double, Double>> = mapOf(
        OverlayControl.BUTTON_A.id to p(0.80, 0.56),
        OverlayControl.BUTTON_B.id to p(0.92, 0.43),
        OverlayControl.BUTTON_X.id to p(0.68, 0.43),
        OverlayControl.BUTTON_Y.id to p(0.80, 0.30),
        OverlayControl.BUTTON_PLUS.id to p(0.56, 0.10),
        OverlayControl.BUTTON_MINUS.id to p(0.44, 0.10),
        OverlayControl.BUTTON_HOME.id to p(0.60, 0.10),
        OverlayControl.BUTTON_CAPTURE.id to p(0.40, 0.10),
        OverlayControl.BUTTON_L.id to p(0.15, 0.17),
        OverlayControl.BUTTON_R.id to p(0.85, 0.17),
        OverlayControl.BUTTON_ZL.id to p(0.15, 0.07),
        OverlayControl.BUTTON_ZR.id to p(0.85, 0.07),
        OverlayControl.STICK_L.id to p(0.22, 0.38),
        OverlayControl.STICK_R.id to p(0.80, 0.81),
        OverlayControl.BUTTON_STICK_L.id to p(0.44, 0.44),
        OverlayControl.BUTTON_STICK_R.id to p(0.50, 0.77),
        OverlayControl.COMBINED_DPAD.id to p(0.22, 0.74)
    )

    private val neonFoldable: Map<String, Pair<Double, Double>> = mapOf(
        OverlayControl.BUTTON_A.id to p(0.908, 0.56),
        OverlayControl.BUTTON_B.id to p(0.79, 0.678),
        OverlayControl.BUTTON_X.id to p(0.79, 0.442),
        OverlayControl.BUTTON_Y.id to p(0.672, 0.56),
        OverlayControl.BUTTON_PLUS.id to p(0.56, 0.08),
        OverlayControl.BUTTON_MINUS.id to p(0.44, 0.08),
        OverlayControl.BUTTON_HOME.id to p(0.60, 0.08),
        OverlayControl.BUTTON_CAPTURE.id to p(0.40, 0.08),
        OverlayControl.BUTTON_L.id to p(0.13, 0.23),
        OverlayControl.BUTTON_R.id to p(0.87, 0.23),
        OverlayControl.BUTTON_ZL.id to p(0.13, 0.09),
        OverlayControl.BUTTON_ZR.id to p(0.87, 0.09),
        OverlayControl.STICK_L.id to p(0.20, 0.63),
        OverlayControl.STICK_R.id to p(0.83, 0.865),
        OverlayControl.BUTTON_STICK_L.id to p(0.35, 0.91),
        OverlayControl.BUTTON_STICK_R.id to p(0.65, 0.91),
        OverlayControl.COMBINED_DPAD.id to p(0.16, 0.87)
    )

    private fun withFoldable(
        base: Map<String, Spec>,
        foldable: Map<String, Pair<Double, Double>>
    ): Map<String, Spec> = base.mapValues { (id, spec) ->
        spec.copy(foldable = foldable[id] ?: spec.landscape)
    }

    private val joyconSpecsResolved: Map<String, Spec> by lazy {
        withFoldable(joyconSpecs, joyconFoldable)
    }
    private val proSpecsResolved: Map<String, Spec> by lazy {
        withFoldable(proSpecs, proFoldable)
    }
    private val xboxSpecsResolved: Map<String, Spec> by lazy {
        withFoldable(xboxSpecs, xboxFoldable)
    }
    private val neonSpecsResolved: Map<String, Spec> by lazy {
        withFoldable(neonSpecs, neonFoldable)
    }

    private fun specsFor(profile: Profile): Map<String, Spec> =
        when (profile) {
            Profile.JOYCON -> joyconSpecsResolved
            Profile.PRO -> proSpecsResolved
            Profile.XBOX -> xboxSpecsResolved
            Profile.NEON -> neonSpecsResolved
        }

    private val prefs
        get() = YuzuApplication.appContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

    fun currentProfile(): Profile = Profile.fromValue(prefs.getInt(KEY_PROFILE, Profile.JOYCON.value))

    fun volumeKeysMode(): VolumeKeys =
        VolumeKeys.fromValue(prefs.getInt(KEY_VOLUME_KEYS, VolumeKeys.OFF.value))

    fun setVolumeKeysMode(mode: VolumeKeys) {
        prefs.edit().putInt(KEY_VOLUME_KEYS, mode.value).apply()
    }

    fun setProfile(profile: Profile) {
        prefs.edit()
            .putInt(KEY_PROFILE, profile.value)
            .putBoolean(KEY_LAYOUT_MIGRATED, true)
            .apply()
        applyProfile(profile)
    }

    /**
     * Applies the profile layout, visibility and base sizes to the saved overlay data.
     */
    fun applyProfile(profile: Profile = currentProfile(), preserveCustomized: Boolean = false) {
        val existing = NativeConfig.getOverlayControlData().associateBy { it.id }
        val specs = specsFor(profile)
        val newData = OverlayControl.entries.map { control ->
            val spec = specs[control.id]
            val current = existing[control.id]
            val legacyDefault = control.toOverlayControlData()
            val keepCustomized = preserveCustomized && current != null && current != legacyDefault
            if (spec != null && !keepCustomized) {
                OverlayControlData(
                    control.id,
                    spec.enabled,
                    spec.landscape,
                    spec.portrait,
                    spec.foldable,
                    1.0f
                )
            } else {
                current ?: legacyDefault
            }
        }
        NativeConfig.setOverlayControlData(newData.toTypedArray())
        NativeConfig.saveGlobalConfig()
    }

    /**
     * Existing installations had no profile selected. Apply the Joy-Con layout once so
     * the touch controls use the new default arrangement.
     */
    fun migrateLegacyLayoutIfNeeded() {
        val preferences = prefs
        if (preferences.getBoolean(KEY_LAYOUT_MIGRATED, false)) {
            return
        }
        applyProfile(currentProfile(), preserveCustomized = true)
        preferences.edit().putBoolean(KEY_LAYOUT_MIGRATED, true).apply()
    }

    fun defaultControlData(id: String): OverlayControlData {
        val control = OverlayControl.from(id)
        val spec = specsFor(currentProfile())[id]
        if (control != null && spec != null) {
            return OverlayControlData(
                control.id,
                spec.enabled,
                spec.landscape,
                spec.portrait,
                spec.foldable,
                1.0f
            )
        }
        return control?.toOverlayControlData()
            ?: OverlayControlData(id, false, Pair(0.0, 0.0), Pair(0.0, 0.0), Pair(0.0, 0.0), 1.0f)
    }

    fun defaultControlDataList(): List<OverlayControlData> =
        OverlayControl.entries.map { defaultControlData(it.id) }

    fun defaultEnabled(id: String): Boolean =
        specsFor(currentProfile())[id]?.enabled ?: OverlayControl.from(id)?.defaultVisibility == true

    fun defaultPosition(id: String, layout: OverlayLayout): Pair<Double, Double> {
        val spec = specsFor(currentProfile())[id]
        if (spec != null) {
            return when (layout) {
                OverlayLayout.Landscape -> spec.landscape
                OverlayLayout.Portrait -> spec.portrait
                OverlayLayout.Foldable -> spec.foldable
            }
        }
        return OverlayControl.from(id)?.getDefaultPositionForLayout(layout) ?: Pair(0.0, 0.0)
    }

    fun defaultIndividualScale(id: String): Float = OverlayScaleRules.defaultIndividualScale(id)

    fun baseScaleFor(id: String, fallback: Float): Float =
        specsFor(currentProfile())[id]?.baseScale ?: fallback

    fun clampScale(context: Context, id: String, scale: Float): Float =
        OverlayScaleRules.clampScale(context, id, scale)

    val profileSetting: AbstractIntSetting = object : AbstractIntSetting {
        override val key: String = KEY_PROFILE_SETTING
        override val defaultValue: Any = Profile.JOYCON.value
        override val isRuntimeModifiable: Boolean = true
        override val pairedSettingKey: String = ""
        override val isSwitchable: Boolean = false
        override val isSaveable: Boolean = false
        override var global: Boolean = true

        override fun getValueAsString(needsGlobal: Boolean): String =
            getInt(needsGlobal).toString()

        override fun reset() {
            setInt(Profile.JOYCON.value)
        }

        override fun getInt(needsGlobal: Boolean): Int = currentProfile().value

        override fun setInt(value: Int) {
            setProfile(Profile.fromValue(value))
        }
    }

    val volumeKeysSetting: AbstractIntSetting = object : AbstractIntSetting {
        override val key: String = KEY_VOLUME_KEYS_SETTING
        override val defaultValue: Any = VolumeKeys.OFF.value
        override val isRuntimeModifiable: Boolean = true
        override val pairedSettingKey: String = ""
        override val isSwitchable: Boolean = false
        override val isSaveable: Boolean = false
        override var global: Boolean = true

        override fun getValueAsString(needsGlobal: Boolean): String =
            getInt(needsGlobal).toString()

        override fun reset() {
            setInt(VolumeKeys.OFF.value)
        }

        override fun getInt(needsGlobal: Boolean): Int = volumeKeysMode().value

        override fun setInt(value: Int) {
            setVolumeKeysMode(VolumeKeys.fromValue(value))
        }
    }
}

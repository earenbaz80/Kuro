// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/** Haptic and sound feedback controller for UI outside SwitchUiHost. */
class SwitchUiFeedback internal constructor(
    private val onClick: () -> Unit,
    private val onHome: () -> Unit = {},
    private val onLaunch: () -> Unit = {},
    private val onError: () -> Unit = {}
) {
    fun click() = onClick()
    fun home() = onHome()
    fun launch() = onLaunch()
    fun error() = onError()
}

private object NoUiFeedback : UiFeedback {
    override fun click() {}
    override fun home() {}
    override fun launch() {}
    override fun error() {}
}

internal interface UiFeedback {
    fun click()
    fun home()
    fun launch()
    fun error()
}

internal val LocalUiFeedback = staticCompositionLocalOf<UiFeedback> { NoUiFeedback }

/** Wii U sounds from myinstants.com, trimmed and leveled for short UI feedback. */
private enum class UiSound(val resId: Int, val volume: Float) {
    STARTUP(R.raw.ui_wiiu_startup, 0.9f),
    CLICK(R.raw.ui_wiiu_click, 0.85f),
    HOME(R.raw.ui_wiiu_home, 0.95f),
    LAUNCH(R.raw.ui_wiiu_launch, 0.9f),
    ERROR(R.raw.ui_wiiu_error, 0.85f)
}

private class UiSoundPlayer(context: Context) {
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    private val sampleIds = IntArray(UiSound.values().size)
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    init {
        for (sound in UiSound.values()) {
            sampleIds[sound.ordinal] = pool.load(context, sound.resId, 1)
        }
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status != 0) {
                return@setOnLoadCompleteListener
            }
            loaded.add(sampleId)
            if (sampleId == sampleId(UiSound.STARTUP) &&
                STARTUP_PLAYED.compareAndSet(false, true)
            ) {
                play(UiSound.STARTUP)
            }
        }
    }

    private fun sampleId(sound: UiSound): Int = sampleIds.getOrElse(sound.ordinal) { 0 }

    fun play(sound: UiSound) {
        val id = sampleId(sound)
        if (id != 0 && loaded.contains(id)) {
            pool.play(id, sound.volume, sound.volume, 1, 0, 1f)
        }
    }

    fun release() {
        runCatching { pool.release() }
    }

    companion object {
        private val STARTUP_PLAYED = AtomicBoolean(false)
    }
}

@Composable
internal fun rememberSwitchUiFeedbackEffect(): SwitchUiFeedback {
    val context = LocalContext.current
    val view = LocalView.current
    // Play our own UI sounds and haptics, so block Android's built-in touch sound.
    DisposableEffect(view) {
        val previousSound = view.isSoundEffectsEnabled
        val previousHaptic = view.isHapticFeedbackEnabled
        view.isSoundEffectsEnabled = false
        view.isHapticFeedbackEnabled = true
        onDispose {
            view.isSoundEffectsEnabled = previousSound
            view.isHapticFeedbackEnabled = previousHaptic
        }
    }
    val soundPlayer = remember(context) {
        runCatching { UiSoundPlayer(context) }.getOrNull()
    }
    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer?.release() }
    }
    return remember(view, soundPlayer) {
        SwitchUiFeedback(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                runCatching { soundPlayer?.play(UiSound.CLICK) }
            },
            onHome = { runCatching { soundPlayer?.play(UiSound.HOME) } },
            onLaunch = { runCatching { soundPlayer?.play(UiSound.LAUNCH) } },
            onError = { runCatching { soundPlayer?.play(UiSound.ERROR) } }
        )
    }
}

/** Feedback with the same haptic pulse and Wii U sounds for screens outside SwitchUiHost. */
@Composable
fun rememberSwitchUiFeedback(): SwitchUiFeedback = rememberSwitchUiFeedbackEffect()

@Composable
internal fun ProvideUiFeedback(content: @Composable () -> Unit) {
    val controller = rememberSwitchUiFeedbackEffect()
    val feedback = remember(controller) {
        object : UiFeedback {
            override fun click() = controller.click()
            override fun home() = controller.home()
            override fun launch() = controller.launch()
            override fun error() = controller.error()
        }
    }
    CompositionLocalProvider(LocalUiFeedback provides feedback, content = content)
}

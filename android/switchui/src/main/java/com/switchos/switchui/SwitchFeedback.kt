// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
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
import java.util.concurrent.atomic.AtomicBoolean

/** Haptic and click-sound feedback controller for UI outside SwitchUiHost. */
class SwitchUiFeedback internal constructor(private val onClick: () -> Unit) {
    fun click() = onClick()
}

private object NoUiFeedback : UiFeedback {
    override fun click() {}
}

internal interface UiFeedback {
    fun click()
}

internal val LocalUiFeedback = staticCompositionLocalOf<UiFeedback> { NoUiFeedback }

private class UiSoundPlayer(context: Context) {
    private val loaded = AtomicBoolean(false)
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    @Volatile
    private var clickId = 0

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == clickId) {
                loaded.set(true)
            }
        }
        clickId = pool.load(context, R.raw.ui_click, 1)
    }

    fun click() {
        val id = clickId
        if (id != 0 && loaded.get()) {
            pool.play(id, 0.8f, 0.8f, 1, 0, 1f)
        }
    }

    fun release() {
        runCatching { pool.release() }
    }
}

@Composable
internal fun rememberSwitchUiFeedbackEffect(): SwitchUiFeedback {
    val context = LocalContext.current
    val view = LocalView.current
    // Play our own UI click and haptics, so block Android's built-in touch sound.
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
        SwitchUiFeedback {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            runCatching { soundPlayer?.click() }
        }
    }
}

/** Feedback with the same haptic pulse and click sound for screens outside SwitchUiHost. */
@Composable
fun rememberSwitchUiFeedback(): SwitchUiFeedback = rememberSwitchUiFeedbackEffect()

@Composable
internal fun ProvideUiFeedback(content: @Composable () -> Unit) {
    val controller = rememberSwitchUiFeedbackEffect()
    val feedback = remember(controller) {
        object : UiFeedback {
            override fun click() = controller.click()
        }
    }
    CompositionLocalProvider(LocalUiFeedback provides feedback, content = content)
}

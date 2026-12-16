// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/** Silent feedback hook for the buttons of the UI. */
internal interface UiFeedback {
    fun click()
}

private object NoUiFeedback : UiFeedback {
    override fun click() {}
}

internal val LocalUiFeedback = staticCompositionLocalOf<UiFeedback> { NoUiFeedback }

@Composable
internal fun ProvideUiFeedback(content: @Composable () -> Unit) {
    val view = LocalView.current
    // Keep the interface silent: also block Android's own touch sound effect.
    DisposableEffect(view) {
        val previous = view.isSoundEffectsEnabled
        view.isSoundEffectsEnabled = false
        onDispose { view.isSoundEffectsEnabled = previous }
    }
    val feedback = remember {
        object : UiFeedback {
            override fun click() {}
        }
    }
    CompositionLocalProvider(LocalUiFeedback provides feedback, content = content)
}

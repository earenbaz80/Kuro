// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

internal enum class SwitchNavDirection { UP, DOWN, LEFT, RIGHT }

private fun SwitchStickDirection.toSwitchNavDirection(): SwitchNavDirection = when (this) {
    SwitchStickDirection.UP -> SwitchNavDirection.UP
    SwitchStickDirection.DOWN -> SwitchNavDirection.DOWN
    SwitchStickDirection.LEFT -> SwitchNavDirection.LEFT
    SwitchStickDirection.RIGHT -> SwitchNavDirection.RIGHT
}

internal enum class SwitchControllerAction {
    UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, OPTIONS, HOME
}

internal class SwitchControllerBus {
    private val _actions = MutableSharedFlow<SwitchControllerAction>(extraBufferCapacity = 32)
    val actions: SharedFlow<SwitchControllerAction> = _actions

    fun send(action: SwitchControllerAction) {
        _actions.tryEmit(action)
    }
}

internal val LocalSwitchControllerBus = staticCompositionLocalOf<SwitchControllerBus?> { null }

/**
 * Listens for controller events while the Compose UI is on screen. D-pad and
 * buttons arrive as key events; analog sticks arrive as generic motion events.
 */
@Composable
internal fun HandleControllerInput(
    enabled: Boolean = true,
    invertConfirmBack: Boolean = false,
    onDirection: (SwitchNavDirection) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
    onOptions: () -> Unit = {},
    onHome: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val enabledState = rememberUpdatedState(enabled)
    val invertConfirmBackState = rememberUpdatedState(invertConfirmBack)
    val directionState = rememberUpdatedState(onDirection)
    val confirmState = rememberUpdatedState(onConfirm)
    val backState = rememberUpdatedState(onBack)
    val optionsState = rememberUpdatedState(onOptions)
    val homeState = rememberUpdatedState(onHome)
    val state = remember {
        SwitchControllerInputState(
            isEnabled = { enabledState.value },
            invertConfirmBack = { invertConfirmBackState.value },
            onDirection = { directionState.value(it) },
            onConfirm = { confirmState.value() },
            onBack = { backState.value() },
            onOptions = { optionsState.value() },
            onHome = { homeState.value() }
        )
    }

    DisposableEffect(activity, state) {
        val window = activity?.window
        val previous = window?.callback
        if (window != null && previous != null) {
            val callback = ControllerWindowCallback(previous, state)
            window.callback = callback
            onDispose {
                state.dispose()
                if (window.callback === callback) {
                    window.callback = previous
                }
            }
        } else {
            onDispose { state.dispose() }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private class ControllerWindowCallback(
    private val delegate: Window.Callback,
    private val state: SwitchControllerInputState
) : Window.Callback by delegate {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return if (state.onKeyEvent(event)) true else delegate.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        return if (state.onGenericMotionEvent(event)) true else {
            delegate.dispatchGenericMotionEvent(event)
        }
    }
}

private class SwitchControllerInputState(
    private val isEnabled: () -> Boolean,
    private val invertConfirmBack: () -> Boolean,
    private val onDirection: (SwitchNavDirection) -> Unit,
    private val onConfirm: () -> Unit,
    private val onBack: () -> Unit,
    private val onOptions: () -> Unit,
    private val onHome: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile
    private var active = true
    private var stickDirection: SwitchNavDirection? = null
    private var stickRepeat: Runnable? = null

    fun onKeyEvent(event: KeyEvent): Boolean {
        val device = SwitchControllerDetection.deviceFor(event)
        if (!active || !isEnabled() ||
            !SwitchControllerDetection.hasControllerSource(event.source, device)
        ) {
            return false
        }
        SwitchControllerMapping.dpadDirection(event.keyCode)?.let { stickDirection ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                onDirection(stickDirection.toSwitchNavDirection())
            }
            return true
        }
        val nintendo = SwitchControllerDetection.isNintendoController(device)
        val callback: (() -> Unit)? = when (
            SwitchControllerMapping.mapKeyAction(event.keyCode, nintendo, invertConfirmBack())
        ) {
            SwitchControllerKeyAction.CONFIRM -> onConfirm
            SwitchControllerKeyAction.BACK -> onBack
            SwitchControllerKeyAction.OPTIONS -> onOptions
            SwitchControllerKeyAction.HOME -> onHome
            null -> null
        }
        if (callback == null && !SwitchControllerMapping.isFaceButton(event.keyCode)) {
            return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            callback?.invoke()
        }
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val device = SwitchControllerDetection.deviceFor(event)
        if (!active || !isEnabled() ||
            !SwitchControllerDetection.hasControllerSource(event.source, device)
        ) {
            return false
        }
        if (event.action == MotionEvent.ACTION_CANCEL) {
            stopStickRepeat()
            return true
        }
        if (event.action != MotionEvent.ACTION_MOVE) {
            return false
        }
        val direction = SwitchControllerMapping.readStickDirection(event)?.toSwitchNavDirection()
        if (direction == null) {
            stopStickRepeat()
            return true
        }
        if (direction != stickDirection) {
            stickDirection = direction
            onDirection(direction)
            scheduleStickRepeat()
        }
        return true
    }

    fun dispose() {
        active = false
        stopStickRepeat()
    }

    private fun scheduleStickRepeat() {
        stickRepeat?.let { handler.removeCallbacks(it) }
        val repeat = object : Runnable {
            override fun run() {
                val direction = stickDirection ?: return
                onDirection(direction)
                handler.postDelayed(this, STICK_REPEAT_MILLIS)
            }
        }
        stickRepeat = repeat
        handler.postDelayed(repeat, STICK_REPEAT_DELAY_MILLIS)
    }

    private fun stopStickRepeat() {
        stickDirection = null
        stickRepeat?.let { handler.removeCallbacks(it) }
        stickRepeat = null
    }

    companion object {
        private const val STICK_REPEAT_DELAY_MILLIS = 400L
        private const val STICK_REPEAT_MILLIS = 150L
    }
}

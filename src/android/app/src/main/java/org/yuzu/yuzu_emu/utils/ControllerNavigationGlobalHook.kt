// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.recyclerview.widget.RecyclerView
import com.switchos.switchui.SwitchControllerDetection
import com.switchos.switchui.SwitchControllerKeyAction
import com.switchos.switchui.SwitchControllerMapping
import com.switchos.switchui.SwitchStickDirection
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.features.settings.model.BooleanSetting
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Makes controller input work on every screen of the app, not only on the
 * Compose home menu:
 * - physical A confirms (clicks the focused item)
 * - physical B goes back
 * - D-pad and analog stick move the focus
 *
 * On Nintendo controllers Android swaps A/B keycodes to match the Xbox layout.
 * We undo that swap so the labels on the controller match the action.
 */
object ControllerNavigationGlobalHook {
    private val installed = AtomicBoolean(false)

    fun install(application: Application) {
        if (!installed.compareAndSet(false, true)) {
            return
        }
        application.registerActivityLifecycleCallbacks(HookInstaller)
    }

    private object HookInstaller : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            installHookIfNeeded(activity)
            if (activity is FragmentActivity) {
                activity.supportFragmentManager.registerFragmentLifecycleCallbacks(
                    object : FragmentManager.FragmentLifecycleCallbacks() {
                        override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
                            hookDialogFragment(activity, f)
                        }

                        override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
                            hookDialogFragment(activity, f)
                        }
                    },
                    true
                )
            }
        }

        override fun onActivityResumed(activity: Activity) {
            installHookIfNeeded(activity)
        }

        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private fun hookDialogFragment(activity: Activity, fragment: Fragment) {
        if (fragment !is DialogFragment) {
            return
        }
        val dialog = fragment.dialog ?: return
        val window = dialog.window ?: return
        installHookOnWindow(activity, window, dialog)
    }

    private fun installHookIfNeeded(activity: Activity) {
        val window = activity.window ?: return
        installHookOnWindow(activity, window, null)
    }

    private fun installHookOnWindow(activity: Activity, window: Window, dialog: Dialog?) {
        val currentCallback = window.callback ?: return
        if (currentCallback is ControllerNavigationWindowCallback) {
            return
        }
        window.callback = ControllerNavigationWindowCallback(activity, currentCallback, dialog)
    }

    private class ControllerNavigationWindowCallback(
        private val activity: Activity,
        private val delegate: Window.Callback,
        private val dialog: Dialog? = null
    ) : Window.Callback by delegate {
        private val componentActivity = activity as? ComponentActivity
        private val handler = Handler(Looper.getMainLooper())
        private var stickDirection: Int? = null
        private var stickRepeat: Runnable? = null
        private var stickRepeatCount = 0
        private var stickDownTime = 0L
        private val gameplayKeyPresses = mutableMapOf<Pair<Int, Int>, Boolean>()

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (activity.isFinishing || activity.isDestroyed) {
                return delegate.dispatchKeyEvent(event)
            }
            if (!BooleanSetting.CONTROLLER_NAVIGATION.getBoolean()) {
                return delegate.dispatchKeyEvent(event)
            }
            if (!isControllerInput(event)) {
                return delegate.dispatchKeyEvent(event)
            }
            if (!isConfirmAction(event.keyCode) && !isBackAction(event.keyCode) &&
                !SwitchControllerMapping.isFocusNavigationKey(event.keyCode)
            ) {
                return delegate.dispatchKeyEvent(event)
            }

            val key = event.deviceId to event.keyCode
            val isGameplayInput = if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                shouldBypassInGameplay().also { gameplayKeyPresses[key] = it }
            } else {
                gameplayKeyPresses[key] ?: shouldBypassInGameplay()
            }
            if (event.action == KeyEvent.ACTION_UP) {
                gameplayKeyPresses.remove(key)
            }
            if (isGameplayInput) {
                return delegate.dispatchKeyEvent(event)
            }

            val keyCode = event.keyCode
            if (SwitchControllerMapping.isFocusNavigationKey(keyCode)) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    ensureViewFocus()
                }
                return delegate.dispatchKeyEvent(event)
            }

            val nintendo = SwitchControllerDetection.isNintendoController(
                SwitchControllerDetection.deviceFor(event)
            )
            val action = SwitchControllerMapping.mapKeyAction(
                keyCode,
                nintendo,
                BooleanSetting.INVERT_CONFIRM_BACK_CONTROLLER_BUTTONS.getBoolean()
            )
            if (action == SwitchControllerKeyAction.CONFIRM) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    ensureViewFocus()
                }
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount > 0) {
                    return true
                }
                val remappedEvent = KeyEvent(
                    event.downTime,
                    event.eventTime,
                    event.action,
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    event.repeatCount,
                    event.metaState,
                    event.deviceId,
                    event.scanCode,
                    event.flags,
                    event.source
                )
                return delegate.dispatchKeyEvent(remappedEvent)
            }

            if (action == SwitchControllerKeyAction.BACK) {
                return when (event.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (event.repeatCount == 0) {
                            if (dialog != null) {
                                dispatchDialogBack()
                            } else {
                                componentActivity?.onBackPressedDispatcher?.onBackPressed()
                            }
                        }
                        true
                    }
                    KeyEvent.ACTION_UP -> true
                    else -> false
                }
            }

            return delegate.dispatchKeyEvent(event)
        }

        override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
            if (activity.isFinishing || activity.isDestroyed) {
                return delegate.dispatchGenericMotionEvent(event)
            }
            if (!BooleanSetting.CONTROLLER_NAVIGATION.getBoolean()) {
                return delegate.dispatchGenericMotionEvent(event)
            }
            if (!isControllerMotion(event)) {
                return delegate.dispatchGenericMotionEvent(event)
            }
            if (shouldBypassInGameplay()) {
                return delegate.dispatchGenericMotionEvent(event)
            }
            if (event.action == MotionEvent.ACTION_CANCEL) {
                releaseStick(dispatchKeyUp = true)
                return true
            }
            if (event.action != MotionEvent.ACTION_MOVE) {
                return delegate.dispatchGenericMotionEvent(event)
            }
            val direction = readStickDirection(event)
            if (direction == null) {
                releaseStick(dispatchKeyUp = true)
                return true
            }
            if (direction != stickDirection) {
                releaseStick(dispatchKeyUp = true)
                ensureViewFocus()
                stickDirection = direction
                stickRepeatCount = 0
                stickDownTime = SystemClock.uptimeMillis()
                dispatchSyntheticDpad(direction, KeyEvent.ACTION_DOWN, 0)
                scheduleStickRepeat()
            }
            return true
        }

        private fun scheduleStickRepeat() {
            stickRepeat?.let { handler.removeCallbacks(it) }
            val repeat = object : Runnable {
                override fun run() {
                    val direction = stickDirection ?: return
                    stickRepeatCount++
                    dispatchSyntheticDpad(direction, KeyEvent.ACTION_DOWN, stickRepeatCount)
                    handler.postDelayed(this, STICK_REPEAT_MILLIS)
                }
            }
            stickRepeat = repeat
            handler.postDelayed(repeat, STICK_REPEAT_DELAY_MILLIS)
        }

        private fun releaseStick(dispatchKeyUp: Boolean) {
            stickRepeat?.let { handler.removeCallbacks(it) }
            stickRepeat = null
            val direction = stickDirection
            stickDirection = null
            if (dispatchKeyUp && direction != null) {
                dispatchSyntheticDpad(direction, KeyEvent.ACTION_UP, 0)
            }
        }

        private fun dispatchSyntheticDpad(keyCode: Int, action: Int, repeatCount: Int): Boolean {
            val now = SystemClock.uptimeMillis()
            val downTime = if (action == KeyEvent.ACTION_DOWN) {
                if (repeatCount == 0) SystemClock.uptimeMillis() else stickDownTime
            } else {
                stickDownTime
            }
            val synthetic = KeyEvent(
                downTime,
                now,
                action,
                keyCode,
                repeatCount,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                0,
                InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_DPAD
            )
            return delegate.dispatchKeyEvent(synthetic)
        }

        private fun readStickDirection(event: MotionEvent): Int? {
            return when (SwitchControllerMapping.readStickDirection(event)) {
                SwitchStickDirection.UP -> KeyEvent.KEYCODE_DPAD_UP
                SwitchStickDirection.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
                SwitchStickDirection.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
                SwitchStickDirection.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
                null -> null
            }
        }

        private fun dispatchDialogBack() {
            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(
                now,
                now,
                KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_BACK,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                0,
                InputDevice.SOURCE_GAMEPAD
            )
            delegate.dispatchKeyEvent(down)
        }

        private fun ensureViewFocus() {
            val window = dialog?.window ?: activity.window ?: return
            if (window.currentFocus != null) {
                return
            }
            val decor = window.decorView
            val recycler = findFirstRecyclerView(decor)
            if (recycler != null) {
                for (index in 0 until recycler.childCount) {
                    val child = recycler.getChildAt(index)
                    val target = findFirstFocusable(child)
                    if (target != null) {
                        target.requestFocus()
                        return
                    }
                }
            }
            val content = decor.findViewById<ViewGroup>(android.R.id.content) ?: decor as? ViewGroup
            if (content != null) {
                findFirstFocusable(content)?.requestFocus()
            }
        }

        private fun findFirstRecyclerView(view: View): RecyclerView? {
            if (view is RecyclerView && view.visibility == View.VISIBLE && view.isShown) {
                return view
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    findFirstRecyclerView(view.getChildAt(index))?.let { return it }
                }
            }
            return null
        }

        private fun findFirstFocusable(view: View): View? {
            if (view.visibility != View.VISIBLE || !view.isShown) {
                return null
            }
            if (view.isFocusable && view.isEnabled) {
                return view
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    findFirstFocusable(view.getChildAt(index))?.let { return it }
                }
            }
            return null
        }

        private fun shouldBypassInGameplay(): Boolean {
            if (dialog != null) {
                return false
            }
            if (activity.javaClass.name != "org.yuzu.yuzu_emu.activities.EmulationActivity") {
                return false
            }
            if (!NativeLibrary.isRunning()) {
                return false
            }

            val surface = activity.findViewById<View?>(R.id.surface_emulation) ?: return false
            if (!surface.isShown || surface.visibility != View.VISIBLE) {
                return false
            }

            if (activity.findViewById<View?>(R.id.done_control_config)?.isShown == true) {
                return false
            }

            val drawerLayout = activity.findViewById<DrawerLayout>(R.id.drawer_layout) ?: return false
            return !drawerLayout.isDrawerVisible(Gravity.START) &&
                !drawerLayout.isDrawerVisible(Gravity.END)
        }

        private fun isControllerInput(event: KeyEvent): Boolean {
            return SwitchControllerDetection.hasControllerSource(
                event.source,
                SwitchControllerDetection.deviceFor(event)
            )
        }

        private fun isConfirmAction(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_BUTTON_A
        }

        private fun isBackAction(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_BUTTON_B
        }

        private fun isControllerMotion(event: MotionEvent): Boolean {
            return SwitchControllerDetection.hasControllerSource(
                event.source,
                SwitchControllerDetection.deviceFor(event)
            )
        }

        companion object {
            private const val STICK_REPEAT_DELAY_MILLIS = 400L
            private const val STICK_REPEAT_MILLIS = 150L
        }
    }
}

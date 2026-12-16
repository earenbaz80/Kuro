package com.switchos.switchui

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwitchControllerMappingTest {
    @Test
    fun nintendoAndInvertBothSwapAB() {
        assertTrue(SwitchControllerMapping.confirmBackSwapped(nintendo = true, invertConfirmBack = false))
        assertTrue(SwitchControllerMapping.confirmBackSwapped(nintendo = false, invertConfirmBack = true))
        assertFalse(SwitchControllerMapping.confirmBackSwapped(nintendo = false, invertConfirmBack = false))
    }

    @Test
    fun buttonABFollowsSwapFlag() {
        assertEquals(
            SwitchControllerKeyAction.CONFIRM,
            SwitchControllerMapping.mapKeyAction(KeyEvent.KEYCODE_BUTTON_A, false, false)
        )
        assertEquals(
            SwitchControllerKeyAction.BACK,
            SwitchControllerMapping.mapKeyAction(KeyEvent.KEYCODE_BUTTON_A, true, false)
        )
        assertEquals(
            SwitchControllerKeyAction.CONFIRM,
            SwitchControllerMapping.mapKeyAction(KeyEvent.KEYCODE_BUTTON_B, true, false)
        )
    }

    @Test
    fun nintendoXYMapToOptionsOnlyOnTheRightButton() {
        assertNull(SwitchControllerMapping.mapKeyAction(KeyEvent.KEYCODE_BUTTON_X, true, false))
        assertEquals(
            SwitchControllerKeyAction.OPTIONS,
            SwitchControllerMapping.mapKeyAction(KeyEvent.KEYCODE_BUTTON_Y, true, false)
        )
        assertEquals(
            SwitchControllerKeyAction.OPTIONS,
            SwitchControllerMapping.mapKeyAction(KeyEvent.KEYCODE_BUTTON_X, false, false)
        )
    }

    @Test
    fun dpadAndFocusKeysAreRecognized() {
        assertTrue(SwitchControllerMapping.isDpadKey(KeyEvent.KEYCODE_DPAD_UP))
        assertFalse(SwitchControllerMapping.isDpadKey(KeyEvent.KEYCODE_BUTTON_A))
        assertTrue(SwitchControllerMapping.isFocusNavigationKey(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(
            SwitchStickDirection.LEFT,
            SwitchControllerMapping.dpadDirection(KeyEvent.KEYCODE_DPAD_LEFT)
        )
    }
}

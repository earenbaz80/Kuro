// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.switchos.switchui.SwitchPalette
import com.switchos.switchui.SwitchThemeMode
import com.switchos.switchui.paletteFor
import org.yuzu.yuzu_emu.utils.ThemeHelper

@Composable
internal fun rememberSwitchPalette(context: Context): SwitchPalette {
    val dark = remember {
        when (ThemeHelper.effectiveThemeMode()) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }
    return paletteFor(if (dark) SwitchThemeMode.DARK else SwitchThemeMode.LIGHT)
}

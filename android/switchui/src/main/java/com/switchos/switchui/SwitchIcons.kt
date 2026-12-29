// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Original Kuro icon set.
 *
 * The shapes are drawn for this project on a 24-unit grid with rounded 2-unit line caps,
 * soft rail silhouettes for controllers and simple geometric system glyphs. They take only
 * the general idea of a split controller and a friendly home menu as reference; they do
 * not copy, trace or extract any Nintendo artwork or resources.
 */
object SwitchIcons {
    val JoyConLeft: ImageVector = switchIcon("SwitchJoyConLeft") {
        solid(PathFillType.EvenOdd) {
            moveTo(14.7f, 2.4f)
            horizontalLineTo(9.3f)
            curveTo(5.8f, 2.4f, 3.2f, 5.0f, 3.2f, 8.5f)
            verticalLineTo(15.5f)
            curveTo(3.2f, 19.0f, 5.8f, 21.6f, 9.3f, 21.6f)
            horizontalLineTo(14.7f)
            curveTo(15.8f, 21.6f, 16.4f, 20.9f, 16.4f, 19.8f)
            verticalLineTo(4.2f)
            curveTo(16.4f, 3.1f, 15.8f, 2.4f, 14.7f, 2.4f)
            close()
            oval(9.2f, 7.5f, 2.15f)
            oval(9.0f, 13.4f, 0.78f)
            oval(11.2f, 13.4f, 0.78f)
            oval(10.1f, 12.3f, 0.78f)
            oval(10.1f, 14.5f, 0.78f)
        }
        solid { oval(9.2f, 7.5f, 0.95f) }
    }

    val JoyConRight: ImageVector = switchIcon("SwitchJoyConRight") {
        solid(PathFillType.EvenOdd) {
            moveTo(9.3f, 2.4f)
            horizontalLineTo(14.7f)
            curveTo(18.2f, 2.4f, 20.8f, 5.0f, 20.8f, 8.5f)
            verticalLineTo(15.5f)
            curveTo(20.8f, 19.0f, 18.2f, 21.6f, 14.7f, 21.6f)
            horizontalLineTo(9.3f)
            curveTo(8.2f, 21.6f, 7.6f, 20.9f, 7.6f, 19.8f)
            verticalLineTo(4.2f)
            curveTo(7.6f, 3.1f, 8.2f, 2.4f, 9.3f, 2.4f)
            close()
            oval(14.8f, 6.9f, 0.78f)
            oval(14.8f, 9.5f, 0.78f)
            oval(13.5f, 8.2f, 0.78f)
            oval(16.1f, 8.2f, 0.78f)
            oval(14.8f, 16.0f, 2.15f)
        }
        solid { oval(14.8f, 16.0f, 0.95f) }
    }

    val JoyConPair: ImageVector = switchIcon("SwitchJoyConPair") {
        solid(PathFillType.EvenOdd) {
            moveTo(8.8f, 2.4f)
            horizontalLineTo(5.6f)
            curveTo(3.2f, 2.4f, 1.6f, 4.2f, 1.6f, 6.8f)
            verticalLineTo(17.2f)
            curveTo(1.6f, 19.8f, 3.2f, 21.6f, 5.6f, 21.6f)
            horizontalLineTo(8.8f)
            curveTo(9.8f, 21.6f, 10.4f, 20.9f, 10.4f, 19.8f)
            verticalLineTo(4.2f)
            curveTo(10.4f, 3.1f, 9.8f, 2.4f, 8.8f, 2.4f)
            close()
            moveTo(15.2f, 2.4f)
            horizontalLineTo(18.4f)
            curveTo(20.8f, 2.4f, 22.4f, 4.2f, 22.4f, 6.8f)
            verticalLineTo(17.2f)
            curveTo(22.4f, 19.8f, 20.8f, 21.6f, 18.4f, 21.6f)
            horizontalLineTo(15.2f)
            curveTo(14.2f, 21.6f, 13.6f, 20.9f, 13.6f, 19.8f)
            verticalLineTo(4.2f)
            curveTo(13.6f, 3.1f, 14.2f, 2.4f, 15.2f, 2.4f)
            close()
            oval(5.9f, 7.4f, 1.65f)
            oval(5.9f, 13.9f, 0.6f)
            oval(5.9f, 16.1f, 0.6f)
            oval(4.8f, 15.0f, 0.6f)
            oval(7.0f, 15.0f, 0.6f)
            oval(18.1f, 7.2f, 0.6f)
            oval(18.1f, 9.4f, 0.6f)
            oval(17.0f, 8.3f, 0.6f)
            oval(19.2f, 8.3f, 0.6f)
            oval(18.1f, 16.4f, 1.65f)
        }
        solid {
            oval(5.9f, 7.4f, 0.72f)
            oval(18.1f, 16.4f, 0.72f)
        }
    }

    val ProController: ImageVector = switchIcon("SwitchProController") {
        solid(PathFillType.EvenOdd) {
            moveTo(7.2f, 5.2f)
            horizontalLineTo(16.8f)
            curveTo(20.3f, 5.2f, 22.2f, 7.6f, 22.2f, 10.8f)
            curveTo(22.2f, 15.6f, 20.0f, 20.2f, 17.4f, 20.2f)
            curveTo(15.8f, 20.2f, 14.9f, 18.8f, 14.2f, 16.8f)
            curveTo(13.6f, 15.3f, 12.8f, 14.8f, 12.0f, 14.8f)
            curveTo(11.2f, 14.8f, 10.4f, 15.3f, 9.8f, 16.8f)
            curveTo(9.1f, 18.8f, 8.2f, 20.2f, 6.6f, 20.2f)
            curveTo(4.0f, 20.2f, 1.8f, 15.6f, 1.8f, 10.8f)
            curveTo(1.8f, 7.6f, 3.7f, 5.2f, 7.2f, 5.2f)
            close()
            oval(8.0f, 9.2f, 1.6f)
            oval(16.0f, 12.8f, 1.6f)
            oval(7.8f, 12.9f, 0.52f)
            oval(7.8f, 15.1f, 0.52f)
            oval(6.7f, 14.0f, 0.52f)
            oval(8.9f, 14.0f, 0.52f)
            oval(16.2f, 8.1f, 0.52f)
            oval(16.2f, 10.3f, 0.52f)
            oval(15.1f, 9.2f, 0.52f)
            oval(17.3f, 9.2f, 0.52f)
            oval(12.0f, 10.9f, 0.62f)
        }
        solid {
            oval(8.0f, 9.2f, 0.7f)
            oval(16.0f, 12.8f, 0.7f)
        }
    }

    val GameCard: ImageVector = switchIcon("SwitchGameCard") {
        line(1.8f) { roundRect(5f, 3f, 19f, 21f, 3f) }
        line(1.8f) {
            moveTo(8.8f, 8.2f)
            horizontalLineTo(15.2f)
            moveTo(8.8f, 11.6f)
            horizontalLineTo(13.2f)
        }
        solid { roundRect(8.8f, 14.8f, 12.8f, 17.2f, 1.1f) }
    }

    val Play: ImageVector = switchIcon("SwitchPlay") {
        solid {
            moveTo(8.4f, 5.6f)
            curveTo(7.4f, 5.0f, 6.2f, 5.7f, 6.2f, 7.0f)
            verticalLineTo(17.0f)
            curveTo(6.2f, 18.3f, 7.4f, 19.0f, 8.4f, 18.4f)
            lineTo(18.2f, 13.4f)
            curveTo(19.4f, 12.7f, 19.4f, 11.3f, 18.2f, 10.6f)
            close()
        }
    }

    val AddGames: ImageVector = switchIcon("SwitchAddGames") {
        line(1.9f) { roundRect(5f, 4f, 19f, 20f, 3.2f) }
        line(2.0f) {
            moveTo(12f, 8.4f)
            verticalLineTo(15.6f)
            moveTo(8.4f, 12f)
            horizontalLineTo(15.6f)
        }
    }

    val Search: ImageVector = switchIcon("SwitchSearch") {
        line(2.0f) { oval(10.6f, 10.6f, 5.6f) }
        line(2.0f) {
            moveTo(14.8f, 14.8f)
            lineTo(20f, 20f)
        }
    }

    val Sort: ImageVector = switchIcon("SwitchSort") {
        line(2.1f) {
            moveTo(4.5f, 6.5f)
            horizontalLineTo(19.5f)
            moveTo(4.5f, 12f)
            horizontalLineTo(15.5f)
            moveTo(4.5f, 17.5f)
            horizontalLineTo(11f)
        }
    }

    val Album: ImageVector = switchIcon("SwitchAlbum") {
        line(1.8f) {
            moveTo(4.2f, 16.8f)
            verticalLineTo(6.8f)
            curveTo(4.2f, 5.2f, 5.4f, 4f, 7f, 4f)
            horizontalLineTo(15.8f)
        }
        line(1.8f) { roundRect(7f, 7f, 20f, 20f, 2.8f) }
        solid { oval(11f, 11.5f, 1.4f) }
        line(1.7f) {
            moveTo(8f, 17.8f)
            lineTo(11.2f, 14.6f)
            lineTo(13.6f, 17f)
            lineTo(15.6f, 15f)
            lineTo(19.2f, 18.6f)
        }
    }

    val Multiplayer: ImageVector = switchIcon("SwitchMultiplayer") {
        line(1.8f) {
            oval(7.5f, 8.2f, 2.2f)
            oval(16.5f, 8.2f, 2.2f)
            moveTo(3.6f, 19.2f)
            curveTo(3.6f, 16.1f, 5.3f, 13.9f, 7.5f, 13.9f)
            curveTo(9.7f, 13.9f, 11.4f, 16.1f, 11.4f, 19.2f)
            moveTo(12.6f, 19.2f)
            curveTo(12.6f, 16.1f, 14.3f, 13.9f, 16.5f, 13.9f)
            curveTo(18.7f, 13.9f, 20.4f, 16.1f, 20.4f, 19.2f)
        }
    }

    val Cast: ImageVector = switchIcon("SwitchCast") {
        line(1.8f) {
            moveTo(5.2f, 4.8f)
            horizontalLineTo(18.8f)
            arcTo(2.4f, 2.4f, 0f, false, true, 21.2f, 7.2f)
            verticalLineTo(16.0f)
            arcTo(2.4f, 2.4f, 0f, false, true, 18.8f, 18.4f)
            horizontalLineTo(13.4f)
        }
        solid { oval(5.6f, 17.4f, 1.35f) }
        line(1.8f) {
            moveTo(5.6f, 13.4f)
            curveTo(8.2f, 13.5f, 10.1f, 15.3f, 10.2f, 17.8f)
            moveTo(5.6f, 9.0f)
            curveTo(10.5f, 9.2f, 14.2f, 12.8f, 14.4f, 17.6f)
        }
    }

    val Homebrew: ImageVector = switchIcon("SwitchHomebrew") {
        line(1.8f) {
            moveTo(5.4f, 8.2f)
            horizontalLineTo(18.6f)
            lineTo(19.7f, 19.0f)
            arcTo(1.6f, 1.6f, 0f, false, true, 18.1f, 20.6f)
            horizontalLineTo(5.9f)
            arcTo(1.6f, 1.6f, 0f, false, true, 4.3f, 19.0f)
            close()
            moveTo(9f, 8.2f)
            curveTo(9f, 5.4f, 10.2f, 4f, 12f, 4f)
            curveTo(13.8f, 4f, 15f, 5.4f, 15f, 8.2f)
        }
        line(1.8f) {
            moveTo(12f, 11.2f)
            verticalLineTo(16.8f)
            moveTo(9.7f, 14.6f)
            lineTo(12f, 16.9f)
            lineTo(14.3f, 14.6f)
        }
    }

    val Settings: ImageVector = switchIcon("SwitchSettings") {
        line(2.0f) {
            moveTo(4f, 6.5f)
            horizontalLineTo(7f)
            moveTo(11f, 6.5f)
            horizontalLineTo(20f)
            moveTo(4f, 12f)
            horizontalLineTo(13.5f)
            moveTo(17.5f, 12f)
            horizontalLineTo(20f)
            moveTo(4f, 17.5f)
            horizontalLineTo(6f)
            moveTo(10f, 17.5f)
            horizontalLineTo(20f)
            oval(9f, 6.5f, 2.0f)
            oval(15.5f, 12f, 2.0f)
            oval(8f, 17.5f, 2.0f)
        }
    }

    val Power: ImageVector = switchIcon("SwitchPower") {
        line(2.1f) {
            moveTo(16.8f, 6.7f)
            curveTo(19.4f, 8.3f, 20.2f, 11.5f, 19.2f, 14.4f)
            curveTo(18.2f, 17.3f, 15.3f, 19.5f, 12.0f, 19.5f)
            curveTo(8.7f, 19.5f, 5.8f, 17.3f, 4.8f, 14.4f)
            curveTo(3.8f, 11.5f, 4.6f, 8.3f, 7.2f, 6.7f)
            moveTo(12.0f, 3.2f)
            verticalLineTo(11.8f)
        }
    }

    val Profile: ImageVector = switchIcon("SwitchProfile") {
        line(1.9f) { oval(12f, 8.4f, 3.2f) }
        line(1.9f) {
            moveTo(5.2f, 19.6f)
            curveTo(5.2f, 15.9f, 8.0f, 13.7f, 12f, 13.7f)
            curveTo(16f, 13.7f, 18.8f, 15.9f, 18.8f, 19.6f)
        }
    }

    val Wifi: ImageVector = switchIcon("SwitchWifi") {
        line(2.0f) {
            moveTo(3.4f, 8.6f)
            curveTo(8.0f, 4.4f, 16.0f, 4.4f, 20.6f, 8.6f)
            moveTo(6.4f, 12.2f)
            curveTo(9.5f, 9.2f, 14.5f, 9.2f, 17.6f, 12.2f)
            moveTo(9.4f, 15.8f)
            curveTo(10.9f, 14.4f, 13.1f, 14.4f, 14.6f, 15.8f)
        }
        solid { oval(12f, 19.2f, 1.45f) }
    }

    val WifiOff: ImageVector = switchIcon("SwitchWifiOff") {
        line(2.0f) {
            moveTo(3.4f, 8.6f)
            curveTo(8.0f, 4.4f, 16.0f, 4.4f, 20.6f, 8.6f)
            moveTo(6.4f, 12.2f)
            curveTo(9.5f, 9.2f, 14.5f, 9.2f, 17.6f, 12.2f)
            moveTo(9.4f, 15.8f)
            curveTo(10.9f, 14.4f, 13.1f, 14.4f, 14.6f, 15.8f)
            moveTo(4.2f, 4.2f)
            lineTo(19.8f, 19.8f)
        }
        solid { oval(12f, 19.2f, 1.45f) }
    }

    val Battery: ImageVector = switchIcon("SwitchBattery") {
        line(1.8f) { roundRect(2.6f, 7.2f, 19.8f, 16.8f, 2.8f) }
        solid {
            roundRect(19.8f, 10.1f, 22.2f, 13.9f, 1.1f)
            roundRect(5.2f, 9.6f, 15.0f, 14.4f, 1.2f)
        }
    }

    val BatteryCharging: ImageVector = switchIcon("SwitchBatteryCharging") {
        line(1.8f) { roundRect(2.6f, 7.2f, 19.8f, 16.8f, 2.8f) }
        solid {
            roundRect(19.8f, 10.1f, 22.2f, 13.9f, 1.1f)
            moveTo(13.4f, 5.8f)
            lineTo(7.8f, 12.6f)
            horizontalLineTo(11.8f)
            lineTo(10.6f, 18.2f)
            lineTo(16.2f, 11.4f)
            horizontalLineTo(12.2f)
            close()
        }
    }

    val ChevronRight: ImageVector = switchIcon("SwitchChevronRight") {
        line(2.2f) {
            moveTo(9.2f, 5.6f)
            lineTo(15.6f, 12f)
            lineTo(9.2f, 18.4f)
        }
    }

    val ChevronDown: ImageVector = switchIcon("SwitchChevronDown") {
        line(2.2f) {
            moveTo(5.6f, 9.2f)
            lineTo(12f, 15.6f)
            lineTo(18.4f, 9.2f)
        }
    }

    val ChevronUp: ImageVector = switchIcon("SwitchChevronUp") {
        line(2.2f) {
            moveTo(5.6f, 14.8f)
            lineTo(12f, 8.4f)
            lineTo(18.4f, 14.8f)
        }
    }

    val Close: ImageVector = switchIcon("SwitchClose") {
        line(2.1f) {
            moveTo(6.2f, 6.2f)
            lineTo(17.8f, 17.8f)
            moveTo(17.8f, 6.2f)
            lineTo(6.2f, 17.8f)
        }
    }

    val ArrowBack: ImageVector = switchIcon("SwitchArrowBack") {
        line(2.2f) {
            moveTo(19f, 12f)
            horizontalLineTo(5f)
            moveTo(10.6f, 6.4f)
            lineTo(5f, 12f)
            lineTo(10.6f, 17.6f)
        }
    }

    val Apps: ImageVector = switchIcon("SwitchApps") {
        line(1.8f) {
            roundRect(4f, 4f, 10.4f, 10.4f, 2.4f)
            roundRect(13.6f, 4f, 20f, 10.4f, 2.4f)
            roundRect(4f, 13.6f, 10.4f, 20f, 2.4f)
        }
        solid { roundRect(13.6f, 13.6f, 20f, 20f, 2.4f) }
    }

    val Appearance: ImageVector = switchIcon("SwitchAppearance") {
        line(1.9f) { oval(12f, 12f, 8.4f) }
        solid {
            oval(8.3f, 9.0f, 1.15f)
            oval(13.0f, 7.5f, 1.15f)
            oval(16.5f, 11.0f, 1.15f)
            oval(9.2f, 14.6f, 1.15f)
        }
        line(1.8f) {
            moveTo(12.0f, 12.4f)
            curveTo(12.0f, 15.0f, 14.4f, 15.4f, 15.2f, 14.2f)
        }
    }

    val Language: ImageVector = switchIcon("SwitchLanguage") {
        line(1.9f) {
            oval(12f, 12f, 8.4f)
            oval(12f, 12f, 3.8f, 8.4f)
            moveTo(3.6f, 12f)
            horizontalLineTo(20.4f)
        }
    }

    val Emulation: ImageVector = switchIcon("SwitchEmulation") {
        line(1.8f) { roundRect(6f, 6f, 18f, 18f, 3f) }
        solid { roundRect(9.2f, 9.2f, 14.8f, 14.8f, 1.6f) }
        line(1.7f) {
            moveTo(9f, 6f)
            verticalLineTo(3.2f)
            moveTo(15f, 6f)
            verticalLineTo(3.2f)
            moveTo(9f, 18f)
            verticalLineTo(20.8f)
            moveTo(15f, 18f)
            verticalLineTo(20.8f)
            moveTo(6f, 9f)
            horizontalLineTo(3.2f)
            moveTo(6f, 15f)
            horizontalLineTo(3.2f)
            moveTo(18f, 9f)
            horizontalLineTo(20.8f)
            moveTo(18f, 15f)
            horizontalLineTo(20.8f)
        }
    }

    val Graphics: ImageVector = switchIcon("SwitchGraphics") {
        line(1.8f) { roundRect(3.2f, 4.8f, 20.8f, 18.2f, 2.8f) }
        solid { oval(8.2f, 9.6f, 1.3f) }
        line(1.8f) {
            moveTo(5.4f, 16.4f)
            lineTo(9.6f, 12.2f)
            lineTo(12.8f, 15.4f)
            lineTo(15.2f, 13.0f)
            lineTo(18.8f, 16.4f)
        }
    }

    val Sparkles: ImageVector = switchIcon("SwitchSparkles") {
        solid {
            moveTo(12f, 3.6f)
            lineTo(13.9f, 9.3f)
            lineTo(19.6f, 11.2f)
            lineTo(13.9f, 13.1f)
            lineTo(12f, 18.8f)
            lineTo(10.1f, 13.1f)
            lineTo(4.4f, 11.2f)
            lineTo(10.1f, 9.3f)
            close()
            moveTo(18.4f, 15.2f)
            lineTo(19.3f, 17.7f)
            lineTo(21.8f, 18.6f)
            lineTo(19.3f, 19.5f)
            lineTo(18.4f, 22f)
            lineTo(17.5f, 19.5f)
            lineTo(15f, 18.6f)
            lineTo(17.5f, 17.7f)
            close()
        }
    }

    val Volume: ImageVector = switchIcon("SwitchVolume") {
        line(1.9f) {
            moveTo(4f, 9.4f)
            horizontalLineTo(7.6f)
            lineTo(11.8f, 5.8f)
            verticalLineTo(18.2f)
            lineTo(7.6f, 14.6f)
            horizontalLineTo(4f)
            close()
        }
        line(1.8f) {
            moveTo(15.2f, 9.0f)
            curveTo(17.1f, 10.5f, 17.1f, 13.5f, 15.2f, 15.0f)
            moveTo(17.9f, 6.4f)
            curveTo(21.4f, 9.4f, 21.4f, 14.6f, 17.9f, 17.6f)
        }
    }

    val TouchOverlay: ImageVector = switchIcon("SwitchTouchOverlay") {
        line(1.8f) { roundRect(4f, 4f, 20f, 20f, 3.4f) }
        line(1.9f) { oval(12f, 12f, 3.2f) }
        solid { oval(12f, 12f, 1.2f) }
    }

    val ColorLens: ImageVector = switchIcon("SwitchColorLens") {
        line(1.8f) {
            oval(9.2f, 9.8f, 4.2f)
            oval(14.8f, 9.8f, 4.2f)
            oval(12f, 14.6f, 4.2f)
        }
    }

    val Gauge: ImageVector = switchIcon("SwitchGauge") {
        line(1.9f) {
            moveTo(3.8f, 16.6f)
            curveTo(4.4f, 7.6f, 19.6f, 7.6f, 20.2f, 16.6f)
        }
        line(1.9f) {
            moveTo(12f, 16.2f)
            lineTo(16.4f, 10.4f)
        }
        solid { oval(12f, 16.4f, 1.5f) }
        line(1.7f) {
            moveTo(6.4f, 19.2f)
            horizontalLineTo(17.6f)
        }
    }

    val Gpu: ImageVector = switchIcon("SwitchGpu") {
        line(1.8f) { roundRect(3f, 6f, 21f, 18f, 2.6f) }
        line(1.8f) {
            oval(8.6f, 12f, 2.6f)
            oval(16.2f, 12f, 2.2f)
        }
        line(1.7f) {
            moveTo(7f, 18f)
            verticalLineTo(20.6f)
            moveTo(10.4f, 18f)
            verticalLineTo(20.6f)
            moveTo(13.8f, 18f)
            verticalLineTo(20.6f)
            moveTo(17.2f, 18f)
            verticalLineTo(20.6f)
        }
    }

    val PostFx: ImageVector = switchIcon("SwitchPostFx") {
        line(2.0f) {
            moveTo(5.2f, 18.8f)
            lineTo(14.8f, 9.2f)
        }
        solid {
            moveTo(16.2f, 3.6f)
            lineTo(17.0f, 5.8f)
            lineTo(19.2f, 6.6f)
            lineTo(17.0f, 7.4f)
            lineTo(16.2f, 9.6f)
            lineTo(15.4f, 7.4f)
            lineTo(13.2f, 6.6f)
            lineTo(15.4f, 5.8f)
            close()
            moveTo(19.4f, 11.4f)
            lineTo(20.0f, 13.0f)
            lineTo(21.6f, 13.6f)
            lineTo(20.0f, 14.2f)
            lineTo(19.4f, 15.8f)
            lineTo(18.8f, 14.2f)
            lineTo(17.2f, 13.6f)
            lineTo(18.8f, 13.0f)
            close()
        }
        line(2.0f) {
            moveTo(15.2f, 14.2f)
            lineTo(19.6f, 18.6f)
        }
    }

    val FrameGen: ImageVector = switchIcon("SwitchFrameGen") {
        line(1.8f) { roundRect(3f, 6f, 15.4f, 18f, 2.4f) }
        line(1.8f) { roundRect(8.6f, 3.4f, 21f, 15.4f, 2.4f) }
        solid {
            moveTo(11f, 6.4f)
            lineTo(16.4f, 9.4f)
            lineTo(11f, 12.4f)
            close()
        }
    }

    val LosslessScale: ImageVector = switchIcon("SwitchLosslessScale") {
        line(1.8f) { roundRect(3.8f, 4.4f, 20.2f, 19.6f, 3f) }
        line(1.9f) {
            moveTo(8.2f, 15.8f)
            lineTo(15.8f, 8.2f)
            moveTo(10.2f, 8.2f)
            horizontalLineTo(15.8f)
            verticalLineTo(13.8f)
            moveTo(13.8f, 15.8f)
            horizontalLineTo(8.2f)
            verticalLineTo(10.2f)
        }
    }

    val Gear: ImageVector = switchIcon("SwitchGear") {
        line(1.9f) { oval(12f, 12f, 4.0f) }
        solid { oval(12f, 12f, 1.5f) }
        line(2.0f) {
            moveTo(12f, 3.4f)
            verticalLineTo(5.8f)
            moveTo(12f, 18.2f)
            verticalLineTo(20.6f)
            moveTo(3.4f, 12f)
            horizontalLineTo(5.8f)
            moveTo(18.2f, 12f)
            horizontalLineTo(20.6f)
            moveTo(5.9f, 5.9f)
            lineTo(7.6f, 7.6f)
            moveTo(16.4f, 16.4f)
            lineTo(18.1f, 18.1f)
            moveTo(18.1f, 5.9f)
            lineTo(16.4f, 7.6f)
            moveTo(7.6f, 16.4f)
            lineTo(5.9f, 18.1f)
        }
    }

    val Folder: ImageVector = switchIcon("SwitchFolder") {
        line(1.8f) {
            moveTo(3.4f, 7.6f)
            curveTo(3.4f, 6.4f, 4.4f, 5.4f, 5.6f, 5.4f)
            horizontalLineTo(9.4f)
            lineTo(11.4f, 7.8f)
            horizontalLineTo(18.4f)
            curveTo(19.6f, 7.8f, 20.6f, 8.8f, 20.6f, 10.0f)
            verticalLineTo(17.2f)
            curveTo(20.6f, 18.4f, 19.6f, 19.4f, 18.4f, 19.4f)
            horizontalLineTo(5.6f)
            curveTo(4.4f, 19.4f, 3.4f, 18.4f, 3.4f, 17.2f)
            close()
        }
    }

    val FolderOpen: ImageVector = switchIcon("SwitchFolderOpen") {
        line(1.8f) {
            moveTo(3.4f, 17.6f)
            verticalLineTo(7.6f)
            curveTo(3.4f, 6.4f, 4.4f, 5.4f, 5.6f, 5.4f)
            horizontalLineTo(9.4f)
            lineTo(11.4f, 7.8f)
            horizontalLineTo(17.4f)
            curveTo(18.6f, 7.8f, 19.6f, 8.8f, 19.6f, 10.0f)
            verticalLineTo(11.2f)
        }
        line(1.8f) {
            moveTo(3.4f, 17.8f)
            lineTo(6.2f, 11.4f)
            horizontalLineTo(21.2f)
            lineTo(18.4f, 17.8f)
            close()
        }
    }

    val CheckCircle: ImageVector = switchIcon("SwitchCheckCircle") {
        line(1.9f) {
            oval(12f, 12f, 8.4f)
            moveTo(8.0f, 12.4f)
            lineTo(10.8f, 15.2f)
            lineTo(16.2f, 9.4f)
        }
    }

    val Report: ImageVector = switchIcon("SwitchReport") {
        line(1.8f) { roundRect(5f, 3.6f, 19f, 20.4f, 2.4f) }
        line(1.8f) {
            moveTo(8.4f, 8.2f)
            horizontalLineTo(15.6f)
            moveTo(8.4f, 11.8f)
            horizontalLineTo(15.6f)
            moveTo(8.4f, 15.4f)
            horizontalLineTo(12.4f)
        }
        solid { oval(15.6f, 16.4f, 1.2f) }
    }

    val Info: ImageVector = switchIcon("SwitchInfo") {
        line(1.9f) { oval(12f, 12f, 8.4f) }
        solid { oval(12f, 7.8f, 1.1f) }
        line(2.0f) {
            moveTo(12f, 11.0f)
            verticalLineTo(16.6f)
        }
    }
}

private fun switchIcon(
    name: String,
    block: ImageVector.Builder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply(block).build()

private fun ImageVector.Builder.solid(
    fillType: PathFillType = PathFillType.NonZero,
    block: PathBuilder.() -> Unit
) {
    path(
        fill = SolidColor(Color.Black),
        fillAlpha = 1f,
        stroke = null,
        strokeAlpha = 1f,
        strokeLineWidth = 0f,
        strokeLineCap = StrokeCap.Butt,
        strokeLineJoin = StrokeJoin.Miter,
        strokeLineMiter = 4f,
        pathFillType = fillType
    ) {
        block()
    }
}

private fun ImageVector.Builder.line(
    width: Float = 1.9f,
    block: PathBuilder.() -> Unit
) {
    path(
        fill = null,
        fillAlpha = 1f,
        stroke = SolidColor(Color.Black),
        strokeAlpha = 1f,
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        strokeLineMiter = 4f,
        pathFillType = PathFillType.NonZero
    ) {
        block()
    }
}

private fun PathBuilder.oval(cx: Float, cy: Float, rx: Float, ry: Float = rx) {
    moveTo(cx + rx, cy)
    arcTo(rx, ry, 0f, true, true, cx - rx, cy)
    arcTo(rx, ry, 0f, true, true, cx + rx, cy)
    close()
}

private fun PathBuilder.roundRect(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    radius: Float
) {
    val r = minOf(radius, (right - left) / 2f, (bottom - top) / 2f)
    moveTo(left + r, top)
    horizontalLineTo(right - r)
    arcTo(r, r, 0f, false, true, right, top + r)
    verticalLineTo(bottom - r)
    arcTo(r, r, 0f, false, true, right - r, bottom)
    horizontalLineTo(left + r)
    arcTo(r, r, 0f, false, true, left, bottom - r)
    verticalLineTo(top + r)
    arcTo(r, r, 0f, false, true, left + r, top)
    close()
}

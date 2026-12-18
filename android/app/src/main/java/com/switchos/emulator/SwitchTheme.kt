package com.switchos.emulator

import androidx.compose.ui.graphics.Color

enum class SwitchThemeMode { LIGHT, DARK }
enum class SwitchLanguage { ES, EN }

data class SwitchPalette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val selectionCyan: Color,
    val accentRed: Color
)

fun paletteFor(mode: SwitchThemeMode): SwitchPalette = when (mode) {
    SwitchThemeMode.LIGHT -> SwitchPalette(
        background = Color(0xFFEBECEE),
        surface = Color(0xFFFFFFFF),
        surfaceAlt = Color(0xFFF3F4F6),
        border = Color(0xFFD1D5DB),
        textPrimary = Color(0xFF1E293B),
        textSecondary = Color(0xFF64748B),
        selectionCyan = Color(0xFF00C2E0),
        accentRed = Color(0xFFE60012)
    )
    SwitchThemeMode.DARK -> SwitchPalette(
        background = Color(0xFF2D2D2D),
        surface = Color(0xFF383838),
        surfaceAlt = Color(0xFF242424),
        border = Color(0xFF4A4A4A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFCBD5E1),
        selectionCyan = Color(0xFF19D3F3),
        accentRed = Color(0xFFE60012)
    )
}

data class RomLibraryItem(
    val id: String,
    val title: String,
    val formatLabel: String,
    val extension: String,
    val sha256Short: String,
    val isExecutableChip8: Boolean,
    val romBytes: ByteArray?,
    val parseResult: RomParseResult?
)

object Chip8Builtin {
    // Public domain 1977 CHIP-8 Maze (Joseph Weisbecker)
    val MAZE_BYTES = byteArrayOf(
        0x60.toByte(), 0x00, 0x61.toByte(), 0x00, 0xA2.toByte(), 0x22, 0xC2.toByte(), 0x01,
        0x32, 0x01, 0xA2.toByte(), 0x1E, 0xD0.toByte(), 0x14, 0x70, 0x04,
        0x30, 0x40, 0x12, 0x04, 0x60.toByte(), 0x00, 0x71, 0x04,
        0x31, 0x20, 0x12, 0x04, 0x12, 0x1C, 0x80.toByte(), 0x40,
        0x20, 0x10, 0x20, 0x40, 0x80.toByte(), 0x10
    )
}

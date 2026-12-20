// SPDX-FileCopyrightText: Copyright 2026 SwitchOS UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.compose.ui.graphics.Color
import java.util.Locale

enum class SwitchThemeMode { LIGHT, DARK }

enum class SwitchLanguage(val code: String, val nativeName: String) {
    ES("es", "Español"),
    EN("en", "English"),
    AR("ar", "العربية"),
    CKB("ckb", "کوردی"),
    CS("cs", "Čeština"),
    DE("de", "Deutsch"),
    FA("fa", "فارسی"),
    FR("fr", "Français"),
    HE("he", "עברית"),
    HU("hu", "Magyar"),
    ID("id", "Bahasa Indonesia"),
    IT("it", "Italiano"),
    JA("ja", "日本語"),
    KO("ko", "한국어"),
    NB("nb", "Norsk bokmål"),
    PL("pl", "Polski"),
    PT_BR("pt-BR", "Português (Brasil)"),
    PT_PT("pt-PT", "Português (Portugal)"),
    RU("ru", "Русский"),
    SR("sr", "Српски"),
    TH("th", "ไทย"),
    UK("uk", "Українська"),
    VI("vi", "Tiếng Việt"),
    ZH_CN("zh-CN", "简体中文"),
    ZH_TW("zh-TW", "繁體中文");

    companion object {
        /** Order used by the native APP_LANGUAGE setting and values/arrays.xml. */
        val PREFERENCE_CODES: List<String> = listOf(
            "system", "en", "es", "fr", "de", "it", "pt", "pt-BR", "ru", "ja", "ko",
            "zh-CN", "zh-TW", "pl", "cs", "nb", "hu", "uk", "vi", "id", "ar", "ckb", "fa", "he", "sr",
            "th"
        )

        fun preferenceIndexForCode(code: String?): Int {
            val normalized = when (val lower = code?.lowercase(Locale.ROOT)) {
                null, "" -> "system"
                "pt-pt" -> "pt"
                else -> lower
            }
            return PREFERENCE_CODES.indexOfFirst { it.equals(normalized, ignoreCase = true) }
                .takeIf { it >= 0 } ?: 0
        }

        fun preferenceCodeForIndex(index: Int): String =
            PREFERENCE_CODES.getOrElse(index) { "system" }

        fun localeForPreferenceCode(code: String): Locale = when {
            code.contains("-") -> {
                val parts = code.split("-")
                Locale.Builder().setLanguage(parts[0]).setRegion(parts[1]).build()
            }
            code == "pt" -> Locale.Builder().setLanguage("pt").setRegion("PT").build()
            else -> Locale.Builder().setLanguage(code).build()
        }

        fun fromCode(code: String?): SwitchLanguage? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }

        fun fromLocale(locale: Locale): SwitchLanguage {
            val language = locale.language.lowercase(Locale.ROOT)
            val country = locale.country.uppercase(Locale.ROOT)
            if (language == "pt") return if (country == "PT") PT_PT else PT_BR
            if (language == "zh") {
                return if (country in setOf("TW", "HK", "MO")) ZH_TW else ZH_CN
            }
            val normalized = if (language == "no") "nb" else language
            return entries.firstOrNull {
                it.code.substringBefore('-').equals(normalized, ignoreCase = true)
            } ?: EN
        }
    }
}

data class SwitchPalette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val selectionCyan: Color,
    val accentRed: Color,
    val labelBlue: Color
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
        accentRed = Color(0xFFE60012),
        labelBlue = Color(0xFF2E6BD6)
    )
    SwitchThemeMode.DARK -> SwitchPalette(
        background = Color(0xFF2D2D2D),
        surface = Color(0xFF383838),
        surfaceAlt = Color(0xFF242424),
        border = Color(0xFF4A4A4A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFCBD5E1),
        selectionCyan = Color(0xFF19D3F3),
        accentRed = Color(0xFFE60012),
        labelBlue = Color(0xFF7FB4FF)
    )
}

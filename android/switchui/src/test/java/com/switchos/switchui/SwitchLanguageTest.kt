package com.switchos.switchui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class SwitchLanguageTest {
    @Test
    fun preferenceIndexAndCodeRoundTrip() {
        assertEquals("system", SwitchLanguage.preferenceCodeForIndex(0))
        assertEquals("pt", SwitchLanguage.preferenceCodeForIndex(6))
        assertEquals(6, SwitchLanguage.preferenceIndexForCode("pt"))
        assertEquals(6, SwitchLanguage.preferenceIndexForCode("pt-PT"))
        assertEquals(SwitchLanguage.PREFERENCE_CODES.size, SwitchLanguage.PREFERENCE_CODES.toSet().size)
    }

    @Test
    fun unknownLanguageFallsBackToSystem() {
        assertEquals(0, SwitchLanguage.preferenceIndexForCode(null))
        assertEquals(0, SwitchLanguage.preferenceIndexForCode("unknown"))
        assertEquals("system", SwitchLanguage.preferenceCodeForIndex(-1))
        assertEquals("system", SwitchLanguage.preferenceCodeForIndex(999))
    }

    @Test
    fun localeForPreferenceCodeUsesRegion() {
        assertEquals(Locale("pt", "PT"), SwitchLanguage.localeForPreferenceCode("pt"))
        assertEquals(Locale("pt", "BR"), SwitchLanguage.localeForPreferenceCode("pt-BR"))
        assertEquals(Locale("zh", "CN"), SwitchLanguage.localeForPreferenceCode("zh-CN"))
        assertEquals(Locale("es"), SwitchLanguage.localeForPreferenceCode("es"))
    }
}

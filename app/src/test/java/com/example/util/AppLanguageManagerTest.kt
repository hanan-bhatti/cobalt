package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageManagerTest {

    @Test
    fun systemSelectionMatchesExactOrBaseSupportedLanguage() {
        val supported = listOf("en", "es", "fr")

        val exact = AppLanguageManager.resolveLanguageSelection("system", listOf("es"), supported)
        assertEquals("system", exact.selectedKey)
        assertEquals("es", exact.effectiveTag)
        assertTrue(exact.systemLanguageSupported)

        val regional = AppLanguageManager.resolveLanguageSelection("system", listOf("fr-CA", "en-US"), supported)
        assertEquals("fr", regional.effectiveTag)
        assertTrue(regional.systemLanguageSupported)
    }

    @Test
    fun systemSelectionFallsBackToEnglishWhenDeviceLanguageIsMissing() {
        val supported = listOf("en", "es")

        val resolved = AppLanguageManager.resolveLanguageSelection("system", listOf("ur-PK"), supported)
        assertEquals("system", resolved.selectedKey)
        assertEquals("en", resolved.effectiveTag)
        assertEquals("ur-PK", resolved.systemLanguageTag)
        assertFalse(resolved.systemLanguageSupported)
    }

    @Test
    fun explicitSelectionUsesSupportedLanguageOrFallsBackToEnglish() {
        val supported = listOf("en", "de")

        val explicit = AppLanguageManager.resolveLanguageSelection("de", listOf("ur-PK"), supported)
        assertEquals("de", explicit.selectedKey)
        assertEquals("de", explicit.effectiveTag)

        val unknown = AppLanguageManager.resolveLanguageSelection("ja", listOf("ur-PK"), supported)
        assertEquals("en", unknown.selectedKey)
        assertEquals("en", unknown.effectiveTag)
    }
}

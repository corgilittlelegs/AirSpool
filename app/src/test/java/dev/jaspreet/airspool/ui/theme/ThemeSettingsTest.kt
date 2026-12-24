package dev.jaspreet.airspool.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSettingsTest {

    @Test
    fun `fromStorageKey parses known values`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("dark"))
    }

    @Test
    fun `fromStorageKey falls back to SYSTEM for null or unknown values`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("sepia"))
    }

    @Test
    fun `default ThemeSettings follows system with Material You enabled`() {
        val defaults = ThemeSettings()
        assertEquals(ThemeMode.SYSTEM, defaults.mode)
        assertTrue(defaults.dynamicColor)
    }

    @Test
    fun `storage keys are unique across ThemeMode entries`() {
        val keys = ThemeMode.entries.map { it.storageKey }
        assertEquals(keys.size, keys.distinct().size)
    }
}

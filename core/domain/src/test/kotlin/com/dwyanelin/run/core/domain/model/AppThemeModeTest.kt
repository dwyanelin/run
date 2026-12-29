package com.dwyanelin.run.core.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppThemeModeTest {
    @Test
    fun `defaults to SYSTEM theme mode`() {
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.default())
        assertEquals(
            listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK),
            AppThemeMode.entries
        )
    }

    @Test
    fun `resolves dark theme accurately across all modes and system states`() {
        assertTrue(AppThemeMode.SYSTEM.resolveDarkTheme(isSystemInDarkTheme = true))
        assertFalse(AppThemeMode.SYSTEM.resolveDarkTheme(isSystemInDarkTheme = false))

        assertFalse(AppThemeMode.LIGHT.resolveDarkTheme(isSystemInDarkTheme = true))
        assertFalse(AppThemeMode.LIGHT.resolveDarkTheme(isSystemInDarkTheme = false))

        assertTrue(AppThemeMode.DARK.resolveDarkTheme(isSystemInDarkTheme = true))
        assertTrue(AppThemeMode.DARK.resolveDarkTheme(isSystemInDarkTheme = false))
    }

    @Test
    fun `ThemeConfig defaults to SYSTEM without dynamic color and enforces value equality`() {
        val defaultConfig = ThemeConfig.default()
        assertEquals(AppThemeMode.SYSTEM, defaultConfig.themeMode)
        assertFalse(defaultConfig.dynamicColorEnabled)

        val sameValues = ThemeConfig(AppThemeMode.SYSTEM, dynamicColorEnabled = false)
        val differentMode = ThemeConfig(AppThemeMode.LIGHT, dynamicColorEnabled = false)
        val differentDynamic = ThemeConfig(AppThemeMode.SYSTEM, dynamicColorEnabled = true)

        assertTrue(defaultConfig == defaultConfig)
        assertEquals(defaultConfig, sameValues)
        assertEquals(defaultConfig.hashCode(), sameValues.hashCode())
        assertNotEquals(defaultConfig, differentMode)
        assertNotEquals(defaultConfig, differentDynamic)
        assertFalse(defaultConfig.equals("not-a-theme-config"))
    }
}

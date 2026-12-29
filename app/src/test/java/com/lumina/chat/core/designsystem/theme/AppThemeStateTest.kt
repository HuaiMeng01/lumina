package com.lumina.chat.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeStateTest {

    @Test
    fun autoDarkModeFollowsSystemUntilManualSelection() {
        val saved = mutableListOf<AppearanceSettings>()
        val state = AppThemeState(
            initial = AppearanceSettings(
                themeMode = ThemeMode.Light,
                autoDarkMode = true,
                predictiveBack = true,
                hapticFeedback = true,
            ),
            onChanged = { saved += it },
        )

        assertTrue(state.effectiveDark(systemDark = true))
        assertEquals(ThemeMode.Dark, state.effectiveMode(systemDark = true))
        assertFalse(state.effectiveDark(systemDark = false))

        state.selectManualMode(ThemeMode.Light)

        assertFalse(state.autoDarkMode)
        assertEquals(ThemeMode.Light, state.mode)
        assertFalse(state.effectiveDark(systemDark = true))
        assertEquals(1, saved.size)
        assertEquals(ThemeMode.Light, saved.last().themeMode)
        assertFalse(saved.last().autoDarkMode)
    }

    @Test
    fun togglesPersistSnapshotsAndKeepUnrelatedFields() {
        val saved = mutableListOf<AppearanceSettings>()
        val state = AppThemeState(
            initial = AppearanceSettings(autoDarkMode = false, themeMode = ThemeMode.Dark),
            onChanged = { saved += it },
        )

        state.predictiveBack = false
        state.hapticFeedback = false
        state.advancedMaterial = false
        state.dynamicColor = true

        val last = saved.last()
        assertEquals(4, saved.size)
        assertEquals(ThemeMode.Dark, last.themeMode)
        assertFalse(last.autoDarkMode)
        assertFalse(last.predictiveBack)
        assertFalse(last.hapticFeedback)
        assertFalse(last.advancedMaterial)
        assertTrue(last.dynamicColor)
    }
}
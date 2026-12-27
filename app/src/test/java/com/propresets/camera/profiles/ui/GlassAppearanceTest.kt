package com.propresets.camera.profiles.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GlassAppearanceTest {
    @Test fun nineSelectableAppearancesHaveDistinctPalettes() {
        val modes = AppThemeMode.entries.filter { it !in setOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT) }
        assertEquals(9, modes.size)
        assertEquals(modes.map { it.appearanceId() }.toSet(), glassAppearances.map { it.id }.toSet())
        assertEquals(9, glassAppearances.map { it.background }.distinct().size)
        assertEquals(9, glassAppearances.map { it.accent }.distinct().size)
        glassAppearances.forEach { assertNotEquals(it.background, it.text) }
    }
}

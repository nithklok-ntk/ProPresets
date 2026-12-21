package com.propresets.camera.profiles.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ManualTextScaleTest {
    @Test
    fun appScaleIsClampedToSupportedRange() {
        assertEquals(MANUAL_TEXT_SCALE_MIN, clampManualTextScale(0.1f))
        assertEquals(1.15f, clampManualTextScale(1.15f))
        assertEquals(MANUAL_TEXT_SCALE_MAX, clampManualTextScale(2f))
    }

    @Test
    fun appScaleMultipliesWithoutDiscardingSystemFontScale() {
        assertEquals(1.725f, manualScaledFontScale(1.5f, 1.15f), 0.0001f)
        assertEquals(1.5f, manualScaledFontScale(1.5f, 1f), 0.0001f)
    }

    @Test
    fun presetsMatchTheApprovedSteps() {
        assertEquals(listOf(0.85f, 1f, 1.15f, 1.30f, 1.50f, 1.75f), MANUAL_TEXT_SCALE_PRESETS)
    }
}

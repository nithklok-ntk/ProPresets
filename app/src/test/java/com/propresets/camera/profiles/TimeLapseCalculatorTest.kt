package com.propresets.camera.profiles

import com.propresets.camera.profiles.model.TimeLapseCalculator
import com.propresets.camera.profiles.model.TimeLapseDurationUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeLapseCalculatorTest {
    @Test
    fun calculatesFramesOutputDurationAndAcceleration() {
        val result = TimeLapseCalculator.calculate(
            sessionMinutes = 60.0,
            intervalSeconds = 2.0,
            outputFramesPerSecond = 30.0,
        )

        assertEquals(1_800, result?.frameCount)
        assertEquals(60.0, result?.outputDurationSeconds ?: 0.0, 0.0)
        assertEquals(60.0, result?.accelerationFactor ?: 0.0, 0.0)
        assertFalse(result?.exposureMayExceedInterval ?: true)
        assertFalse(result?.processingMayExceedInterval ?: true)
    }

    @Test
    fun flagsExposureAndProcessingThatMayConsumeTheWholeInterval() {
        val result = TimeLapseCalculator.calculate(
            sessionMinutes = 10.0,
            intervalSeconds = 2.0,
            outputFramesPerSecond = 24.0,
            exposureSeconds = 2.0,
            processingSeconds = 0.1,
        )

        assertTrue(result?.exposureMayExceedInterval == true)
        assertTrue(result?.processingMayExceedInterval == true)
    }

    @Test
    fun rejectsNonPositiveAndExcessiveInputs() {
        assertNull(TimeLapseCalculator.calculate(0.0, 2.0, 30.0))
        assertNull(TimeLapseCalculator.calculate(10.0, 0.0, 30.0))
        assertNull(TimeLapseCalculator.calculate(10.0, 2.0, 121.0))
        assertNull(TimeLapseCalculator.calculate(1_440.0, 0.1, 30.0))
        assertNull(TimeLapseCalculator.calculate(Double.NaN, 2.0, 30.0))
    }

    @Test
    fun calculatesLongSessionsWithExplicitUnitsAndKeepsResolutionAsMetadata() {
        val result = TimeLapseCalculator.calculate(
            sessionDuration = 2.0,
            sessionUnit = TimeLapseDurationUnit.HOURS,
            intervalDuration = 5.0,
            intervalUnit = TimeLapseDurationUnit.MINUTES,
            outputFramesPerSecond = 30.0,
            outputResolution = "4K",
        )

        assertEquals(24, result?.frameCount)
        assertEquals(0.8, result?.outputDurationSeconds ?: 0.0, 0.0001)
        assertEquals(9_000.0, result?.accelerationFactor ?: 0.0, 0.0)
        assertEquals("4K", result?.outputResolution)
    }

    @Test
    fun acceptsSubMinuteSessionsAndIntervals() {
        val result = TimeLapseCalculator.calculate(
            sessionDuration = 30.0,
            sessionUnit = TimeLapseDurationUnit.SECONDS,
            intervalDuration = 5.0,
            intervalUnit = TimeLapseDurationUnit.SECONDS,
            outputFramesPerSecond = 24.0,
        )

        assertEquals(6, result?.frameCount)
    }
}

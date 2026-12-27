package com.propresets.camera.profiles

import com.propresets.camera.profiles.model.adjustedExposureSeconds
import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.withEditedParameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExposureConversionTest {
    @Test fun scalesWithApertureSquaredAndInverseIso() {
        assertEquals(0.001, adjustedExposureSeconds(0.001, 100.0, 1.9, 100.0)!!, 1e-12)
        assertEquals(0.002, adjustedExposureSeconds(0.001, 100.0, 1.9, 50.0)!!, 1e-12)
        assertEquals(0.004, adjustedExposureSeconds(0.001, 100.0, 3.8, 100.0)!!, 1e-12)
        assertNull(adjustedExposureSeconds(0.001, 100.0, Double.NaN, 100.0))
        assertNull(adjustedExposureSeconds(0.001, 100.0, 1.9, 0.0))
        assertEquals(0.004, adjustedExposureSeconds(0.001, 100.0, 4.0, 100.0, 2.0)!!, 1e-12)
    }

    @Test fun editingInvalidatesCalculatedReferencesButKeepsSolarSafety() {
        val original = CaptureVariant("solar", "Solar", "", emptyList(), referenceAperture = 1.9,
            referenceEv100 = 14.0, requiredNdStops = 3.0, solarFilterRequired = true)
        val edited = original.withEditedParameters(listOf(ProfileParameter("exposure.iso", ParameterState.MANUAL, ParameterValue.Numeric(100.0, "1"))))
        assertNull(edited.referenceAperture)
        assertNull(edited.referenceEv100)
        assertNull(edited.requiredNdStops)
        assertEquals(true, edited.solarFilterRequired)
    }
}

package com.propresets.camera.profiles.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.propresets.camera.profiles.data.transfer.CaptureVariantCodec
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ProfileParameterKeys
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.log2

@RunWith(AndroidJUnit4::class)
class CaptureVariantsContractTest {
    @Test fun allPackagedConfigurationsDecodeAndRoundTrip() = runBlocking {
        val catalog = ManualCatalogV2Provider.load(InstrumentationRegistry.getInstrumentation().targetContext)
        assertEquals(348, catalog.profiles.size)
        assertEquals(1570, catalog.profiles.sumOf { it.variants.size })
        catalog.profiles.forEach { profile ->
            assertTrue(profile.id, profile.variants.isNotEmpty())
            assertEquals(profile.id, profile.parameters, profile.variants.first().parameters)
            val decoded = CaptureVariantCodec.decode(CaptureVariantCodec.encode(profile.variants))
            assertEquals(profile.id, profile.variants, decoded)
            profile.variants.forEach { variant ->
                fun numeric(key: String) = (variant.parameters.firstOrNull { it.key == key }?.value as? ParameterValue.Numeric)?.value
                val shutter = numeric(ProfileParameterKeys.SHUTTER_SPEED)
                val fps = numeric(ProfileParameterKeys.CAPTURE_FPS)
                val interval = numeric(ProfileParameterKeys.TIME_LAPSE_INTERVAL)
                if (shutter != null && fps != null) assertTrue(profile.id, shutter <= 1 / fps + 1e-9)
                if (shutter != null && interval != null) assertTrue(profile.id, shutter < interval)
                val iso = numeric(ProfileParameterKeys.ISO)
                val aperture = variant.referenceAperture
                val ev = variant.referenceEv100
                if (shutter != null && iso != null && aperture != null && ev != null) {
                    assertTrue(profile.id + "/" + variant.id,
                        abs(log2(aperture * aperture / shutter * 100 / iso) + (variant.requiredNdStops ?: 0.0) - ev) < 0.15)
                }
            }
        }
    }
}

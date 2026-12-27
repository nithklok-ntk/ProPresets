package com.propresets.camera.profiles

import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.selectedVariant
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultVariantSelectionTest {
    @Test fun factoryRecommendationAndSavedChoiceAreIndependent() {
        val first = CaptureVariant("first", "First", "", emptyList())
        val recommended = CaptureVariant("recommended", "Recommended", "", emptyList())
        val profile = PhotoProfile("factory.test", "Test", "nature", "Description", "Intent", emptyList(),
            emptyList(), null, null, emptyList(), emptyList(), true, 1, null, false, 0, 0, 0,
            variants = listOf(first, recommended), defaultVariantId = recommended.id)
        assertEquals("recommended", profile.selectedVariant(null)?.id)
        assertEquals("first", profile.selectedVariant("first")?.id)
        assertEquals("recommended", profile.selectedVariant("missing")?.id)
    }
}

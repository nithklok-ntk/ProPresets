package com.propresets.camera.profiles.ui

import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogPresentationStateTest {
    @Test
    fun lensFilterSeparatesFacingAndNormalizesWideRecommendations() {
        val profile = FactoryProfileCatalog.profiles.first().copy(lensRecommendation = "wide")
        assertTrue(profileMatchesRecommendedLens(profile, "ultra-wide"))
        assertFalse(profileMatchesRecommendedLens(profile, "telephoto"))
        assertTrue(profileMatchesRecommendedLens(profile, "all"))

        val frontAvailability = profile.copy(lensRecommendation = "front_available")
        assertFalse(hasRecommendedPhoneLens(frontAvailability))
        assertFalse(profileMatchesRecommendedLens(frontAvailability, "ultra-wide"))
        assertFalse(profileMatchesRecommendedLens(frontAvailability, "main"))
    }

    @Test
    fun lensFilterCanMatchAnyOfMultipleProfileRecommendations() {
        val profile = FactoryProfileCatalog.profiles.first().copy(
            lensRecommendation = "main|wide",
            accessories = listOf(
                com.propresets.camera.profiles.model.ProfileAccessory(
                    id = "optional-wide",
                    typeCode = com.propresets.camera.profiles.model.ProfileAccessoryTypes.CUSTOM,
                    recommendedPhoneLens = "ultra-wide",
                ),
            ),
        )
        assertTrue(profileMatchesRecommendedLens(profile, "main"))
        assertTrue(profileMatchesRecommendedLens(profile, "ultra-wide"))
        assertFalse(profileMatchesRecommendedLens(profile, "macro"))
    }

    @Test
    fun sharedCatalogStateCarriesOneTextScaleAndIndependentFavoritesFilter() {
        val state = CatalogUiState()
        state.textScale = 1.35f
        state.favoritesOnly = true
        state.scopeId = "custom"

        assertEquals(1.35f, state.textScale)
        assertTrue(state.favoritesOnly)
        assertEquals("custom", state.scopeId)
    }

    @Test
    fun textScaleIncludesRequiredBoundariesAndResetValue() {
        assertEquals(0.85f, MANUAL_TEXT_SCALE_PRESETS.first(), 0.001f)
        assertEquals(1f, MANUAL_TEXT_SCALE_PRESETS[1], 0.001f)
        assertEquals(1.75f, MANUAL_TEXT_SCALE_PRESETS.last(), 0.001f)
        assertEquals(0.85f, clampManualTextScale(0f), 0.001f)
        assertEquals(1.75f, clampManualTextScale(2f), 0.001f)
    }
}

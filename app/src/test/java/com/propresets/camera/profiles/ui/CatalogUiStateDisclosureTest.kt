package com.propresets.camera.profiles.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogUiStateDisclosureTest {
    @Test
    fun profileDisclosureSectionsCanExpandIndependentlyAndRemainOpenTogether() {
        val state = CatalogUiState()

        state.toggleGuideSection("factory.moon", "advanced")
        state.toggleGuideSection("factory.moon", "conditions")

        assertTrue(state.isGuideSectionExpanded("factory.moon", "advanced"))
        assertTrue(state.isGuideSectionExpanded("factory.moon", "conditions"))
        assertFalse(state.isGuideSectionExpanded("factory.mountain", "advanced"))

        state.toggleGuideSection("factory.moon", "advanced")
        assertFalse(state.isGuideSectionExpanded("factory.moon", "advanced"))
        assertTrue(state.isGuideSectionExpanded("factory.moon", "conditions"))
    }
}

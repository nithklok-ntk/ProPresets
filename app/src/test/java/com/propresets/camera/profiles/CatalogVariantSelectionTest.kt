package com.propresets.camera.profiles

import com.propresets.camera.profiles.ui.CatalogUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogVariantSelectionTest {
    @Test fun selectionsAreIndependentPerProfileAndRestoredFromStorage() {
        val stored = mutableMapOf<String, String>()
        val state = CatalogUiState(persistVariant = { profile, variant -> stored[profile] = variant })
        state.selectVariant("factory.day", "sun")
        state.selectVariant("factory.night", "tripod")
        val restored = CatalogUiState(stored.toMap())
        assertEquals("sun", restored.variantId("factory.day"))
        assertEquals("tripod", restored.variantId("factory.night"))
        assertNull(restored.variantId("factory.other"))
        restored.selectVariant("factory.day", "shade")
        assertEquals("tripod", restored.variantId("factory.night"))
    }

    @Test fun selectingTheSameVariantDoesNotWriteAgain() {
        var writes = 0
        val state = CatalogUiState(mapOf("p" to "v")) { _, _ -> writes++ }
        state.selectVariant("p", "v")
        assertEquals(0, writes)
        state.selectVariant("p", "other")
        assertEquals(1, writes)
    }
}

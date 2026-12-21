package com.propresets.camera.profiles

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraLaunchContextTest {
    @Test
    fun capturesAllCatalogSelectionsAndFiltersWithoutCanonicalizingAll() {
        val filters = ProfileFilterSnapshot(
            query = "luna",
            scopeId = "all",
            favoritesOnly = true,
            cameraFacingId = "REAR",
            lensId = "telephoto",
            alphabetical = true,
        )
        val context = createCameraLaunchContext(
            requestId = "request-42",
            catalog = CatalogNavigationSnapshot(
                modeId = "PHOTO",
                categoryId = "all",
                subcategoryId = "all",
                profileId = "factory.full-moon",
                filters = filters,
            ),
            explicitProfileId = null,
            selectedProfileId = null,
            savedProfileId = "factory.old-selection",
        )

        assertEquals("request-42", context.requestId)
        assertEquals("PHOTO", context.modeId)
        assertEquals("all", context.categoryId)
        assertEquals("all", context.subcategoryId)
        assertEquals("factory.full-moon", context.profileId)
        assertEquals(filters, context.filters)
    }

    @Test
    fun explicitProfileWinsWithoutReplacingCatalogSnapshot() {
        val catalog = CatalogNavigationSnapshot(
            modeId = "TIME_LAPSE",
            categoryId = "all",
            subcategoryId = "all",
            profileId = "factory.catalog-selection",
            filters = ProfileFilterSnapshot(query = "sunset"),
        )

        val context = createCameraLaunchContext(
            requestId = "request-43",
            catalog = catalog,
            explicitProfileId = "custom.explicit-selection",
            selectedProfileId = "factory.activity-selection",
            savedProfileId = "factory.saved-selection",
        )

        assertEquals("custom.explicit-selection", context.profileId)
        assertEquals("TIME_LAPSE", context.modeId)
        assertEquals("all", context.categoryId)
        assertEquals("all", context.subcategoryId)
        assertEquals(catalog.filters, context.filters)
    }
}

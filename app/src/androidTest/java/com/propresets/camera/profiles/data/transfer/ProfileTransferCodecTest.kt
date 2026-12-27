package com.propresets.camera.profiles.data.transfer

import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileAccessory
import com.propresets.camera.profiles.model.ProfileAccessoryTypes
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileTransferCodecTest {
    @Test
    fun roundTripPreservesGuidanceAndImportCreatesFreshCustomIdentity() {
        val source = customProfile()

        val imported = ProfileTransferCodec.decode(ProfileTransferCodec.encode(listOf(source))).single()

        assertNotEquals(source.id, imported.id)
        assertEquals(source.name, imported.name)
        assertEquals(source.description, imported.description)
        assertEquals(source.parameters, imported.parameters)
        assertEquals(source.accessories, imported.accessories)
        assertEquals(source.subcategoryId, imported.subcategoryId)
        assertEquals(source.compatibleCameraFacings, imported.compatibleCameraFacings)
        assertFalse(imported.isFactory)
        assertTrue("Portable JSON must preserve the favorite state", imported.isFavorite)
        assertTrue(imported.createdAtEpochMillis > 0)
    }

    @Test
    fun factoryProfilesCannotBeExportedOrImportedAsCustom() {
        val error = runCatching { ProfileTransferCodec.encode(listOf(FactoryProfileCatalog.profiles.first())) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun numericRangesAndLegacySchemaOneRemainTransferable() {
        val source = customProfile().copy(
            parameters = customProfile().parameters + ProfileParameter(
                "video.capture_fps",
                ParameterState.MANUAL,
                ParameterValue.NumericRange(24.0, 60.0, "fps"),
            ),
        )

        val imported = ProfileTransferCodec.decode(ProfileTransferCodec.encode(listOf(source))).single()

        assertEquals(source.parameters, imported.parameters)
        val legacyJson = ProfileTransferCodec.encode(listOf(customProfile())).replace(Regex("\"schemaVersion\"\\s*:\\s*5"), "\"schemaVersion\":1")
        assertEquals(100.0, (ProfileTransferCodec.decode(legacyJson).single().parameters.single().value as ParameterValue.Numeric).value, 0.0)
    }

    @Test fun versionFivePreservesCompleteVariantsAndSafetyMetadata() {
        val source = customProfile().copy(variants = listOf(CaptureVariant(
            "solar", "Filtro confirmado", "Solo con filtro", customProfile().parameters,
            referenceAperture = 1.9, referenceEv100 = 14.0, solarFilterRequired = true,
            conditionsJson = """{"all":[{"path":"user.certifiedSolarFilterConfirmed","op":"EQ","value":true}]}""",
            unknownPolicy = "DISPLAY_ONLY", evidence = "CALCULATED_OR_EDITORIAL_NOT_PHYSICAL",
        )))
        val imported = ProfileTransferCodec.decode(ProfileTransferCodec.encode(listOf(source))).single()
        assertEquals(source.variants, imported.variants)
    }

    @Test
    fun versionFourTransferCarriesImageAndSubcategoryWithoutExportingPrivateStorageKey() {
        val source = customProfile().copy(customArtworkKey = "private-device-key.jpg", subcategoryId = "urban-night")
        val imageBytes = byteArrayOf(1, 2, 3, 4)
        val json = ProfileTransferCodec.encodeWithArtwork(listOf(source), mapOf(source.id to imageBytes))
        val imported = ProfileTransferCodec.decodeWithArtwork(json).single()

        assertEquals(imageBytes.toList(), imported.artworkBytes?.toList())
        assertNotEquals(source.id, imported.profile.id)
        assertNull(imported.profile.customArtworkKey)
        assertEquals("urban-night", imported.profile.subcategoryId)
        assertTrue("Version 4 must preserve favorite state", imported.profile.isFavorite)
        assertEquals(source.parameters, imported.profile.parameters)
        assertEquals(source.description, imported.profile.description)
        val repeatedImport = ProfileTransferCodec.decodeWithArtwork(json).single()
        assertNotEquals(imported.profile.id, repeatedImport.profile.id)
        assertEquals(imageBytes.toList(), repeatedImport.artworkBytes?.toList())
    }

    private fun customProfile() = PhotoProfile(
        id = "custom-transfer-source",
        name = "Night skyline",
        categoryId = "urban",
        description = "City lights while preserving highlight detail.",
        intent = "Low noise and controlled highlights.",
        recommendedConditions = listOf("Use a stable support."),
        warnings = listOf("Check local exposure limits."),
        tripodRecommendation = "Tripod",
        lensRecommendation = "main",
        adaptationRules = listOf("Use the widest supported aperture."),
        parameters = listOf(ProfileParameter("iso", ParameterState.MANUAL, ParameterValue.Numeric(100.0, "ISO"))),
        isFactory = false,
        factoryVersion = null,
        derivedFromFactoryId = null,
        isFavorite = true,
        sortOrder = 4,
        createdAtEpochMillis = 100,
        updatedAtEpochMillis = 200,
        modality = ProfileModality.PHOTO,
        captureType = ProfileCaptureType.STILL,
        tags = listOf("night", "tripod"),
        accessories = listOf(ProfileAccessory("acc-1", ProfileAccessoryTypes.TRIPOD, name = "Travel tripod")),
        subcategoryId = "urban-night",
        preferredCameraFacing = ProfileCameraFacing.REAR,
        requiredCameraFacing = null,
        compatibleCameraFacings = setOf(ProfileCameraFacing.REAR),
    )
}

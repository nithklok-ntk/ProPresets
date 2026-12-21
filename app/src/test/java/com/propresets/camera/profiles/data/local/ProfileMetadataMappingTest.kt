package com.propresets.camera.profiles.data.local

import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileAccessory
import com.propresets.camera.profiles.model.ProfileAccessoryTypes
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileMetadataMappingTest {
    @Test
    fun legacyPhotoEntityDefaultsToStillPhoto() {
        val profile = FactoryProfileCatalog.profiles.first { it.id == "factory.full-moon" }.copy(tags = emptyList())

        val entity = profile.toEntity()
        val restored = PhotoProfileRecord(
            profile = entity,
            parameters = profile.toParameterEntities(),
            annotations = profile.toAnnotationEntities().filterNot { it.kind == "camera_scope" },
        ).toDomain()

        assertEquals(ProfileModality.PHOTO, restored.modality)
        assertEquals(ProfileCaptureType.STILL, restored.captureType)
        assertEquals(ProfileCameraFacing.ANY, restored.preferredCameraFacing)
        assertEquals(setOf(ProfileCameraFacing.ANY), restored.compatibleCameraFacings)
        assertEquals(emptyList<String>(), restored.tags)
    }

    @Test
    fun timeLapseMetadataAndMultipleTagsSurviveEntityRoundTrip() {
        val profile = FactoryProfileCatalog.profiles.first().copy(
            modality = ProfileModality.VIDEO,
            captureType = ProfileCaptureType.TIME_LAPSE,
            tags = listOf("night", "tripod", "astronomy"),
        )

        val restored = PhotoProfileRecord(
            profile = profile.toEntity(),
            parameters = profile.toParameterEntities(),
            annotations = profile.toAnnotationEntities(),
        ).toDomain()

        assertEquals(profile, restored)
    }

    @Test
    fun optionalAccessoryDetailsSurviveLocalAnnotationRoundTrip() {
        val accessory = ProfileAccessory(
            id = "lens-1",
            typeCode = ProfileAccessoryTypes.MACRO_LENS,
            name = "Lente cercano",
            brand = "Óptica; Norte",
            model = "10× | edición 2",
            statedMagnification = "10×",
            workingDistance = "35 mm",
            recommendedPhoneLens = "Principal 1×",
            observations = "Uso manual",
            calibrationNotes = "Probado a 35 mm",
        )
        val profile = FactoryProfileCatalog.profiles.first().copy(accessories = listOf(accessory))

        val restored = PhotoProfileRecord(
            profile = profile.toEntity(),
            parameters = profile.toParameterEntities(),
            annotations = profile.toAnnotationEntities(),
        ).toDomain()

        assertEquals(listOf(accessory), restored.accessories)
    }

    @Test
    fun cameraFacingScopeSurvivesLocalAnnotationRoundTrip() {
        val profile = FactoryProfileCatalog.profiles.single { it.id == "factory.front-selfie-day" }

        val restored = PhotoProfileRecord(
            profile = profile.toEntity(),
            parameters = profile.toParameterEntities(),
            annotations = profile.toAnnotationEntities(),
        ).toDomain()

        assertEquals(ProfileCameraFacing.FRONT, restored.preferredCameraFacing)
        assertEquals(ProfileCameraFacing.FRONT, restored.requiredCameraFacing)
        assertEquals(setOf(ProfileCameraFacing.FRONT), restored.compatibleCameraFacings)
    }

    @Test
    fun extendedPhotoVideoAndRangeValuesSurviveRoomEntityMappingWithoutSchemaChanges() {
        val profile = FactoryProfileCatalog.profiles.first().copy(
            parameters = listOf(
                ProfileParameter(ProfileParameterKeys.ISO, ParameterState.MANUAL, ParameterValue.NumericRange(100.0, 800.0, ProfileParameterUnits.NONE)),
                ProfileParameter(ProfileParameterKeys.APERTURE, ParameterState.MANUAL, ParameterValue.Numeric(2.8, ProfileParameterUnits.F_NUMBER)),
                ProfileParameter(ProfileParameterKeys.CAPTURE_FPS, ParameterState.MANUAL, ParameterValue.Numeric(60.0, ProfileParameterUnits.FRAMES_PER_SECOND)),
                ProfileParameter(ProfileParameterKeys.VIDEO_RESOLUTION, ParameterState.MANUAL, ParameterValue.Choice("4K")),
                ProfileParameter(ProfileParameterKeys.HDR, ParameterState.MANUAL, ParameterValue.Toggle(true)),
                ProfileParameter(ProfileParameterKeys.WHITE_BALANCE, ParameterState.AUTO),
            ),
        )

        val restored = PhotoProfileRecord(
            profile = profile.toEntity(),
            parameters = profile.toParameterEntities(),
            annotations = profile.toAnnotationEntities(),
        ).toDomain()

        assertEquals(profile, restored)
    }
}

package com.propresets.camera.profiles

import com.propresets.camera.profiles.adapter.CameraAdapterIds
import com.propresets.camera.profiles.adapter.CameraAdapterRegistry
import com.propresets.camera.profiles.adapter.CameraTarget
import com.propresets.camera.profiles.adapter.CapabilityEvidence
import com.propresets.camera.profiles.adapter.ParameterAutomationSupport
import com.propresets.camera.profiles.adapter.XiaomiCameraAdapter
import com.propresets.camera.profiles.application.ParameterApplicationResult
import com.propresets.camera.profiles.application.ParameterApplicationStatus
import com.propresets.camera.profiles.application.ProfileApplicationResult
import com.propresets.camera.profiles.application.ProfileApplicationState
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.catalog.FactoryProfileEnhancementCatalog
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileCategoryIds
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.model.preserveCustomProfileIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileContractsTest {
    @Test
    fun factoryCatalogHasTwoHundredTenStableUniqueProfilesByModalityAndFacing() {
        val profiles = FactoryProfileCatalog.profiles
        assertEquals(210, profiles.size)
        assertEquals(210, profiles.map(PhotoProfile::id).distinct().size)
        assertTrue(FactoryProfileCatalog.profiles.all { it.isFactory && it.factoryVersion == 1 })
        assertEquals(96, profiles.count { it.modality == ProfileModality.PHOTO })
        assertEquals(76, profiles.count { it.modality == ProfileModality.VIDEO && it.captureType != ProfileCaptureType.TIME_LAPSE })
        assertEquals(38, profiles.count { it.captureType == ProfileCaptureType.TIME_LAPSE })
        assertEquals(37, profiles.count { it.requiredCameraFacing == ProfileCameraFacing.FRONT })
        assertEquals(17, profiles.count { it.requiredCameraFacing == ProfileCameraFacing.FRONT && it.modality == ProfileModality.PHOTO })
        assertEquals(14, profiles.count { it.requiredCameraFacing == ProfileCameraFacing.FRONT && it.captureType != ProfileCaptureType.TIME_LAPSE && it.modality == ProfileModality.VIDEO })
        assertEquals(6, profiles.count { it.requiredCameraFacing == ProfileCameraFacing.FRONT && it.captureType == ProfileCaptureType.TIME_LAPSE })
        assertEquals(48, profiles.count {
            ProfileCameraFacing.FRONT in it.compatibleCameraFacings || ProfileCameraFacing.ANY in it.compatibleCameraFacings
        })
        assertTrue(profiles.any { it.id == "factory.pets" && "events" in it.tags })
        assertTrue(profiles.any { it.id == "factory.video-fireworks" && it.modality == ProfileModality.VIDEO })
        assertTrue(profiles.any { it.id == "factory.tl-storms" && it.captureType == ProfileCaptureType.TIME_LAPSE })
        val legacyIds = setOf(
            "full-moon", "crescent-moon", "quarter-moon", "lunar-eclipse", "planets", "stars", "milky-way", "star-trails",
            "day-landscape", "night-landscape", "sunrise", "sunset", "mountains", "waterfalls", "macro", "wildlife",
            "day-portrait", "night-portrait", "street", "architecture", "interiors", "sports", "light-trails", "long-exposure",
        ).map { "factory.$it" }.toSet()
        assertEquals(legacyIds, profiles.filter { it.id in legacyIds }.map(PhotoProfile::id).toSet())
        assertTrue(profiles.any { it.id == "factory.full-moon" && it.name == "Luna llena" && it.parameters.isNotEmpty() })
        assertTrue(profiles.any { it.id == "factory.video-full-moon" && it.modality == ProfileModality.VIDEO })
        assertTrue(profiles.any { it.id == "factory.tl-clouds" && "interval-2-5s" in it.tags })
        val originalMacro = profiles.single { it.id == "factory.macro" }
        assertEquals(ProfileCategoryIds.MACRO, originalMacro.categoryId)
        assertTrue("macro" in originalMacro.tags && "nature" !in originalMacro.tags)
        assertTrue(originalMacro.adaptationRules.any { "1/125 s" in it })
        assertTrue(profiles.any { it.id == "factory.macro-insects" && it.parameters.isEmpty() })
        assertTrue(profiles.any { it.id == "factory.video-macro-slow-motion" && it.captureType == ProfileCaptureType.SLOW_MOTION })
        assertTrue(profiles.any { it.id == "factory.tl-macro-germination" && "interval" in it.warnings.first().lowercase() })
        assertTrue(profiles.filter { it.modality == ProfileModality.VIDEO }.all { it.parameters.isEmpty() })
        assertTrue(profiles.filter { it.requiredCameraFacing == ProfileCameraFacing.FRONT }.all {
            it.compatibleCameraFacings == setOf(ProfileCameraFacing.FRONT)
        })
        assertTrue(profiles.any { it.id == "factory.front-selfie-day" })
        assertTrue(profiles.any { it.id == "factory.front-video-vlog-day" })
        assertTrue(profiles.any { it.id == "factory.front-tl-study" })
        assertEquals(162, profiles.count { it.id !in FactoryProfileEnhancementCatalog.profiles.keys || FactoryProfileEnhancementCatalog.profiles[it.id]?.origin == "existing_162" })
        assertEquals(48, profiles.count { FactoryProfileEnhancementCatalog.profiles[it.id]?.origin == "approved_expansion_48" })
        assertTrue(profiles.filter { FactoryProfileEnhancementCatalog.profiles[it.id]?.origin == "approved_expansion_48" }
            .all { it.parameters.isEmpty() && it.warnings.any { warning -> "no está calibrada" in warning } })
    }

    @Test
    fun duplicatingFactoryProfileCreatesEditableCopyWithStableOrigin() {
        val original = FactoryProfileCatalog.profiles.first()
        val copy = original.duplicateAsCustom("user.test-copy", "Mi copia", 1_000L)

        assertTrue(original.isFactory)
        assertFalse(copy.isFactory)
        assertEquals(null, copy.factoryVersion)
        assertEquals(original.id, copy.derivedFromFactoryId)
        assertEquals(original.parameters, copy.parameters)
        assertFalse(copy.isFavorite)
        assertNotEquals(original.id, copy.id)
        assertEquals(1_000L, copy.createdAtEpochMillis)
        assertEquals(1_000L, copy.updatedAtEpochMillis)
    }

    @Test
    fun duplicateCustomProfileIsIndependentAndDoesNotInheritFavorite() {
        val source = FactoryProfileCatalog.profiles.first().duplicateAsCustom("user.source", "Source", 100L)
            .copy(isFavorite = true, customArtworkKey = "artwork/source.jpg", subcategoryId = "custom-night")
        val copy = source.duplicateAsCustom("user.copy", "Copy", 200L)

        assertNotEquals(source.id, copy.id)
        assertEquals(source.parameters, copy.parameters)
        assertEquals(source.accessories, copy.accessories)
        assertEquals(source.tags, copy.tags)
        assertEquals(source.customArtworkKey, copy.customArtworkKey)
        assertEquals(source.subcategoryId, copy.subcategoryId)
        assertFalse(copy.isFavorite)
        assertEquals(source.derivedFromFactoryId, copy.derivedFromFactoryId)
        assertEquals(200L, copy.createdAtEpochMillis)
    }

    @Test
    fun editingCustomProfileKeepsIdentityFavoriteAndCreationDateButUpdatesTimestamp() {
        val original = FactoryProfileCatalog.profiles.first().duplicateAsCustom("user.edit", "Before", 100L)
            .copy(isFavorite = true, subcategoryId = "night-city")
        val draft = original.copy(name = "After", description = "Edited description", isFavorite = false, createdAtEpochMillis = 1L, subcategoryId = "urban-night")
        val edited = preserveCustomProfileIdentity(original, draft, 300L)

        assertEquals(original.id, edited.id)
        assertEquals(original.isFavorite, edited.isFavorite)
        assertEquals(original.createdAtEpochMillis, edited.createdAtEpochMillis)
        assertEquals(300L, edited.updatedAtEpochMillis)
        assertEquals("After", edited.name)
        assertEquals("Edited description", edited.description)
        assertEquals("urban-night", edited.subcategoryId)
        assertFalse(runCatching { preserveCustomProfileIdentity(FactoryProfileCatalog.profiles.first(), edited, 400L) }.isSuccess)
    }

    @Test
    fun timeLapseIsAVideoCaptureTypeAndDuplicateRetainsMetadata() {
        val original = FactoryProfileCatalog.profiles.first().copy(
            modality = ProfileModality.VIDEO,
            captureType = ProfileCaptureType.TIME_LAPSE,
            tags = listOf("night", "tripod"),
        )

        val copy = original.duplicateAsCustom("user.timelapse-test", "Time-lapse de prueba", 2_000L)

        assertEquals(ProfileModality.VIDEO, copy.modality)
        assertEquals(ProfileCaptureType.TIME_LAPSE, copy.captureType)
        assertEquals(listOf("night", "tripod"), copy.tags)
    }

    @Test
    fun xiaomiAdapterOnlyMatchesPhysicallyTestedTargetAndReportsPartialControls() {
        val target = CameraTarget(
            manufacturer = "Xiaomi",
            deviceModelCode = XiaomiCameraAdapter.TESTED_MODEL_CODE,
            androidApiLevel = 36,
            systemBuild = XiaomiCameraAdapter.TESTED_SYSTEM_BUILD,
            cameraPackage = XiaomiCameraAdapter.TESTED_CAMERA_PACKAGE,
            cameraVersion = XiaomiCameraAdapter.TESTED_CAMERA_VERSION,
        )
        val adapter = CameraAdapterRegistry().resolve(target)

        assertEquals(CameraAdapterIds.XIAOMI_13T_PRO, adapter?.id)
        assertTrue(adapter?.matches(target.copy(deviceModelCode = "Xiaomi 13T Pro")) == true)
        assertEquals(
            ParameterAutomationSupport.AUTOMATABLE,
            adapter?.capability(target, ProfileParameterKeys.ISO)?.support,
        )
        assertEquals(
            CapabilityEvidence.PHYSICALLY_VERIFIED,
            adapter?.capability(target, ProfileParameterKeys.ISO)?.evidence,
        )
        assertEquals(
            ParameterAutomationSupport.READ_ONLY,
            adapter?.capability(target, ProfileParameterKeys.WHITE_BALANCE)?.support,
        )

        val changedCamera = target.copy(cameraVersion = "different")
        assertEquals(CameraAdapterIds.GENERIC_MANUAL, CameraAdapterRegistry().resolve(changedCamera)?.id)
    }

    @Test
    fun simulatedTargetIsNeverReportedAsPhysicallyValidated() {
        val target = CameraTarget(
            manufacturer = "Mock",
            deviceModelCode = "mock-device",
            androidApiLevel = 36,
            systemBuild = null,
            cameraPackage = "mock.camera",
            cameraVersion = "1",
            isSimulation = true,
        )
        val adapter = CameraAdapterRegistry().resolve(target)
        val compatibility = adapter?.compatibility(target)

        assertEquals(CameraAdapterIds.MOCK, adapter?.id)
        assertNotNull(compatibility)
        assertTrue(compatibility!!.isSimulation)
        assertFalse(compatibility.physicallyValidated)
        assertEquals(CapabilityEvidence.SIMULATED, adapter.capability(target, "exposure.iso").evidence)
    }

    @Test(expected = IllegalArgumentException::class)
    fun verifiedResultRequiresMatchingReadback() {
        val request = ProfileParameter(
            ProfileParameterKeys.ISO,
            ParameterState.MANUAL,
            ParameterValue.Numeric(100.0, ProfileParameterUnits.NONE),
        )
        ParameterApplicationResult(
            requested = request,
            status = ParameterApplicationStatus.APPLIED_AND_VERIFIED,
            appliedValue = ParameterValue.Numeric(100.0, ProfileParameterUnits.NONE),
            verifiedValue = ParameterValue.Numeric(50.0, ProfileParameterUnits.NONE),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun incompleteParametersCannotBeReportedAsFullyCompleted() {
        val request = ProfileParameter(
            ProfileParameterKeys.ISO,
            ParameterState.MANUAL,
            ParameterValue.Numeric(100.0, ProfileParameterUnits.NONE),
        )
        val result = ParameterApplicationResult(
            request,
            ParameterApplicationStatus.APPLIED_UNVERIFIED,
            appliedValue = request.value,
        )
        ProfileApplicationResult(
            profileId = "user.test",
            adapterId = CameraAdapterIds.XIAOMI_13T_PRO,
            state = ProfileApplicationState.COMPLETED,
            parameters = listOf(result),
            startedAtEpochMillis = 1L,
            finishedAtEpochMillis = 2L,
        )
    }
}

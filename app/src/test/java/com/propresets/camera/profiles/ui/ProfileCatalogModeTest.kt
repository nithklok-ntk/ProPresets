package com.propresets.camera.profiles.ui

import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileParameterKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCatalogModeTest {
    @Test
    fun eachCaptureModeHasItsOwnFactoryProfiles() {
        val profiles = FactoryProfileCatalog.profiles

        assertEquals(210, profiles.size)
        assertEquals(96, profiles.count { it.matchesCatalogMode(CatalogMode.PHOTO) })
        assertEquals(71, profiles.count { it.matchesCatalogMode(CatalogMode.VIDEO) })
        assertEquals(38, profiles.count { it.matchesCatalogMode(CatalogMode.TIME_LAPSE) })
        assertEquals(5, profiles.count { it.matchesCatalogMode(CatalogMode.SLOW_MOTION) })
        assertEquals(210, CatalogMode.entries.sumOf { mode -> profiles.count { it.matchesCatalogMode(mode) } })
    }

    @Test
    fun professionalVideoRemainsInsideTheVideoModality() {
        val professionalVideo = FactoryProfileCatalog.profiles
            .first { it.matchesCatalogMode(CatalogMode.VIDEO) }
            .copy(captureType = ProfileCaptureType.PROFESSIONAL_VIDEO)

        assertTrue(professionalVideo.matchesCatalogMode(CatalogMode.VIDEO))
        assertEquals(210, FactoryProfileCatalog.profiles.size)
    }

    @Test
    fun provisionalMainCategoriesAreDisplayOnlyAndNeverEmpty() {
        val profiles = FactoryProfileCatalog.profiles
        val idsBefore = profiles.map { it.id }
        val categories = catalogMainCategoriesFor(profiles)

        assertTrue(categories.isNotEmpty())
        assertTrue(categories.all { category -> profiles.any { it.mainCatalogCategory() == category } })
        assertEquals(idsBefore, profiles.map { it.id })
        assertEquals(210, profiles.size)
    }

    @Test
    fun allCameraFilterRetainsFrontAndRearSpecificProfiles() {
        val moon = FactoryProfileCatalog.profiles.single { it.id == "factory.full-moon" }
        val front = FactoryProfileCatalog.profiles.single { it.id == "factory.front-selfie-day" }

        assertTrue(moon.compatibleCameraFacings.contains(ProfileCameraFacing.REAR))
        assertTrue(front.compatibleCameraFacings.contains(ProfileCameraFacing.FRONT))
        assertTrue(moon.matchesCameraFacingFilter("ALL"))
        assertTrue(moon.matchesCameraFacingFilter("all"))
        assertTrue(front.matchesCameraFacingFilter("ALL"))
        assertTrue(moon.matchesCameraFacingFilter("REAR"))
        assertTrue(front.matchesCameraFacingFilter("FRONT"))
        assertTrue(!moon.matchesCameraFacingFilter("FRONT"))
        assertTrue(!front.matchesCameraFacingFilter("REAR"))
        assertTrue(moon.mainCatalogCategory() == CatalogMainCategory.ASTRONOMY)
    }

    @Test
    fun editorOffersOnlyParametersRelevantToEachCaptureType() {
        val photo = editableParameterKeysFor(ProfileCaptureType.STILL)
        val video = editableParameterKeysFor(ProfileCaptureType.STANDARD_VIDEO)
        val timeLapse = editableParameterKeysFor(ProfileCaptureType.TIME_LAPSE)
        val slowMotion = editableParameterKeysFor(ProfileCaptureType.SLOW_MOTION)

        assertTrue(ProfileParameterKeys.APERTURE in photo)
        assertTrue(ProfileParameterKeys.VIDEO_RESOLUTION in photo)
        assertTrue(ProfileParameterKeys.HDR in photo)
        assertTrue(ProfileParameterKeys.CAPTURE_FPS !in photo)
        assertTrue(ProfileParameterKeys.CAPTURE_FPS in video)
        assertTrue(ProfileParameterKeys.PLAYBACK_FPS !in video)
        assertTrue(ProfileParameterKeys.TIME_LAPSE_INTERVAL in timeLapse)
        assertTrue(ProfileParameterKeys.PLAYBACK_FPS in timeLapse)
        assertTrue(ProfileParameterKeys.CAPTURE_FPS in slowMotion)
        assertTrue(ProfileParameterKeys.PLAYBACK_FPS in slowMotion)
    }
}

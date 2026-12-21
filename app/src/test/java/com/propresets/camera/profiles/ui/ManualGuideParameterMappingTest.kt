package com.propresets.camera.profiles.ui

import com.propresets.camera.profiles.catalog.ManualGuideV2Row
import com.propresets.camera.profiles.model.ProfileParameterKeys
import org.junit.Assert.assertEquals
import org.junit.Test

class ManualGuideParameterMappingTest {
    @Test
    fun fundamentalGuideRowsMapToStoredParameterKeys() {
        assertEquals(setOf(ProfileParameterKeys.ISO), row("iso").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.SHUTTER_SPEED), row("shutter").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.WHITE_BALANCE), row("wb").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.FOCUS_MODE, ProfileParameterKeys.FOCUS_DISTANCE), row("focus").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.EXPOSURE_COMPENSATION), row("ev").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.CAPTURE_FPS), row("fps").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.PLAYBACK_FPS), row("playback").profileParameterKeys())
    }

    @Test
    fun advancedGuideRowsMapToStoredParameterKeysWithoutDuplicatingValues() {
        assertEquals(setOf(ProfileParameterKeys.VIDEO_RESOLUTION), row("resolution").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.VIDEO_FORMAT), row("format").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.HDR), row("hdr").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.TIME_LAPSE_INTERVAL), row("interval").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.CAPTURE_DURATION), row("duration").profileParameterKeys())
        assertEquals(setOf(ProfileParameterKeys.TIME_LAPSE_SPEED), row("speed").profileParameterKeys())
        assertEquals(emptySet<String>(), row("metering").profileParameterKeys())
    }

    private fun row(key: String) = ManualGuideV2Row(key, key, "value", "", "")
}

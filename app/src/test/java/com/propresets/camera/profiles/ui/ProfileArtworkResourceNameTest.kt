package com.propresets.camera.profiles.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileArtworkResourceNameTest {
    @Test
    fun factoryProfileIdMapsToBundledDrawableConvention() {
        assertEquals("profile_factory_full_moon", profileArtworkResourceName("factory.full-moon"))
    }

    @Test
    fun customProfileIdIsLowercaseAndResourceSafe() {
        assertEquals("profile_custom_profile_7", profileArtworkResourceName("Custom.Profile-7"))
    }

    @Test
    fun unsupportedCharactersDoNotEscapeResourceName() {
        assertEquals("profile_unsafe_name", profileArtworkResourceName("unsafe/ name"))
    }
}

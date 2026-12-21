package com.propresets.camera.profiles

import com.propresets.camera.profiles.catalog.EditorialRecommendation
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.catalog.FactoryProfileEnhancementCatalog
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.ui.ManualProfileRecommendationResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ManualProfileRecommendationAuditTest {
    private val profiles = FactoryProfileCatalog.profiles
    private val editorial = FactoryProfileEnhancementCatalog.profiles

    @Test
    fun all210FactoryProfilesHaveUniqueIdsAndEditorialGuidance() {
        assertEquals(210, profiles.size)
        assertEquals(210, profiles.map { it.id }.distinct().size)
        assertEquals(profiles.map { it.id }.toSet(), editorial.keys)
        assertTrue(profiles.all { it.name.isNotBlank() && it.intent.isNotBlank() })
    }

    @Test
    fun everyRecommendationHasValidStructureAndEveryRangeIsOrderedAndUnitLabeled() {
        editorial.values.forEach { profile ->
            assertTrue("${profile.profileId} has no purpose", profile.objective.isNotBlank())
            assertTrue("${profile.profileId} has no recommendation", profile.recommendations.isNotEmpty())
            profile.recommendations.forEach { recommendation ->
                assertTrue("${profile.profileId}: blank recommendation key", recommendation.key.isNotBlank())
                when (recommendation) {
                    is EditorialRecommendation.NumericRange -> {
                        assertTrue("${profile.profileId}/${recommendation.key}: non-finite bounds", recommendation.minimum.isFinite() && recommendation.maximum.isFinite())
                        assertTrue("${profile.profileId}/${recommendation.key}: inverted range", recommendation.minimum <= recommendation.maximum)
                        assertTrue("${profile.profileId}/${recommendation.key}: unit missing", recommendation.unit.isNotBlank())
                        val expectedUnit = when (recommendation.key) {
                            "iso" -> "1"
                            "shutter_s", "interval_s" -> "s"
                            else -> null
                        }
                        if (expectedUnit != null) assertEquals("${profile.profileId}/${recommendation.key}: unit", expectedUnit, recommendation.unit)
                        when (recommendation.key) {
                            "iso" -> {
                                assertTrue("${profile.profileId}: ISO recommendation below 50", recommendation.minimum >= 50.0)
                                assertTrue("${profile.profileId}: ISO recommendation above 3200", recommendation.maximum <= 3200.0)
                            }
                            "shutter_s", "interval_s" -> assertTrue("${profile.profileId}/${recommendation.key}: seconds must be positive", recommendation.minimum > 0.0)
                        }
                    }
                    is EditorialRecommendation.Choices -> {
                        assertTrue("${profile.profileId}/${recommendation.key}: choices missing", recommendation.values.isNotEmpty())
                        assertTrue("${profile.profileId}/${recommendation.key}: duplicate choices", recommendation.values.distinct().size == recommendation.values.size)
                        assertTrue(recommendation.values.all(String::isNotBlank))
                    }
                    is EditorialRecommendation.Guidance -> assertTrue("${profile.profileId}/${recommendation.key}: guidance missing", recommendation.value.isNotBlank())
                }
            }
        }
    }

    @Test
    fun numericStarterValuesStayWithinTheirProfileSpecificEditorialRanges() {
        val rangeKeys = mapOf("exposure.iso" to "iso", "exposure.shutter_speed" to "shutter_s")
        profiles.forEach { profile ->
            val guidance = requireNotNull(editorial[profile.id])
            profile.parameters.forEach { parameter ->
                val value = parameter.value as? ParameterValue.Numeric ?: return@forEach
                val rangeKey = rangeKeys[parameter.key] ?: return@forEach
                val range = guidance.recommendations.filterIsInstance<EditorialRecommendation.NumericRange>()
                    .firstOrNull { it.key == rangeKey } ?: return@forEach
                assertTrue("${profile.id}/${parameter.key}: starter below range", value.value >= range.minimum)
                assertTrue("${profile.id}/${parameter.key}: starter above range", value.value <= range.maximum)
                if (parameter.key == "exposure.shutter_speed") assertEquals("s", value.unit)
            }
        }
    }

    @Test
    fun captureTypesKeepTheirOwnResolutionAndTimingGuidance() {
        profiles.forEach { profile ->
            val recommendations = requireNotNull(editorial[profile.id]).recommendations
            assertTrue("${profile.id}: no resolution guidance", recommendations.any { it.key in setOf("resolution", "resolution_candidates") })
            assertTrue("${profile.id}: no white-balance guidance", recommendations.any { it.key == "white_balance" })
            assertTrue("${profile.id}: no focus guidance", recommendations.any { it.key == "focus" })
            assertTrue("${profile.id}: no lens guidance", recommendations.any { it.key == "lens" })
            when (profile.captureType) {
                ProfileCaptureType.STILL -> {
                    assertTrue("${profile.id}: no ISO value/range/guidance", recommendations.any { it.key == "iso" })
                    assertTrue("${profile.id}: no shutter value/range/guidance", recommendations.any { it.key == "shutter_s" || it.key == "shutter_policy" })
                }
                ProfileCaptureType.STANDARD_VIDEO, ProfileCaptureType.PROFESSIONAL_VIDEO -> {
                    assertTrue("${profile.id}: no FPS guidance", recommendations.any { it.key == "fps_candidates" })
                    assertTrue("${profile.id}: no shutter policy", recommendations.any { it.key == "shutter_policy" })
                    assertTrue("${profile.id}: no ISO guidance", recommendations.any { it.key == "iso" })
                }
                ProfileCaptureType.SLOW_MOTION -> {
                    val fps = recommendations.filterIsInstance<EditorialRecommendation.Choices>()
                        .firstOrNull { it.key == "fps_candidates" }
                    assertTrue("${profile.id}: missing slow-motion capture rates", fps?.values?.any { it.toIntOrNull()?.let { rate -> rate > 30 } == true } == true)
                    assertTrue("${profile.id}: no resolution guidance", recommendations.any { it.key in setOf("resolution", "resolution_candidates") })
                    assertTrue("${profile.id}: no shutter policy", recommendations.any { it.key == "shutter_policy" })
                    assertTrue("${profile.id}: no ISO guidance", recommendations.any { it.key == "iso" })
                }
                ProfileCaptureType.TIME_LAPSE -> {
                    val interval = recommendations.filterIsInstance<EditorialRecommendation.NumericRange>()
                        .firstOrNull { it.key == "interval_s" }
                    assertTrue("${profile.id}: interval must be positive", interval?.minimum?.let { it > 0.0 } == true)
                    assertTrue(recommendations.any { it.key == "playback_fps_candidates" })
                    assertTrue(recommendations.any { it.key == "interval_definition" })
                    assertTrue("${profile.id}: no exposure guidance", recommendations.any { it.key == "iso" || it.key == "shutter_policy" })
                }
            }
        }
    }

    @Test
    fun kelvinReferencesAreOnlyDerivedFromExplicitDaylightOrCloudyStarterPresets() {
        val startersWithWhiteBalance = profiles.mapNotNull { profile ->
            profile.parameters.firstOrNull { it.key == "color.white_balance" }?.let { profile to it }
        }
        assertEquals(24, startersWithWhiteBalance.size)
        assertEquals(13, startersWithWhiteBalance.count { (profile, _) -> profile.parameters.first { it.key == "color.white_balance" }.value == ParameterValue.Choice("daylight") })
        assertEquals(2, startersWithWhiteBalance.count { (profile, _) -> profile.parameters.first { it.key == "color.white_balance" }.value == ParameterValue.Choice("cloudy") })
        assertEquals(9, startersWithWhiteBalance.count { (_, parameter) -> parameter.state == ParameterState.AUTO })
        assertTrue(startersWithWhiteBalance.filter { (_, parameter) -> parameter.state == ParameterState.AUTO }.all { (_, parameter) -> parameter.value == null })
    }

    @Test
    fun manualPresentationKeepsRangesReadableAndResolvesCustomCopiesToSourceProfile() {
        val profile = requireNotNull(profiles.firstOrNull { it.id == "factory.full-moon" })
        val recommendation = requireNotNull(editorial[profile.id]).recommendations.first { it.key == "iso" }
        assertEquals("ISO 50–200", ManualProfileRecommendationResolver.displayValue(recommendation, Locale.US))
        assertEquals(editorial[profile.id], ManualProfileRecommendationResolver.guidanceFor(profile))
        val customCopy = profile.duplicateAsCustom("audit-copy", "Audit copy", 1L)
        assertEquals(editorial[profile.id], ManualProfileRecommendationResolver.guidanceFor(customCopy))
    }

    @Test
    fun commonConditionalGuidanceIsReadableInSpanishAndEnglish() {
        assertEquals(
            "No es predeterminado; compatibilidad de la cámara sin confirmar.",
            ManualProfileRecommendationResolver.displayGuidance("hdr", "not_default_unknown_OEM_support", Locale.forLanguageTag("es")),
        )
        assertEquals(
            "Not a default; camera support is unconfirmed.",
            ManualProfileRecommendationResolver.displayGuidance("hdr", "not_default_unknown_OEM_support", Locale.forLanguageTag("en")),
        )
        assertEquals("telephoto", ManualProfileRecommendationResolver.displayChoice("lens", "telephoto", Locale.forLanguageTag("en")))
    }
}

package com.propresets.camera.profiles.catalog

import com.propresets.camera.profiles.model.CapabilityDomain
import com.propresets.camera.profiles.model.CapabilityDependency
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileAlternative
import com.propresets.camera.profiles.model.ProfileAdaptationSpec
import com.propresets.camera.profiles.model.ProfileCapabilityNeed
import com.propresets.camera.profiles.model.ProfileCapabilityRole
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileQualityPriority
import com.propresets.camera.profiles.model.ProfileSceneFocus
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.F6VAdaptationRule

/**
 * Builds advisory specifications from metadata already present in the factory catalogue.
 * It adds no guessed device values and does not change or persist factory/custom profiles.
 */
object FactoryProfileAdaptationCatalog {
    val specifications: Map<String, ProfileAdaptationSpec> by lazy {
        FactoryProfileCatalog.profiles.associate { profile -> profile.id to specificationFor(profile) }
    }

    fun find(profileId: String): ProfileAdaptationSpec? = specifications[profileId]

    /** Derives advisory needs from a factory or user-edited profile without changing its values. */
    fun specificationFor(profile: PhotoProfile): ProfileAdaptationSpec = create(profile)

    private fun create(profile: PhotoProfile): ProfileAdaptationSpec {
        val editorial = FactoryProfileEnhancementCatalog.profiles[profile.id]
        val needs = linkedMapOf<String, ProfileCapabilityNeed>()
        val dependencies = linkedSetOf<CapabilityDependency>()
        val alternatives = linkedSetOf<ProfileAlternative>()
        val focus = sceneFocus(profile)
        profile.parameters.forEach { parameter ->
            needs[parameter.key] = ProfileCapabilityNeed(
                functionId = parameter.key,
                role = ProfileCapabilityRole.PREFERRED,
                referenceParameter = parameter,
                rationaleCode = if (profile.isFactory) {
                    "existing_factory_reference_value_not_calibrated"
                } else {
                    "custom_profile_reference_value_not_device_calibrated"
                },
            )
        }

        editorial?.recommendations.orEmpty().forEach { recommendation ->
            editorialNeed(recommendation)?.let { candidate ->
                val existing = needs[candidate.functionId]
                if (existing == null) {
                    needs[candidate.functionId] = candidate
                } else if (existing.referenceParameter == null && existing.preferredNumericRange == null &&
                    existing.desiredChoices.isEmpty() && candidate.referenceParameter == null
                ) {
                    needs[candidate.functionId] = candidate.copy(rationaleCode = "editorial_advisory_${recommendation.key}")
                }
            }
        }

        // Curated from explicit control guidance in these factory profiles. The prose contains
        // example ranges, not device-calibrated values, so expose only capability needs.
        explicitGuidanceNeeds(profile.id).forEach { (functionId, rationale) ->
            addPreference(needs, functionId, rationale)
        }

        profile.lensRecommendation?.let(::canonicalLens)?.let { lensCode ->
            needs.putIfAbsent(
                "optics.lens",
                ProfileCapabilityNeed(
                    functionId = "optics.lens",
                    role = ProfileCapabilityRole.PREFERRED,
                    desiredChoices = setOf(lensCode),
                    rationaleCode = "existing_profile_lens_recommendation",
                ),
            )
            alternatives += ProfileAlternative(
                functionId = "optics.lens",
                choiceCode = "native_lens_matching_profile_framing",
                rationaleCode = "confirm_framing_and_detail_in_preview",
            )
        }

        val hasEditorialHdrCandidate = editorial?.origin == "approved_expansion_48" &&
            editorial.recommendations.any { it.key == "hdr" }
        val hasExistingHdrGuidance = editorial?.origin != "approved_expansion_48" &&
            profile.adaptationRules.any { it.contains("HDR", ignoreCase = true) }
        if (hasEditorialHdrCandidate || hasExistingHdrGuidance) {
            addPreference(needs, "capture.hdr", "explicit_hdr_guidance_requires_native_mode_check")
            dependencies += CapabilityDependency("capture.hdr", "capture.raw", "advisory_hdr_raw_combination_device_check")
            dependencies += CapabilityDependency("capture.hdr", "optics.lens", "advisory_hdr_lens_combination_device_check")
            if (profile.modality == ProfileModality.VIDEO && profile.captureType != ProfileCaptureType.TIME_LAPSE) {
                dependencies += CapabilityDependency("capture.hdr", "video.color_profile", "advisory_hdr_log_combination_device_check")
                dependencies += CapabilityDependency("capture.hdr", "video.output_resolution", "advisory_hdr_resolution_device_check")
                dependencies += CapabilityDependency("capture.hdr", "video.frame_rate", "advisory_hdr_fps_device_check")
                dependencies += CapabilityDependency("capture.hdr", "stabilization.capture", "advisory_hdr_stabilization_device_check")
            }
            if (profile.captureType == ProfileCaptureType.TIME_LAPSE) {
                dependencies += CapabilityDependency("capture.hdr", "time_lapse.interval", "advisory_hdr_time_lapse_device_check")
                dependencies += CapabilityDependency("capture.hdr", "time_lapse.output_fps", "advisory_hdr_time_lapse_fps_device_check")
            }
        }

        if (needs.containsKey("exposure.iso") && needs.containsKey("exposure.shutter_speed")) {
            dependencies += CapabilityDependency(
                firstFunctionId = "exposure.iso",
                secondFunctionId = "exposure.shutter_speed",
                ruleCode = "advisory_exposure_tradeoff_joint_review",
            )
        }

        if ("subject-moving" in profile.tags) {
            needs.putIfAbsent(
                "focus.subject_tracking",
                ProfileCapabilityNeed(
                    "focus.subject_tracking",
                    ProfileCapabilityRole.PREFERRED,
                    desiredChoices = setOf("subject_tracking"),
                    rationaleCode = "explicit_subject_moving_tag",
                ),
            )
        }
        if (profile.modality == ProfileModality.VIDEO && "log" in profile.tags) {
            needs.putIfAbsent(
                "video.color_profile",
                ProfileCapabilityNeed(
                    "video.color_profile",
                    ProfileCapabilityRole.PREFERRED,
                    desiredChoices = setOf("log"),
                    rationaleCode = "explicit_log_profile_tag",
                ),
            )
        }
        if (profile.captureType == ProfileCaptureType.SLOW_MOTION) {
            needs.putIfAbsent(
                "video.capture_mode",
                ProfileCapabilityNeed(
                    "video.capture_mode",
                    ProfileCapabilityRole.PREFERRED,
                    desiredChoices = setOf("slow_motion"),
                    rationaleCode = "factory_slow_motion_capture_type",
                ),
            )
            dependencies += CapabilityDependency(
                firstFunctionId = "video.capture_mode",
                secondFunctionId = "video.frame_rate",
                ruleCode = "advisory_slow_motion_fps_mode_scoped_review",
            )
        }
        if (profile.modality == ProfileModality.VIDEO) {
            addPreference(needs, "video.output_resolution", "video_profile_requires_resolution_adaptation")
            addPreference(needs, "video.frame_rate", "video_profile_requires_frame_rate_adaptation")
            dependencies += CapabilityDependency(
                firstFunctionId = "video.output_resolution",
                secondFunctionId = "video.frame_rate",
                ruleCode = "advisory_resolution_fps_same_mode_review",
            )
        }
        if (ProfileSceneFocus.NIGHT_SCENE in focus) {
            addPreference(needs, "exposure.low_light", "explicit_night_or_astro_scene_tag")
        }
        if (ProfileSceneFocus.MOVING_SUBJECT in focus) {
            addPreference(needs, "focus.subject_tracking", "explicit_moving_subject_tag")
        }
        if (ProfileSceneFocus.PERSON in focus) {
            addPreference(needs, "focus.face_or_eye", "explicit_person_or_selfie_scene")
        }
        if (ProfileSceneFocus.CLOSE_DETAIL in focus) {
            addPreference(needs, "focus.minimum_distance", "explicit_macro_or_detail_tag")
        }
        if (ProfileSceneFocus.LANDSCAPE in focus) {
            addPreference(needs, "optics.field_of_view", "explicit_landscape_or_nature_tag")
        }
        if (ProfileSceneFocus.ARCHITECTURE in focus) {
            addPreference(needs, "optics.distortion_characteristics", "explicit_architecture_tag")
        }
        if (ProfileSceneFocus.HANDHELD in focus) {
            addPreference(needs, "stabilization.capture", "explicit_handheld_tag")
        }
        if (ProfileSceneFocus.BACKLIT_SCENE in focus) {
            addPreference(needs, "exposure.highlight_retention", "explicit_backlit_tag")
        }
        if (ProfileSceneFocus.AUDIO_RELEVANT in focus) {
            addPreference(needs, "audio.capture_controls", "explicit_audio_tag")
        }
        if (profile.captureType == ProfileCaptureType.TIME_LAPSE) {
            needs["time_lapse.interval"] = intervalNeed(profile.tags) ?: ProfileCapabilityNeed(
                functionId = "time_lapse.interval",
                role = ProfileCapabilityRole.PREFERRED,
                rationaleCode = "time_lapse_profile_requires_manual_interval_review",
            )
            addPreference(needs, "time_lapse.output_fps", "time_lapse_output_needs_device_specific_review")
            dependencies += CapabilityDependency(
                firstFunctionId = "time_lapse.interval",
                secondFunctionId = "time_lapse.output_fps",
                ruleCode = "advisory_time_lapse_duration_relation_review",
            )
        } else {
            intervalNeed(profile.tags)?.let { needs[it.functionId] = it }
        }

        val priorities = buildList {
            if (profile.captureType == ProfileCaptureType.TIME_LAPSE) add(ProfileQualityPriority.TEMPORAL_STABILITY)
            if (profile.tags.any { it in setOf("movement", "subject-moving", "slow-motion", "events", "sports") }) {
                add(ProfileQualityPriority.MOTION_RENDERING)
            }
            if (profile.tags.any { it in setOf("night", "astro") }) add(ProfileQualityPriority.LOW_LIGHT)
            if (profile.tags.any {
                    it in setOf("detail", "macro", "architecture", "landscape", "text", "texture", "insect", "flower")
                }) {
                add(ProfileQualityPriority.IMAGE_DETAIL)
            }
            add(ProfileQualityPriority.RELIABILITY)
        }.distinct()

        return ProfileAdaptationSpec(
            profileId = profile.id,
            objective = profile.intent,
            recommendedConditions = profile.recommendedConditions,
            sceneFocus = focus,
            capabilityNeeds = needs.values.toList(),
            constraints = dependencies.toList(),
            alternatives = alternatives.toList(),
            qualityPriorities = priorities,
            editorialRecommendations = editorial?.recommendations.orEmpty().map(::editorialText),
            editorialPriorityConcepts = editorial?.priorityConcepts.orEmpty(),
            editorialPreferenceRanks = editorial?.preferenceRanks.orEmpty(),
            f6vRuleIds = routedRuleIds(profile.captureType),
        )
    }

    private fun editorialNeed(recommendation: EditorialRecommendation): ProfileCapabilityNeed? {
        val functionId = when (recommendation.key) {
            "iso" -> "exposure.iso"
            "shutter_s" -> "exposure.shutter_speed"
            "lens" -> "optics.lens"
            "focus" -> "focus.mode"
            "white_balance" -> "color.white_balance"
            "aperture" -> "optics.aperture"
            "format_candidates" -> "capture.format"
            "hdr" -> "capture.hdr"
            "ev" -> "exposure.compensation"
            "stabilization" -> "stabilization.capture"
            "resolution", "resolution_candidates" -> "video.output_resolution"
            "fps_candidates", "playback_fps_candidates" -> "video.frame_rate"
            "log" -> "video.color_profile"
            "bit_depth" -> "video.bit_depth"
            "color_space" -> "video.color_space"
            "interval_s" -> "time_lapse.interval"
            "capture_duration_s" -> "time_lapse.duration"
            "speed_multiplier" -> "time_lapse.speed"
            "audio" -> "audio.capture_controls"
            else -> return null
        }
        val numeric = (recommendation as? EditorialRecommendation.NumericRange)?.let { range ->
            val unit = when (recommendation.key) {
                "iso" -> "ISO"
                "shutter_s", "interval_s", "capture_duration_s" -> "s"
                "speed_multiplier" -> "x"
                else -> range.unit
            }
            CapabilityDomain.Numeric(range.minimum, range.maximum, unit)
        }
        val choices = when (recommendation) {
            is EditorialRecommendation.Choices -> recommendation.values
            is EditorialRecommendation.Guidance -> emptyList()
            is EditorialRecommendation.NumericRange -> emptyList()
        }
        if (numeric == null && choices.isEmpty()) return null
        return ProfileCapabilityNeed(
            functionId = functionId,
            role = ProfileCapabilityRole.PREFERRED,
            desiredChoices = choices.toSet(),
            preferredNumericRange = numeric,
            rationaleCode = "editorial_advisory_${recommendation.key}",
        )
    }

    private fun editorialText(recommendation: EditorialRecommendation): String = when (recommendation) {
        is EditorialRecommendation.NumericRange -> "${recommendation.key}: ${recommendation.minimum}–${recommendation.maximum} ${recommendation.unit}"
        is EditorialRecommendation.Choices -> "${recommendation.key}: ${recommendation.values.joinToString(", ")}"
        is EditorialRecommendation.Guidance -> "${recommendation.key}: ${recommendation.value}"
    }

    private fun routedRuleIds(captureType: ProfileCaptureType): Set<F6VAdaptationRule> = buildSet {
        addAll(listOf(F6VAdaptationRule.R01, F6VAdaptationRule.R02, F6VAdaptationRule.R03, F6VAdaptationRule.R04,
            F6VAdaptationRule.R05, F6VAdaptationRule.R06, F6VAdaptationRule.R07, F6VAdaptationRule.R10,
            F6VAdaptationRule.R11, F6VAdaptationRule.R21, F6VAdaptationRule.R22, F6VAdaptationRule.R23,
            F6VAdaptationRule.R24, F6VAdaptationRule.R26, F6VAdaptationRule.R27, F6VAdaptationRule.R28))
        addAll(when (captureType) {
            ProfileCaptureType.STILL -> listOf(F6VAdaptationRule.R08, F6VAdaptationRule.R09, F6VAdaptationRule.R12,
                F6VAdaptationRule.R13, F6VAdaptationRule.R17, F6VAdaptationRule.R20)
            ProfileCaptureType.STANDARD_VIDEO, ProfileCaptureType.PROFESSIONAL_VIDEO, ProfileCaptureType.SLOW_MOTION -> listOf(F6VAdaptationRule.R08,
                F6VAdaptationRule.R09, F6VAdaptationRule.R13, F6VAdaptationRule.R14, F6VAdaptationRule.R15,
                F6VAdaptationRule.R16, F6VAdaptationRule.R17, F6VAdaptationRule.R18, F6VAdaptationRule.R20)
            ProfileCaptureType.TIME_LAPSE -> listOf(F6VAdaptationRule.R08, F6VAdaptationRule.R09,
                F6VAdaptationRule.R13, F6VAdaptationRule.R17, F6VAdaptationRule.R19, F6VAdaptationRule.R20)
        })
    }

    private fun addPreference(
        target: MutableMap<String, ProfileCapabilityNeed>,
        functionId: String,
        rationaleCode: String,
    ) {
        target.putIfAbsent(
            functionId,
            ProfileCapabilityNeed(
                functionId = functionId,
                role = ProfileCapabilityRole.PREFERRED,
                rationaleCode = rationaleCode,
            ),
        )
    }

    private fun explicitGuidanceNeeds(profileId: String): List<Pair<String, String>> = when (profileId) {
        "factory.street-day" -> listOf(
            "exposure.iso" to "explicit_street_photo_iso_guidance",
            "exposure.shutter_speed" to "explicit_street_photo_shutter_guidance",
            "focus.mode" to "explicit_street_photo_focus_guidance",
        )
        "factory.food" -> listOf(
            "exposure.iso" to "explicit_food_photo_iso_guidance",
            "exposure.shutter_speed" to "explicit_food_photo_shutter_guidance",
            "focus.minimum_distance" to "explicit_food_photo_close_focus_guidance",
        )
        "factory.product" -> listOf(
            "exposure.iso" to "explicit_product_photo_iso_guidance",
            "exposure.shutter_speed" to "explicit_product_photo_shutter_guidance",
            "focus.mode" to "explicit_product_photo_precision_focus_guidance",
        )
        else -> emptyList()
    }

    private fun sceneFocus(profile: PhotoProfile): Set<ProfileSceneFocus> = buildSet {
        when (profile.modality) {
            ProfileModality.PHOTO -> add(ProfileSceneFocus.PHOTO)
            ProfileModality.VIDEO -> add(ProfileSceneFocus.VIDEO)
        }
        when (profile.captureType) {
            ProfileCaptureType.TIME_LAPSE -> add(ProfileSceneFocus.TIME_LAPSE)
            ProfileCaptureType.STILL -> add(ProfileSceneFocus.PHOTO)
            else -> Unit
        }
        when (profile.preferredCameraFacing) {
            ProfileCameraFacing.FRONT -> add(ProfileSceneFocus.FRONT_CAMERA)
            ProfileCameraFacing.REAR -> add(ProfileSceneFocus.REAR_CAMERA)
            ProfileCameraFacing.ANY -> Unit
        }
        val tags = profile.tags.toSet()
        if (tags.any { it in setOf("night", "astro") }) add(ProfileSceneFocus.NIGHT_SCENE)
        if ("day" in tags) add(ProfileSceneFocus.DAY_SCENE)
        if (tags.any { it in setOf("indoor", "interior") }) add(ProfileSceneFocus.INDOOR_SCENE)
        if (tags.any { it in setOf("movement", "subject-moving", "events", "sports") }) add(ProfileSceneFocus.MOVING_SUBJECT)
        if ("subject-still" in tags) add(ProfileSceneFocus.STATIC_SUBJECT)
        if (tags.any { it in setOf("portrait", "selfie", "group", "speech", "interview") }) add(ProfileSceneFocus.PERSON)
        if (profile.modality == ProfileModality.PHOTO && "front-travel" in tags) add(ProfileSceneFocus.PERSON)
        if (tags.any { it in setOf("macro", "detail", "text", "texture", "insect", "flower") }) add(ProfileSceneFocus.CLOSE_DETAIL)
        if ("telephoto" in tags || canonicalLens(profile.lensRecommendation.orEmpty()) == "telephoto") {
            add(ProfileSceneFocus.DISTANT_SUBJECT)
        }
        if (tags.any { it in setOf("landscape", "nature") }) add(ProfileSceneFocus.LANDSCAPE)
        if ("architecture" in tags) add(ProfileSceneFocus.ARCHITECTURE)
        if ("handheld" in tags) add(ProfileSceneFocus.HANDHELD)
        if ("tripod" in tags || !profile.tripodRecommendation.isNullOrBlank()) add(ProfileSceneFocus.TRIPOD_RECOMMENDED)
        if (tags.any { it in setOf("backlit", "backlight") }) add(ProfileSceneFocus.BACKLIT_SCENE)
        if ("audio" in tags) add(ProfileSceneFocus.AUDIO_RELEVANT)
        if (tags.any { it in setOf("weather", "rain", "storm", "fog") }) add(ProfileSceneFocus.WEATHER)
        if (tags.any { it in setOf("travel", "front-travel") }) add(ProfileSceneFocus.TRAVEL)
    }

    private fun intervalNeed(tags: List<String>): ProfileCapabilityNeed? {
        val tag = tags.firstOrNull { intervalTag.matches(it) } ?: return null
        val match = intervalTag.matchEntire(tag) ?: return null
        val minimum = match.groupValues[1].toDoubleOrNull() ?: return null
        val maximum = match.groupValues[2].toDoubleOrNull() ?: return null
        if (minimum > maximum) return null
        return ProfileCapabilityNeed(
            functionId = "time_lapse.interval",
            role = ProfileCapabilityRole.PREFERRED,
            preferredNumericRange = CapabilityDomain.Numeric(minimum, maximum, "s"),
            rationaleCode = "explicit_interval_seconds_tag",
        )
    }

    private fun canonicalLens(recommendation: String): String? = when (recommendation.trim().lowercase()) {
        "main", "wide", "wide_angle" -> "main"
        "ultrawide", "ultra_wide", "ultra-wide" -> "ultrawide"
        "telephoto", "tele", "periscope" -> "telephoto"
        "macro" -> "macro"
        "front" -> "front"
        else -> null
    }

    private val intervalTag = Regex("^interval-([0-9]+(?:\\.[0-9]+)?)-([0-9]+(?:\\.[0-9]+)?)s$")
}

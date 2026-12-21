package com.propresets.camera.profiles.model

/** Where a capability was observed. One layer never implies that a later layer is available. */
enum class CapabilityEvidenceLayer {
    PHYSICAL,
    ANDROID_REPORTED,
    NATIVE_CAMERA_VISIBLE,
    CURRENT_MODE_AVAILABLE,
    CALIBRATED,
    AUTOMATABLE,
    VERIFIED,
}

enum class CapabilityAvailability { AVAILABLE, UNAVAILABLE, UNKNOWN }

enum class CapabilityRuntimeKind {
    PHYSICAL_CAMERA,
    EMULATED_DEVICE,
    SIMULATED_CAMERA_FIXTURE,
}

/** Observation identity. Facts from a different camera, lens, mode, app build, or runtime never carry over. */
data class CameraCapabilityScope(
    val manufacturer: String,
    val deviceModelCode: String,
    val systemBuild: String?,
    val cameraPackage: String,
    val cameraVersion: String?,
    val cameraId: String?,
    val cameraFacing: ProfileCameraFacing?,
    val lensId: String?,
    val modeId: String?,
    val runtimeKind: CapabilityRuntimeKind,
) {
    init {
        require(manufacturer.isNotBlank() && deviceModelCode.isNotBlank())
        require(cameraPackage.isNotBlank())
        require(systemBuild == null || systemBuild.isNotBlank())
        require(cameraVersion == null || cameraVersion.isNotBlank())
        require(cameraId == null || cameraId.isNotBlank())
        require(lensId == null || lensId.isNotBlank())
        require(modeId == null || modeId.isNotBlank())
    }

    /** A fact may be broader than a mode/lens, but never broader than the identified physical camera. */
    fun appliesTo(active: CameraCapabilityScope): Boolean =
        manufacturer.equals(active.manufacturer, ignoreCase = true) &&
            deviceModelCode == active.deviceModelCode &&
            systemBuild == active.systemBuild &&
            cameraPackage == active.cameraPackage &&
            cameraVersion == active.cameraVersion &&
            cameraId != null && cameraId == active.cameraId &&
            runtimeKind == active.runtimeKind &&
            (cameraFacing == null || cameraFacing == active.cameraFacing) &&
            (lensId == null || lensId == active.lensId) &&
            (modeId == null || modeId == active.modeId)
}

sealed interface CapabilityDomain {
    data class Numeric(
        val minimum: Double,
        val maximum: Double,
        val unit: String,
        val step: Double? = null,
    ) : CapabilityDomain {
        init {
            require(minimum.isFinite() && maximum.isFinite() && minimum <= maximum)
            require(unit.isNotBlank())
            require(step == null || (step.isFinite() && step > 0.0))
        }
    }

    data class Choices(val values: Set<String>) : CapabilityDomain {
        init {
            require(values.isNotEmpty() && values.all(String::isNotBlank))
        }
    }
}

/** A fact is scoped to an exact camera/runtime and may be mode/lens-wide or more specific. */
data class CameraCapabilityFact(
    val functionId: String,
    val layer: CapabilityEvidenceLayer,
    val availability: CapabilityAvailability,
    val scope: CameraCapabilityScope,
    val domain: CapabilityDomain? = null,
    val evidenceId: String? = null,
) {
    init {
        require(functionId.isNotBlank() && functionId.none(Char::isWhitespace))
        require(evidenceId == null || evidenceId.isNotBlank())
        require(scope.cameraId != null) { "Camera capability facts need an identified camera." }
        if (layer in MODE_SCOPED_EVIDENCE_LAYERS) {
            require(scope.modeId != null) { "Native, calibrated, and verified facts need a camera mode." }
        }
        require(layer != CapabilityEvidenceLayer.PHYSICAL || scope.runtimeKind == CapabilityRuntimeKind.PHYSICAL_CAMERA) {
            "Physical evidence cannot be attached to an emulated or simulated runtime."
        }
        require(availability == CapabilityAvailability.AVAILABLE || domain == null) {
            "Unavailable or unknown capabilities cannot advertise a usable value domain."
        }
    }

    private companion object {
        val MODE_SCOPED_EVIDENCE_LAYERS = setOf(
            CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE,
            CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE,
            CapabilityEvidenceLayer.CALIBRATED,
            CapabilityEvidenceLayer.AUTOMATABLE,
            CapabilityEvidenceLayer.VERIFIED,
        )
    }
}

enum class ProfileCapabilityRole { REQUIRED, PREFERRED, OPTIONAL }

/** Scene facts sourced only from the profile's existing tags and capture metadata. */
enum class ProfileSceneFocus {
    PHOTO,
    VIDEO,
    TIME_LAPSE,
    FRONT_CAMERA,
    REAR_CAMERA,
    NIGHT_SCENE,
    DAY_SCENE,
    INDOOR_SCENE,
    MOVING_SUBJECT,
    STATIC_SUBJECT,
    PERSON,
    CLOSE_DETAIL,
    DISTANT_SUBJECT,
    LANDSCAPE,
    ARCHITECTURE,
    HANDHELD,
    TRIPOD_RECOMMENDED,
    BACKLIT_SCENE,
    AUDIO_RELEVANT,
    WEATHER,
    TRAVEL,
}

data class ProfileCapabilityNeed(
    val functionId: String,
    val role: ProfileCapabilityRole,
    val desiredChoices: Set<String> = emptySet(),
    val preferredNumericRange: CapabilityDomain.Numeric? = null,
    val referenceParameter: ProfileParameter? = null,
    val rationaleCode: String = "profile_goal_guidance",
) {
    init {
        require(functionId.isNotBlank() && functionId.none(Char::isWhitespace))
        require(desiredChoices.all(String::isNotBlank))
        require(desiredChoices.isEmpty() || preferredNumericRange == null)
        require(referenceParameter == null || referenceParameter.key == functionId)
        require(rationaleCode.isNotBlank())
    }
}

/** Declarative profile intent; it does not authorize or execute camera actions. */
data class ProfileAdaptationSpec(
    val profileId: String,
    val objective: String,
    val recommendedConditions: List<String> = emptyList(),
    val sceneFocus: Set<ProfileSceneFocus> = emptySet(),
    val capabilityNeeds: List<ProfileCapabilityNeed> = emptyList(),
    /** Advisory relationships only; they never authorize or execute camera operations. */
    val constraints: List<CapabilityDependency> = emptyList(),
    val alternatives: List<ProfileAlternative> = emptyList(),
    val qualityPriorities: List<ProfileQualityPriority> = emptyList(),
    /** Editorial values remain advisory; they are never treated as camera facts or write requests. */
    val editorialRecommendations: List<String> = emptyList(),
    val editorialPriorityConcepts: List<String> = emptyList(),
    val editorialPreferenceRanks: Map<UserQualityPreference, List<String>> = emptyMap(),
    /** Routing references to the F6V contract; executable behavior stays in typed engine guards. */
    val f6vRuleIds: Set<F6VAdaptationRule> = emptySet(),
) {
    init {
        require(profileId.isNotBlank())
        require(objective.isNotBlank())
        require(capabilityNeeds.map(ProfileCapabilityNeed::functionId).distinct().size == capabilityNeeds.size)
    }
}

/** Typed references to the candidate F6V contract; the contract text is never interpreted as code. */
enum class F6VAdaptationRule {
    R01, R02, R03, R04, R05, R06, R07, R08, R09, R10, R11, R12, R13, R14,
    R15, R16, R17, R18, R19, R20, R21, R22, R23, R24, R25, R26, R27, R28,
}

/** Related controls that must be assessed together; this is not an executable restriction. */
data class CapabilityDependency(
    val firstFunctionId: String,
    val secondFunctionId: String,
    val ruleCode: String,
) {
    init {
        require(firstFunctionId.isNotBlank() && secondFunctionId.isNotBlank())
        require(ruleCode.isNotBlank())
    }
}

data class ProfileAlternative(
    val functionId: String,
    val choiceCode: String,
    val rationaleCode: String,
) {
    init {
        require(functionId.isNotBlank() && choiceCode.isNotBlank() && rationaleCode.isNotBlank())
    }
}

enum class ProfileQualityPriority {
    IMAGE_DETAIL,
    MOTION_RENDERING,
    LOW_LIGHT,
    COLOR_FIDELITY,
    TEMPORAL_STABILITY,
    FILE_SIZE,
    PERFORMANCE,
    RELIABILITY,
}

enum class UserQualityPreference { AUTOMATIC, MAXIMUM_QUALITY, BALANCED, LIGHTWEIGHT }


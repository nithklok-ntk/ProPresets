package com.propresets.camera.profiles.application

import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.CapabilityEvidenceLayer
import com.propresets.camera.profiles.model.ProfileCapabilityRole
import com.propresets.camera.profiles.model.UserQualityPreference
import com.propresets.camera.profiles.model.CameraCapabilityScope
import com.propresets.camera.profiles.model.ProfileQualityPriority
import com.propresets.camera.profiles.model.ProfileAlternative

enum class ParameterApplicationStatus {
    APPLIED_AND_VERIFIED,
    ALREADY_SATISFIED,
    APPLIED_UNVERIFIED,
    APPROXIMATED,
    OMITTED_UNCHANGED,
    UNSUPPORTED,
    UNKNOWN,
    FAILED,
    CANCELLED,
}

enum class ProfileApplicationState {
    COMPLETED,
    PARTIALLY_COMPLETED,
    CANCELLED,
    FAILED,
}

enum class ProfileCapabilityReadiness {
    NOT_AVAILABLE_IN_CURRENT_MODE,
    CAMERA_CONTROL_NOT_EXPOSED,
    UNKNOWN,
    MANUAL_OR_CALIBRATION_PENDING,
    AUTOMATION_CANDIDATE,
    EMULATED_ONLY,
    SIMULATED_ONLY,
    CAMERA_FACING_UNKNOWN,
    CAMERA_FACING_MISMATCH,
}

enum class ProfileCameraFacingAssessment { MATCHED, UNKNOWN, MISMATCH }

/** Advisory comparison of a profile's desired domain with exact current-mode evidence. */
enum class ProfileCapabilityDomainFit {
    NOT_REQUESTED,
    MATCHED,
    PARTIALLY_MATCHED,
    NOT_MATCHED,
    UNKNOWN,
    SIMULATED_ONLY,
}

data class ProfileNeedAssessment(
    val functionId: String,
    val role: ProfileCapabilityRole,
    val readiness: ProfileCapabilityReadiness,
    val evidenceLayers: Set<CapabilityEvidenceLayer>,
    val readbackVerified: Boolean,
    val reasonCode: String,
    val domainFit: ProfileCapabilityDomainFit = ProfileCapabilityDomainFit.UNKNOWN,
)

enum class ProfileRelationshipReadiness {
    UNKNOWN,
    NOT_AVAILABLE_IN_CURRENT_MODE,
    CAMERA_CONTROL_NOT_EXPOSED,
    COMBINATION_REQUIRES_DEVICE_CHECK,
    EMULATED_ONLY,
    SIMULATED_ONLY,
    CAMERA_FACING_UNKNOWN,
    CAMERA_FACING_MISMATCH,
}

/** Advisory pair state; visible controls do not prove their values work together. */
data class ProfileRelationshipAssessment(
    val firstFunctionId: String,
    val secondFunctionId: String,
    val ruleCode: String,
    val readiness: ProfileRelationshipReadiness,
    val firstEvidenceLayers: Set<CapabilityEvidenceLayer>,
    val secondEvidenceLayers: Set<CapabilityEvidenceLayer>,
    val reasonCode: String,
)

/** Advisory only; this result never authorizes operations in the native camera. */
data class ProfileAdaptationAssessment(
    val profileId: String,
    val scope: CameraCapabilityScope,
    val cameraFacingAssessment: ProfileCameraFacingAssessment,
    val qualityPreference: UserQualityPreference,
    val resolvedQualityPriorities: List<ProfileQualityPriority>,
    val isSimulation: Boolean,
    val needs: List<ProfileNeedAssessment>,
    val relationships: List<ProfileRelationshipAssessment> = emptyList(),
    val alternatives: List<ProfileAlternative> = emptyList(),
    val preservesProfileObjective: Boolean = true,
) {
    init {
        require(profileId.isNotBlank())
        require(resolvedQualityPriorities.distinct().size == resolvedQualityPriorities.size)
        require(needs.map(ProfileNeedAssessment::functionId).distinct().size == needs.size)
        require(relationships.map { it.firstFunctionId to it.secondFunctionId }.distinct().size == relationships.size)
        require(alternatives.map { it.functionId to it.choiceCode }.distinct().size == alternatives.size)
        require(preservesProfileObjective)
    }
}

data class ParameterApplicationResult(
    val requested: ProfileParameter,
    val status: ParameterApplicationStatus,
    val appliedValue: ParameterValue? = null,
    val verifiedValue: ParameterValue? = null,
    val reasonCode: String? = null,
) {
    init {
        when (status) {
            ParameterApplicationStatus.APPLIED_AND_VERIFIED,
            ParameterApplicationStatus.ALREADY_SATISFIED,
            -> {
                require(
                    if (requested.state == ParameterState.AUTO) appliedValue == null && verifiedValue == null
                    else appliedValue != null && verifiedValue == appliedValue,
                ) {
                    "Verified application must include a matching readback value."
                }
            }
            ParameterApplicationStatus.APPLIED_UNVERIFIED -> {
                require(
                    if (requested.state == ParameterState.AUTO) appliedValue == null && verifiedValue == null
                    else appliedValue != null && verifiedValue == null,
                ) {
                    "Unverified application must include the applied value without readback."
                }
            }
            ParameterApplicationStatus.APPROXIMATED -> {
                require(requested.state == ParameterState.MANUAL && appliedValue != null) {
                    "Approximation requires a manual request and an applied value."
                }
            }
            ParameterApplicationStatus.OMITTED_UNCHANGED -> {
                require(requested.state == ParameterState.UNCHANGED) {
                    "Only unchanged parameters can be reported as omitted unchanged."
                }
            }
            ParameterApplicationStatus.UNSUPPORTED,
            ParameterApplicationStatus.UNKNOWN,
            ParameterApplicationStatus.FAILED,
            ParameterApplicationStatus.CANCELLED,
            -> Unit
        }
    }
}

data class ProfileApplicationResult(
    val profileId: String,
    val adapterId: String,
    val state: ProfileApplicationState,
    val parameters: List<ParameterApplicationResult>,
    val startedAtEpochMillis: Long,
    val finishedAtEpochMillis: Long,
) {
    init {
        require(profileId.isNotBlank())
        require(adapterId.isNotBlank())
        require(startedAtEpochMillis >= 0 && finishedAtEpochMillis >= startedAtEpochMillis)
        require(parameters.map { it.requested.key }.distinct().size == parameters.size) {
            "An application result cannot contain duplicate parameter keys."
        }
        if (state == ProfileApplicationState.COMPLETED) {
            require(parameters.isNotEmpty()) { "An empty result cannot report a completed application." }
            require(parameters.all {
                it.status == ParameterApplicationStatus.APPLIED_AND_VERIFIED ||
                    it.status == ParameterApplicationStatus.ALREADY_SATISFIED ||
                    it.status == ParameterApplicationStatus.OMITTED_UNCHANGED
            }) {
                "A completed profile must verify every applied parameter and omit only unchanged values."
            }
        }
    }
}

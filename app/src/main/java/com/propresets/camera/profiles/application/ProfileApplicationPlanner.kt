package com.propresets.camera.profiles.application

import com.propresets.camera.profiles.adapter.CameraAdapterRegistry
import com.propresets.camera.profiles.adapter.CameraCompatibility
import com.propresets.camera.profiles.adapter.CameraAdapterIds
import com.propresets.camera.profiles.adapter.CameraTarget
import com.propresets.camera.profiles.adapter.CompatibilityLevel
import com.propresets.camera.profiles.adapter.ParameterAutomationSupport
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.CapabilityAvailability
import com.propresets.camera.profiles.model.CapabilityEvidenceLayer
import com.propresets.camera.profiles.model.CameraCapabilityFact
import com.propresets.camera.profiles.model.ProfileAdaptationSpec
import com.propresets.camera.profiles.model.UserQualityPreference
import com.propresets.camera.profiles.model.CapabilityDependency
import com.propresets.camera.profiles.model.CameraCapabilityScope
import com.propresets.camera.profiles.model.CapabilityRuntimeKind
import com.propresets.camera.profiles.model.CapabilityDomain

data class ProfileApplicationPlan(
    val profileId: String,
    val adapterId: String,
    val compatibility: CameraCompatibility,
    val executableParameters: List<ProfileParameter>,
    val preliminaryResults: List<ParameterApplicationResult>,
) {
    init {
        require(profileId.isNotBlank())
        require(adapterId.isNotBlank())
        val executableKeys = executableParameters.map(ProfileParameter::key)
        val resultKeys = preliminaryResults.map { it.requested.key }
        require(executableKeys.distinct().size == executableKeys.size)
        require(resultKeys.distinct().size == resultKeys.size)
        require(executableKeys.intersect(resultKeys.toSet()).isEmpty()) {
            "A parameter cannot be both executable and pre-resolved."
        }
    }
}

class ProfileApplicationPlanner(
    private val adapters: CameraAdapterRegistry = CameraAdapterRegistry(),
) {
    /** Advisory capability reading. It does not authorize or schedule camera operations. */
    fun assessCapabilities(
        profile: PhotoProfile,
        specification: ProfileAdaptationSpec,
        facts: List<CameraCapabilityFact>,
        scope: CameraCapabilityScope,
        qualityPreference: UserQualityPreference = UserQualityPreference.AUTOMATIC,
    ): ProfileAdaptationAssessment {
        require(specification.profileId == profile.id) { "Adaptation intent must belong to this profile." }
        val facingAssessment = when {
            ProfileCameraFacing.ANY in profile.compatibleCameraFacings -> ProfileCameraFacingAssessment.MATCHED
            scope.cameraFacing == null -> ProfileCameraFacingAssessment.UNKNOWN
            scope.cameraFacing in profile.compatibleCameraFacings -> ProfileCameraFacingAssessment.MATCHED
            else -> ProfileCameraFacingAssessment.MISMATCH
        }
        val scopedFacts = if (facingAssessment == ProfileCameraFacingAssessment.MATCHED) {
            facts.filter { it.scope.appliesTo(scope) }
        } else {
            emptyList()
        }
        val factsByFunction = scopedFacts.groupBy(CameraCapabilityFact::functionId)
        val isSimulation = scope.runtimeKind != CapabilityRuntimeKind.PHYSICAL_CAMERA
        val needs = specification.capabilityNeeds.map { need ->
            val matching = factsByFunction[need.functionId].orEmpty()
            val availableLayers = matching
                .filter { it.availability == CapabilityAvailability.AVAILABLE }
                .mapTo(mutableSetOf(), CameraCapabilityFact::layer)
            val unavailableLayers = matching
                .filter { it.availability == CapabilityAvailability.UNAVAILABLE }
                .map(CameraCapabilityFact::layer)
            val modeAvailable = CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE in availableLayers
            val modeUnavailable = CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE in unavailableLayers
            val nativeVisible = CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE in availableLayers
            val nativeHidden = CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE in unavailableLayers
            val automationReady = CapabilityEvidenceLayer.CALIBRATED in availableLayers &&
                CapabilityEvidenceLayer.AUTOMATABLE in availableLayers
            val readiness = when {
                facingAssessment == ProfileCameraFacingAssessment.UNKNOWN -> ProfileCapabilityReadiness.CAMERA_FACING_UNKNOWN
                facingAssessment == ProfileCameraFacingAssessment.MISMATCH -> ProfileCapabilityReadiness.CAMERA_FACING_MISMATCH
                modeUnavailable -> ProfileCapabilityReadiness.NOT_AVAILABLE_IN_CURRENT_MODE
                !modeAvailable -> ProfileCapabilityReadiness.UNKNOWN
                nativeHidden -> ProfileCapabilityReadiness.CAMERA_CONTROL_NOT_EXPOSED
                !nativeVisible -> ProfileCapabilityReadiness.UNKNOWN
                !automationReady -> ProfileCapabilityReadiness.MANUAL_OR_CALIBRATION_PENDING
                scope.runtimeKind == CapabilityRuntimeKind.EMULATED_DEVICE -> ProfileCapabilityReadiness.EMULATED_ONLY
                isSimulation -> ProfileCapabilityReadiness.SIMULATED_ONLY
                else -> ProfileCapabilityReadiness.AUTOMATION_CANDIDATE
            }
            ProfileNeedAssessment(
                functionId = need.functionId,
                role = need.role,
                readiness = readiness,
                evidenceLayers = availableLayers,
                readbackVerified = CapabilityEvidenceLayer.VERIFIED in availableLayers,
                reasonCode = when (readiness) {
                    ProfileCapabilityReadiness.CAMERA_FACING_UNKNOWN -> "profile_camera_facing_not_identified"
                    ProfileCapabilityReadiness.CAMERA_FACING_MISMATCH -> "profile_not_compatible_with_active_camera_facing"
                    ProfileCapabilityReadiness.NOT_AVAILABLE_IN_CURRENT_MODE -> "unavailable_in_confirmed_mode"
                    ProfileCapabilityReadiness.CAMERA_CONTROL_NOT_EXPOSED -> "native_camera_control_not_visible"
                    ProfileCapabilityReadiness.UNKNOWN -> "insufficient_layer_specific_evidence"
                    ProfileCapabilityReadiness.MANUAL_OR_CALIBRATION_PENDING -> "manual_or_calibration_required"
                    ProfileCapabilityReadiness.AUTOMATION_CANDIDATE -> "calibrated_and_automatable_candidate"
                    ProfileCapabilityReadiness.EMULATED_ONLY -> "emulated_camera_cannot_validate_physical_operation"
                    ProfileCapabilityReadiness.SIMULATED_ONLY -> "simulation_cannot_validate_physical_operation"
                },
                domainFit = assessDomainFit(
                    need = need,
                    facts = matching,
                    isSimulation = isSimulation,
                    facingAssessment = facingAssessment,
                ),
            )
        }
        return ProfileAdaptationAssessment(
            profileId = profile.id,
            scope = scope,
            cameraFacingAssessment = facingAssessment,
            qualityPreference = qualityPreference,
            resolvedQualityPriorities = ProfileQualityPriorityResolver.resolve(
                specification.qualityPriorities,
                qualityPreference,
                specification.editorialPreferenceRanks[qualityPreference].orEmpty(),
                specification.editorialPriorityConcepts,
            ),
            isSimulation = isSimulation,
            needs = needs,
            relationships = specification.constraints.map { dependency ->
                assessRelationship(dependency, factsByFunction, isSimulation, scope, facingAssessment)
            },
            alternatives = specification.alternatives,
        )
    }

    private fun assessDomainFit(
        need: com.propresets.camera.profiles.model.ProfileCapabilityNeed,
        facts: List<CameraCapabilityFact>,
        isSimulation: Boolean,
        facingAssessment: ProfileCameraFacingAssessment,
    ): ProfileCapabilityDomainFit {
        val requestedChoices = need.desiredChoices
        val requestedRange = need.preferredNumericRange
        if (requestedChoices.isEmpty() && requestedRange == null) return ProfileCapabilityDomainFit.NOT_REQUESTED
        if (facingAssessment != ProfileCameraFacingAssessment.MATCHED) return ProfileCapabilityDomainFit.UNKNOWN
        val domains = facts.asSequence()
            .filter {
                it.layer == CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE &&
                    it.availability == CapabilityAvailability.AVAILABLE
            }
            .mapNotNull(CameraCapabilityFact::domain)
            .distinct()
            .toList()
        val domain = domains.singleOrNull() ?: return ProfileCapabilityDomainFit.UNKNOWN
        val fit = when {
            requestedChoices.isNotEmpty() && domain is CapabilityDomain.Choices -> {
                val available = domain.values.map(String::lowercase).toSet()
                val overlap = requestedChoices.count { it.lowercase() in available }
                when {
                    overlap == 0 -> ProfileCapabilityDomainFit.NOT_MATCHED
                    overlap == requestedChoices.size -> ProfileCapabilityDomainFit.MATCHED
                    else -> ProfileCapabilityDomainFit.PARTIALLY_MATCHED
                }
            }
            requestedRange != null && domain is CapabilityDomain.Numeric &&
                requestedRange.unit.equals(domain.unit, ignoreCase = true) -> {
                val overlaps = domain.maximum >= requestedRange.minimum && domain.minimum <= requestedRange.maximum
                when {
                    !overlaps -> ProfileCapabilityDomainFit.NOT_MATCHED
                    domain.minimum <= requestedRange.minimum && domain.maximum >= requestedRange.maximum ->
                        ProfileCapabilityDomainFit.MATCHED
                    else -> ProfileCapabilityDomainFit.PARTIALLY_MATCHED
                }
            }
            else -> ProfileCapabilityDomainFit.UNKNOWN
        }
        return if (isSimulation && fit != ProfileCapabilityDomainFit.UNKNOWN) {
            ProfileCapabilityDomainFit.SIMULATED_ONLY
        } else fit
    }

    private fun assessRelationship(
        dependency: CapabilityDependency,
        factsByFunction: Map<String, List<CameraCapabilityFact>>,
        isSimulation: Boolean,
        scope: CameraCapabilityScope,
        facingAssessment: ProfileCameraFacingAssessment,
    ): ProfileRelationshipAssessment {
        fun availableLayers(functionId: String) = factsByFunction[functionId].orEmpty()
            .filter { it.availability == CapabilityAvailability.AVAILABLE }
            .mapTo(mutableSetOf(), CameraCapabilityFact::layer)

        fun unavailableLayers(functionId: String) = factsByFunction[functionId].orEmpty()
            .filter { it.availability == CapabilityAvailability.UNAVAILABLE }
            .mapTo(mutableSetOf(), CameraCapabilityFact::layer)

        val firstAvailable = availableLayers(dependency.firstFunctionId)
        val secondAvailable = availableLayers(dependency.secondFunctionId)
        val firstUnavailable = unavailableLayers(dependency.firstFunctionId)
        val secondUnavailable = unavailableLayers(dependency.secondFunctionId)
        val bothModeAvailable = CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE in firstAvailable &&
            CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE in secondAvailable
        val modeUnavailable = CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE in firstUnavailable ||
            CapabilityEvidenceLayer.CURRENT_MODE_AVAILABLE in secondUnavailable
        val nativeUnavailable = CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE in firstUnavailable ||
            CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE in secondUnavailable
        val bothNativeVisible = CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE in firstAvailable &&
            CapabilityEvidenceLayer.NATIVE_CAMERA_VISIBLE in secondAvailable
        val readiness = when {
            facingAssessment == ProfileCameraFacingAssessment.UNKNOWN -> ProfileRelationshipReadiness.CAMERA_FACING_UNKNOWN
            facingAssessment == ProfileCameraFacingAssessment.MISMATCH -> ProfileRelationshipReadiness.CAMERA_FACING_MISMATCH
            modeUnavailable -> ProfileRelationshipReadiness.NOT_AVAILABLE_IN_CURRENT_MODE
            !bothModeAvailable -> ProfileRelationshipReadiness.UNKNOWN
            nativeUnavailable -> ProfileRelationshipReadiness.CAMERA_CONTROL_NOT_EXPOSED
            !bothNativeVisible -> ProfileRelationshipReadiness.UNKNOWN
            scope.runtimeKind == CapabilityRuntimeKind.EMULATED_DEVICE -> ProfileRelationshipReadiness.EMULATED_ONLY
            isSimulation -> ProfileRelationshipReadiness.SIMULATED_ONLY
            else -> ProfileRelationshipReadiness.COMBINATION_REQUIRES_DEVICE_CHECK
        }
        return ProfileRelationshipAssessment(
            firstFunctionId = dependency.firstFunctionId,
            secondFunctionId = dependency.secondFunctionId,
            ruleCode = dependency.ruleCode,
            readiness = readiness,
            firstEvidenceLayers = firstAvailable,
            secondEvidenceLayers = secondAvailable,
            reasonCode = when (readiness) {
                ProfileRelationshipReadiness.CAMERA_FACING_UNKNOWN -> "profile_camera_facing_not_identified"
                ProfileRelationshipReadiness.CAMERA_FACING_MISMATCH -> "profile_not_compatible_with_active_camera_facing"
                ProfileRelationshipReadiness.NOT_AVAILABLE_IN_CURRENT_MODE -> "relationship_unavailable_in_confirmed_mode"
                ProfileRelationshipReadiness.CAMERA_CONTROL_NOT_EXPOSED -> "relationship_control_not_visible_in_native_camera"
                ProfileRelationshipReadiness.UNKNOWN -> "relationship_evidence_incomplete"
                ProfileRelationshipReadiness.COMBINATION_REQUIRES_DEVICE_CHECK -> "visible_controls_do_not_prove_combination_compatibility"
                ProfileRelationshipReadiness.EMULATED_ONLY -> "emulated_relationship_needs_physical_device_check"
                ProfileRelationshipReadiness.SIMULATED_ONLY -> "simulated_relationship_needs_physical_device_check"
            },
        )
    }

    fun plan(profile: PhotoProfile, target: CameraTarget): ProfileApplicationPlan {
        val facingMismatch = when {
            profile.requiredCameraFacing != null && target.activeCameraFacing == null -> "active_camera_facing_unknown"
            profile.requiredCameraFacing != null && profile.requiredCameraFacing != target.activeCameraFacing -> "required_camera_facing_mismatch"
            target.activeCameraFacing != null && ProfileCameraFacing.ANY !in profile.compatibleCameraFacings &&
                target.activeCameraFacing !in profile.compatibleCameraFacings -> "camera_facing_not_compatible"
            else -> null
        }
        if (facingMismatch != null) {
            return ProfileApplicationPlan(
                profileId = profile.id,
                adapterId = adapters.resolve(target)?.id ?: NO_ADAPTER_ID,
                compatibility = CameraCompatibility(CompatibilityLevel.PARTIAL, false, target.isSimulation, facingMismatch),
                executableParameters = emptyList(),
                preliminaryResults = profile.parameters.map { parameter ->
                    result(
                        parameter,
                        if (target.activeCameraFacing == null) ParameterApplicationStatus.UNKNOWN else ParameterApplicationStatus.UNSUPPORTED,
                        facingMismatch,
                    )
                },
            )
        }
        val adapter = adapters.resolve(target)
        if (adapter == null) {
            return ProfileApplicationPlan(
                profileId = profile.id,
                adapterId = NO_ADAPTER_ID,
                compatibility = CameraCompatibility(
                    level = CompatibilityLevel.NOT_COMPATIBLE,
                    physicallyValidated = false,
                    isSimulation = target.isSimulation,
                    reasonCode = "no_matching_camera_adapter",
                ),
                executableParameters = emptyList(),
                preliminaryResults = profile.parameters.map { parameter ->
                    result(parameter, ParameterApplicationStatus.UNKNOWN, "no_matching_camera_adapter")
                },
            )
        }

        val executable = mutableListOf<ProfileParameter>()
        val resolved = mutableListOf<ParameterApplicationResult>()
        profile.parameters.forEach { parameter ->
            when (parameter.state) {
                ParameterState.UNCHANGED -> resolved += result(
                    parameter,
                    ParameterApplicationStatus.OMITTED_UNCHANGED,
                    "profile_marks_unchanged",
                )
                ParameterState.UNSUPPORTED -> resolved += result(
                    parameter,
                    ParameterApplicationStatus.UNSUPPORTED,
                    "profile_marks_unsupported",
                )
                ParameterState.UNKNOWN -> resolved += result(
                    parameter,
                    ParameterApplicationStatus.UNKNOWN,
                    "profile_value_unknown",
                )
                ParameterState.AUTO, ParameterState.MANUAL -> {
                    if (profile.modality == ProfileModality.VIDEO) {
                        resolved += result(
                            parameter,
                            ParameterApplicationStatus.UNSUPPORTED,
                            "video_controls_not_physically_verified",
                        )
                        return@forEach
                    }
                    val capability = adapter.capability(target, parameter.key)
                    when (capability.support) {
                        ParameterAutomationSupport.AUTOMATABLE -> {
                            val targetNotValidated = adapter.id == CameraAdapterIds.XIAOMI_13T_PRO &&
                                parameter.key == ProfileParameterKeys.ISO &&
                                parameter.value != ParameterValue.Numeric(100.0, ProfileParameterUnits.NONE)
                            if (targetNotValidated) {
                                resolved += result(
                                    parameter,
                                    ParameterApplicationStatus.UNSUPPORTED,
                                    "xiaomi_iso_target_not_physically_verified",
                                )
                            } else {
                                executable += parameter
                            }
                        }
                        ParameterAutomationSupport.UNKNOWN -> resolved += result(
                            parameter,
                            ParameterApplicationStatus.UNKNOWN,
                            capability.reasonCode,
                        )
                        ParameterAutomationSupport.READ_ONLY,
                        ParameterAutomationSupport.MANUAL,
                        ParameterAutomationSupport.UNSUPPORTED,
                        -> resolved += result(
                            parameter,
                            ParameterApplicationStatus.UNSUPPORTED,
                            capability.reasonCode,
                        )
                    }
                }
            }
        }
        return ProfileApplicationPlan(
            profileId = profile.id,
            adapterId = adapter.id,
            compatibility = adapter.compatibility(target),
            executableParameters = executable,
            preliminaryResults = resolved,
        )
    }

    private fun result(
        parameter: ProfileParameter,
        status: ParameterApplicationStatus,
        reasonCode: String,
    ) = ParameterApplicationResult(
        requested = parameter,
        status = status,
        reasonCode = reasonCode,
    )

    private companion object {
        const val NO_ADAPTER_ID = "none"
    }
}

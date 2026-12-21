package com.propresets.camera.profiles.adapter

import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileCameraFacing

data class CameraTarget(
    val manufacturer: String,
    val deviceModelCode: String,
    val androidApiLevel: Int,
    val systemBuild: String?,
    val cameraPackage: String?,
    val cameraVersion: String?,
    val isSimulation: Boolean = false,
    /** Runtime camera selection; null means the active camera has not been identified. */
    val activeCameraFacing: ProfileCameraFacing? = null,
    val activeLensId: String? = null,
) {
    init {
        require(manufacturer.isNotBlank())
        require(deviceModelCode.isNotBlank())
        require(androidApiLevel > 0)
        require(isSimulation || !cameraPackage.isNullOrBlank()) {
            "A physical target needs an identified camera package."
        }
    }
}

enum class CompatibilityLevel {
    NATIVE_VALIDATED,
    UNIVERSALLY_CALIBRATED,
    PARTIAL,
    MANUAL,
    NOT_COMPATIBLE,
}

enum class ParameterAutomationSupport {
    AUTOMATABLE,
    READ_ONLY,
    MANUAL,
    UNSUPPORTED,
    UNKNOWN,
}

enum class CapabilityEvidence {
    PHYSICALLY_VERIFIED,
    CALIBRATED,
    SIMULATED,
    UNTESTED,
}

data class ParameterCapability(
    val parameterKey: String,
    val support: ParameterAutomationSupport,
    val evidence: CapabilityEvidence,
    val reasonCode: String,
) {
    init {
        require(parameterKey.isNotBlank())
        require(reasonCode.isNotBlank())
    }
}

data class CameraCompatibility(
    val level: CompatibilityLevel,
    val physicallyValidated: Boolean,
    val isSimulation: Boolean,
    val reasonCode: String,
)

interface CameraAdapter {
    val id: String
    val simulationOnly: Boolean

    fun matches(target: CameraTarget): Boolean

    fun compatibility(target: CameraTarget): CameraCompatibility

    fun capability(target: CameraTarget, parameterKey: String): ParameterCapability
}

object CameraAdapterIds {
    const val XIAOMI_13T_PRO = "xiaomi.13t_pro"
    const val GENERIC_MANUAL = "generic.manual"
    const val MOCK = "mock.simulation"
}

object XiaomiCameraAdapter : CameraAdapter {
    const val TESTED_MODEL_CODE = "23078PND5G"
    const val TESTED_SYSTEM_BUILD = "OS3.0.306.0.WMLEUXM"
    const val TESTED_CAMERA_PACKAGE = "com.android.camera"
    const val TESTED_CAMERA_VERSION = "6.4.000500.1"

    override val id = CameraAdapterIds.XIAOMI_13T_PRO
    override val simulationOnly = false

    private val testedModelIdentifiers = setOf(TESTED_MODEL_CODE, "Xiaomi 13T Pro")

    override fun matches(target: CameraTarget): Boolean =
        !target.isSimulation &&
            target.manufacturer.equals("Xiaomi", ignoreCase = true) &&
            target.deviceModelCode in testedModelIdentifiers &&
            target.androidApiLevel == 36 &&
            target.systemBuild == TESTED_SYSTEM_BUILD &&
            target.cameraPackage == TESTED_CAMERA_PACKAGE &&
            target.cameraVersion == TESTED_CAMERA_VERSION

    override fun compatibility(target: CameraTarget) = CameraCompatibility(
        level = if (matches(target)) CompatibilityLevel.NATIVE_VALIDATED else CompatibilityLevel.NOT_COMPATIBLE,
        physicallyValidated = matches(target),
        isSimulation = false,
        reasonCode = if (matches(target)) "xiaomi_13t_pro_camera_version_physically_tested" else "target_not_physically_validated",
    )

    override fun capability(target: CameraTarget, parameterKey: String): ParameterCapability {
        if (!matches(target)) {
            return capabilityResult(parameterKey, ParameterAutomationSupport.UNKNOWN, CapabilityEvidence.UNTESTED, "target_not_physically_validated")
        }
        return when (parameterKey) {
            ProfileParameterKeys.ISO -> capabilityResult(
                parameterKey,
                ParameterAutomationSupport.AUTOMATABLE,
                CapabilityEvidence.PHYSICALLY_VERIFIED,
                "iso_50_to_64_and_100_verified",
            )
            ProfileParameterKeys.SHUTTER_SPEED, ProfileParameterKeys.WHITE_BALANCE -> capabilityResult(
                parameterKey,
                ParameterAutomationSupport.READ_ONLY,
                CapabilityEvidence.PHYSICALLY_VERIFIED,
                "values_read_but_write_not_verified",
            )
            else -> capabilityResult(
                parameterKey,
                ParameterAutomationSupport.MANUAL,
                CapabilityEvidence.UNTESTED,
                "control_not_automated_or_verified",
            )
        }
    }
}

object GenericCameraAdapter : CameraAdapter {
    override val id = CameraAdapterIds.GENERIC_MANUAL
    override val simulationOnly = false

    override fun matches(target: CameraTarget): Boolean =
        !target.isSimulation && !target.cameraPackage.isNullOrBlank()

    override fun compatibility(target: CameraTarget) = CameraCompatibility(
        level = if (matches(target)) CompatibilityLevel.MANUAL else CompatibilityLevel.NOT_COMPATIBLE,
        physicallyValidated = false,
        isSimulation = false,
        reasonCode = "generic_camera_requires_manual_profile_use",
    )

    override fun capability(target: CameraTarget, parameterKey: String) = capabilityResult(
        parameterKey,
        if (matches(target)) ParameterAutomationSupport.MANUAL else ParameterAutomationSupport.UNKNOWN,
        CapabilityEvidence.UNTESTED,
        "no_camera_controls_calibrated_for_target",
    )
}

object MockCameraAdapter : CameraAdapter {
    override val id = CameraAdapterIds.MOCK
    override val simulationOnly = true

    override fun matches(target: CameraTarget): Boolean = target.isSimulation

    override fun compatibility(target: CameraTarget) = CameraCompatibility(
        level = if (matches(target)) CompatibilityLevel.PARTIAL else CompatibilityLevel.NOT_COMPATIBLE,
        physicallyValidated = false,
        isSimulation = true,
        reasonCode = "mock_results_are_simulated",
    )

    override fun capability(target: CameraTarget, parameterKey: String) = capabilityResult(
        parameterKey,
        if (matches(target)) ParameterAutomationSupport.AUTOMATABLE else ParameterAutomationSupport.UNKNOWN,
        CapabilityEvidence.SIMULATED,
        "simulation_only_not_hardware_evidence",
    )
}

class CameraAdapterRegistry(
    private val adapters: List<CameraAdapter> = listOf(
        MockCameraAdapter,
        XiaomiCameraAdapter,
        GenericCameraAdapter,
    ),
) {
    fun resolve(target: CameraTarget): CameraAdapter? = adapters.firstOrNull { it.matches(target) }
}

private fun capabilityResult(
    key: String,
    support: ParameterAutomationSupport,
    evidence: CapabilityEvidence,
    reason: String,
) = ParameterCapability(key, support, evidence, reason)

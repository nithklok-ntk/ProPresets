package com.propresets.camera.recognition

import com.propresets.camera.profiles.model.CameraCapabilityScope
import com.propresets.camera.profiles.model.CapabilityRuntimeKind
import com.propresets.camera.profiles.model.ProfileCameraFacing

enum class ProAutoInitializationAction {
    SET_MANUAL,
    ALREADY_MANUAL,
    UNKNOWN_STATE,
    CAMERA_SCOPE_UNKNOWN,
    NO_CALIBRATED_ROUTE,
    CAMERA_NOT_AUTHORIZED,
    SERVICE_DISCONNECTED,
    PRO_NOT_CONFIRMED,
    DEVICE_LOCKED,
    RECORDING_ACTIVE,
    RECORDING_UNKNOWN,
}

/** Resolve recording only from explicit active evidence or a fresh Pro-photo gate. */
object ProAutoRecordingStateResolver {
    fun resolve(screenState: CameraScreenState, proPhotoConfirmed: Boolean): RecordingState = when {
        screenState == CameraScreenState.RECORDING -> RecordingState.ACTIVE
        proPhotoConfirmed -> RecordingState.IDLE
        else -> RecordingState.UNKNOWN
    }
}

data class ProAutoInitializationEnvironment(
    val authorizedCameraActive: Boolean,
    val accessibilityConnected: Boolean,
    val proModeConfirmed: Boolean,
    val deviceUnlocked: Boolean,
    val recordingState: RecordingState,
)

data class ProAutoInitializationStep(
    val function: CameraFunctionId,
    val observedState: ObservedAutoState,
    val action: ProAutoInitializationAction,
)

/** A manually calibrated route is usable only for its exact physical camera and Pro-mode context. */
data class CalibratedAutoToManualRoute(
    val function: CameraFunctionId,
    val scope: CameraCapabilityScope,
    val initialState: ObservedAutoState,
    val verifiedReadbackState: ObservedAutoState,
    val actionEvidenceId: String,
    val readbackEvidenceId: String,
) {
    init {
        require(scope.runtimeKind == CapabilityRuntimeKind.PHYSICAL_CAMERA)
        require(scope.cameraId != null && scope.cameraFacing in setOf(ProfileCameraFacing.FRONT, ProfileCameraFacing.REAR))
        require(scope.modeId != null)
        require(initialState == ObservedAutoState.AUTO)
        require(verifiedReadbackState == ObservedAutoState.MANUAL)
        require(actionEvidenceId.isNotBlank() && readbackEvidenceId.isNotBlank())
        require(actionEvidenceId != readbackEvidenceId) { "Manual action and readback need independent evidence." }
    }
}

/** Plans one safe Auto-to-Manual attempt after confirmed Pro entry; it never executes UI actions. */
object ProAutoInitializationPlanner {
    val functions = listOf(
        CameraFunctionId.SHUTTER_SPEED,
        CameraFunctionId.ISO,
        CameraFunctionId.WHITE_BALANCE,
        CameraFunctionId.FOCUS,
    )

    fun plan(
        observed: Map<CameraFunctionId, ObservedAutoState>,
        calibratedAutoToManualRoutes: Set<CalibratedAutoToManualRoute>,
        environment: ProAutoInitializationEnvironment,
        activeCameraScope: CameraCapabilityScope? = null,
    ): List<ProAutoInitializationStep> {
        val blocked = when {
            !environment.authorizedCameraActive -> ProAutoInitializationAction.CAMERA_NOT_AUTHORIZED
            !environment.accessibilityConnected -> ProAutoInitializationAction.SERVICE_DISCONNECTED
            !environment.proModeConfirmed -> ProAutoInitializationAction.PRO_NOT_CONFIRMED
            !environment.deviceUnlocked -> ProAutoInitializationAction.DEVICE_LOCKED
            environment.recordingState == RecordingState.ACTIVE -> ProAutoInitializationAction.RECORDING_ACTIVE
            environment.recordingState == RecordingState.UNKNOWN -> ProAutoInitializationAction.RECORDING_UNKNOWN
            else -> null
        }

        return functions.map { function ->
            val state = observed[function] ?: ObservedAutoState.UNKNOWN
            val action = blocked ?: when (state) {
                ObservedAutoState.MANUAL -> ProAutoInitializationAction.ALREADY_MANUAL
                ObservedAutoState.UNKNOWN -> ProAutoInitializationAction.UNKNOWN_STATE
                ObservedAutoState.AUTO -> when {
                    activeCameraScope == null -> ProAutoInitializationAction.CAMERA_SCOPE_UNKNOWN
                    calibratedAutoToManualRoutes.any {
                        it.function == function && it.scope == activeCameraScope
                    } -> ProAutoInitializationAction.SET_MANUAL
                    else -> ProAutoInitializationAction.NO_CALIBRATED_ROUTE
                }
            }
            ProAutoInitializationStep(function, state, action)
        }
    }
}

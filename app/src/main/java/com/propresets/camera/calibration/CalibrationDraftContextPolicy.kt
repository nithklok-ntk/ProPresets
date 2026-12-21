package com.propresets.camera.calibration

import com.propresets.camera.recognition.CameraScreenState

enum class CalibrationDraftContextStatus {
    READY,
    CAMERA_NOT_AUTHORIZED,
    CAMERA_MISMATCH,
    SCREEN_UNKNOWN,
    SCREEN_MISMATCH,
    CONTROL_SELECTION_STALE,
}

/** Keeps a saved draft tied to the authorized camera, observed mode and selected snapshot. */
object CalibrationDraftContextPolicy {
    fun evaluate(
        authorizedCameraPackage: String?,
        observedCameraPackage: String,
        observedSnapshotId: String,
        observedScreen: CameraScreenState,
        selectedScreen: CameraScreenState,
        selectedControl: Boolean,
        selectedControlSnapshotId: String?,
    ): CalibrationDraftContextStatus = when {
        authorizedCameraPackage.isNullOrBlank() -> CalibrationDraftContextStatus.CAMERA_NOT_AUTHORIZED
        observedCameraPackage != authorizedCameraPackage -> CalibrationDraftContextStatus.CAMERA_MISMATCH
        observedScreen == CameraScreenState.UNKNOWN || selectedScreen == CameraScreenState.UNKNOWN ->
            CalibrationDraftContextStatus.SCREEN_UNKNOWN
        observedScreen != selectedScreen -> CalibrationDraftContextStatus.SCREEN_MISMATCH
        selectedControl && selectedControlSnapshotId != observedSnapshotId ->
            CalibrationDraftContextStatus.CONTROL_SELECTION_STALE
        else -> CalibrationDraftContextStatus.READY
    }
}

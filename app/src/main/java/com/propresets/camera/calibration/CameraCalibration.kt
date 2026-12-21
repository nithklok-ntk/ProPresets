package com.propresets.camera.calibration

import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraScreenState
import com.propresets.camera.recognition.NavigationActionType
import java.security.MessageDigest
import java.util.Locale

enum class CalibrationValidation { DRAFT, VERIFIED, STALE, REJECTED }
enum class CalibratedAutoState { AUTO, MANUAL, UNKNOWN, NOT_APPLICABLE }

data class CalibrationVerificationEvidence(
    val actionId: String,
    val readbackId: String,
    val expectedVisibleValue: String,
    val observedVisibleValue: String,
    val observedAtEpochMillis: Long,
) {
    init {
        require(actionId.isNotBlank() && readbackId.isNotBlank() && actionId != readbackId)
        require(expectedVisibleValue.isNotBlank() && observedVisibleValue.isNotBlank())
        require(expectedVisibleValue == observedVisibleValue && observedAtEpochMillis > 0)
    }
}

data class CalibrationDeviceScope(
    val manufacturer: String,
    val modelCode: String,
    val androidApiLevel: Int,
    val systemBuild: String?,
    val cameraPackage: String,
    val cameraVersion: String?,
    val localeTag: String,
    val windowWidthPx: Int,
    val windowHeightPx: Int,
    val densityDpi: Int,
    val orientation: String,
    val cameraFacing: String?,
    val lensId: String?,
) {
    init {
        require(manufacturer.isNotBlank() && modelCode.isNotBlank() && cameraPackage.isNotBlank())
        require(androidApiLevel > 0 && windowWidthPx > 0 && windowHeightPx > 0 && densityDpi > 0)
        require(orientation in setOf("PORTRAIT", "LANDSCAPE", "UNKNOWN"))
    }

    val compatibilityKey: String
        get() {
            val raw = listOf(
                manufacturer, modelCode, androidApiLevel.toString(), systemBuild.orEmpty(), cameraPackage,
                cameraVersion.orEmpty(), localeTag, windowWidthPx.toString(), windowHeightPx.toString(),
                densityDpi.toString(), orientation, cameraFacing.orEmpty(), lensId.orEmpty(),
            ).joinToString("\u001f") { it.trim().lowercase(Locale.ROOT) }
            return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }

    /** Readback is reusable only inside the exact calibration context used to learn the control. */
    fun matchesReadbackIdentity(other: CalibrationDeviceScope): Boolean =
        compatibilityKey == other.compatibilityKey
}

data class CameraCalibration(
    val id: String,
    val scope: CalibrationDeviceScope,
    val screen: CameraScreenState,
    val function: CameraFunctionId,
    val selectorResourceId: String?,
    val selectorLabel: String,
    val unitCode: String?,
    val visibleValue: String?,
    val normalizedValue: String?,
    val rangeMinimum: Double?,
    val rangeMaximum: Double?,
    val rangeStep: Double?,
    val autoState: CalibratedAutoState,
    val validation: CalibrationValidation,
    val lastValidatedAtEpochMillis: Long?,
    val verificationActionId: String?,
    val verificationReadbackId: String?,
    val verificationValue: String?,
    val updatedAtEpochMillis: Long,
    val schemaVersion: Int = 1,
) {
    init {
        require(id.isNotBlank() && selectorLabel.isNotBlank())
        require(screen != CameraScreenState.UNKNOWN)
        require(schemaVersion > 0 && updatedAtEpochMillis >= 0)
        if (rangeMinimum != null && rangeMaximum != null) require(rangeMinimum <= rangeMaximum)
        if (rangeStep != null) require(rangeStep > 0)
        if (validation == CalibrationValidation.VERIFIED) {
            require(!verificationActionId.isNullOrBlank() && !verificationReadbackId.isNullOrBlank())
            require(verificationActionId != verificationReadbackId && !verificationValue.isNullOrBlank())
        }
    }
}

data class CalibrationRouteStep(
    val calibrationId: String,
    val position: Int,
    val from: CameraScreenState,
    val to: CameraScreenState,
    val action: NavigationActionType,
    val target: CameraFunctionId?,
    val selectorResourceId: String?,
    val expectedLabel: String?,
    val timeoutMillis: Long = 2_000,
    val maxRetries: Int = 0,
    val verified: Boolean,
) {
    init {
        require(calibrationId.isNotBlank() && position >= 0)
        require(from != CameraScreenState.UNKNOWN && to != CameraScreenState.UNKNOWN)
        require(timeoutMillis in 100..10_000 && maxRetries in 0..2)
        require(action !in setOf(NavigationActionType.SELECT_MODE, NavigationActionType.OPEN_CONTROL, NavigationActionType.SELECT_OPTION) || target != null)
    }
}

data class CalibratedValue(
    val calibrationId: String,
    val position: Int,
    val visibleValue: String,
    val unitCode: String?,
    val normalizedValue: String?,
) {
    init {
        require(calibrationId.isNotBlank() && position >= 0 && visibleValue.isNotBlank())
    }
}

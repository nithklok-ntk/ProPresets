package com.propresets.camera.calibration

import com.propresets.camera.recognition.CameraScreenState

data class CalibrationReadbackCandidate(
    val resourceId: String?,
    val label: String?,
    val value: String?,
)

data class CalibrationReadbackObservation(
    val id: String,
    val scope: CalibrationDeviceScope,
    val screen: CameraScreenState,
    val observedAtEpochMillis: Long,
    val truncated: Boolean,
    val candidates: List<CalibrationReadbackCandidate>,
)

enum class CalibrationReadbackStatus {
    VERIFIED, BASELINE_MISSING, SAME_OBSERVATION, INCOMPLETE_OBSERVATION,
    CAMERA_MISMATCH, AMBIGUOUS_CONTROL, CONTROL_NOT_FOUND, VALUE_NOT_MATCHED,
}

data class CalibrationReadbackResult(
    val status: CalibrationReadbackStatus,
    val evidence: CalibrationVerificationEvidence? = null,
)

/** A manual readback verifies a control association only; it never verifies route playback. */
object CalibrationReadbackPolicy {
    fun evaluate(
        calibration: CameraCalibration,
        baselineObservationId: String?,
        baselineVisibleValue: String?,
        expectedVisibleValue: String,
        observation: CalibrationReadbackObservation,
    ): CalibrationReadbackResult {
        if (baselineObservationId.isNullOrBlank() || baselineVisibleValue.isNullOrBlank()) {
            return CalibrationReadbackResult(CalibrationReadbackStatus.BASELINE_MISSING)
        }
        if (observation.id.isBlank() || observation.id == baselineObservationId ||
            observation.observedAtEpochMillis <= calibration.updatedAtEpochMillis
        ) return CalibrationReadbackResult(CalibrationReadbackStatus.SAME_OBSERVATION)
        if (observation.truncated) return CalibrationReadbackResult(CalibrationReadbackStatus.INCOMPLETE_OBSERVATION)
        if (!calibration.scope.matchesReadbackIdentity(observation.scope) || observation.screen != calibration.screen) {
            return CalibrationReadbackResult(CalibrationReadbackStatus.CAMERA_MISMATCH)
        }

        val matches = observation.candidates.filter { candidate ->
            if (!calibration.selectorResourceId.isNullOrBlank()) {
                candidate.resourceId == calibration.selectorResourceId
            } else {
                candidate.label?.trim()?.equals(calibration.selectorLabel.trim(), ignoreCase = true) == true
            }
        }
        if (matches.size > 1) return CalibrationReadbackResult(CalibrationReadbackStatus.AMBIGUOUS_CONTROL)
        val value = matches.singleOrNull()?.value?.trim()?.takeIf(String::isNotBlank)
            ?: return CalibrationReadbackResult(
                if (matches.isEmpty()) CalibrationReadbackStatus.CONTROL_NOT_FOUND else CalibrationReadbackStatus.VALUE_NOT_MATCHED,
            )
        val expected = expectedVisibleValue.trim()
        if (expected.isBlank() || value != expected || value == baselineVisibleValue.trim()) {
            return CalibrationReadbackResult(CalibrationReadbackStatus.VALUE_NOT_MATCHED)
        }
        return CalibrationReadbackResult(
            CalibrationReadbackStatus.VERIFIED,
            CalibrationVerificationEvidence(
                actionId = "manual-change:$baselineObservationId",
                readbackId = observation.id,
                expectedVisibleValue = expected,
                observedVisibleValue = value,
                observedAtEpochMillis = observation.observedAtEpochMillis,
            ),
        )
    }
}

package com.propresets.camera.calibration

/** Creates verification evidence only for a dispatched selection and a matching later observation. */
object UniversalCalibrationEvidence {
    fun afterSelection(
        selectionDispatched: Boolean,
        actionId: String?,
        readbackId: String,
        expectedValue: String,
        observedValue: String,
        observedAtEpochMillis: Long,
    ): CalibrationVerificationEvidence? {
        if (!selectionDispatched || actionId.isNullOrBlank() || readbackId.isBlank() || actionId == readbackId) return null
        if (expectedValue.isBlank() || expectedValue != observedValue || observedAtEpochMillis <= 0) return null
        return CalibrationVerificationEvidence(
            actionId = actionId,
            readbackId = readbackId,
            expectedVisibleValue = expectedValue,
            observedVisibleValue = observedValue,
            observedAtEpochMillis = observedAtEpochMillis,
        )
    }
}

package com.propresets.camera.calibration

import com.propresets.camera.ObservedCameraControl
import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraScreenState
import com.propresets.camera.recognition.CameraValueSemantics
import com.propresets.camera.recognition.RecognitionConfidence
import java.security.MessageDigest
import java.util.Locale

/** Builds local, unverified calibration drafts from a complete Pro-photo observation. */
object AutomaticObservationDrafts {
    fun from(
        scope: CalibrationDeviceScope,
        screen: CameraScreenState,
        truncated: Boolean,
        controls: List<ObservedCameraControl>,
        observedAtEpochMillis: Long,
    ): List<CameraCalibrationRecord> {
        if (screen != CameraScreenState.PRO_PHOTO || truncated || observedAtEpochMillis <= 0) return emptyList()

        // A label-only accessibility node can repeat the same control exposed by an
        // actionable child (for example, a row title beside an ISO selector). It is
        // useful evidence for reading, but cannot identify a selector to calibrate.
        return controls.filter { it.actions.isNotEmpty() }.mapNotNull { control ->
            val function = control.function ?: return@mapNotNull null
            if (function in setOf(CameraFunctionId.PRO_PHOTO, CameraFunctionId.PRO_VIDEO) ||
                control.confidence !in setOf(RecognitionConfidence.VERIFIED, RecognitionConfidence.PROBABLE) ||
                control.possibleFunctions.size > 1 ||
                control.possibleFunctions.isNotEmpty() && function !in control.possibleFunctions
            ) return@mapNotNull null

            val selectorLabel = control.label?.trim()?.takeIf(String::isNotEmpty)
                ?: control.resourceId?.substringAfterLast('/')?.replace('_', ' ')?.trim()?.takeIf(String::isNotEmpty)
                ?: return@mapNotNull null
            val selectorIdentity = control.resourceId?.trim()?.takeIf(String::isNotEmpty)
                ?: selectorLabel.lowercase(Locale.ROOT)
            val id = stableId(scope.compatibilityKey, function.name, selectorIdentity)
            val rawVisibleValue = control.value?.trim()?.takeIf(String::isNotEmpty)
                .takeUnless { control.valueIsRangePosition }
            val interpretation = rawVisibleValue
                ?.let { CameraValueSemantics.interpret(function, it) }
            val visibleValue = interpretation?.visibleValue ?: rawVisibleValue
            val calibration = CameraCalibration(
                id = id,
                scope = scope,
                screen = CameraScreenState.PRO_PHOTO,
                function = function,
                selectorResourceId = control.resourceId,
                selectorLabel = selectorLabel,
                unitCode = interpretation?.unitCode,
                visibleValue = visibleValue,
                normalizedValue = interpretation?.normalizedValue,
                rangeMinimum = control.rangeMinimum?.toDouble(),
                rangeMaximum = control.rangeMaximum?.toDouble(),
                rangeStep = null,
                autoState = when (interpretation?.autoState) {
                    com.propresets.camera.recognition.ObservedAutoState.AUTO -> CalibratedAutoState.AUTO
                    com.propresets.camera.recognition.ObservedAutoState.MANUAL -> CalibratedAutoState.MANUAL
                    else -> CalibratedAutoState.UNKNOWN
                },
                validation = CalibrationValidation.DRAFT,
                lastValidatedAtEpochMillis = null,
                verificationActionId = null,
                verificationReadbackId = null,
                verificationValue = null,
                updatedAtEpochMillis = observedAtEpochMillis,
            )
            val values = visibleValue?.let { visible ->
                listOf(CalibratedValue(id, 0, visible, interpretation?.unitCode, interpretation?.normalizedValue))
            }.orEmpty()
            CameraCalibrationRecord(calibration, route = emptyList(), values = values)
        }.distinctBy { it.calibration.id }
    }

    private fun stableId(scopeKey: String, function: String, selector: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$scopeKey\u001f$function\u001f$selector".toByteArray(Charsets.UTF_8))
        return "observed-" + bytes.take(16).joinToString("") { "%02x".format(it) }
    }
}

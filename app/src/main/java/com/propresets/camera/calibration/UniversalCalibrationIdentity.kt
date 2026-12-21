package com.propresets.camera.calibration

import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraScreenState
import com.propresets.camera.recognition.CameraValueSemantics
import java.security.MessageDigest

/** Stable identity and exact-scope matching for routes learned by the universal profile motor. */
object UniversalCalibrationIdentity {
    fun id(
        scope: CalibrationDeviceScope,
        function: CameraFunctionId,
        screen: CameraScreenState,
        targetValue: String,
    ): String {
        val key = listOf(scope.compatibilityKey, function.name, screen.name, semanticTarget(function, targetValue))
            .joinToString("\u001f")
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return "universal-" + digest.take(16).joinToString("") { "%02x".format(it) }
    }

    fun matchesTarget(
        calibration: CameraCalibration,
        scope: CalibrationDeviceScope,
        function: CameraFunctionId,
        screen: CameraScreenState,
        targetValue: String,
    ): Boolean = calibration.scope.matchesReadbackIdentity(scope) &&
        calibration.function == function && calibration.screen == screen &&
        semanticTarget(function, calibration.visibleValue.orEmpty()) == semanticTarget(function, targetValue)

    private fun semanticTarget(function: CameraFunctionId, value: String): String {
        val interpreted = CameraValueSemantics.interpret(function, value)
        return interpreted?.normalizedValue
            ?: interpreted?.autoState?.takeIf { it.name != "UNKNOWN" }?.name?.lowercase()
            ?: value.trim().lowercase()
    }
}

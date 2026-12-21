package com.propresets.camera.profiles.application

import com.propresets.camera.ObservedCameraControl
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraValueSemantics
import com.propresets.camera.recognition.ObservedAutoState
import com.propresets.camera.recognition.RecognitionConfidence
import com.propresets.camera.recognition.UniversalCameraControlRecognizer

/** Converts a complete, confirmed Pro observation into read-only profile comparison values. */
object RecognizedProfileParameterReader {
    fun read(
        controls: List<ObservedCameraControl>,
        proModeConfirmed: Boolean,
        treeTruncated: Boolean,
    ): List<ProfileParameter> {
        if (!proModeConfirmed || treeTruncated) return emptyList()

        return CONTROL_FUNCTIONS.mapNotNull { function ->
            val matching = controls.filter { control ->
                control.function == function &&
                    control.confidence in setOf(RecognitionConfidence.VERIFIED, RecognitionConfidence.PROBABLE) &&
                    control.possibleFunctions.all { it == function }
            }
            val parameters = matching.mapNotNull { control -> parameter(function, control) }.distinct()
            parameters.singleOrNull()
        }.distinctBy(ProfileParameter::key)
    }

    private fun parameter(function: CameraFunctionId, control: ObservedCameraControl): ProfileParameter? {
        val raw = control.value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (control.valueIsRangePosition) return null
        val interpreted = CameraValueSemantics.interpret(function, raw) ?: return null
        val (key, units) = when (function) {
            CameraFunctionId.ISO -> ProfileParameterKeys.ISO to ProfileParameterUnits.NONE
            CameraFunctionId.SHUTTER_SPEED -> ProfileParameterKeys.SHUTTER_SPEED to ProfileParameterUnits.SECONDS
            CameraFunctionId.WHITE_BALANCE -> ProfileParameterKeys.WHITE_BALANCE to ProfileParameterUnits.KELVIN
            CameraFunctionId.FOCUS -> ProfileParameterKeys.FOCUS_MODE to null
            else -> return null
        }
        when (interpreted.autoState) {
            ObservedAutoState.AUTO -> return ProfileParameter(key, ParameterState.AUTO)
            ObservedAutoState.MANUAL -> {
                if (function == CameraFunctionId.FOCUS) {
                    return ProfileParameter(key, ParameterState.MANUAL, ParameterValue.Choice("manual"))
                }
                return null
            }
            ObservedAutoState.UNKNOWN -> Unit
        }

        if (function == CameraFunctionId.FOCUS) return null
        val value = when (function) {
            CameraFunctionId.ISO -> (interpreted.normalizedValue ?: raw).toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 }
                ?.let { ParameterValue.Numeric(it, units!!) }
            CameraFunctionId.SHUTTER_SPEED -> parseSeconds(interpreted.normalizedValue ?: raw)
                ?.let { ParameterValue.Numeric(it, units!!) }
            CameraFunctionId.WHITE_BALANCE -> when {
                interpreted.unitCode == ProfileParameterUnits.KELVIN -> interpreted.normalizedValue
                    ?.toDoubleOrNull()
                    ?.takeIf { it in 1_000.0..15_000.0 }
                    ?.let { ParameterValue.Numeric(it, units!!) }
                else -> whiteBalancePresetCode(raw)?.let(ParameterValue::Choice)
            }
            CameraFunctionId.FOCUS -> null
        } ?: return null
        return ProfileParameter(key, ParameterState.MANUAL, value)
    }

    private fun parseSeconds(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        val fraction = Regex("^(\\d{1,6})\\s*/\\s*(\\d{1,6})(?:\\s*(?:s|sec(?:s)?|seconds?|seg(?:undos?)?|sekunden?|秒))?$",
            RegexOption.IGNORE_CASE,
        ).matchEntire(normalized)
        if (fraction != null) {
            val numerator = fraction.groupValues[1].toDoubleOrNull() ?: return null
            val denominator = fraction.groupValues[2].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            return (numerator / denominator).takeIf { it.isFinite() && it > 0.0 }
        }
        val seconds = Regex("^([+]?(?:\\d{1,8})(?:\\.\\d{1,8})?)(?:\\s*(?:s|sec(?:s)?|seconds?|seg(?:undos?)?|sekunden?|秒))?$",
            RegexOption.IGNORE_CASE,
        ).matchEntire(normalized)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        return seconds.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun whiteBalancePresetCode(raw: String): String? = when (
        UniversalCameraControlRecognizer.normalize(raw)
    ) {
        "daylight", "sunlight", "daylight white balance", "luz de dia", "luz del dia" -> "daylight"
        "cloudy", "cloud", "overcast", "nublado", "nublados" -> "cloudy"
        else -> null
    }

    private val CONTROL_FUNCTIONS = listOf(
        CameraFunctionId.ISO,
        CameraFunctionId.WHITE_BALANCE,
        CameraFunctionId.SHUTTER_SPEED,
        CameraFunctionId.FOCUS,
    )
}

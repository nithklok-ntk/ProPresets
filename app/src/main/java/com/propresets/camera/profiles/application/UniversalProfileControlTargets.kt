package com.propresets.camera.profiles.application

import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraValueSemantics
import java.util.Locale
import kotlin.math.abs

data class UniversalControlTarget(
    val function: CameraFunctionId,
    val parameter: ProfileParameter,
    val semanticValue: String,
)

/** Resolves only exact, semantically selectable targets for the four currently recognized Pro controls. */
object UniversalProfileControlTargets {
    fun resolve(profile: PhotoProfile): List<UniversalControlTarget> {
        if (profile.modality != ProfileModality.PHOTO) return emptyList()
        val byKey = profile.parameters.associateBy(ProfileParameter::key)
        return CONTROL_ORDER.mapNotNull { (key, function) ->
            byKey[key]?.let { parameter -> target(function, parameter) }
        }
    }

    private fun target(function: CameraFunctionId, parameter: ProfileParameter): UniversalControlTarget? {
        val semanticValue = when (parameter.state) {
            ParameterState.AUTO -> if (function == CameraFunctionId.FOCUS) "AF" else "Auto"
            ParameterState.MANUAL -> when (function) {
                CameraFunctionId.ISO -> (parameter.value as? ParameterValue.Numeric)
                    ?.takeIf { it.unit == ProfileParameterUnits.NONE && it.value > 0.0 }
                    ?.value?.let(::canonicalNumber)
                CameraFunctionId.WHITE_BALANCE -> (parameter.value as? ParameterValue.Numeric)
                    ?.takeIf { it.unit == ProfileParameterUnits.KELVIN && it.value in 1_000.0..15_000.0 }
                    ?.value?.let { "${canonicalNumber(it)} K" }
                    ?: (parameter.value as? ParameterValue.Choice)?.code?.trim()?.takeIf { code ->
                        CameraValueSemantics.interpret(function, code)?.normalizedValue in setOf("preset:daylight", "preset:cloudy")
                    }
                CameraFunctionId.SHUTTER_SPEED -> (parameter.value as? ParameterValue.Numeric)
                    ?.takeIf { it.unit == ProfileParameterUnits.SECONDS && it.value > 0.0 }
                    ?.value?.let(::formatShutter)
                CameraFunctionId.FOCUS -> (parameter.value as? ParameterValue.Choice)
                    ?.code?.trim()?.lowercase(Locale.ROOT)
                    ?.takeIf { it in setOf("manual", "mf", "auto", "af") }
                else -> null
            }
            ParameterState.UNKNOWN, ParameterState.UNCHANGED, ParameterState.UNSUPPORTED -> null
        } ?: return null
        return UniversalControlTarget(function, parameter, semanticValue)
    }

    private fun canonicalNumber(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

    private fun formatShutter(seconds: Double): String {
        val denominator = 1.0 / seconds
        val rounded = denominator.toLong()
        return if (rounded > 0 && abs(denominator - rounded) < 0.000001) {
            "1/$rounded s"
        } else {
            "${canonicalNumber(seconds)} s"
        }
    }

    private val CONTROL_ORDER = listOf(
        ProfileParameterKeys.ISO to CameraFunctionId.ISO,
        ProfileParameterKeys.WHITE_BALANCE to CameraFunctionId.WHITE_BALANCE,
        ProfileParameterKeys.SHUTTER_SPEED to CameraFunctionId.SHUTTER_SPEED,
        ProfileParameterKeys.FOCUS_MODE to CameraFunctionId.FOCUS,
    )
}

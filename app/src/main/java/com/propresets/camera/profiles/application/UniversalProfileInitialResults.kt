package com.propresets.camera.profiles.application

import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys

/** Classifies profile entries outside the executable target set before universal application begins. */
object UniversalProfileInitialResults {
    private val recognizedKeys = setOf(
        ProfileParameterKeys.ISO,
        ProfileParameterKeys.WHITE_BALANCE,
        ProfileParameterKeys.SHUTTER_SPEED,
        ProfileParameterKeys.FOCUS_MODE,
    )

    fun resolve(
        parameters: List<ProfileParameter>,
        executableTargets: List<UniversalControlTarget>,
    ): Map<String, ParameterApplicationResult> {
        val executableKeys = executableTargets.mapTo(mutableSetOf()) { it.parameter.key }
        return parameters.asSequence()
            .filterNot { it.key in executableKeys }
            .associate { parameter ->
                val (status, reason) = when (parameter.state) {
                    ParameterState.UNCHANGED -> ParameterApplicationStatus.OMITTED_UNCHANGED to "profile_marks_parameter_unchanged"
                    ParameterState.UNKNOWN -> ParameterApplicationStatus.UNKNOWN to "profile_value_unknown"
                    ParameterState.UNSUPPORTED -> ParameterApplicationStatus.UNSUPPORTED to "profile_marks_parameter_unsupported"
                    ParameterState.AUTO, ParameterState.MANUAL -> {
                        val reasonCode = if (parameter.key in recognizedKeys) {
                            "target_value_not_semantically_supported"
                        } else {
                            "control_not_in_verified_universal_set"
                        }
                        ParameterApplicationStatus.UNSUPPORTED to reasonCode
                    }
                }
                parameter.key to ParameterApplicationResult(parameter, status, reasonCode = reason)
            }
    }
}

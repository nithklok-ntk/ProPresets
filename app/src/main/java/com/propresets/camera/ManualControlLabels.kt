package com.propresets.camera

import java.util.Locale
import com.propresets.camera.recognition.CameraValueSemantics

internal object ManualControlLabels {
    const val ISO = "ISO"
    const val SHUTTER = "SHUTTER"
    const val WHITE_BALANCE = "WB"
    const val FOCUS = "FOCUS"
    private val labelWithValue = Regex("^(.+)[ :|]+(.+)$")
    private val numericValue = Regex("^[0-9]{1,5}([/.,][0-9]{1,5})?[ks]?$", RegexOption.IGNORE_CASE)
    private val explicitValueAtDescriptionStart = Regex(
        "^(auto(?:matico|matic)?|manual|af|mf|[+-]?[0-9]{1,8}(?:[.,][0-9]{1,8})?(?:\\s*/\\s*[0-9]{1,8})?(?:\\s*(?:k|kelvin|s|sec|ms|ev|fps))?)(?:\\s|$)",
        RegexOption.IGNORE_CASE,
    )
    private val whiteBalancePresetAtDescriptionStart = Regex(
        "^(daylight white balance|luz de dia|luz del dia|sunlight|daylight|overcast|cloudy|cloud|nublados|nublado)(?:\\s+(?:control panel|customization panel|panel de personalizacion))?$",
        RegexOption.IGNORE_CASE,
    )
    private val semanticPrefixes = mapOf(
        ISO to listOf("sensitivity iso", "sensibilidad iso", "iso"),
        SHUTTER to listOf("velocidad de obturacion", "velocidad de obturación", "tiempo de exposicion", "tiempo de exposición", "obturacion", "obturación", "shutter speed", "exposure time", "shutter"),
        WHITE_BALANCE to listOf("balance de blancos", "white balance", "wb"),
        FOCUS to listOf("enfocar", "enfoque", "manual focus", "focus"),
    )

    fun classify(value: String): String? {
        val normalized = value.trim().lowercase(Locale.ROOT)
        return when {
            "iso" in normalized -> ISO
            "shutter" in normalized || "exposure time" in normalized || "obturación" in normalized ||
                normalized == "s" || normalized == "ss" -> SHUTTER
            "white balance" in normalized || "balance de blancos" in normalized || normalized == "wb" -> WHITE_BALANCE
            "focus" in normalized || "enfoque" in normalized || "enfocar" in normalized -> FOCUS
            else -> null
        }
    }

    fun valueFromLabel(value: String, expectedControl: String): String? {
        val match = labelWithValue.matchEntire(value.trim())
        val parsed = if (match != null && classify(match.groupValues[1]) == expectedControl) {
            match.groupValues[2].takeIf { isValue(it) || expectedControl == FOCUS && CameraValueSemantics.isExplicitStateText(
                com.propresets.camera.recognition.CameraFunctionId.FOCUS,
                it,
            ) }
        } else null
        val explicit = parsed ?: valueFromVerboseDescription(value, expectedControl) ?: return null
        val focusState = expectedControl == FOCUS && CameraValueSemantics.isExplicitStateText(
            com.propresets.camera.recognition.CameraFunctionId.FOCUS,
            explicit,
        )
        val whiteBalancePreset = expectedControl == WHITE_BALANCE &&
            CameraValueSemantics.interpret(com.propresets.camera.recognition.CameraFunctionId.WHITE_BALANCE, explicit)
                ?.normalizedValue?.startsWith("preset:") == true
        if (!isValue(explicit) && !focusState && !whiteBalancePreset) return null
        return if (CameraValueSemantics.isExplicitAutoText(explicit) || explicit.equals("AF", true)) "Auto" else explicit.uppercase(Locale.ROOT)
    }

    fun isLabeledValue(value: String): Boolean {
        val match = labelWithValue.matchEntire(value.trim()) ?: return false
        val control = classify(match.groupValues[1])
        return (control != null && valueFromLabel(value, control) != null) ||
            semanticPrefixes.keys.any { valueFromLabel(value, it) != null }
    }

    /** Canonical semantic label only when the description contains a value after a known control name. */
    fun semanticLabelForLabeledValue(value: String): String? = semanticPrefixes.entries.firstNotNullOfOrNull { (control, _) ->
        valueFromLabel(value, control)?.let {
            when (control) {
                ISO -> "ISO"
                SHUTTER -> "shutter speed"
                WHITE_BALANCE -> "white balance"
                FOCUS -> "focus"
                else -> null
            }
        }
    }

    fun isValue(value: String): Boolean = numericValue.matches(value.trim()) ||
        CameraValueSemantics.isExplicitStateText(value)

    private fun valueFromVerboseDescription(value: String, expectedControl: String): String? {
        val raw = value.trim()
        val normalized = com.propresets.camera.recognition.UniversalCameraControlRecognizer.normalize(raw)
        val prefix = semanticPrefixes[expectedControl]?.firstOrNull {
            normalized.startsWith(com.propresets.camera.recognition.UniversalCameraControlRecognizer.normalize(it))
        } ?: return null
        val remainder = (if (expectedControl == SHUTTER) {
            semanticPrefixes.getValue(expectedControl).firstNotNullOfOrNull { candidatePrefix ->
                val prefixPattern = candidatePrefix.split(Regex("\\s+")).joinToString("\\s+") { Regex.escape(it) }
                Regex("^$prefixPattern(?:\\s*[:|]\\s*|\\s+)(.+)$", RegexOption.IGNORE_CASE)
                    .matchEntire(raw)?.groupValues?.get(1)
            }
        } else normalized.removePrefix(
            com.propresets.camera.recognition.UniversalCameraControlRecognizer.normalize(prefix),
        )) ?: return null
        val trimmedRemainder = remainder.trimStart()
        val stateToken = trimmedRemainder.substringBefore(' ')
        if (CameraValueSemantics.isExplicitStateText(stateToken)) return stateToken
        if (expectedControl == WHITE_BALANCE) {
            whiteBalancePresetAtDescriptionStart.find(trimmedRemainder)?.let { return it.groupValues[1] }
        }
        val match = explicitValueAtDescriptionStart.find(trimmedRemainder) ?: return null
        return match.groupValues[1]
            .replace(Regex("\\s*/\\s*"), "/")
            .replace(Regex("\\s+(?=(?:k|kelvin|s|sec|ms|ev|fps)$)"), "")
    }

    fun hasExplicitAutoState(value: String): Boolean = CameraValueSemantics.isExplicitAutoText(value)
}

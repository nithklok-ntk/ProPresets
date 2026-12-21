package com.propresets.camera.recognition

import java.math.BigDecimal
import java.math.BigInteger

enum class ObservedAutoState { AUTO, MANUAL, UNKNOWN }

data class CameraValueInterpretation(
    val visibleValue: String,
    val normalizedValue: String?,
    val unitCode: String?,
    val autoState: ObservedAutoState,
)

/** Deterministic parsing of explicit camera text; numeric slider positions are never semantic values. */
object CameraValueSemantics {
    private val decimal = Regex("^[+-]?[0-9]{1,8}(?:[.,][0-9]{1,8})?$")
    private val shutterFraction = Regex(
        "^([0-9]{1,6})\\s*/\\s*([0-9]{1,6})(?:\\s*(?:s|sec(?:s)?|seconds?|seg(?:undos?)?|sekunden?|秒))?$",
        RegexOption.IGNORE_CASE,
    )
    private val shutterSeconds = Regex(
        "^([+-]?[0-9]{1,8}(?:[.,][0-9]{1,8})?)\\s*(?:s|sec(?:s)?|seconds?|seg(?:undos?)?|sekunden?|秒)$",
        RegexOption.IGNORE_CASE,
    )
    private val suffixedNumber = Regex("^([+-]?[0-9]{1,8}(?:[.,][0-9]{1,8})?)\\s*(k|kelvin|ev|fps|f\\s*/\\s*s|x|×)$", RegexOption.IGNORE_CASE)
    private val duration = Regex("^([0-9]{1,8}(?:[.,][0-9]{1,8})?)\\s*(ms|msec|millisecond|milliseconds|milisegundo|milisegundos|s|sec|secs|seg|segundo|segundos|min|mins|minuto|minutos|m|h|hr|hrs|hora|horas)$", RegexOption.IGNORE_CASE)

    fun isExplicitStateText(value: String?): Boolean {
        val normalized = value?.let(UniversalCameraControlRecognizer::normalize) ?: return false
        return normalized in AUTO_VALUES || normalized in MANUAL_VALUES
    }

    fun isExplicitStateText(function: CameraFunctionId?, value: String?): Boolean {
        val normalized = value?.let(UniversalCameraControlRecognizer::normalize) ?: return false
        return isExplicitStateText(value) || function == CameraFunctionId.FOCUS && normalized in FOCUS_MODE_VALUES
    }

    fun isExplicitAutoText(value: String?): Boolean {
        val normalized = value?.let(UniversalCameraControlRecognizer::normalize) ?: return false
        return normalized in AUTO_VALUES
    }

    fun interpret(function: CameraFunctionId?, value: String?, isRangePosition: Boolean = false): CameraValueInterpretation? {
        val visible = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val normalized = visible.lowercase().replace('á', 'a')
        val normalizedState = UniversalCameraControlRecognizer.normalize(visible)
        val numericText = UniversalCameraControlRecognizer.normalizeNumericText(visible)
        if (isRangePosition) return CameraValueInterpretation(visible, null, null, ObservedAutoState.UNKNOWN)
        if (function == CameraFunctionId.HDR && normalizedState in HDR_SWITCH_VALUES) {
            return CameraValueInterpretation(visible, normalizedState, null, ObservedAutoState.UNKNOWN)
        }
        if (function == CameraFunctionId.FOCUS && normalizedState in FOCUS_AUTO_VALUES) {
            return CameraValueInterpretation(visible, null, null, ObservedAutoState.AUTO)
        }
        if (function == CameraFunctionId.FOCUS && normalizedState in FOCUS_MANUAL_VALUES) {
            return CameraValueInterpretation(visible, null, null, ObservedAutoState.MANUAL)
        }
        if (normalizedState in AUTO_VALUES) return CameraValueInterpretation(visible, null, null, ObservedAutoState.AUTO)
        if (normalizedState in MANUAL_VALUES) return CameraValueInterpretation(visible, null, null, ObservedAutoState.MANUAL)
        if (function == CameraFunctionId.WHITE_BALANCE) {
            val preset = WHITE_BALANCE_PRESETS[UniversalCameraControlRecognizer.normalize(visible)]
            if (preset != null) return CameraValueInterpretation(visible, "preset:$preset", null, ObservedAutoState.UNKNOWN)
        }

        if (function == CameraFunctionId.SHUTTER_SPEED) {
            shutterFraction.matchEntire(numericText)?.let { match ->
                val numerator = match.groupValues[1].toBigIntegerOrNull() ?: return@let
                val denominator = match.groupValues[2].toBigIntegerOrNull() ?: return@let
                if (denominator.signum() > 0 && numerator.signum() > 0) {
                    val gcd = numerator.gcd(denominator)
                    return CameraValueInterpretation(visible, "${numerator / gcd}/${denominator / gcd}", "s", ObservedAutoState.UNKNOWN)
                }
            }
            shutterSeconds.matchEntire(numericText)?.let { match ->
                val seconds = parseDecimal(match.groupValues[1])?.takeIf { it.signum() > 0 } ?: return@let
                return CameraValueInterpretation(visible, canonical(seconds), "s", ObservedAutoState.UNKNOWN)
            }
        }

        if (function in setOf(CameraFunctionId.TIME_LAPSE_DURATION, CameraFunctionId.TIME_LAPSE_INTERVAL)) {
            if (visible == "∞" || normalized in setOf("infinity", "infinite", "infinito")) {
                return CameraValueInterpretation(visible, "∞", null, ObservedAutoState.UNKNOWN)
            }
            duration.matchEntire(numericText)?.let { match ->
                val amount = parseDecimal(match.groupValues[1]) ?: return@let
                val unit = match.groupValues[2].lowercase()
                val seconds = when (unit) {
                    "ms", "msec", "millisecond", "milliseconds", "milisegundo", "milisegundos" -> amount.multiply(BigDecimal("0.001"))
                    "h", "hr", "hrs", "hora", "horas" -> amount.multiply(BigDecimal.valueOf(3600))
                    "m", "min", "mins", "minuto", "minutos" -> amount.multiply(BigDecimal.valueOf(60))
                    else -> amount
                }
                return CameraValueInterpretation(visible, canonical(seconds), "s", ObservedAutoState.UNKNOWN)
            }
        }

        suffixedNumber.matchEntire(numericText)?.let { match ->
            val number = parseDecimal(match.groupValues[1]) ?: return@let
            val suffix = match.groupValues[2].lowercase().replace(Regex("\\s+"), "")
            val unit = when {
                suffix in setOf("k", "kelvin") -> "K"
                suffix == "ev" -> "EV"
                suffix in setOf("fps", "f/s") -> "fps"
                suffix in setOf("x", "×") -> "x"
                else -> null
            }
            if (unit != null && functionAcceptsUnit(function, unit)) {
                return CameraValueInterpretation(visible, canonical(number), unit, ObservedAutoState.UNKNOWN)
            }
        }

        if (decimal.matches(numericText)) {
            val number = parseDecimal(numericText) ?: return null
            return CameraValueInterpretation(visible, canonical(number), null, ObservedAutoState.UNKNOWN)
        }
        return CameraValueInterpretation(visible, null, null, ObservedAutoState.UNKNOWN)
    }

    private fun functionAcceptsUnit(function: CameraFunctionId?, unit: String): Boolean = when (unit) {
        "K" -> function == CameraFunctionId.WHITE_BALANCE
        "EV" -> function == CameraFunctionId.EXPOSURE_COMPENSATION
        "fps" -> function == CameraFunctionId.FRAME_RATE
        "x" -> function == CameraFunctionId.TIME_LAPSE_SPEED
        else -> false
    }

    private fun parseDecimal(value: String): BigDecimal? =
        value.replace(',', '.').toBigDecimalOrNull()

    private fun canonical(value: BigDecimal): String = value.stripTrailingZeros().toPlainString()

    private val AUTO_VALUES = setOf(
        "auto", "automatic", "automático", "automatico", "automatique", "automatik", "otomatik",
        "авто", "автоматически", "自动", "自動", "자동", "स्वचालित", "tự động", "تلقائي",
    ).map(UniversalCameraControlRecognizer::normalize).toSet()
    private val MANUAL_VALUES = setOf(
        "manual", "modo manual", "manual mode", "manuel", "manuell", "manuale", "manuel",
        "ручной", "手动", "手動", "수동", "मैनुअल", "يدوي",
    ).map(UniversalCameraControlRecognizer::normalize).toSet()
    private val FOCUS_AUTO_VALUES = setOf("af", "autofocus", "auto focus")
        .map(UniversalCameraControlRecognizer::normalize).toSet()
    private val FOCUS_MANUAL_VALUES = setOf("mf", "manual focus", "focus manual")
        .map(UniversalCameraControlRecognizer::normalize).toSet()
    private val FOCUS_MODE_VALUES = FOCUS_AUTO_VALUES + FOCUS_MANUAL_VALUES
    private val WHITE_BALANCE_PRESETS = mapOf(
        "daylight" to "daylight",
        "sunlight" to "daylight",
        "daylight white balance" to "daylight",
        "luz de dia" to "daylight",
        "luz del dia" to "daylight",
        "cloudy" to "cloudy",
        "cloud" to "cloudy",
        "overcast" to "cloudy",
        "nublado" to "cloudy",
        "nublados" to "cloudy",
    )
    private val HDR_SWITCH_VALUES = setOf(
        "on", "off", "enabled", "disabled", "active", "inactive", "activado", "desactivado",
        "encendido", "apagado", "activé", "désactivé", "ein", "aus",
        "attivo", "disattivato", "开启", "关闭", "开", "关", "켜짐", "꺼짐", "تشغيل", "إيقاف",
    ).map(UniversalCameraControlRecognizer::normalize).toSet()
}

package com.propresets.camera.recognition

import java.text.Normalizer
import java.util.Locale

/** Manufacturer-independent meanings used by screen recognition and calibration. */
enum class CameraFunctionId {
    PHOTO, PRO_PHOTO, VIDEO, PRO_VIDEO, TIME_LAPSE, SLOW_MOTION, PORTRAIT, NIGHT, MACRO, PANORAMA,
    CAMERA_SWITCH, LENS_SELECTOR, ISO, SHUTTER_SPEED, WHITE_BALANCE, FOCUS, EXPOSURE_COMPENSATION,
    RESOLUTION, FRAME_RATE, HDR, LOG, STABILIZATION, TIMER, ASPECT_RATIO,
    TIME_LAPSE_INTERVAL, TIME_LAPSE_SPEED, TIME_LAPSE_DURATION,
}

enum class CameraScreenState {
    UNKNOWN, CAMERA_HOME, MODE_SELECTOR, PHOTO, PRO_PHOTO, VIDEO, PRO_VIDEO, TIME_LAPSE, SLOW_MOTION,
    RESOLUTION_SELECTOR, FRAME_RATE_SELECTOR, PARAMETER_PANEL, RECORDING,
}

enum class RecognitionConfidence { VERIFIED, PROBABLE, AMBIGUOUS, NOT_FOUND }
enum class RecognitionMethod { CALIBRATED_RESOURCE_ID, RESOURCE_ID, SEMANTIC_LABEL, CONTAINER_CONTEXT }

data class CameraControlEvidence(
    val resourceId: String? = null,
    val visibleLabels: List<String> = emptyList(),
    val containerLabels: List<String> = emptyList(),
    val screen: CameraScreenState = CameraScreenState.UNKNOWN,
    val calibratedResourceIds: Map<CameraFunctionId, Set<String>> = emptyMap(),
)

data class CameraControlMatch(
    val function: CameraFunctionId? = null,
    val confidence: RecognitionConfidence,
    val method: RecognitionMethod? = null,
    val candidates: Set<CameraFunctionId> = emptySet(),
)

/** Exact, local, deterministic matching. A semantic match is never treated as write authorization. */
object UniversalCameraControlRecognizer {
    private data class Definition(val aliases: Set<String>)
    private val timeLapseSpeedValue = Regex("^[0-9]+(?:[.,][0-9]+)?\\s*[x×]$", RegexOption.IGNORE_CASE)
    private val timeLapseDurationValue = Regex("^(?:∞|infinito|infinite|[0-9]+(?:[.,][0-9]+)?\\s*(?:ms|msec|millisecond(?:s)?|milisegundos?|s|sec|secs|seg(?:undos?)?|min|mins|minutos?|m|hr|hrs|h|horas?))$", RegexOption.IGNORE_CASE)

    private val definitions = mapOf(
        CameraFunctionId.PHOTO to Definition(setOf("photo", "foto", "photography", "fotografia")),
        CameraFunctionId.PRO_PHOTO to Definition(setOf("pro", "pro mode", "modo pro", "professional photo", "fotografia profesional")),
        CameraFunctionId.VIDEO to Definition(setOf("video", "video mode", "modo video")),
        CameraFunctionId.PRO_VIDEO to Definition(setOf("pro", "pro video", "video pro", "professional video", "video profesional")),
        CameraFunctionId.TIME_LAPSE to Definition(setOf(
            "time lapse", "timelapse", "lapso de tiempo", "camara rapida", "video acelerado",
            "accelere", "video acceleree", "zeitraffer", "ripresa accelerata", "lapso temporal",
            "hizlandirilmis cekim", "hızlandırılmış çekim", "延时摄影", "延时", "タイムラプス", "微速度撮影", "타임랩스",
            "تصوير متسارع", "tua nhanh", "video tua nhanh", "таймлапс", "ускоренная съемка", "टाइम लैप्स",
        )),
        CameraFunctionId.SLOW_MOTION to Definition(setOf("slow motion", "slowmo", "camara lenta")),
        CameraFunctionId.PORTRAIT to Definition(setOf("portrait", "retrato")),
        CameraFunctionId.NIGHT to Definition(setOf("night", "night mode", "nocturno", "modo noche")),
        CameraFunctionId.MACRO to Definition(setOf("macro")),
        CameraFunctionId.PANORAMA to Definition(setOf("panorama", "panoramica")),
        CameraFunctionId.CAMERA_SWITCH to Definition(setOf("switch camera", "flip camera", "cambiar camara", "camara frontal trasera")),
        CameraFunctionId.LENS_SELECTOR to Definition(setOf("lens", "lens selector", "lente", "selector de lente")),
        CameraFunctionId.ISO to Definition(setOf("iso")),
        CameraFunctionId.SHUTTER_SPEED to Definition(setOf("shutter", "shutter speed", "exposure time", "obturacion", "velocidad de obturacion", "tiempo de exposicion", "belichtungszeit", "s")),
        CameraFunctionId.WHITE_BALANCE to Definition(setOf("wb", "white balance", "balance de blancos", "weissabgleich")),
        CameraFunctionId.FOCUS to Definition(setOf("focus", "focus mode", "manual focus", "enfoque", "enfocar", "fokus", "fokusmodus")),
        CameraFunctionId.EXPOSURE_COMPENSATION to Definition(setOf("ev", "exposure compensation", "compensacion de exposicion")),
        CameraFunctionId.RESOLUTION to Definition(setOf("resolution", "resolucion")),
        CameraFunctionId.FRAME_RATE to Definition(setOf("fps", "frame rate", "frames per second", "fotogramas por segundo")),
        CameraFunctionId.HDR to Definition(setOf("hdr")),
        CameraFunctionId.LOG to Definition(setOf("log", "log video")),
        CameraFunctionId.STABILIZATION to Definition(setOf("stabilization", "stabilisation", "estabilizacion")),
        CameraFunctionId.TIMER to Definition(setOf("timer", "temporizador")),
        CameraFunctionId.ASPECT_RATIO to Definition(setOf("aspect ratio", "ratio", "relacion de aspecto")),
        CameraFunctionId.TIME_LAPSE_INTERVAL to Definition(setOf(
            "time lapse interval", "capture interval", "intervalo time lapse", "intervalo de captura",
            "intervalle de capture", "aufnahmeintervall", "intervallo di acquisizione", "intervallo de captura",
            "cekim araligi", "çekim aralığı", "拍摄间隔", "撮影間隔", "촬영 간격", "فاصل التصوير",
            "khoảng thời gian chụp", "интервал съемки", "कैप्चर अंतराल",
        )),
        CameraFunctionId.TIME_LAPSE_SPEED to Definition(setOf(
            "time lapse speed", "speed", "velocidad time lapse", "velocidad", "vitesse", "geschwindigkeit",
            "velocita", "velocidade", "hiz", "hız", "速度", "速率", "속도", "السرعة", "tốc độ", "скорость", "गति",
        )),
        CameraFunctionId.TIME_LAPSE_DURATION to Definition(setOf(
            "time lapse duration", "duration", "duracion", "duree", "dauer", "durata", "duracao", "sure",
            "持续时间", "时长", "時間", "長さ", "기간", "المدة", "thời lượng", "длительность", "अवधि",
        )),
    )
    private val normalizedAliases = definitions.mapValues { (_, definition) -> definition.aliases.map(::normalize).toSet() }

    fun isTimeLapseModeLabel(value: String): Boolean =
        normalize(value) in normalizedAliases.getValue(CameraFunctionId.TIME_LAPSE)

    fun recognize(evidence: CameraControlEvidence): CameraControlMatch {
        val resourceId = evidence.resourceId?.trim()?.lowercase(Locale.ROOT)
        val calibrated = evidence.calibratedResourceIds.entries.firstOrNull { (function, ids) ->
            functionAllowed(function, evidence.screen) && resourceId != null && ids.any { it.trim().equals(resourceId, ignoreCase = true) }
        }
        if (calibrated != null) return CameraControlMatch(
            function = calibrated.key,
            confidence = RecognitionConfidence.VERIFIED,
            method = RecognitionMethod.CALIBRATED_RESOURCE_ID,
            candidates = setOf(calibrated.key),
        )

        val texts = buildList {
            resourceId?.let { add(it to RecognitionMethod.RESOURCE_ID) }
            evidence.visibleLabels.forEach { add(it to RecognitionMethod.SEMANTIC_LABEL) }
            evidence.containerLabels.forEach { add(it to RecognitionMethod.CONTAINER_CONTEXT) }
        }
        val ranked = definitions.flatMap { (function, _) ->
            if (!functionAllowed(function, evidence.screen)) return@flatMap emptyList()
            val hits = texts.mapNotNull { (text, method) ->
                val normalized = normalize(text)
                if (normalized.isEmpty() || normalizedAliases.getValue(function).none { it == normalized || method == RecognitionMethod.RESOURCE_ID && idContainsAlias(normalized, it) }) null
                else when (method) {
                    RecognitionMethod.RESOURCE_ID -> 90 to method
                    RecognitionMethod.SEMANTIC_LABEL -> 80 to method
                    RecognitionMethod.CONTAINER_CONTEXT -> 50 to method
                    RecognitionMethod.CALIBRATED_RESOURCE_ID -> null
                }
            }
            hits.maxByOrNull { it.first }?.let { listOf(Triple(function, it.first, it.second)) }.orEmpty()
        }.sortedByDescending { it.second }

        val best = ranked.firstOrNull() ?: return CameraControlMatch(confidence = RecognitionConfidence.NOT_FOUND)
        val ties = ranked.filter { it.second == best.second }.map { it.first }.toSet()
        if (ties.size > 1) return CameraControlMatch(
            confidence = RecognitionConfidence.AMBIGUOUS,
            candidates = ties,
        )
        return CameraControlMatch(
            function = best.first,
            confidence = RecognitionConfidence.PROBABLE,
            method = best.third,
            candidates = setOf(best.first),
        )
    }

    /** Resolves a sole unlabeled range only from selected, accessible scene evidence. */
    fun recognizeSingleRangeContext(
        screen: CameraScreenState,
        rangeCandidateCount: Int,
        sceneLabels: List<String>,
        selectedLabels: List<String>,
    ): CameraControlMatch {
        if (rangeCandidateCount != 1) return CameraControlMatch(confidence = RecognitionConfidence.NOT_FOUND)
        val allowed = setOf(
            CameraFunctionId.ISO,
            CameraFunctionId.SHUTTER_SPEED,
            CameraFunctionId.WHITE_BALANCE,
            CameraFunctionId.FOCUS,
            CameraFunctionId.EXPOSURE_COMPENSATION,
            CameraFunctionId.RESOLUTION,
            CameraFunctionId.FRAME_RATE,
            CameraFunctionId.TIME_LAPSE_INTERVAL,
            CameraFunctionId.TIME_LAPSE_SPEED,
            CameraFunctionId.TIME_LAPSE_DURATION,
        )
        val selectedMatches = selectedLabels.map { label ->
            recognize(CameraControlEvidence(visibleLabels = listOf(label), screen = screen))
        }.filter { it.function in allowed }
        val selectedFunctions = selectedMatches.mapNotNull { it.function }.toSet()
        if (selectedFunctions.size == 1) {
            val function = selectedFunctions.single()
            if (screen == CameraScreenState.TIME_LAPSE) {
                val selectedValueFunctions = selectedLabels.mapNotNull(::timeLapseValueFunction).toSet()
                if (selectedValueFunctions.size > 1 ||
                    selectedValueFunctions.isNotEmpty() && function !in selectedValueFunctions
                ) return CameraControlMatch(
                    confidence = RecognitionConfidence.AMBIGUOUS,
                    candidates = selectedFunctions + selectedValueFunctions,
                )
            }
            return CameraControlMatch(
                function = function,
                confidence = RecognitionConfidence.PROBABLE,
                method = RecognitionMethod.CONTAINER_CONTEXT,
                candidates = setOf(function),
            )
        }
        if (selectedFunctions.size > 1) return CameraControlMatch(
            confidence = RecognitionConfidence.AMBIGUOUS,
            candidates = selectedFunctions,
        )

        if (screen == CameraScreenState.TIME_LAPSE) {
            val selectedValues = selectedLabels.map(String::trim).filter(String::isNotBlank)
            val inferredFunctions = buildSet {
                selectedValues.mapNotNullTo(this, ::timeLapseValueFunction)
                val normalized = sceneLabels.map(::normalize).toSet()
                if (normalized.containsAll(setOf("velocidad", "duracion")) &&
                    selectedValues.any(timeLapseSpeedValue::matches)
                ) add(CameraFunctionId.TIME_LAPSE_SPEED)
            }
            if (inferredFunctions.size == 1) {
                val function = inferredFunctions.single()
                return CameraControlMatch(
                    function = function,
                    confidence = RecognitionConfidence.PROBABLE,
                    method = RecognitionMethod.CONTAINER_CONTEXT,
                    candidates = setOf(function),
                )
            }
            if (inferredFunctions.size > 1) return CameraControlMatch(
                confidence = RecognitionConfidence.AMBIGUOUS,
                candidates = inferredFunctions,
            )
        }
        return CameraControlMatch(confidence = RecognitionConfidence.NOT_FOUND)
    }

    fun selectedValueFor(function: CameraFunctionId, selectedLabels: List<String>): String? {
        val pattern = when (function) {
            CameraFunctionId.TIME_LAPSE_SPEED -> timeLapseSpeedValue
            CameraFunctionId.TIME_LAPSE_DURATION -> timeLapseDurationValue
            else -> return null
        }
        return selectedLabels.map(String::trim).filter { pattern.matches(normalizeNumericText(it)) }.distinct().singleOrNull()
    }

    private fun timeLapseValueFunction(value: String): CameraFunctionId? = when {
        timeLapseSpeedValue.matches(normalizeNumericText(value.trim())) -> CameraFunctionId.TIME_LAPSE_SPEED
        timeLapseDurationValue.matches(normalizeNumericText(value.trim())) -> CameraFunctionId.TIME_LAPSE_DURATION
        else -> null
    }

    /** Converts Unicode decimal digits and locale decimal punctuation for parsing, preserving source text elsewhere. */
    fun normalizeNumericText(value: String): String = buildString(value.length) {
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            val digit = Character.digit(codePoint, 10)
            when {
                digit >= 0 -> append(('0'.code + digit).toChar())
                codePoint == 0x066B -> append('.') // Arabic decimal separator
                codePoint == 0x066C -> Unit // Arabic thousands separator
                codePoint == 0x2212 -> append('-') // Unicode minus
                else -> appendCodePoint(codePoint)
            }
            index += Character.charCount(codePoint)
        }
    }

    fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(Locale.ROOT)
        .replace("ß", "ss")
        .replace('×', 'x')
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    private fun functionAllowed(function: CameraFunctionId, screen: CameraScreenState): Boolean = when (function) {
        CameraFunctionId.PRO_PHOTO -> screen in setOf(
            CameraScreenState.UNKNOWN,
            CameraScreenState.CAMERA_HOME,
            CameraScreenState.MODE_SELECTOR,
            CameraScreenState.PHOTO,
            CameraScreenState.PRO_PHOTO,
        )
        CameraFunctionId.PRO_VIDEO -> screen in setOf(
            CameraScreenState.UNKNOWN,
            CameraScreenState.CAMERA_HOME,
            CameraScreenState.MODE_SELECTOR,
            CameraScreenState.VIDEO,
            CameraScreenState.PRO_VIDEO,
        )
        CameraFunctionId.TIME_LAPSE_INTERVAL, CameraFunctionId.TIME_LAPSE_SPEED, CameraFunctionId.TIME_LAPSE_DURATION ->
            screen == CameraScreenState.TIME_LAPSE
        else -> true
    }

    private fun idContainsAlias(normalizedId: String, normalizedAlias: String): Boolean =
        normalizedId.split(' ').any { it == normalizedAlias } || normalizedId.contains(" $normalizedAlias ")
}

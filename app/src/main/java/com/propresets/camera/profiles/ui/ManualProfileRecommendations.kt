package com.propresets.camera.profiles.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.propresets.camera.R
import com.propresets.camera.profiles.catalog.EditorialProfileGuidance
import com.propresets.camera.profiles.catalog.EditorialRecommendation
import com.propresets.camera.profiles.catalog.FactoryProfileEnhancementCatalog
import com.propresets.camera.profiles.catalog.ManualGuideV2
import com.propresets.camera.profiles.catalog.ManualGuideV2Row
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.model.selectedVariant
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import java.text.NumberFormat
import java.util.Locale

/** Presentation-only filtering. The catalog and its interoperability contracts stay untouched. */
internal object GuidePresentation {
    private val technicalPattern = Regex("[=≈×²]|[a-z]+_[a-z]+|\\b(?:t_ref|ISO_ref|EV100)\\b", RegexOption.IGNORE_CASE)
    val primaryKeys = listOf("camera", "lens", "iso", "shutter", "wb", "white_balance", "focus", "ev", "fps", "playback", "fps_playback", "interval", "duration", "speed")

    fun usefulNote(raw: String): String? {
        val text = raw.trim().replace("Valores orientativos, capacidades sin confirmar.", "")
            .replace("Valores orientativos, capacidades sin confirmar", "").trim()
        if (text.isBlank() || technicalPattern.containsMatchIn(text)) return null
        if (text.startsWith("Valores orientativos", true) || text.startsWith("La referencia una referencia", true) ||
            text.startsWith("Sin valores de cámara verificados", true) || text.startsWith("Usar únicamente controles presentes", true) ||
            text.startsWith("Si se usa otra cámara compatible", true) ||
            text.startsWith("No mezcles valores de configuraciones distintas", true) ||
            text.startsWith("Solo con medición y luz controlada; ND si necesario.", true) ||
            text.startsWith("Referencia f/", true) || text.startsWith("Apertura de referencia", true)) return null
        return text
    }

    fun recommendations(guide: ManualGuideV2?, profile: PhotoProfile, variant: CaptureVariant?): List<String> =
        (listOfNotNull(guide?.adjustment) + profile.adaptationRules + profile.recommendedConditions +
            listOfNotNull(variant?.caution) + profile.warnings)
            .mapNotNull(::usefulNote)
            .filterNot { isCriticalSafety(it) }
            .distinctBy { it.lowercase(Locale.ROOT).trimEnd('.') }

    fun isCriticalSafety(text: String): Boolean {
        val normalized = text.lowercase(Locale.ROOT)
        return ("solar" in normalized || "sol " in normalized || "sol." in normalized) &&
            listOf("filtro", "ocular", "óptica", "directamente", "apunt", "certificado").any { it in normalized }
    }

    fun safetyNotes(profile: PhotoProfile, variant: CaptureVariant?): List<String> =
        (profile.warnings + listOfNotNull(variant?.caution))
            .filter { isCriticalSafety(it) || (!profile.isFactory && it in profile.warnings) }
            .filter(String::isNotBlank).distinct()
}

/** Manual-only presentation of existing editorial guidance; this never reads or changes camera controls. */
internal object ManualProfileRecommendationResolver {
    fun guidanceFor(profile: PhotoProfile): EditorialProfileGuidance? {
        val sourceId = if (profile.isFactory) profile.id else profile.derivedFromFactoryId
        return sourceId?.let(FactoryProfileEnhancementCatalog.profiles::get)
    }

    fun displayValue(recommendation: EditorialRecommendation, locale: Locale): String = when (recommendation) {
        is EditorialRecommendation.NumericRange -> {
            val range = "${number(recommendation.minimum, locale)}–${number(recommendation.maximum, locale)}"
            if (recommendation.key == "iso") "ISO $range"
            else listOf(range, recommendation.unit.takeUnless { it == "1" }.orEmpty())
                .filter(String::isNotBlank).joinToString(" ")
        }
        is EditorialRecommendation.Choices -> recommendation.values.joinToString(", ") { choice ->
            displayChoice(recommendation.key, choice, locale)
        }
        is EditorialRecommendation.Guidance -> displayGuidance(recommendation.key, recommendation.value, locale)
    }

    fun displayChoice(key: String, value: String, locale: Locale = Locale.forLanguageTag("es")): String = when {
        key in setOf("fps_candidates", "playback_fps_candidates") -> "$value fps"
        key in setOf("resolution", "resolution_candidates") -> value
        key == "lens" -> when (value) {
            "main" -> if (locale.language == "es") "principal" else "main"
            "ultrawide" -> if (locale.language == "es") "ultra gran angular" else "ultra-wide"
            "telephoto" -> if (locale.language == "es") "telefoto" else "telephoto"
            "macro" -> "macro"
            "front_available" -> if (locale.language == "es") "frontal disponible" else "front camera if available"
            else -> humanize(value)
        }
        key == "format_candidates" -> when (value) {
            "RAW_DNG_if_editing_intent" -> if (locale.language == "es") "RAW/DNG (si se editará)" else "RAW/DNG (if editing)"
            else -> value
        }
        else -> humanize(value)
    }

    fun displayGuidance(key: String, value: String, locale: Locale = Locale.forLanguageTag("es")): String = if (locale.language == "es") {
        displayGuidanceSpanish(key, value)
    } else {
        displayGuidanceEnglish(key, value)
    }

    private fun displayGuidanceSpanish(key: String, value: String): String = when (key to value) {
        "iso" to "auto_or_lowest_usable_with_exposure_goal" -> "Auto o el ISO más bajo que permita exponer correctamente."
        "iso" to "lowest_usable_or_verified_exposure_smoothing_for_change" -> "ISO bajo utilizable; en cambios de luz, prioriza una exposición uniforme."
        "white_balance" to "auto_or_scene_neutral_verified" -> "Auto o preset neutro de la escena; comprueba el color."
        "white_balance" to "lock_after_neutral_check_if_supported" -> "Comprueba un tono neutro y bloquea el balance si la cámara lo permite."
        "white_balance" to "stable_if_available" -> "Mantén el balance estable si la cámara ofrece ese control."
        "white_balance" to "stable_manual_if_available" -> "Usa balance manual estable solo si está disponible."
        "white_balance" to "stable_scene_neutral_if_available" -> "Elige un preset neutro y mantenlo si está disponible."
        "hdr" to "not_default_unknown_OEM_support" -> "No es predeterminado; compatibilidad de la cámara sin confirmar."
        "hdr" to "not_default_review_motion_and_highlights" -> "No es predeterminado; revisa movimiento y altas luces."
        "hdr" to "optional_only_if_motion_and_color_compatible" -> "Opcional si el movimiento y el color resultan adecuados."
        "hdr" to "optional_only_if_verified_and_goal_compatible" -> "Opcional solo si la cámara lo ofrece y sirve al objetivo."
        "hdr" to "preferred_if_verified_and_delivery_compatible" -> "Preferible solo si está disponible y el formato de entrega es compatible."
        "hdr" to "preferred_if_verified_and_static" -> "Preferible solo si está disponible y la escena permanece estable."
        "hdr" to "SDR_default_HDR_only_if_verified_and_delivery_compatible" -> "SDR como base; HDR solo si está disponible y es compatible con la entrega."
        "shutter_policy" to "start_near_1_over_2fps_if_supported; adapt_for_motion_light_flicker; never_exceed_frame_period" -> "Punto inicial cercano a 1/(2×FPS); adapta a movimiento, luz y parpadeo. No excedas el periodo de cada fotograma."
        "shutter_policy" to "short_enough_for_motion_and_at_most_frame_period; requires_light" -> "Tiempo suficientemente corto para el movimiento y dentro del periodo del fotograma; necesita luz."
        "shutter_policy" to "exposure_plus_processing_must_fit_interval" -> "La exposición y el procesamiento deben caber dentro del intervalo."
        "shutter_policy" to "exposure_plus_processing_must_fit_interval; star_motion_limit_if_point_stars" -> "La exposición debe caber en el intervalo; limita el movimiento si quieres estrellas puntuales."
        "fps_kind" to "capture_real" -> "FPS de captura (no de reproducción)."
        "interval_definition" to "start_to_start_seconds" -> "Segundos entre el inicio de una captura y el de la siguiente."
        "duration_policy" to "user_select_or_scene_event; calculate from interval_and_desired_output" -> "Capturas ≈ duración de captura ÷ intervalo; duración del vídeo ≈ capturas ÷ FPS de salida. La aceleración aproximada es intervalo × FPS de salida."
        "speed_policy" to "derive_only_from_verified_OEM_mapping" -> "No conviertas un multiplicador a duración sin una equivalencia comprobada en esa cámara."
        "bit_depth" to "verified_combination_only" -> "Usa solo una combinación ofrecida por la cámara."
        "log" to "off_unless_editing_goal_and_verified" -> "Desactivado salvo que se vaya a etalonar y la cámara lo admita."
        "color_space" to "match_format_dynamic_range_and_delivery" -> "Debe coincidir con el formato, el rango dinámico y la entrega."
        "codec" to "native_compatible_with_delivery" -> "Elige un códec que la cámara ofrezca y que sea compatible con la entrega."
        "stabilization" to "native_if_compatible_and_support_requires" -> "Estabilización nativa si es compatible y la toma la necesita."
        "stabilization" to "verify_on_fixed_support" -> "En soporte fijo, comprueba si conviene desactivar la estabilización."
        "stabilization" to "verify_resolution_fps_lens_crop_and_support" -> "Comprueba su efecto en resolución, FPS, recorte, lente y soporte."
        "aperture" to "fixed_if_fixed_else_choose_for_light_and_depth" -> "La apertura puede ser fija; si se ajusta, elige según luz y profundidad de campo."
        "aperture" to "fixed_if_fixed_else_avoid_flicker" -> "La apertura puede ser fija; evita cambios que causen parpadeo si puede ajustarse."
        "aperture" to "fixed_if_fixed_else_scene_dependent" -> "Puede ser fija; si es ajustable, depende de la escena."
        "focus" to "af_continuous" -> "Enfoque automático continuo."
        "focus" to "af_continuous_or_single" -> "AF continuo para seguimiento o AF simple para un sujeto quieto."
        "focus" to "af_single" -> "AF simple; confirma el plano de enfoque."
        "focus" to "af_single_or_manual" -> "AF simple; manual solo si puedes confirmar el foco."
        "focus" to "far_verified" -> "Enfoque lejano; confirma nitidez en la vista previa."
        "focus" to "near_verified" -> "Enfoque cercano; confirma nitidez sobre el sujeto."
        "focus" to "near_verified_on_glass_not_background" -> "Enfoca el vidrio o sujeto cercano, no el fondo."
        "focus" to "near_verified_on_glass_then_lock_if_supported" -> "Enfoca el vidrio y bloquea el foco si la cámara lo permite."
        "focus" to "prefocus_on_impact_point" -> "Preenfoca el punto donde ocurrirá la acción."
        "focus" to "prefocus_or_tracking" -> "Preenfoca el punto previsto o usa seguimiento si está disponible."
        else -> humanize(value)
    }

    private fun displayGuidanceEnglish(key: String, value: String): String = when (key to value) {
        "iso" to "auto_or_lowest_usable_with_exposure_goal" -> "Auto or the lowest ISO that gives a correct exposure."
        "iso" to "lowest_usable_or_verified_exposure_smoothing_for_change" -> "Use a low usable ISO; prioritize consistent exposure when light changes."
        "white_balance" to "auto_or_scene_neutral_verified" -> "Auto or a neutral scene preset; check the color."
        "white_balance" to "lock_after_neutral_check_if_supported" -> "Check a neutral tone and lock white balance if the camera allows it."
        "white_balance" to "stable_if_available" -> "Keep white balance stable if the camera offers that control."
        "white_balance" to "stable_manual_if_available" -> "Use stable manual white balance only if available."
        "white_balance" to "stable_scene_neutral_if_available" -> "Choose and keep a neutral preset if available."
        "hdr" to "not_default_review_motion_and_highlights" -> "Not a default; review motion and highlights."
        "hdr" to "not_default_unknown_OEM_support" -> "Not a default; camera support is unconfirmed."
        "hdr" to "optional_only_if_motion_and_color_compatible" -> "Optional if motion and color remain suitable."
        "hdr" to "optional_only_if_verified_and_goal_compatible" -> "Optional only if the camera offers it and it suits the goal."
        "hdr" to "preferred_if_verified_and_delivery_compatible" -> "Prefer only if available and compatible with delivery."
        "hdr" to "preferred_if_verified_and_static" -> "Prefer only if available and the scene stays still."
        "hdr" to "SDR_default_HDR_only_if_verified_and_delivery_compatible" -> "Use SDR by default; HDR only if available and delivery-compatible."
        "shutter_policy" to "start_near_1_over_2fps_if_supported; adapt_for_motion_light_flicker; never_exceed_frame_period" -> "Start near 1/(2×FPS) if supported; adapt to motion, light, and flicker. Do not exceed a frame period."
        "shutter_policy" to "short_enough_for_motion_and_at_most_frame_period; requires_light" -> "Keep exposure short enough for motion and within one frame period; this needs light."
        "shutter_policy" to "exposure_plus_processing_must_fit_interval" -> "Exposure and processing must fit within the interval."
        "shutter_policy" to "exposure_plus_processing_must_fit_interval; star_motion_limit_if_point_stars" -> "Exposure must fit the interval; limit star movement for point-like stars."
        "fps_kind" to "capture_real" -> "Capture FPS (not playback FPS)."
        "interval_definition" to "start_to_start_seconds" -> "Seconds from the start of one capture to the next."
        "duration_policy" to "user_select_or_scene_event; calculate from interval_and_desired_output" -> "Captures ≈ capture duration ÷ interval; clip duration ≈ captures ÷ output FPS. Approximate speed-up is interval × output FPS."
        "speed_policy" to "derive_only_from_verified_OEM_mapping" -> "Do not convert a speed multiplier to duration without a verified camera mapping."
        "bit_depth" to "verified_combination_only" -> "Use only a combination offered by the camera."
        "log" to "off_unless_editing_goal_and_verified" -> "Keep off unless grading is intended and the camera supports it."
        "color_space" to "match_format_dynamic_range_and_delivery" -> "Match the format, dynamic range, and delivery."
        "codec" to "native_compatible_with_delivery" -> "Choose a camera-offered codec compatible with delivery."
        "stabilization" to "native_if_compatible_and_support_requires" -> "Use native stabilization if compatible and needed for the shot."
        "stabilization" to "verify_on_fixed_support" -> "On fixed support, check whether stabilization should be off."
        "stabilization" to "verify_resolution_fps_lens_crop_and_support" -> "Check its effect on resolution, FPS, crop, lens, and support."
        "aperture" to "fixed_if_fixed_else_choose_for_light_and_depth" -> "Aperture may be fixed; if adjustable, choose for light and depth of field."
        "aperture" to "fixed_if_fixed_else_avoid_flicker" -> "Aperture may be fixed; avoid changes that cause flicker if adjustable."
        "aperture" to "fixed_if_fixed_else_scene_dependent" -> "Aperture may be fixed; if adjustable, choose for the scene."
        "focus" to "af_continuous" -> "Continuous autofocus."
        "focus" to "af_continuous_or_single" -> "Continuous AF for tracking or single AF for a still subject."
        "focus" to "af_single" -> "Single AF; check the focus plane."
        "focus" to "af_single_or_manual" -> "Single AF; manual only if you can confirm focus."
        "focus" to "far_verified" -> "Focus far away; confirm sharpness in the preview."
        "focus" to "near_verified" -> "Focus near the subject and confirm sharpness."
        "focus" to "near_verified_on_glass_not_background" -> "Focus on the glass or near subject, not the background."
        "focus" to "near_verified_on_glass_then_lock_if_supported" -> "Focus on the glass, then lock focus if the camera allows it."
        "focus" to "prefocus_on_impact_point" -> "Pre-focus on the expected point of action."
        "focus" to "prefocus_or_tracking" -> "Pre-focus on the expected point or use tracking if available."
        else -> humanize(value)
    }

    fun labelResource(key: String, captureType: ProfileCaptureType): Int = when {
        key == "resolution" && captureType == ProfileCaptureType.STILL -> R.string.manual_rec_photo_resolution
        key == "resolution" || key == "resolution_candidates" -> R.string.capability_video_resolution
        key == "iso" -> R.string.parameter_iso
        key == "shutter_s" || key == "shutter_policy" -> R.string.parameter_shutter
        key == "white_balance" -> R.string.parameter_wb
        key == "focus" -> R.string.parameter_focus_mode
        key == "lens" -> R.string.parameter_lens
        key == "aperture" -> R.string.manual_rec_aperture
        key == "ev" -> R.string.parameter_ev
        key in setOf("fps_candidates", "playback_fps_candidates", "fps_kind", "min_capture_fps_goal") -> R.string.capability_video_frame_rate
        key in setOf("interval_s", "interval_definition") -> R.string.capability_time_lapse_interval
        key in setOf("capture_duration_s", "duration_policy") -> R.string.manual_rec_duration
        key in setOf("speed_multiplier", "speed_policy") -> R.string.manual_rec_speed
        key == "hdr" -> R.string.manual_rec_hdr
        key == "format_candidates" -> R.string.manual_rec_format
        key == "codec" -> R.string.manual_rec_codec
        key == "bit_depth" -> R.string.manual_rec_bit_depth
        key == "color_space" -> R.string.manual_rec_color_space
        key == "log" -> R.string.manual_rec_log
        key == "stabilization" -> R.string.manual_rec_stabilization
        key == "audio" -> R.string.manual_rec_audio
        key == "support" -> R.string.manual_rec_support
        key == "exposure_intent" -> R.string.manual_rec_exposure_intent
        key == "notes" -> R.string.manual_rec_notes
        else -> R.string.manual_rec_other
    }

    fun number(value: Double, locale: Locale): String = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = 4
        minimumFractionDigits = 0
    }.format(value)

    private fun humanize(value: String, locale: Locale = Locale.getDefault()): String = value
        .replace('_', ' ')
        .replace(';', '·')
        .replace(Regex("\\s+"), " ")
        .trim()
        .replaceFirstChar { it.uppercase(locale) }
}

@Composable
internal fun ManualProfileRecommendations(profile: PhotoProfile, compact: Boolean = false) {
    val guideCatalog by ManualGuideV2Store.guides.collectAsState()
    val sourceId = ManualGuideV2Store.sourceProfileId(profile)
    val guideV2 = sourceId?.let(guideCatalog::get)
    if (guideV2 != null) {
        ManualGuideV2Content(profile, guideV2, compact)
        return
    }
    val locale = LocalLocale.current.platformLocale
    val guidance = ManualProfileRecommendationResolver.guidanceFor(profile) ?: return
    val sortedRecommendations = guidance.recommendations.sortedBy { keyOrder(it.key, profile.captureType) }
    val recommendations = sortedRecommendations
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp)) {
        if (!compact) {
            Text(stringResource(R.string.manual_rec_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.manual_rec_caveat), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        profile.parameters.firstOrNull { it.key == "color.white_balance" }?.let { parameter ->
            val code = (parameter.value as? ParameterValue.Choice)?.code
            val note = when (code) {
                "daylight" -> R.string.manual_rec_kelvin_daylight
                "cloudy" -> R.string.manual_rec_kelvin_cloudy
                else -> null
            }
            if (note != null) Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (profile.captureType == ProfileCaptureType.SLOW_MOTION) {
            Text(stringResource(R.string.manual_rec_slow_motion_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        recommendations.forEach { recommendation ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    stringResource(ManualProfileRecommendationResolver.labelResource(recommendation.key, profile.captureType)),
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    ManualProfileRecommendationResolver.displayValue(recommendation, locale),
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (compact) {
            Text(stringResource(R.string.manual_rec_compact_caveat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ManualProfileQuickSummary(profile: PhotoProfile) {
    val guideCatalog by ManualGuideV2Store.guides.collectAsState()
    val sourceId = ManualGuideV2Store.sourceProfileId(profile)
    val guide = sourceId?.let(guideCatalog::get)
    if (guide == null) {
        ManualProfileRecommendations(profile, compact = true)
    } else {
        GuideRows(guide.primary.take(3).map { row -> row.resolveFromProfile(profile) }, compact = true)
    }
}

/** Keeps the selected profile's useful information inline in either catalog host. */
@Composable
internal fun ManualProfileInlineDetails(profile: PhotoProfile, state: CatalogUiState, compact: Boolean, actions: @Composable () -> Unit = {}) {
    val guideCatalog by ManualGuideV2Store.guides.collectAsState()
    val guide = ManualGuideV2Store.sourceProfileId(profile)?.let(guideCatalog::get)
    val selectedVariant = profile.selectedVariant(state.variantId(profile.id))
    val displayed = selectedVariant?.parameters ?: profile.parameters
    val primaryRows = remember(guide) { guide?.primary.orEmpty()
        .filter { it.label.isNotBlank() && it.recommendation.isNotBlank() }
        .sortedBy { GuidePresentation.primaryKeys.indexOf(it.key.lowercase()).let { i -> if (i < 0) Int.MAX_VALUE else i } } }
    val primaryKeys = remember(primaryRows) { primaryRows.flatMap { it.parameterReference?.let(::setOf) ?: it.profileParameterKeys() }.toSet() }
    val primaryParameters = remember(displayed, primaryKeys, primaryRows) { displayed.filter { it.key in primaryKeys ||
        (primaryRows.isEmpty() && it.key in setOf(ProfileParameterKeys.ISO, ProfileParameterKeys.SHUTTER_SPEED,
            ProfileParameterKeys.WHITE_BALANCE, ProfileParameterKeys.FOCUS_MODE, ProfileParameterKeys.EXPOSURE_COMPENSATION,
            ProfileParameterKeys.CAPTURE_FPS, ProfileParameterKeys.TIME_LAPSE_INTERVAL)) } }
    val additional = remember(displayed, primaryParameters) {
        val shownKeys = primaryParameters.map { it.key }.toSet()
        displayed.filter { it.key !in shownKeys }
    }
    val notes = remember(guide, profile, selectedVariant) { GuidePresentation.recommendations(guide, profile, selectedVariant) }
    val safety = remember(profile, selectedVariant) { GuidePresentation.safetyNotes(profile, selectedVariant) }
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
        Text(profile.name, style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        actions()
        Text("${stringResource(R.string.profile_recommended_use)}: ${profile.intent.ifBlank { profile.description }}",
            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        safety.forEach { warning ->
            Text(warning, style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
        if ((profile.variants.any { it.solarFilterRequired } || profile.id == "factory.v1f-eclipse-solar-filtrado" ||
                profile.derivedFromFactoryId == "factory.v1f-eclipse-solar-filtrado") && !state.solarFilterConfirmed(profile.id)) {
            Text("No apuntes al Sol sin un filtro solar certificado adecuado para toda la óptica activa y protección ocular independiente.",
                color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { state.confirmSolarFilter(profile.id, true) }) {
                Text("Confirmo que el filtro solar certificado está instalado")
            }
            return@Column
        }
        if (selectedVariant != null) {
            var expanded by rememberSaveable(profile.id) { mutableStateOf(false) }
            val appearance = LocalGlassAppearance.current
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth().background(appearance.surface, shape)
                        .border(1.dp, appearance.selectedBorder, shape)
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(selectedVariant.name, Modifier.weight(1f), color = appearance.text,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(if (expanded) "▴" else "▾", color = appearance.accent)
                }
                AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        profile.variants.forEach { variant ->
                            val active = variant.id == selectedVariant.id
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(if (active) appearance.accent.copy(alpha = .24f) else appearance.surface.copy(alpha = .65f), shape)
                                    .border(1.dp, if (active) appearance.selectedBorder else appearance.border.copy(alpha = .45f), shape)
                                    .semantics { selected = active; role = Role.RadioButton }
                                    .clickable(role = Role.RadioButton) {
                                        state.selectVariant(profile.id, variant.id)
                                        expanded = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(variant.name, Modifier.weight(1f), color = appearance.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                                if (active) Text("✓", color = appearance.accent)
                            }
                        }
                    }
                }
            }
        }
        if (primaryParameters.isNotEmpty()) primaryParameters.forEach { InlineParameterRow(it, compact) }
        // Camera preference has no structured parameter in some profiles.
        primaryRows.filter { it.key == "camera" && it.parameterReference == null }.forEach {
            InlineParameterRowText(it.label, it.recommendation, compact)
        }
        InlineGuideDisclosure(state, profile, "advanced", stringResource(R.string.manual_guide_advanced), additional.size, compact) {
            additional.forEach { InlineParameterRow(it, compact) }
        }
        val manufacturer = guide?.manufacturerOptions.orEmpty().filter { it.label.isNotBlank() && it.recommendation.isNotBlank() }
        InlineGuideDisclosure(state, profile, "manufacturer", stringResource(R.string.manual_guide_manufacturer), manufacturer.size, compact) {
            manufacturer.forEach { InlineParameterRowText(it.label, it.recommendation, compact) }
        }
        InlineGuideDisclosure(state, profile, "recommendations", stringResource(R.string.profile_recommendations), notes.size, compact) {
            notes.forEach { InlineNote(it, compact) }
        }
    }
}

@Composable
private fun InlineParameterRowText(label: String, value: String, compact: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(value, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
/** Canonical stored parameter keys already represented by an editorial guide row. */
internal fun ManualGuideV2Row.profileParameterKeys(): Set<String> = when (key.lowercase()) {
    "lens" -> setOf(ProfileParameterKeys.LENS)
    "iso" -> setOf(ProfileParameterKeys.ISO)
    "shutter" -> setOf(ProfileParameterKeys.SHUTTER_SPEED)
    "wb", "white_balance" -> setOf(ProfileParameterKeys.WHITE_BALANCE)
    "focus" -> setOf(ProfileParameterKeys.FOCUS_MODE, ProfileParameterKeys.FOCUS_DISTANCE)
    "ev" -> setOf(ProfileParameterKeys.EXPOSURE_COMPENSATION)
    "fps" -> setOf(ProfileParameterKeys.CAPTURE_FPS)
    "playback", "fps_playback" -> setOf(ProfileParameterKeys.PLAYBACK_FPS)
    "aperture" -> setOf(ProfileParameterKeys.APERTURE)
    "hdr" -> setOf(ProfileParameterKeys.HDR)
    "stabilization" -> setOf(ProfileParameterKeys.STABILIZATION)
    "format" -> setOf(ProfileParameterKeys.VIDEO_FORMAT)
    "resolution" -> setOf(ProfileParameterKeys.VIDEO_RESOLUTION)
    "aspect" -> setOf(ProfileParameterKeys.ASPECT_RATIO)
    "codec" -> setOf(ProfileParameterKeys.CODEC)
    "bitrate" -> setOf(ProfileParameterKeys.BITRATE)
    "interval" -> setOf(ProfileParameterKeys.TIME_LAPSE_INTERVAL)
    "duration" -> setOf(ProfileParameterKeys.CAPTURE_DURATION)
    "speed" -> setOf(ProfileParameterKeys.TIME_LAPSE_SPEED)
    else -> emptySet()
}

@Composable
internal fun ManualGuideV2Row.resolveFromProfile(profile: PhotoProfile, useSelectedVariant: Boolean = false): ManualGuideV2Row {
    val keys = parameterReference?.let(::setOf) ?: if (!profile.isFactory || useSelectedVariant) profileParameterKeys() else emptySet()
    val stored = keys.firstNotNullOfOrNull { key -> profile.parameters.firstOrNull { it.key == key } }
    return if (stored == null) this else copy(recommendation = parameterDisplay(stored))
}

@Composable
private fun InlineParameterRow(parameter: ProfileParameter, compact: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(stringResource(parameterLabel(parameter.key)), style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(parameterDisplay(parameter), style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InlineNote(text: String, compact: Boolean) {
    Text(text, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun InlineGuideDisclosure(
    state: CatalogUiState,
    profile: PhotoProfile,
    sectionId: String,
    title: String,
    count: Int,
    compact: Boolean,
    content: @Composable () -> Unit,
) {
    if (count <= 0) return
    val expanded = state.isGuideSectionExpanded(profile.id, sectionId)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TextButton(onClick = { state.toggleGuideSection(profile.id, sectionId) }, modifier = Modifier.fillMaxWidth()) {
            Text("${if (expanded) "−" else "+"}  $title", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium)
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) { content() }
        }
    }
}

@Composable
internal fun ManualProfileParameterSection(profile: PhotoProfile) {
    val guideCatalog by ManualGuideV2Store.guides.collectAsState()
    val sourceId = ManualGuideV2Store.sourceProfileId(profile)
    if (sourceId?.let(guideCatalog::containsKey) == true || profile.parameters.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_parameters), style = MaterialTheme.typography.titleLarge)
        profile.parameters.forEach { parameter ->
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(parameterLabel(parameter.key)), fontWeight = FontWeight.SemiBold)
                    Text(parameterDisplay(parameter), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ManualGuideV2Content(profile: PhotoProfile, guide: ManualGuideV2, compact: Boolean) {
    var advancedExpanded by rememberSaveable(profile.id) { mutableStateOf(false) }
    var manufacturerExpanded by rememberSaveable(profile.id) { mutableStateOf(false) }
    var alternativesExpanded by rememberSaveable(profile.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 9.dp)) {
        if (!compact) {
            Text(stringResource(R.string.manual_rec_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.manual_rec_caveat), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GuideRows(guide.primary, compact)
        GuideDisclosure(stringResource(R.string.manual_guide_advanced), guide.advanced.size, advancedExpanded, { advancedExpanded = !advancedExpanded }) {
            GuideRows(guide.advanced, compact)
        }
        GuideDisclosure(stringResource(R.string.manual_guide_manufacturer), guide.manufacturerOptions.size, manufacturerExpanded, { manufacturerExpanded = !manufacturerExpanded }) {
            GuideRows(guide.manufacturerOptions, compact)
        }
        val notes = listOf(guide.adjustment, guide.compatibilityNote, guide.cameraVariantsNote).filter(String::isNotBlank)
        GuideDisclosure(stringResource(R.string.manual_guide_alternatives), notes.size, alternativesExpanded, { alternativesExpanded = !alternativesExpanded }) {
            notes.forEach { note -> Text(note, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (compact) Text(stringResource(R.string.manual_rec_compact_caveat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GuideRows(rows: List<ManualGuideV2Row>, compact: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 7.dp)) {
        rows.forEach { row ->
            val value = GuidePresentation.usefulNote(row.recommendation)
                ?: if (row.key == "shutter") stringResource(R.string.parameter_shutter) else null
            if (value == null) return@forEach
            val spokenSummary = "${row.label}. $value"
            Column(
                Modifier.semantics(mergeDescendants = true) { contentDescription = spokenSummary },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(row.label, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(value, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GuideDisclosure(title: String, count: Int, expanded: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
            Text("${if (expanded) "−" else "+"}  $title ($count)", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        }
        if (expanded) content()
    }
}

private fun keyOrder(key: String, captureType: ProfileCaptureType): Int = when (captureType) {
    ProfileCaptureType.STILL -> when (key) {
        "iso" -> 0
        "shutter_s", "shutter_policy" -> 1
        "white_balance" -> 2
        "focus" -> 3
        "lens" -> 4
        "aperture" -> 5
        "ev" -> 6
        else -> 20
    }
    ProfileCaptureType.TIME_LAPSE -> when (key) {
        "interval_s", "interval_definition" -> 0
        "duration_policy", "capture_duration_s" -> 1
        "playback_fps_candidates" -> 2
        "shutter_s", "shutter_policy" -> 3
        "iso" -> 4
        "white_balance" -> 5
        "focus" -> 6
        else -> 20
    }
    ProfileCaptureType.SLOW_MOTION -> when (key) {
        "fps_candidates", "fps_kind", "min_capture_fps_goal" -> 0
        "resolution", "resolution_candidates" -> 1
        "shutter_s", "shutter_policy" -> 2
        "iso" -> 3
        "white_balance" -> 4
        "focus" -> 5
        "hdr" -> 6
        else -> 20
    }
    ProfileCaptureType.STANDARD_VIDEO, ProfileCaptureType.PROFESSIONAL_VIDEO -> when (key) {
        "resolution", "resolution_candidates" -> 0
        "fps_candidates", "fps_kind" -> 1
        "shutter_s", "shutter_policy" -> 2
        "iso" -> 3
        "white_balance" -> 4
        "focus" -> 5
        "hdr" -> 6
        else -> 20
    }
}

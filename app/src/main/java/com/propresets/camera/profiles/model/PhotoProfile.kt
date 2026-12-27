package com.propresets.camera.profiles.model

enum class ParameterState {
    AUTO,
    MANUAL,
    UNCHANGED,
    UNSUPPORTED,
    UNKNOWN,
}

enum class ProfileModality { PHOTO, VIDEO }
enum class ProfileCameraFacing { ANY, FRONT, REAR }

enum class ProfileCaptureType {
    STILL,
    STANDARD_VIDEO,
    PROFESSIONAL_VIDEO,
    SLOW_MOTION,
    TIME_LAPSE,
}

sealed interface ParameterValue {
    data class Numeric(val value: Double, val unit: String) : ParameterValue {
        init {
            require(value.isFinite()) { "Numeric profile values must be finite." }
            require(unit.isNotBlank()) { "Numeric profile values need a normalized unit." }
        }
    }

    data class NumericRange(val minimum: Double, val maximum: Double, val unit: String) : ParameterValue {
        init {
            require(minimum.isFinite() && maximum.isFinite() && minimum <= maximum)
            require(unit.isNotBlank())
        }
    }

    data class Choice(val code: String) : ParameterValue {
        init {
            require(code.isNotBlank()) { "Choice profile values need a stable code." }
        }
    }

    data class Toggle(val enabled: Boolean) : ParameterValue
}

data class ProfileParameter(
    val key: String,
    val state: ParameterState,
    val value: ParameterValue? = null,
) {
    init {
        require(key.isNotBlank() && key.none(Char::isWhitespace)) {
            "Parameter keys must be stable, non-empty codes without whitespace."
        }
        require((state == ParameterState.MANUAL) == (value != null)) {
            "Only MANUAL parameters carry a value."
        }
    }
}

/** A complete advisory setting set. Values in different variants must not be combined implicitly. */
data class CaptureVariant(
    val id: String,
    val name: String,
    val condition: String,
    val parameters: List<ProfileParameter>,
    val caution: String = "",
    val referenceAperture: Double? = null,
    val referenceEv100: Double? = null,
    val requiredNdStops: Double? = null,
    val solarFilterRequired: Boolean = false,
    val conditionsJson: String? = null,
    val unknownPolicy: String? = null,
    val executionPolicy: String = "DISPLAY_ONLY",
    val capabilityStatus: String = "UNKNOWN",
    val evidence: String? = null,
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(parameters.map { it.key }.distinct().size == parameters.size)
        require(executionPolicy == "DISPLAY_ONLY")
    }
}

/** User edits invalidate calculated exposure references; safety requirements remain in force. */
fun CaptureVariant.withEditedParameters(edited: List<ProfileParameter>): CaptureVariant =
    if (parameters == edited) this else copy(
        parameters = edited,
        referenceAperture = null,
        referenceEv100 = null,
        requiredNdStops = null,
        conditionsJson = null,
        evidence = "USER_EDITED_NOT_PHYSICALLY_VERIFIED",
        caution = "Valores personalizados. Comprueba luz, movimiento y capacidades de la cámara antes de capturar." +
            if (solarFilterRequired) " Requiere filtro solar certificado confirmado." else "",
    )

/** Optional, user-entered optical or support accessory metadata. This is never auto-detected. */
data class ProfileAccessory(
    val id: String,
    val typeCode: String,
    val name: String = "",
    val brand: String = "",
    val model: String = "",
    val statedMagnification: String = "",
    val workingDistance: String = "",
    val recommendedPhoneLens: String = "",
    val observations: String = "",
    val calibrationNotes: String = "",
) {
    init {
        require(id.isNotBlank())
        require(typeCode.isNotBlank() && typeCode.none(Char::isWhitespace))
    }
}

object ProfileAccessoryTypes {
    const val MACRO_LENS = "macro_lens"
    const val TELEPHOTO = "telephoto"
    const val TELESCOPE = "telescope"
    const val ND_FILTER = "nd_filter"
    const val POLARIZER = "polarizer"
    const val TRIPOD = "tripod"
    const val LIGHTING = "lighting"
    const val CUSTOM = "custom"
}

/** Details whose decoder validates variant IDs when materialized. */
internal interface DeferredCaptureVariants : List<CaptureVariant>

data class PhotoProfile(
    val id: String,
    val name: String,
    val categoryId: String,
    val description: String,
    val intent: String,
    val recommendedConditions: List<String>,
    val warnings: List<String>,
    val tripodRecommendation: String?,
    val lensRecommendation: String?,
    val adaptationRules: List<String>,
    val parameters: List<ProfileParameter>,
    val isFactory: Boolean,
    val factoryVersion: Int?,
    val derivedFromFactoryId: String?,
    val isFavorite: Boolean,
    val sortOrder: Int,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val modality: ProfileModality = ProfileModality.PHOTO,
    val captureType: ProfileCaptureType = ProfileCaptureType.STILL,
    val tags: List<String> = emptyList(),
    val accessories: List<ProfileAccessory> = emptyList(),
    val preferredCameraFacing: ProfileCameraFacing = ProfileCameraFacing.ANY,
    val requiredCameraFacing: ProfileCameraFacing? = null,
    val compatibleCameraFacings: Set<ProfileCameraFacing> = setOf(ProfileCameraFacing.ANY),
    /** Stable private file key managed by Pro Presets; null uses bundled profile artwork. */
    val customArtworkKey: String? = null,
    val artworkScale: Float = 1f,
    val artworkOffsetX: Float = 0f,
    val artworkOffsetY: Float = 0f,
    /** Optional user-editable catalog subcategory; factory profiles use the bundled guide mapping. */
    val subcategoryId: String? = null,
    val variants: List<CaptureVariant> = emptyList(),
    /** Factory/editor recommendation, independent of the user's last selection. */
    val defaultVariantId: String? = null,
) {
    init {
        require(id.isNotBlank()) { "Profiles need a stable id." }
        if (variants !is DeferredCaptureVariants) {
            require(variants.map { it.id }.distinct().size == variants.size)
        }
        require(name.isNotBlank()) { "Profiles need a name." }
        require(categoryId.isNotBlank()) { "Profiles need a category id." }
        require(description.isNotBlank()) { "Profiles need a description." }
        require(intent.isNotBlank()) { "Profiles need a photographic intent." }
        require(parameters.map(ProfileParameter::key).distinct().size == parameters.size) {
            "A profile cannot contain duplicate parameter keys."
        }
        require((modality == ProfileModality.PHOTO) == (captureType == ProfileCaptureType.STILL)) {
            "PHOTO profiles must use STILL capture; VIDEO profiles need a video capture type."
        }
        require(tags.all { it.isNotBlank() && it.none(Char::isWhitespace) } && tags.distinct().size == tags.size) {
            "Profile tags must be unique, non-empty stable codes without whitespace."
        }
        require(compatibleCameraFacings.isNotEmpty()) { "Profiles need at least one compatible camera facing." }
        require(requiredCameraFacing == null || requiredCameraFacing in compatibleCameraFacings || ProfileCameraFacing.ANY in compatibleCameraFacings) {
            "A required camera facing must also be compatible."
        }
        if (isFactory) {
            require(id.startsWith(ProfileIds.FACTORY_PREFIX)) {
                "Factory profile ids must use the reserved factory namespace."
            }
            require(factoryVersion != null && factoryVersion > 0) {
                "Factory profiles need a positive factory version."
            }
            require(derivedFromFactoryId == null) {
                "Factory profiles cannot be derived from another profile."
            }
        } else {
            require(!id.startsWith(ProfileIds.FACTORY_PREFIX)) {
                "Custom profile ids cannot use the reserved factory namespace."
            }
            require(factoryVersion == null) { "Custom profiles do not have a factory version." }
        }
        require(createdAtEpochMillis >= 0 && updatedAtEpochMillis >= 0) {
            "Profile timestamps must be non-negative epoch milliseconds."
        }
    }
}

fun PhotoProfile.recommendedVariant(): CaptureVariant? =
    defaultVariantId?.let { id -> variants.firstOrNull { it.id == id } } ?: variants.firstOrNull()

fun PhotoProfile.selectedVariant(savedId: String?): CaptureVariant? =
    savedId?.let { id -> variants.firstOrNull { it.id == id } } ?: recommendedVariant()

fun PhotoProfile.duplicateAsCustom(
    newId: String,
    newName: String,
    nowEpochMillis: Long,
): PhotoProfile {
    require(newId.isNotBlank()) { "The duplicate needs a new stable id." }
    require(newId != id) { "A duplicate cannot reuse the source id." }
    require(newName.isNotBlank()) { "The duplicate needs a name." }
    require(nowEpochMillis >= 0) { "The duplicate timestamp must be non-negative." }
    return copy(
        id = newId,
        name = newName,
        isFactory = false,
        factoryVersion = null,
        derivedFromFactoryId = if (isFactory) id else (derivedFromFactoryId ?: id),
        isFavorite = false,
        createdAtEpochMillis = nowEpochMillis,
        updatedAtEpochMillis = nowEpochMillis,
        variants = variants.map { it.copy(parameters = it.parameters.toList()) },
    )
}

/** Exposure-time conversion for a known aperture and ISO. No camera capabilities are inferred. */
fun adjustedExposureSeconds(referenceSeconds: Double, referenceIso: Double, aperture: Double, iso: Double, referenceAperture: Double = 1.9): Double? {
    if (listOf(referenceSeconds, referenceIso, aperture, iso, referenceAperture).any { !it.isFinite() || it <= 0 }) return null
    return (referenceSeconds * (aperture / referenceAperture) * (aperture / referenceAperture) * referenceIso / iso).takeIf { it.isFinite() && it > 0 }
}

object ProfileCategoryIds {
    const val ASTROPHOTOGRAPHY = "astrophotography"
    const val NATURE = "nature"
    const val GENERAL = "general"
    const val MACRO = "macro"
    const val ASTRONOMY_V2 = "astronomia"
    const val NATURE_LANDSCAPES = "naturaleza-paisajes"
    const val CITY_ARCHITECTURE = "ciudad-arquitectura"
    const val PEOPLE_PETS = "personas-mascotas"
    const val VEHICLES_TRAVEL = "vehiculos-viajes"
    const val MACRO_DETAILS = "macro-detalles"
    const val CREATIVE_EFFECTS = "creatividad-efectos"
    const val EVERYDAY_PROFESSIONAL = "cotidiano-profesional"
}

object ProfileIds {
    const val FACTORY_PREFIX = "factory."
}

object ProfileParameterKeys {
    const val ISO = "exposure.iso"
    const val SHUTTER_SPEED = "exposure.shutter_speed"
    const val EXPOSURE_COMPENSATION = "exposure.compensation"
    const val WHITE_BALANCE = "color.white_balance"
    const val FOCUS_MODE = "focus.mode"
    const val FOCUS_DISTANCE = "focus.distance"
    const val LENS = "optics.lens"
    const val APERTURE = "optics.aperture"
    const val VIDEO_RESOLUTION = "capture.resolution"
    const val CAPTURE_FPS = "video.capture_fps"
    const val PLAYBACK_FPS = "video.playback_fps"
    const val ASPECT_RATIO = "video.aspect_ratio"
    const val VIDEO_FORMAT = "capture.format"
    const val HDR = "video.hdr"
    const val STABILIZATION = "video.stabilization"
    const val CODEC = "video.codec"
    const val BITRATE = "video.bitrate"
    const val BIT_DEPTH = "video.bit_depth"
    const val COLOR_SPACE = "video.color_space"
    const val LOG_PROFILE = "video.log_profile"
    const val AUDIO = "video.audio"
    const val TIME_LAPSE_INTERVAL = "time_lapse.interval"
    const val CAPTURE_DURATION = "time_lapse.duration"
    const val TIME_LAPSE_SPEED = "time_lapse.speed"
    const val ND_FILTER = "optics.nd_filter"
    const val TELEPROMPTER = "video.teleprompter"
}

object ProfileParameterUnits {
    const val NONE = "1"
    const val SECONDS = "s"
    const val EXPOSURE_VALUE = "EV"
    const val KELVIN = "K"
    const val METERS = "m"
    const val F_NUMBER = "f"
    const val FRAMES_PER_SECOND = "fps"
    const val MEGABITS_PER_SECOND = "Mbit/s"
    const val MULTIPLIER = "×"
    const val STOPS = "stops"
}

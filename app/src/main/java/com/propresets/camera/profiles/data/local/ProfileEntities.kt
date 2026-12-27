package com.propresets.camera.profiles.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileAccessory
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.data.transfer.CaptureVariantCodec
import org.json.JSONArray

@Entity(
    tableName = "photo_profiles",
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["is_favorite"]),
        Index(value = ["is_factory"]),
    ],
)
data class PhotoProfileEntity(
    @PrimaryKey val id: String,
    @androidx.room.ColumnInfo(name = "name") val name: String,
    @androidx.room.ColumnInfo(name = "category_id") val categoryId: String,
    @androidx.room.ColumnInfo(name = "description") val description: String,
    @androidx.room.ColumnInfo(name = "intent") val intent: String,
    @androidx.room.ColumnInfo(name = "tripod_recommendation") val tripodRecommendation: String?,
    @androidx.room.ColumnInfo(name = "lens_recommendation") val lensRecommendation: String?,
    @androidx.room.ColumnInfo(name = "is_factory") val isFactory: Boolean,
    @androidx.room.ColumnInfo(name = "factory_version") val factoryVersion: Int?,
    @androidx.room.ColumnInfo(name = "derived_from_factory_id") val derivedFromFactoryId: String?,
    @androidx.room.ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @androidx.room.ColumnInfo(name = "sort_order") val sortOrder: Int,
    @androidx.room.ColumnInfo(name = "created_at_epoch_millis") val createdAtEpochMillis: Long,
    @androidx.room.ColumnInfo(name = "updated_at_epoch_millis") val updatedAtEpochMillis: Long,
    @androidx.room.ColumnInfo(name = "modality", defaultValue = "'PHOTO'") val modality: String = ProfileModality.PHOTO.name,
    @androidx.room.ColumnInfo(name = "capture_type", defaultValue = "'STILL'") val captureType: String = ProfileCaptureType.STILL.name,
    @androidx.room.ColumnInfo(name = "custom_artwork_key") val customArtworkKey: String? = null,
    @androidx.room.ColumnInfo(name = "artwork_scale", defaultValue = "1.0") val artworkScale: Float = 1f,
    @androidx.room.ColumnInfo(name = "artwork_offset_x", defaultValue = "0.0") val artworkOffsetX: Float = 0f,
    @androidx.room.ColumnInfo(name = "artwork_offset_y", defaultValue = "0.0") val artworkOffsetY: Float = 0f,
    @androidx.room.ColumnInfo(name = "subcategory_id") val subcategoryId: String? = null,
)

@Entity(
    tableName = "profile_parameters",
    primaryKeys = ["profile_id", "parameter_key"],
    foreignKeys = [
        ForeignKey(
            entity = PhotoProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profile_id"])],
)
data class ProfileParameterEntity(
    @androidx.room.ColumnInfo(name = "profile_id") val profileId: String,
    @androidx.room.ColumnInfo(name = "parameter_key") val parameterKey: String,
    @androidx.room.ColumnInfo(name = "position") val position: Int,
    @androidx.room.ColumnInfo(name = "state") val state: String,
    @androidx.room.ColumnInfo(name = "value_kind") val valueKind: String?,
    @androidx.room.ColumnInfo(name = "numeric_value") val numericValue: Double?,
    @androidx.room.ColumnInfo(name = "text_value") val textValue: String?,
    @androidx.room.ColumnInfo(name = "boolean_value") val booleanValue: Boolean?,
    @androidx.room.ColumnInfo(name = "unit") val unit: String?,
)

@Entity(
    tableName = "profile_annotations",
    primaryKeys = ["profile_id", "kind", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PhotoProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profile_id"])],
)
data class ProfileAnnotationEntity(
    @androidx.room.ColumnInfo(name = "profile_id") val profileId: String,
    @androidx.room.ColumnInfo(name = "kind") val kind: String,
    @androidx.room.ColumnInfo(name = "position") val position: Int,
    @androidx.room.ColumnInfo(name = "text") val text: String,
)

data class PhotoProfileRecord(
    @Embedded val profile: PhotoProfileEntity,
    @Relation(parentColumn = "id", entityColumn = "profile_id")
    val parameters: List<ProfileParameterEntity>,
    @Relation(parentColumn = "id", entityColumn = "profile_id")
    val annotations: List<ProfileAnnotationEntity>,
)

internal fun PhotoProfile.toEntity() = PhotoProfileEntity(
    id = id,
    name = name,
    categoryId = categoryId,
    description = description,
    intent = intent,
    tripodRecommendation = tripodRecommendation,
    lensRecommendation = lensRecommendation,
    isFactory = isFactory,
    factoryVersion = factoryVersion,
    derivedFromFactoryId = derivedFromFactoryId,
    isFavorite = isFavorite,
    sortOrder = sortOrder,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    modality = modality.name,
    captureType = captureType.name,
    customArtworkKey = customArtworkKey,
    artworkScale = artworkScale,
    artworkOffsetX = artworkOffsetX,
    artworkOffsetY = artworkOffsetY,
    subcategoryId = subcategoryId,
)

internal fun PhotoProfile.toParameterEntities() = parameters.mapIndexed { index, parameter ->
    val value = parameter.value
    ProfileParameterEntity(
        profileId = id,
        parameterKey = parameter.key,
        position = index,
        state = parameter.state.name,
        valueKind = when (value) {
            is ParameterValue.Numeric -> "numeric"
            is ParameterValue.NumericRange -> "range"
            is ParameterValue.Choice -> "choice"
            is ParameterValue.Toggle -> "toggle"
            null -> null
        },
        numericValue = when (value) {
            is ParameterValue.Numeric -> value.value
            is ParameterValue.NumericRange -> value.minimum
            else -> null
        },
        textValue = when (value) {
            is ParameterValue.NumericRange -> value.maximum.toString()
            is ParameterValue.Choice -> value.code
            else -> null
        },
        booleanValue = (value as? ParameterValue.Toggle)?.enabled,
        unit = when (value) {
            is ParameterValue.Numeric -> value.unit
            is ParameterValue.NumericRange -> value.unit
            else -> null
        },
    )
}

internal fun PhotoProfile.toAnnotationEntities(): List<ProfileAnnotationEntity> = buildList {
    recommendedConditions.forEachIndexed { index, text ->
        add(ProfileAnnotationEntity(id, ANNOTATION_CONDITION, index, text))
    }
    warnings.forEachIndexed { index, text ->
        add(ProfileAnnotationEntity(id, ANNOTATION_WARNING, index, text))
    }
    adaptationRules.forEachIndexed { index, text ->
        add(ProfileAnnotationEntity(id, ANNOTATION_ADAPTATION_RULE, index, text))
    }
    tags.forEachIndexed { index, tag ->
        add(ProfileAnnotationEntity(id, ANNOTATION_TAG, index, tag))
    }
    accessories.forEachIndexed { index, accessory ->
        add(ProfileAnnotationEntity(id, ANNOTATION_ACCESSORY, index, accessory.encode()))
    }
    if (variants.isNotEmpty()) add(ProfileAnnotationEntity(id, "capture_variant", 0, CaptureVariantCodec.encode(variants).toString()))
    defaultVariantId?.let { add(ProfileAnnotationEntity(id, "default_capture_variant", 0, it)) }
    add(toCameraScopeAnnotationEntity())
}

internal fun PhotoProfile.toCameraScopeAnnotationEntity() =
    ProfileAnnotationEntity(id, ANNOTATION_CAMERA_SCOPE, 0, cameraScopeEncode())

internal fun PhotoProfileRecord.toDomain(): PhotoProfile {
    val orderedAnnotations = annotations.sortedBy(ProfileAnnotationEntity::position)
    return PhotoProfile(
        id = profile.id,
        name = profile.name,
        categoryId = profile.categoryId,
        description = profile.description,
        intent = profile.intent,
        recommendedConditions = orderedAnnotations.filter { it.kind == ANNOTATION_CONDITION }.map { it.text },
        warnings = orderedAnnotations.filter { it.kind == ANNOTATION_WARNING }.map { it.text },
        tripodRecommendation = profile.tripodRecommendation,
        lensRecommendation = profile.lensRecommendation,
        adaptationRules = orderedAnnotations.filter { it.kind == ANNOTATION_ADAPTATION_RULE }.map { it.text },
        parameters = parameters.sortedBy(ProfileParameterEntity::position).map(ProfileParameterEntity::toDomain),
        isFactory = profile.isFactory,
        factoryVersion = profile.factoryVersion,
        derivedFromFactoryId = profile.derivedFromFactoryId,
        isFavorite = profile.isFavorite,
        sortOrder = profile.sortOrder,
        createdAtEpochMillis = profile.createdAtEpochMillis,
        updatedAtEpochMillis = profile.updatedAtEpochMillis,
        modality = ProfileModality.valueOf(profile.modality),
        captureType = ProfileCaptureType.valueOf(profile.captureType),
        customArtworkKey = profile.customArtworkKey,
        artworkScale = profile.artworkScale,
        artworkOffsetX = profile.artworkOffsetX,
        artworkOffsetY = profile.artworkOffsetY,
        subcategoryId = profile.subcategoryId,
        defaultVariantId = orderedAnnotations.firstOrNull { it.kind == "default_capture_variant" }?.text,
        variants = orderedAnnotations.filter { it.kind == "capture_variant" }.map { it.text }.let { encoded ->
            if (encoded.isNotEmpty()) LazyStoredCaptureVariants(encoded) else {
            if (profile.isFactory) emptyList() else listOf(com.propresets.camera.profiles.model.CaptureVariant(
                "original", "Configuración original", "Valores guardados por el usuario",
                parameters.sortedBy(ProfileParameterEntity::position).map(ProfileParameterEntity::toDomain),
            ))
            }
        },
        tags = orderedAnnotations.filter { it.kind == ANNOTATION_TAG }.map { it.text },
        accessories = orderedAnnotations.filter { it.kind == ANNOTATION_ACCESSORY }.map { decodeProfileAccessory(it.text) },
        preferredCameraFacing = orderedAnnotations.firstOrNull { it.kind == ANNOTATION_CAMERA_SCOPE }
            ?.text?.let(::decodeCameraScope)?.first ?: ProfileCameraFacing.ANY,
        requiredCameraFacing = orderedAnnotations.firstOrNull { it.kind == ANNOTATION_CAMERA_SCOPE }
            ?.text?.let(::decodeCameraScope)?.second,
        compatibleCameraFacings = orderedAnnotations.firstOrNull { it.kind == ANNOTATION_CAMERA_SCOPE }
            ?.text?.let(::decodeCameraScope)?.third ?: setOf(ProfileCameraFacing.ANY),
    )
}

/** Keep the stored details intact and decode them only when a profile's settings are requested. */
private class LazyStoredCaptureVariants(private val encoded: List<String>) :
    AbstractList<com.propresets.camera.profiles.model.CaptureVariant>(),
    com.propresets.camera.profiles.model.DeferredCaptureVariants {
    private val decoded by lazy(LazyThreadSafetyMode.PUBLICATION) {
        encoded.flatMap(CaptureVariantCodec::decodeAnnotation)
    }
    override val size: Int get() = decoded.size
    override fun get(index: Int) = decoded[index]
    // Catalog snapshots can be compared during state publication. Equal encoded data
    // need no JSON decoding merely to establish equality.
    override fun equals(other: Any?): Boolean =
        if (other is LazyStoredCaptureVariants && encoded == other.encoded) true else super.equals(other)
    override fun hashCode(): Int = super.hashCode()
}

private fun ProfileParameterEntity.toDomain(): ProfileParameter {
    val parameterState = ParameterState.valueOf(state)
    val parameterValue = when (valueKind) {
        "numeric" -> ParameterValue.Numeric(
            value = requireNotNull(numericValue),
            unit = requireNotNull(unit),
        )
        "range" -> ParameterValue.NumericRange(
            minimum = requireNotNull(numericValue),
            maximum = requireNotNull(textValue).toDouble(),
            unit = requireNotNull(unit),
        )
        "choice" -> ParameterValue.Choice(requireNotNull(textValue))
        "toggle" -> ParameterValue.Toggle(requireNotNull(booleanValue))
        null -> null
        else -> error("Unknown stored parameter value kind: $valueKind")
    }
    return ProfileParameter(parameterKey, parameterState, parameterValue)
}

private const val ANNOTATION_CONDITION = "recommended_condition"
private const val ANNOTATION_WARNING = "warning"
private const val ANNOTATION_ADAPTATION_RULE = "adaptation_rule"
private const val ANNOTATION_TAG = "tag"
private const val ANNOTATION_ACCESSORY = "accessory"
internal const val ANNOTATION_CAMERA_SCOPE = "camera_scope"

private fun PhotoProfile.cameraScopeEncode(): String = listOf(
    "v1",
    preferredCameraFacing.name,
    requiredCameraFacing?.name ?: "-",
    compatibleCameraFacings.map(ProfileCameraFacing::name).sorted().joinToString(","),
).joinToString("|")

private fun decodeCameraScope(encoded: String): Triple<ProfileCameraFacing, ProfileCameraFacing?, Set<ProfileCameraFacing>> {
    val fields = encoded.split('|', limit = 4)
    require(fields.size == 4 && fields[0] == "v1") { "Unknown stored camera scope format." }
    return Triple(
        ProfileCameraFacing.valueOf(fields[1]),
        fields[2].takeUnless { it == "-" }?.let(ProfileCameraFacing::valueOf),
        fields[3].split(',').filter(String::isNotBlank).map(ProfileCameraFacing::valueOf).toSet(),
    )
}

private fun ProfileAccessory.encode(): String = listOf(
    id, typeCode, name, brand, model, statedMagnification, workingDistance,
    recommendedPhoneLens, observations, calibrationNotes,
).joinToString(";") { java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray(Charsets.UTF_8)) }
    .let { "v1;$it" }

private fun decodeProfileAccessory(encoded: String): ProfileAccessory {
    require(encoded.startsWith("v1;")) { "Unknown stored accessory format." }
    val fields = encoded.removePrefix("v1;").split(';', limit = 10)
    require(fields.size == 10) { "Incomplete stored accessory." }
    val values = fields.map { String(java.util.Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }
    return ProfileAccessory(
        id = values[0], typeCode = values[1], name = values[2], brand = values[3], model = values[4],
        statedMagnification = values[5], workingDistance = values[6], recommendedPhoneLens = values[7],
        observations = values[8], calibrationNotes = values[9],
    )
}

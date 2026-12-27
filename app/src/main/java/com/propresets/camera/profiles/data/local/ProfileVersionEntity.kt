package com.propresets.camera.profiles.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileVersion
import com.propresets.camera.profiles.model.ProfileAccessory
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.data.transfer.CaptureVariantCodec
import org.json.JSONArray
import org.json.JSONObject

@Entity(
    tableName = "profile_versions",
    foreignKeys = [
        ForeignKey(
            entity = PhotoProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profile_id"]),
        Index(value = ["profile_id", "version_number"], unique = true),
    ],
)
data class ProfileVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "profile_id") val profileId: String,
    @ColumnInfo(name = "version_number") val versionNumber: Int,
    @ColumnInfo(name = "created_at_epoch_millis") val createdAtEpochMillis: Long,
    @ColumnInfo(name = "changed_keys_json") val changedKeysJson: String,
    @ColumnInfo(name = "snapshot_json") val snapshotJson: String,
)

internal fun PhotoProfile.toVersionEntity(versionNumber: Int, changedKeys: List<String>) =
    ProfileVersionEntity(
        profileId = id,
        versionNumber = versionNumber,
        createdAtEpochMillis = updatedAtEpochMillis,
        changedKeysJson = JSONArray().apply { changedKeys.forEach(::put) }.toString(),
        snapshotJson = toSnapshotJson(),
    )

internal fun ProfileVersionEntity.toDomain() = ProfileVersion(
    id = id,
    profileId = profileId,
    versionNumber = versionNumber,
    createdAtEpochMillis = createdAtEpochMillis,
    changedKeys = JSONArray(changedKeysJson).let { array ->
        List(array.length()) { index -> array.getString(index) }
    },
    snapshot = photoProfileFromSnapshotJson(snapshotJson),
)

private fun PhotoProfile.toSnapshotJson(): String = JSONObject()
    .put("captureVariants", CaptureVariantCodec.encode(variants))
    .put("defaultVariantId", defaultVariantId ?: JSONObject.NULL)
    .put("id", id)
    .put("name", name)
    .put("categoryId", categoryId)
    .put("subcategoryId", subcategoryId ?: JSONObject.NULL)
    .put("description", description)
    .put("intent", intent)
    .put("recommendedConditions", recommendedConditions.toJsonArray())
    .put("warnings", warnings.toJsonArray())
    .put("tripodRecommendation", tripodRecommendation ?: JSONObject.NULL)
    .put("lensRecommendation", lensRecommendation ?: JSONObject.NULL)
    .put("adaptationRules", adaptationRules.toJsonArray())
    .put("parameters", JSONArray().apply {
        parameters.forEach { parameter ->
            val item = JSONObject()
                .put("key", parameter.key)
                .put("state", parameter.state.name)
            when (val value = parameter.value) {
                is ParameterValue.Numeric -> item
                    .put("valueKind", "numeric")
                    .put("value", value.value)
                    .put("unit", value.unit)
                is ParameterValue.NumericRange -> item
                    .put("valueKind", "range")
                    .put("minimum", value.minimum)
                    .put("maximum", value.maximum)
                    .put("unit", value.unit)
                is ParameterValue.Choice -> item
                    .put("valueKind", "choice")
                    .put("value", value.code)
                is ParameterValue.Toggle -> item
                    .put("valueKind", "toggle")
                    .put("value", value.enabled)
                null -> Unit
            }
            put(item)
        }
    })
    .put("isFavorite", isFavorite)
    .put("sortOrder", sortOrder)
    .put("createdAtEpochMillis", createdAtEpochMillis)
    .put("updatedAtEpochMillis", updatedAtEpochMillis)
    .put("derivedFromFactoryId", derivedFromFactoryId ?: JSONObject.NULL)
    .put("modality", modality.name)
    .put("captureType", captureType.name)
    .put("tags", tags.toJsonArray())
    .put("accessories", JSONArray().apply {
        accessories.forEach { accessory ->
            put(JSONObject()
                .put("id", accessory.id)
                .put("typeCode", accessory.typeCode)
                .put("name", accessory.name)
                .put("brand", accessory.brand)
                .put("model", accessory.model)
                .put("statedMagnification", accessory.statedMagnification)
                .put("workingDistance", accessory.workingDistance)
                .put("recommendedPhoneLens", accessory.recommendedPhoneLens)
                .put("observations", accessory.observations)
                .put("calibrationNotes", accessory.calibrationNotes))
        }
    })
    .put("preferredCameraFacing", preferredCameraFacing.name)
    .put("requiredCameraFacing", requiredCameraFacing?.name ?: JSONObject.NULL)
    .put("compatibleCameraFacings", JSONArray().apply { compatibleCameraFacings.map(ProfileCameraFacing::name).sorted().forEach(::put) })
    .toString()

private fun photoProfileFromSnapshotJson(snapshotJson: String): PhotoProfile {
    val json = JSONObject(snapshotJson)
    val parametersJson = json.getJSONArray("parameters")
    val parameters = List(parametersJson.length()) { index ->
        val item = parametersJson.getJSONObject(index)
        val state = ParameterState.valueOf(item.getString("state"))
        val value = when (item.optString("valueKind")) {
            "numeric" -> ParameterValue.Numeric(item.getDouble("value"), item.getString("unit"))
            "range" -> ParameterValue.NumericRange(item.getDouble("minimum"), item.getDouble("maximum"), item.getString("unit"))
            "choice" -> ParameterValue.Choice(item.getString("value"))
            "toggle" -> ParameterValue.Toggle(item.getBoolean("value"))
            else -> null
        }
        ProfileParameter(item.getString("key"), state, value)
    }
    return PhotoProfile(
        id = json.getString("id"),
        name = json.getString("name"),
        categoryId = json.getString("categoryId"),
        subcategoryId = json.nullableString("subcategoryId"),
        description = json.getString("description"),
        intent = json.getString("intent"),
        recommendedConditions = json.getJSONArray("recommendedConditions").toStringList(),
        warnings = json.getJSONArray("warnings").toStringList(),
        tripodRecommendation = json.nullableString("tripodRecommendation"),
        lensRecommendation = json.nullableString("lensRecommendation"),
        adaptationRules = json.getJSONArray("adaptationRules").toStringList(),
        parameters = parameters,
        variants = CaptureVariantCodec.decode(json.optJSONArray("captureVariants")),
        defaultVariantId = json.nullableString("defaultVariantId"),
        isFactory = false,
        factoryVersion = null,
        derivedFromFactoryId = json.nullableString("derivedFromFactoryId"),
        isFavorite = json.getBoolean("isFavorite"),
        sortOrder = json.getInt("sortOrder"),
        createdAtEpochMillis = json.getLong("createdAtEpochMillis"),
        updatedAtEpochMillis = json.getLong("updatedAtEpochMillis"),
        modality = ProfileModality.valueOf(json.optString("modality", ProfileModality.PHOTO.name)),
        captureType = ProfileCaptureType.valueOf(json.optString("captureType", ProfileCaptureType.STILL.name)),
        tags = json.optJSONArray("tags")?.toStringList().orEmpty(),
        accessories = json.optJSONArray("accessories")?.let { array ->
            List(array.length()) { index -> array.getJSONObject(index).let { item ->
                ProfileAccessory(
                    id = item.getString("id"),
                    typeCode = item.getString("typeCode"),
                    name = item.optString("name"),
                    brand = item.optString("brand"),
                    model = item.optString("model"),
                    statedMagnification = item.optString("statedMagnification"),
                    workingDistance = item.optString("workingDistance"),
                    recommendedPhoneLens = item.optString("recommendedPhoneLens"),
                    observations = item.optString("observations"),
                    calibrationNotes = item.optString("calibrationNotes"),
                )
            } }
        }.orEmpty(),
        preferredCameraFacing = ProfileCameraFacing.valueOf(
            json.optString("preferredCameraFacing", ProfileCameraFacing.ANY.name),
        ),
        requiredCameraFacing = if (json.has("requiredCameraFacing") && !json.isNull("requiredCameraFacing")) {
            ProfileCameraFacing.valueOf(json.getString("requiredCameraFacing"))
        } else null,
        compatibleCameraFacings = json.optJSONArray("compatibleCameraFacings")?.let { array ->
            List(array.length()) { index -> ProfileCameraFacing.valueOf(array.getString(index)) }.toSet()
        } ?: setOf(ProfileCameraFacing.ANY),
    )
}

private fun List<String>.toJsonArray() = JSONArray().apply { forEach(::put) }

private fun JSONArray.toStringList() = List(length()) { index -> getString(index) }

private fun JSONObject.nullableString(key: String): String? =
    if (isNull(key)) null else getString(key)

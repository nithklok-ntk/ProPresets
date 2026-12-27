package com.propresets.camera.profiles.data.transfer

import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileAccessory
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameter
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.Base64

/** Versioned, bounded JSON interchange for user-created profiles only. */
object ProfileTransferCodec {
    private const val SCHEMA_VERSION = 5
    private val SUPPORTED_SCHEMA_VERSIONS = setOf(1, 2, 3, 4, SCHEMA_VERSION)
    const val MAX_PROFILES = 500
    const val MAX_JSON_BYTES = 16 * 1024 * 1024
    const val MAX_ARTWORK_BYTES = 2 * 1024 * 1024
    private const val MAX_TOTAL_ARTWORK_BYTES = 12 * 1024 * 1024

    data class ImportedProfile(val profile: PhotoProfile, val artworkBytes: ByteArray?)

    fun encode(profiles: List<PhotoProfile>): String {
        return encodeWithArtwork(profiles, emptyMap())
    }

    fun encodeWithArtwork(profiles: List<PhotoProfile>, artworkByProfileId: Map<String, ByteArray>): String {
        require(profiles.all { !it.isFactory }) { "Only custom profiles can be exported." }
        require(profiles.size <= MAX_PROFILES) { "Too many profiles to export." }
        require(profiles.map(PhotoProfile::id).distinct().size == profiles.size) { "Profile IDs must be unique." }
        require(artworkByProfileId.keys.all { id -> profiles.any { it.id == id } }) { "Artwork refers to an unknown profile." }
        require(artworkByProfileId.values.all { it.size <= MAX_ARTWORK_BYTES } && artworkByProfileId.values.sumOf { it.size } <= MAX_TOTAL_ARTWORK_BYTES) {
            "Profile images exceed the transfer size limit."
        }
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(profile.toJson().apply {
                artworkByProfileId[profile.id]?.let { put("artworkBase64", Base64.getEncoder().withoutPadding().encodeToString(it)) }
            })
        }
        val json = JSONObject().put("schemaVersion", SCHEMA_VERSION).put("profiles", array).toString(2)
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_JSON_BYTES) { "The exported profiles exceed the transfer size limit." }
        return json
    }

    fun decode(json: String): List<PhotoProfile> {
        return decodeWithArtwork(json).map(ImportedProfile::profile)
    }

    fun decodeWithArtwork(json: String): List<ImportedProfile> {
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_JSON_BYTES) { "The JSON file exceeds the size limit." }
        val root = JSONObject(json)
        require(root.getInt("schemaVersion") in SUPPORTED_SCHEMA_VERSIONS) { "Unsupported profile file version." }
        val array = root.getJSONArray("profiles")
        require(array.length() in 0..MAX_PROFILES) { "The file can contain at most $MAX_PROFILES profiles." }
        val rawItems = List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val profile = item.toProfile()
            val artworkBytes = item.optString("artworkBase64").takeIf(String::isNotBlank)?.let { encoded ->
                val bytes = runCatching { Base64.getDecoder().decode(encoded) }.getOrElse { error("The file contains invalid artwork data.") }
                require(bytes.size <= MAX_ARTWORK_BYTES) { "A profile image exceeds the transfer size limit." }
                bytes
            }
            profile to artworkBytes
        }
        val decoded = rawItems.map { it.first }
        require(decoded.none(PhotoProfile::isFactory)) { "Factory profiles cannot be imported or replaced." }
        require(decoded.map(PhotoProfile::id).distinct().size == decoded.size) { "The file contains duplicate IDs." }
        require(rawItems.sumOf { it.second?.size ?: 0 } <= MAX_TOTAL_ARTWORK_BYTES) { "The profile images exceed the transfer size limit." }
        return rawItems.map { (profile, artworkBytes) ->
            ImportedProfile(profile.copy(
                id = UUID.randomUUID().toString(),
                isFactory = false,
                factoryVersion = null,
                sortOrder = 0,
                createdAtEpochMillis = System.currentTimeMillis(),
                updatedAtEpochMillis = System.currentTimeMillis(),
                customArtworkKey = null,
            ), artworkBytes)
        }
    }

    private fun PhotoProfile.toJson() = JSONObject()
        .put("id", id).put("name", name).put("categoryId", categoryId)
        .put("description", description).put("intent", intent)
        .put("recommendedConditions", recommendedConditions.jsonArray())
        .put("warnings", warnings.jsonArray())
        .put("tripodRecommendation", tripodRecommendation.jsonValue())
        .put("lensRecommendation", lensRecommendation.jsonValue())
        .put("adaptationRules", adaptationRules.jsonArray())
        .put("parameters", JSONArray().apply { parameters.forEach { put(it.toJson()) } })
        .put("isFactory", isFactory).put("factoryVersion", factoryVersion.jsonValue())
        .put("derivedFromFactoryId", derivedFromFactoryId.jsonValue())
        .put("isFavorite", isFavorite).put("sortOrder", sortOrder)
        .put("createdAtEpochMillis", createdAtEpochMillis).put("updatedAtEpochMillis", updatedAtEpochMillis)
        .put("modality", modality.name).put("captureType", captureType.name)
        .put("tags", tags.jsonArray())
        .put("accessories", JSONArray().apply { accessories.forEach { put(it.toJson()) } })
        .put("preferredCameraFacing", preferredCameraFacing.name)
        .put("requiredCameraFacing", requiredCameraFacing?.name.jsonValue())
        .put("compatibleCameraFacings", JSONArray().apply { compatibleCameraFacings.forEach { put(it.name) } })
        .put("artworkScale", artworkScale.toDouble())
        .put("artworkOffsetX", artworkOffsetX.toDouble())
        .put("artworkOffsetY", artworkOffsetY.toDouble())
        .put("subcategoryId", subcategoryId.jsonValue())
        .put("captureVariants", CaptureVariantCodec.encode(variants))
        .put("defaultVariantId", defaultVariantId.jsonValue())

    private fun JSONObject.toProfile(): PhotoProfile {
        val isFactory = getBoolean("isFactory")
        return PhotoProfile(
            id = getString("id"),
            name = getString("name"),
            categoryId = getString("categoryId"),
            description = getString("description"),
            intent = getString("intent"),
            recommendedConditions = getJSONArray("recommendedConditions").toStrings(),
            warnings = getJSONArray("warnings").toStrings(),
            tripodRecommendation = optNullableString("tripodRecommendation"),
            lensRecommendation = optNullableString("lensRecommendation"),
            adaptationRules = getJSONArray("adaptationRules").toStrings(),
            parameters = getJSONArray("parameters").let { array -> List(array.length()) { array.getJSONObject(it).toParameter() } },
            isFactory = isFactory,
            factoryVersion = if (isFactory) optInt("factoryVersion").takeIf { has("factoryVersion") && !isNull("factoryVersion") } else null,
            derivedFromFactoryId = optNullableString("derivedFromFactoryId"),
            isFavorite = optBoolean("isFavorite", false),
            sortOrder = optInt("sortOrder", 0),
            createdAtEpochMillis = optLong("createdAtEpochMillis", 0L),
            updatedAtEpochMillis = optLong("updatedAtEpochMillis", 0L),
            modality = enumValue<ProfileModality>(getString("modality")),
            captureType = enumValue<ProfileCaptureType>(getString("captureType")),
            tags = getJSONArray("tags").toStrings(),
            accessories = getJSONArray("accessories").let { array -> List(array.length()) { array.getJSONObject(it).toAccessory() } },
            preferredCameraFacing = enumValue(getString("preferredCameraFacing")),
            requiredCameraFacing = optNullableString("requiredCameraFacing")?.let { enumValue(it) },
            compatibleCameraFacings = getJSONArray("compatibleCameraFacings").toStrings().mapTo(linkedSetOf()) { enumValue<ProfileCameraFacing>(it) },
            artworkScale = optDouble("artworkScale", 1.0).toFloat().coerceIn(1f, 2.5f),
            artworkOffsetX = optDouble("artworkOffsetX", 0.0).toFloat().coerceIn(-0.45f, 0.45f),
            artworkOffsetY = optDouble("artworkOffsetY", 0.0).toFloat().coerceIn(-0.45f, 0.45f),
            subcategoryId = optNullableString("subcategoryId"),
            variants = CaptureVariantCodec.decode(optJSONArray("captureVariants")),
            defaultVariantId = optNullableString("defaultVariantId"),
        )
    }

    private fun ProfileParameter.toJson() = JSONObject().put("key", key).put("state", state.name).also { json ->
        when (val current = value) {
            is ParameterValue.Numeric -> json.put("value", JSONObject().put("kind", "numeric").put("value", current.value).put("unit", current.unit))
            is ParameterValue.NumericRange -> json.put("value", JSONObject().put("kind", "range").put("minimum", current.minimum).put("maximum", current.maximum).put("unit", current.unit))
            is ParameterValue.Choice -> json.put("value", JSONObject().put("kind", "choice").put("code", current.code))
            is ParameterValue.Toggle -> json.put("value", JSONObject().put("kind", "toggle").put("enabled", current.enabled))
            null -> json.put("value", JSONObject.NULL)
        }
    }

    private fun JSONObject.toParameter(): ProfileParameter {
        val raw = optJSONObject("value")
        val parsedValue = raw?.let {
            when (it.getString("kind")) {
                "numeric" -> ParameterValue.Numeric(it.getDouble("value"), it.getString("unit"))
                "range" -> ParameterValue.NumericRange(it.getDouble("minimum"), it.getDouble("maximum"), it.getString("unit"))
                "choice" -> ParameterValue.Choice(it.getString("code"))
                "toggle" -> ParameterValue.Toggle(it.getBoolean("enabled"))
                else -> error("Unknown profile parameter value type.")
            }
        }
        return ProfileParameter(getString("key"), enumValue(getString("state")), parsedValue)
    }

    private fun ProfileAccessory.toJson() = JSONObject()
        .put("id", id).put("typeCode", typeCode).put("name", name).put("brand", brand)
        .put("model", model).put("statedMagnification", statedMagnification)
        .put("workingDistance", workingDistance).put("recommendedPhoneLens", recommendedPhoneLens)
        .put("observations", observations).put("calibrationNotes", calibrationNotes)

    private fun JSONObject.toAccessory() = ProfileAccessory(
        id = getString("id"), typeCode = getString("typeCode"), name = optString("name"),
        brand = optString("brand"), model = optString("model"),
        statedMagnification = optString("statedMagnification"), workingDistance = optString("workingDistance"),
        recommendedPhoneLens = optString("recommendedPhoneLens"), observations = optString("observations"),
        calibrationNotes = optString("calibrationNotes"),
    )

    private fun List<String>.jsonArray() = JSONArray().apply { forEach(::put) }
    private fun String?.jsonValue(): Any = this ?: JSONObject.NULL
    private fun Int?.jsonValue(): Any = this ?: JSONObject.NULL
    private fun JSONArray.toStrings() = List(length()) { getString(it) }
    private fun JSONObject.optNullableString(key: String): String? = if (!has(key) || isNull(key)) null else getString(key)
    private inline fun <reified T : Enum<T>> enumValue(value: String): T = enumValues<T>().firstOrNull { it.name == value }
        ?: error("Unknown ${T::class.simpleName} value.")
}

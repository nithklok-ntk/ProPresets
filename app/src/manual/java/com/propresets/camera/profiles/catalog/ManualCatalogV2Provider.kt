package com.propresets.camera.profiles.catalog

import android.content.Context
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.CaptureVariant
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal object ManualCatalogV2Provider {
    @Volatile private var cached: ManualCatalogV2Data? = null

    suspend fun load(context: Context): ManualCatalogV2Data = cached ?: withContext(Dispatchers.IO) {
        cached ?: synchronized(this) {
            cached ?: context.applicationContext.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { reader ->
                val text = reader.readText()
                val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                decodeCatalog(JSONObject(text)).copy(digest = digest).also { catalog -> cached = catalog }
            }
        }
    }

    private fun decodeCatalog(root: JSONObject): ManualCatalogV2Data {
        val schemaVersion = root.optInt("schemaVersion", 2)
        require(schemaVersion in 2..3) { "Unsupported manual catalog schema version: $schemaVersion" }
        if (schemaVersion >= 3) {
            require(root.optInt("photographicKnowledgeContractVersion") == 1) {
                "Unsupported photographic knowledge contract version."
            }
        }
        val rows = root.getJSONArray("profiles")
        require(root.getInt("profileCount") == rows.length() && rows.length() > 0) {
            "Manual catalog V2 profile count must match its profile rows."
        }
        val profiles = ArrayList<PhotoProfile>(rows.length())
        val guides = LinkedHashMap<String, ManualGuideV2>(rows.length())
        val illustrativeImageIds = LinkedHashSet<String>()
        val subcategoryIds = LinkedHashMap<String, String>(rows.length())
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val id = row.getString("id")
            val guide = decodeGuide(row.getJSONObject("manualGuideV2"))
            require(guide.informationalOnly && guide.primary.isNotEmpty()) { "Manual guide is not advisory or is empty: $id" }
            val profile = decodeProfile(row, index)
            if (schemaVersion >= 3) {
                val parameterKeys = profile.parameters.map(ProfileParameter::key).toSet()
                val references = (guide.primary + guide.advanced + guide.manufacturerOptions)
                    .mapNotNull(ManualGuideV2Row::parameterReference)
                require(references.all(parameterKeys::contains)) {
                    "Manual guide references an absent structured parameter: $id"
                }
                val knowledge = row.getJSONObject("photographicKnowledge")
                require(knowledge.optInt("contractVersion") == 1 && knowledge.getJSONArray("rules").length() > 0) {
                    "Invalid photographic knowledge block: $id"
                }
            }
            profiles += profile
            row.optString("subcategoryId").takeIf(String::isNotBlank)?.let { subcategoryIds[id] = it }
            if (row.optJSONObject("image")?.optBoolean("illustrative", false) == true) illustrativeImageIds += id
            require(guides.put(id, guide) == null) { "Duplicate manual profile ID: $id" }
        }
        return ManualCatalogV2Data(profiles, guides, illustrativeImageIds, subcategoryIds, root.optInt("editorialRevision", 3))
    }

    private fun decodeProfile(row: JSONObject, sortOrder: Int): PhotoProfile {
        val id = row.getString("id")
        val tags = row.getJSONArray("tags").strings().toMutableList().apply {
            row.optString("subcategoryId").takeIf(String::isNotBlank)?.let(::add)
        }.distinct()
        val compatible = row.getJSONArray("compatibleCameraFacings").strings()
            .map(ProfileCameraFacing::valueOf).toSet().ifEmpty { setOf(ProfileCameraFacing.ANY) }
        val requiredFacing = row.nullableString("requiredCameraFacing")?.let(ProfileCameraFacing::valueOf)
        return PhotoProfile(
            id = id,
            name = row.getString("name"),
            categoryId = row.getString("categoryId"),
            description = row.optString("description").ifBlank { row.getString("name") },
            intent = row.optString("intent").ifBlank { row.getString("name") },
            recommendedConditions = row.optJSONArray("recommendedConditions")?.strings().orEmpty(),
            warnings = row.optJSONArray("warnings")?.strings().orEmpty(),
            tripodRecommendation = row.nullableString("tripodRecommendation"),
            lensRecommendation = row.nullableString("lensRecommendation"),
            adaptationRules = row.optJSONArray("adaptationRules")?.strings().orEmpty(),
            parameters = row.getJSONArray("initialParameters").let { array ->
                List(array.length()) { array.getJSONObject(it).let(::decodeParameter) }
            },
            isFactory = true,
            factoryVersion = 6,
            derivedFromFactoryId = null,
            isFavorite = false,
            sortOrder = sortOrder,
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
            modality = ProfileModality.valueOf(row.getString("modality")),
            captureType = ProfileCaptureType.valueOf(row.getString("captureType")),
            tags = tags,
            preferredCameraFacing = ProfileCameraFacing.valueOf(row.getString("preferredCameraFacing")),
            requiredCameraFacing = requiredFacing,
            compatibleCameraFacings = compatible,
            subcategoryId = row.nullableString("subcategoryId"),
            defaultVariantId = row.nullableString("defaultVariantId"),
            variants = row.optJSONArray("captureVariants")?.let { variants ->
                object : AbstractList<CaptureVariant>(), com.propresets.camera.profiles.model.DeferredCaptureVariants {
                    override val size: Int get() = variants.length()
                    private val decoded by lazy(LazyThreadSafetyMode.PUBLICATION) {
                        List(variants.length()) { index ->
                    val variant = variants.getJSONObject(index)
                    CaptureVariant(variant.getString("id"), variant.getString("name"), variant.optString("condition"),
                        variant.getJSONArray("parameters").let { values ->
                            List(values.length()) { decodeParameter(values.getJSONObject(it)) }
                        }, variant.optString("caution"), variant.nullableNumber("referenceAperture"),
                        variant.nullableNumber("referenceEv100"), variant.nullableNumber("requiredNdStops"),
                        variant.optBoolean("solarFilterRequired"), variant.optJSONObject("conditionsStructured")?.toString(),
                        variant.nullableString("unknownPolicy"), variant.optString("executionPolicy", "DISPLAY_ONLY"),
                        variant.optString("capabilityStatus", "UNKNOWN"), variant.nullableString("evidence"))
                        }.also { decoded -> require(decoded.map { it.id }.distinct().size == decoded.size) }
                    }
                    override fun get(index: Int): CaptureVariant = decoded[index]
                }
            }.orEmpty(),
        )
    }

    private fun decodeParameter(row: JSONObject): ProfileParameter {
        val state = ParameterState.valueOf(row.getString("state"))
        val valueJson = if (row.isNull("value")) null else row.getJSONObject("value")
        val value = valueJson?.let { item ->
            when (item.getString("kind")) {
                "numeric" -> ParameterValue.Numeric(item.getDouble("value"), item.getString("unit"))
                "range" -> ParameterValue.NumericRange(item.getDouble("minimum"), item.getDouble("maximum"), item.getString("unit"))
                "choice" -> ParameterValue.Choice(item.getString("code"))
                "toggle" -> ParameterValue.Toggle(item.getBoolean("enabled"))
                else -> error("Unsupported manual parameter value kind: ${item.optString("kind")}")
            }
        }
        return ProfileParameter(row.getString("key"), state, value)
    }

    private fun decodeGuide(json: JSONObject) = ManualGuideV2(
        informationalOnly = json.getBoolean("informationalOnly"),
        objective = json.optString("objective"),
        primary = json.getJSONArray("primary").guideRows(),
        advanced = json.getJSONArray("advanced").guideRows(),
        manufacturerOptions = json.getJSONArray("manufacturerOptions").guideRows(),
        adjustment = json.optString("adjustment"),
        compatibilityNote = json.optString("compatibilityNote"),
        cameraVariantsNote = json.optString("cameraVariantsNote"),
    )

    private fun JSONArray.guideRows() = List(length()) { index ->
        getJSONObject(index).let { row ->
            ManualGuideV2Row(
                key = row.getString("key"),
                label = row.getString("label"),
                recommendation = row.getString("recommendation"),
                condition = row.optString("condition"),
                fallback = row.optString("fallback"),
                parameterReference = row.optString("parameterReference").takeIf(String::isNotBlank),
            )
        }
    }

    private fun JSONArray.strings() = List(length()) { getString(it) }

    private fun JSONObject.nullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun JSONObject.nullableNumber(key: String): Double? =
        if (isNull(key)) null else getDouble(key).takeIf(Double::isFinite)

    private const val ASSET_NAME = "manual-catalog-v2.json"
}

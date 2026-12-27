package com.propresets.camera.profiles.data.transfer

import com.propresets.camera.profiles.model.*
import org.json.JSONArray
import org.json.JSONObject

internal object CaptureVariantCodec {
    // Room emits the full catalog when favorites change. Reuse immutable decoded annotations.
    private val annotationCache = object : LinkedHashMap<String, List<CaptureVariant>>(2048, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<CaptureVariant>>?): Boolean = size > 2048
    }

    fun decodeAnnotation(json: String): List<CaptureVariant> = synchronized(annotationCache) {
        annotationCache[json] ?: decode(JSONArray(json)).also { annotationCache[json] = it }
    }

    fun encode(variants: List<CaptureVariant>): JSONArray = JSONArray().apply {
        variants.forEach { variant ->
            put(JSONObject().put("id", variant.id).put("name", variant.name)
                .put("condition", variant.condition).put("caution", variant.caution)
                .put("referenceAperture", variant.referenceAperture ?: JSONObject.NULL)
                .put("referenceEv100", variant.referenceEv100 ?: JSONObject.NULL)
                .put("requiredNdStops", variant.requiredNdStops ?: JSONObject.NULL)
                .put("solarFilterRequired", variant.solarFilterRequired)
                .put("conditionsStructured", variant.conditionsJson?.let(::JSONObject) ?: JSONObject.NULL)
                .put("unknownPolicy", variant.unknownPolicy ?: JSONObject.NULL)
                .put("executionPolicy", variant.executionPolicy)
                .put("capabilityStatus", variant.capabilityStatus)
                .put("evidence", variant.evidence ?: JSONObject.NULL)
                .put("parameters", JSONArray().apply {
                    variant.parameters.forEach { p ->
                        val value = when (val v = p.value) {
                            is ParameterValue.Numeric -> JSONObject().put("kind", "numeric").put("value", v.value).put("unit", v.unit)
                            is ParameterValue.NumericRange -> JSONObject().put("kind", "range").put("minimum", v.minimum).put("maximum", v.maximum).put("unit", v.unit)
                            is ParameterValue.Choice -> JSONObject().put("kind", "choice").put("code", v.code)
                            is ParameterValue.Toggle -> JSONObject().put("kind", "toggle").put("enabled", v.enabled)
                            null -> JSONObject.NULL
                        }
                        put(JSONObject().put("key", p.key).put("state", p.state.name).put("value", value))
                    }
                }))
        }
    }

    fun decode(array: JSONArray?): List<CaptureVariant> = if (array == null) emptyList() else List(array.length()) { i ->
        val v = array.getJSONObject(i)
        val parameters = v.getJSONArray("parameters")
        CaptureVariant(v.getString("id"), v.getString("name"), v.optString("condition"),
            List(parameters.length()) { j ->
                val p = parameters.getJSONObject(j)
                val raw = p.optJSONObject("value")
                val value = raw?.let {
                    when (it.getString("kind")) {
                        "numeric" -> ParameterValue.Numeric(it.getDouble("value"), it.getString("unit"))
                        "range" -> ParameterValue.NumericRange(it.getDouble("minimum"), it.getDouble("maximum"), it.getString("unit"))
                        "choice" -> ParameterValue.Choice(it.getString("code"))
                        "toggle" -> ParameterValue.Toggle(it.getBoolean("enabled"))
                        else -> error("Unknown variant parameter kind")
                    }
                }
                ProfileParameter(p.getString("key"), ParameterState.valueOf(p.getString("state")), value)
            }, v.optString("caution"), v.nullableNumber("referenceAperture"), v.nullableNumber("referenceEv100"),
            v.nullableNumber("requiredNdStops"), v.optBoolean("solarFilterRequired"),
            v.optJSONObject("conditionsStructured")?.toString(), v.nullableText("unknownPolicy"),
            v.optString("executionPolicy", "DISPLAY_ONLY"), v.optString("capabilityStatus", "UNKNOWN"), v.nullableText("evidence"))
    }.also { variants ->
        require(variants.size <= 32 && variants.map { it.id }.distinct().size == variants.size)
    }

    private fun JSONObject.nullableNumber(key: String): Double? =
        if (isNull(key)) null else getDouble(key).takeIf(Double::isFinite)
    private fun JSONObject.nullableText(key: String): String? = if (isNull(key)) null else optString(key)
}

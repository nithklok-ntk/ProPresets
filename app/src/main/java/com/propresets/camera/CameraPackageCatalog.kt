package com.propresets.camera

import android.content.res.AssetManager
import org.json.JSONArray

/** Loads the R2 inventory copied from the single checked-in JSON source at build time. */
internal object CameraPackageCatalog {
    private const val ASSET_NAME = "camera-packages.json"

    fun candidates(assets: AssetManager, manufacturer: String, brand: String): List<String> {
        if (listOf(manufacturer, brand).all(String::isBlank)) return emptyList()
        return runCatching {
            val source = assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText().removePrefix("\uFEFF") }
            val entries = JSONArray(source)
            buildList {
                for (index in 0 until entries.length()) {
                    val entry = entries.optJSONObject(index) ?: continue
                    val aliases = entry.optJSONArray("aliases") ?: JSONArray()
                    val matches = (0 until aliases.length()).any { matchesAlias(aliases.optString(it), manufacturer, brand) }
                    if (!matches) continue
                    val packages = entry.optJSONArray("paquetes") ?: JSONArray()
                    for (packageIndex in 0 until packages.length()) {
                        packages.optString(packageIndex).takeIf(String::isNotBlank)?.let(::add)
                    }
                }
            }.distinct()
        }.getOrDefault(emptyList())
    }

    fun matchesAlias(alias: String, manufacturer: String, brand: String): Boolean {
        val normalizedAlias = normalize(alias)
        return normalizedAlias.length >= 3 && listOf(manufacturer, brand).any { normalize(it).startsWith(normalizedAlias) }
    }

    fun isEligible(applicationEnabled: Boolean, activityEnabled: Boolean, activityExported: Boolean, callerPermissionGranted: Boolean): Boolean =
        applicationEnabled && activityEnabled && activityExported && callerPermissionGranted

    private fun normalize(value: String): String = value.trim().lowercase().filter(Char::isLetterOrDigit)
}

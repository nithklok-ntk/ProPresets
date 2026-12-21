package com.propresets.camera.profiles.ui

internal const val PROFILE_PREFERENCES_FILE = "profile_quality_preferences"
internal const val RECENT_PROFILES_KEY = "recent_profiles_v1"
internal const val RECENT_PROFILES_LIMIT = 210

internal fun updateRecentProfileIds(current: List<String>, viewedId: String): List<String> =
    (listOf(viewedId) + current.filterNot { it == viewedId }).take(RECENT_PROFILES_LIMIT)

/** Puts viewed entries first while preserving the catalog order for everything else. */
internal fun <T> orderProfilesByRecency(
    items: List<T>,
    idOf: (T) -> String,
    recentIds: List<String>,
): List<T> {
    val rank = recentIds.withIndex().associate { it.value to it.index }
    return items.withIndex()
        .sortedWith(compareBy({ rank[idOf(it.value)] ?: Int.MAX_VALUE }, { it.index }))
        .map { it.value }
}

package com.propresets.camera.profiles.application

import com.propresets.camera.profiles.model.ProfileQualityPriority
import com.propresets.camera.profiles.model.UserQualityPreference

/** Resolves advisory priority order only; it never chooses camera values or authorizes actions. */
object ProfileQualityPriorityResolver {
    fun resolve(
        profilePriorities: List<ProfileQualityPriority>,
        preference: UserQualityPreference,
        editorialRank: List<String> = emptyList(),
        editorialPriorityConcepts: List<String> = emptyList(),
    ): List<ProfileQualityPriority> {
        val profileIntent = profilePriorities.distinct()
        val objectivePriorities = profileIntent.filterNot { it == ProfileQualityPriority.RELIABILITY }
        val editorialPriorities = editorialRank.mapNotNull(::editorialPriority)
        val objectiveConceptPriorities = editorialPriorityConcepts.mapNotNull(::editorialPriority)
        val preferencePriorities = when (preference) {
            UserQualityPreference.AUTOMATIC -> emptyList()
            UserQualityPreference.MAXIMUM_QUALITY -> listOf(
                ProfileQualityPriority.IMAGE_DETAIL,
                ProfileQualityPriority.COLOR_FIDELITY,
                ProfileQualityPriority.LOW_LIGHT,
                ProfileQualityPriority.MOTION_RENDERING,
                ProfileQualityPriority.TEMPORAL_STABILITY,
                ProfileQualityPriority.RELIABILITY,
            )
            UserQualityPreference.BALANCED -> listOf(
                ProfileQualityPriority.RELIABILITY,
                ProfileQualityPriority.PERFORMANCE,
            )
            UserQualityPreference.LIGHTWEIGHT -> listOf(
                ProfileQualityPriority.PERFORMANCE,
                ProfileQualityPriority.FILE_SIZE,
                ProfileQualityPriority.RELIABILITY,
            )
        }
        return (objectiveConceptPriorities + editorialPriorities + objectivePriorities + preferencePriorities).distinct()
    }

    private fun editorialPriority(concept: String): ProfileQualityPriority? = when (concept.lowercase()) {
        "detail", "focus", "framing", "resolution" -> ProfileQualityPriority.IMAGE_DETAIL
        "exposure", "noise", "low_light" -> ProfileQualityPriority.LOW_LIGHT
        "exposure_and_motion", "motion", "motion_intent" -> ProfileQualityPriority.MOTION_RENDERING
        "detail_or_temporal_fidelity", "temporal_fidelity" -> ProfileQualityPriority.TEMPORAL_STABILITY
        "color", "color_fidelity", "white_balance" -> ProfileQualityPriority.COLOR_FIDELITY
        "storage", "file_size" -> ProfileQualityPriority.FILE_SIZE
        "thermal_stability", "performance" -> ProfileQualityPriority.PERFORMANCE
        "reliability", "verified_compatibility" -> ProfileQualityPriority.RELIABILITY
        else -> null
    }
}

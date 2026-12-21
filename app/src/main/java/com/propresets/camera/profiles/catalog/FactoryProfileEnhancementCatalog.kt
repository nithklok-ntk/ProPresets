package com.propresets.camera.profiles.catalog

import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileCategoryIds
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.UserQualityPreference

/** Editorial guidance imported from the validated F6V package. It never asserts OEM capability or authorizes camera actions. */
data class EditorialProfileGuidance(
    val profileId: String, val name: String, val origin: String, val objective: String, val strategy: String,
    val conditions: List<String>, val recommendations: List<EditorialRecommendation>,
    val priorityConcepts: List<String>, val fallback: String, val referenceGuidance: String,
    val preferenceRanks: Map<UserQualityPreference, List<String>>,
    val modality: ProfileModality, val captureType: ProfileCaptureType, val categoryId: String,
    val preferredFacing: ProfileCameraFacing, val requiredFacing: ProfileCameraFacing?,
)

sealed interface EditorialRecommendation {
    val key: String
    data class NumericRange(override val key: String, val minimum: Double, val maximum: Double, val unit: String) : EditorialRecommendation
    data class Choices(override val key: String, val values: List<String>) : EditorialRecommendation
    data class Guidance(override val key: String, val value: String) : EditorialRecommendation
}

object FactoryProfileEnhancementCatalog {
    val profiles: Map<String, EditorialProfileGuidance> = listOf(FactoryProfileEnhancementCatalogPart00.rows, FactoryProfileEnhancementCatalogPart01.rows, FactoryProfileEnhancementCatalogPart02.rows, FactoryProfileEnhancementCatalogPart03.rows, FactoryProfileEnhancementCatalogPart04.rows, FactoryProfileEnhancementCatalogPart05.rows, FactoryProfileEnhancementCatalogPart06.rows, FactoryProfileEnhancementCatalogPart07.rows, FactoryProfileEnhancementCatalogPart08.rows, FactoryProfileEnhancementCatalogPart09.rows, FactoryProfileEnhancementCatalogPart10.rows, FactoryProfileEnhancementCatalogPart11.rows, FactoryProfileEnhancementCatalogPart12.rows, FactoryProfileEnhancementCatalogPart13.rows, FactoryProfileEnhancementCatalogPart14.rows, FactoryProfileEnhancementCatalogPart15.rows, FactoryProfileEnhancementCatalogPart16.rows, FactoryProfileEnhancementCatalogPart17.rows).flatten()
        .associateBy(EditorialProfileGuidance::profileId)

    fun newFactoryProfiles(): List<com.propresets.camera.profiles.model.PhotoProfile> = profiles.values
        .filter { it.origin == "approved_expansion_48" }
        .mapIndexed(::toFactoryProfile)

    private fun toFactoryProfile(index: Int, guidance: EditorialProfileGuidance) =
        com.propresets.camera.profiles.model.PhotoProfile(
            id = guidance.profileId, name = guidance.name,
            categoryId = guidance.categoryId, description = guidance.objective, intent = guidance.objective,
            recommendedConditions = guidance.conditions,
            warnings = listOf("Guía editorial orientativa; no está calibrada ni confirma compatibilidad de cámara."),
            tripodRecommendation = null,
            lensRecommendation = (guidance.recommendations.firstOrNull { it.key == "lens" } as? EditorialRecommendation.Choices)?.values?.firstOrNull(),
            adaptationRules = listOf(guidance.referenceGuidance, guidance.fallback), parameters = emptyList(),
            isFactory = true, factoryVersion = 1, derivedFromFactoryId = null, isFavorite = false, sortOrder = index,
            createdAtEpochMillis = 0L, updatedAtEpochMillis = 0L, modality = guidance.modality, captureType = guidance.captureType,
            tags = buildSet {
                add(when (guidance.categoryId) { ProfileCategoryIds.ASTROPHOTOGRAPHY -> "astro"; ProfileCategoryIds.NATURE -> "nature"; ProfileCategoryIds.MACRO -> "macro"; else -> "general" })
                if (guidance.priorityConcepts.any { it.contains("motion", ignoreCase = true) }) add("movement")
                add("editorial-expansion")
            }.toList(),
            preferredCameraFacing = guidance.preferredFacing, requiredCameraFacing = guidance.requiredFacing,
            compatibleCameraFacings = setOf(guidance.requiredFacing ?: guidance.preferredFacing),
        )
}

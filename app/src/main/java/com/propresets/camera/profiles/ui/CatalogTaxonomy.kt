package com.propresets.camera.profiles.ui

import com.propresets.camera.R
import com.propresets.camera.profiles.model.ProfileCategoryIds
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.PhotoProfile

/** Display-only categories from the V2 catalog, with legacy fallbacks for custom profiles. */
internal enum class CatalogMainCategory(val id: String, val label: Int, val icon: String) {
    NATURE("nature-landscapes", R.string.catalog_main_nature, "△"),
    ASTRONOMY("astronomy", R.string.catalog_main_astronomy, "✦"),
    CITY("city-architecture", R.string.catalog_main_urban, "▥"),
    PEOPLE("people-pets", R.string.catalog_main_people, "●"),
    VEHICLES("vehicles-travel", R.string.catalog_main_travel, "↗"),
    MACRO("macro-details", R.string.catalog_main_macro, "✿"),
    CREATIVE("creative-effects", R.string.catalog_main_creative, "✧"),
    EVERYDAY("everyday-professional", R.string.catalog_main_everyday, "▤"),
}

internal fun PhotoProfile.mainCatalogCategory(): CatalogMainCategory {
    val normalized = tags.mapTo(hashSetOf()) { it.lowercase() }
    fun has(vararg values: String) = normalized.any(values::contains)
    return when {
        categoryId == "naturaleza-paisajes" -> CatalogMainCategory.NATURE
        categoryId == "astronomia" -> CatalogMainCategory.ASTRONOMY
        categoryId == "ciudad-arquitectura" -> CatalogMainCategory.CITY
        categoryId == "personas-mascotas" -> CatalogMainCategory.PEOPLE
        categoryId == "vehiculos-viajes" -> CatalogMainCategory.VEHICLES
        categoryId == "macro-detalles" -> CatalogMainCategory.MACRO
        categoryId == "creatividad-efectos" -> CatalogMainCategory.CREATIVE
        categoryId == "cotidiano-profesional" -> CatalogMainCategory.EVERYDAY
        categoryId == ProfileCategoryIds.ASTROPHOTOGRAPHY || has("astro", "astronomy", "space", "stars", "planets", "moon") -> CatalogMainCategory.ASTRONOMY
        has("city", "architecture", "urban", "interior") -> CatalogMainCategory.CITY
        has("portrait", "selfie", "group", "people", "person", "pet", "pets", "dog", "cat") || normalized.any { it.startsWith("front-") } -> CatalogMainCategory.PEOPLE
        has("vehicle", "vehicles", "car", "cars", "motorcycle", "automotive", "transport", "road", "travel") -> CatalogMainCategory.VEHICLES
        categoryId == ProfileCategoryIds.MACRO || has("macro", "detail", "texture", "flower", "insect", "food-product") -> CatalogMainCategory.MACRO
        has("creative-effects", "specialized", "cinematic", "long-exposure", "light-trails", "backlit") -> CatalogMainCategory.CREATIVE
        categoryId == ProfileCategoryIds.NATURE || has("nature", "landscape", "weather", "water", "sunset", "forest", "wildlife", "animal", "fauna") -> CatalogMainCategory.NATURE
        else -> CatalogMainCategory.EVERYDAY
    }
}

/** `ALL` is an unfiltered view and must retain profiles restricted to either camera. */
internal fun PhotoProfile.matchesCameraFacingFilter(filter: String): Boolean = when (filter.uppercase()) {
    "ALL", "" -> true
    "FRONT" -> ProfileCameraFacing.ANY in compatibleCameraFacings || ProfileCameraFacing.FRONT in compatibleCameraFacings
    "REAR" -> ProfileCameraFacing.ANY in compatibleCameraFacings || ProfileCameraFacing.REAR in compatibleCameraFacings
    "ANY" -> ProfileCameraFacing.ANY in compatibleCameraFacings
    else -> compatibleCameraFacings.any { it.name.equals(filter, ignoreCase = true) }
}

internal fun catalogMainCategoriesFor(profiles: List<PhotoProfile>): List<CatalogMainCategory> {
    val present = profiles.mapTo(hashSetOf()) { it.mainCatalogCategory() }
    return CatalogMainCategory.entries.filter(present::contains)
}

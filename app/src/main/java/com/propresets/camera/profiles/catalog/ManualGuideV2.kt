package com.propresets.camera.profiles.catalog

import com.propresets.camera.profiles.model.PhotoProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ManualGuideV2Row(
    val key: String,
    val label: String,
    val recommendation: String,
    val condition: String,
    val fallback: String,
    /** Stable pointer into the structured profile parameters when a direct value exists. */
    val parameterReference: String? = null,
)

data class ManualGuideV2(
    val informationalOnly: Boolean,
    val objective: String,
    val primary: List<ManualGuideV2Row>,
    val advanced: List<ManualGuideV2Row>,
    val manufacturerOptions: List<ManualGuideV2Row>,
    val adjustment: String,
    val compatibilityNote: String,
    val cameraVariantsNote: String,
)

data class ManualCatalogV2Data(
    val profiles: List<PhotoProfile>,
    val guides: Map<String, ManualGuideV2>,
    val illustrativeImageIds: Set<String> = emptySet(),
    val subcategoryIds: Map<String, String> = emptyMap(),
    val revision: Int = 1,
    val digest: String = "",
)

/** Publishes only advisory content loaded by the manual edition's catalog provider. */
object ManualGuideV2Store {
    private val mutableGuides = MutableStateFlow<Map<String, ManualGuideV2>>(emptyMap())
    val guides: StateFlow<Map<String, ManualGuideV2>> = mutableGuides.asStateFlow()
    private val mutableIllustrativeIds = MutableStateFlow<Set<String>>(emptySet())
    val illustrativeImageIds: StateFlow<Set<String>> = mutableIllustrativeIds.asStateFlow()
    private val mutableSubcategoryIds = MutableStateFlow<Map<String, String>>(emptyMap())
    val subcategoryIds: StateFlow<Map<String, String>> = mutableSubcategoryIds.asStateFlow()

    internal fun publish(catalog: ManualCatalogV2Data) {
        mutableGuides.value = catalog.guides
        mutableIllustrativeIds.value = catalog.illustrativeImageIds
        mutableSubcategoryIds.value = catalog.subcategoryIds
    }

    fun sourceProfileId(profile: PhotoProfile): String? =
        if (profile.isFactory) profile.id else profile.derivedFromFactoryId
}

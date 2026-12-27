package com.propresets.camera.profiles.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import com.propresets.camera.profiles.model.PhotoProfile

/** Process-scoped navigation state used by both Android presentation containers. */
class CatalogUiState(
    initialVariants: Map<String, String> = emptyMap(),
    private val persistVariant: (String, String) -> Unit = { _, _ -> },
) {
    var modeName by mutableStateOf(CatalogMode.PHOTO.name)
    var query by mutableStateOf("")
    var categoryId by mutableStateOf("all")
    var subcategoryId by mutableStateOf("all")
    var scopeId by mutableStateOf("all")
    var favoritesOnly by mutableStateOf(false)
    var alphabetical by mutableStateOf(false)
    var textScale by mutableFloatStateOf(1f)
    var themeMode by mutableStateOf(AppThemeMode.DARK)
    var filtersExpanded by mutableStateOf(false)
    var cameraFacingId by mutableStateOf("ALL")
    var lensId by mutableStateOf("all")
    var selectedProfileId by mutableStateOf<String?>(null)
    private val selectedVariants = mutableStateMapOf<String, String>().apply { putAll(initialVariants) }
    private val confirmedSolarFilters = mutableStateMapOf<String, Boolean>()
    fun solarFilterConfirmed(profileId: String) = confirmedSolarFilters[profileId] == true
    fun confirmSolarFilter(profileId: String, confirmed: Boolean) { confirmedSolarFilters[profileId] = confirmed }
    fun variantId(profileId: String): String? = selectedVariants[profileId]
    internal fun restoreVariantInMemory(profileId: String, id: String?) {
        if (id == null) selectedVariants.remove(profileId) else selectedVariants[profileId] = id
    }
    fun selectVariant(profileId: String, variantId: String) {
        if (selectedVariants[profileId] == variantId) return
        selectedVariants[profileId] = variantId
        persistVariant(profileId, variantId)
    }
    var profiles by mutableStateOf<List<PhotoProfile>>(emptyList())
    var pendingProfileAction by mutableStateOf<PendingCatalogProfileAction?>(null)
    private val expandedGuideSections = mutableStateMapOf<String, Set<String>>()

    fun isGuideSectionExpanded(profileId: String, sectionId: String): Boolean =
        sectionId in expandedGuideSections[profileId].orEmpty()

    fun toggleGuideSection(profileId: String, sectionId: String) {
        val current = expandedGuideSections[profileId].orEmpty()
        expandedGuideSections[profileId] = if (sectionId in current) current - sectionId else current + sectionId
    }
}

enum class CatalogProfileAction { CREATE, EDIT, DUPLICATE, BEGIN_COMPARISON }

data class PendingCatalogProfileAction(
    val requestId: Long,
    val profileId: String,
    val action: CatalogProfileAction,
)

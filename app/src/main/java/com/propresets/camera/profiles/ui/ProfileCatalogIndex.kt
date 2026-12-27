package com.propresets.camera.profiles.ui

import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.Composable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.propresets.camera.R
import java.text.Normalizer
import java.util.Locale

private val nonSearchableEditorialTags = setOf("general", "specialized", "editorial-expansion", "v1-final")

/** Shared, precomputed catalog metadata used by the main and floating profile browsers. */
internal data class IndexedCatalogProfile(
    val profile: PhotoProfile,
    val categoryId: String,
    val subcategoryId: String?,
    val nameSearchText: String,
    val nameSearchTokens: Set<String>,
    val categorySearchText: String,
    val categorySearchTokens: Set<String>,
    val subcategorySearchText: String,
    val subcategorySearchTokens: Set<String>,
    val tagSearchTokens: Set<String>,
)

/** Same search control in both catalogs; its query and focus remain owned by each panel. */
@Composable
internal fun CatalogSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFocusChange: ((Boolean) -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val focusModifier = if (onFocusChange == null) Modifier else Modifier
        .onFocusChanged { onFocusChange?.invoke(it.isFocused) }
        .pointerInput(onFocusChange) {
            awaitEachGesture {
                awaitFirstDown(pass = PointerEventPass.Initial)
                onFocusChange?.invoke(true)
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
            }
        }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.then(focusModifier),
        placeholder = { Text(stringResource(R.string.library_search_short), maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    )
}

/** Both hosts receive the same immutable catalog snapshot. Keep only its most recent index. */
internal object SharedCatalogIndex {
    private var profiles: List<PhotoProfile>? = null
    private var subcategories: Map<String, String>? = null
    private var index: List<IndexedCatalogProfile> = emptyList()

    @Synchronized
    fun get(profiles: List<PhotoProfile>, subcategories: Map<String, String>): List<IndexedCatalogProfile> {
        if (this.profiles !== profiles || this.subcategories !== subcategories) {
            index = indexCatalogProfiles(profiles, subcategories)
            this.profiles = profiles
            this.subcategories = subcategories
        }
        return index
    }
}

internal fun indexCatalogProfiles(
    profiles: List<PhotoProfile>,
    subcategoryIds: Map<String, String>,
): List<IndexedCatalogProfile> = profiles.map { profile ->
    val subcategory = profile.subcategoryId
        ?: subcategoryIds[ManualGuideV2Store.sourceProfileId(profile) ?: profile.id]
    val category = profile.mainCatalogCategory()
    val categoryLabel = when (category) {
        CatalogMainCategory.NATURE -> "naturaleza paisajes"
        CatalogMainCategory.ASTRONOMY -> "astronomia cielo estrellas"
        CatalogMainCategory.CITY -> "ciudad arquitectura"
        CatalogMainCategory.PEOPLE -> "personas mascotas"
        CatalogMainCategory.VEHICLES -> "vehiculos viajes"
        CatalogMainCategory.MACRO -> "macro detalles"
        CatalogMainCategory.CREATIVE -> "creatividad efectos"
        CatalogMainCategory.EVERYDAY -> "cotidiano profesional"
    }
    val modalityLabel = when (profile.captureType) {
        com.propresets.camera.profiles.model.ProfileCaptureType.STILL -> "fotografia foto"
        com.propresets.camera.profiles.model.ProfileCaptureType.STANDARD_VIDEO,
        com.propresets.camera.profiles.model.ProfileCaptureType.PROFESSIONAL_VIDEO -> "video"
        com.propresets.camera.profiles.model.ProfileCaptureType.TIME_LAPSE -> "time lapse lapso temporal"
        com.propresets.camera.profiles.model.ProfileCaptureType.SLOW_MOTION -> "camara lenta slow motion"
    }
    val normalizedName = normalizeCatalogSearch(profile.name)
    val normalizedCategory = normalizeCatalogSearch("$categoryLabel $modalityLabel")
    val normalizedSubcategory = normalizeCatalogSearch(subcategory.orEmpty())
    IndexedCatalogProfile(
        profile = profile,
        categoryId = category.id,
        subcategoryId = subcategory,
        nameSearchText = normalizedName,
        nameSearchTokens = normalizedName.searchTokens(),
        // User-facing category and modality names are searchable. Internal IDs,
        // descriptions and technical recommendation prose are deliberately not.
        categorySearchText = normalizedCategory,
        categorySearchTokens = normalizedCategory.searchTokens(),
        subcategorySearchText = normalizedSubcategory,
        subcategorySearchTokens = normalizedSubcategory.searchTokens(),
        tagSearchTokens = profile.tags.asSequence()
            // These are editorial bookkeeping labels, not useful search terms.
            .filterNot(nonSearchableEditorialTags::contains)
            .flatMap { normalizeCatalogSearch(it).split(' ').asSequence() }
            .filter(String::isNotBlank)
            .toSet(),
    )
}

/** Accent-insensitive normalization used for both indexed catalog fields and each query. */
internal fun normalizeCatalogSearch(value: String): String {
    val source = if (value.any { it.code > 0x7f }) {
        Normalizer.normalize(value, Normalizer.Form.NFD)
    } else value
    val normalized = source.lowercase(Locale.ROOT)
    return buildString(normalized.length) {
        normalized.forEach { character ->
            when (Character.getType(character)) {
                Character.NON_SPACING_MARK.toInt(),
                Character.COMBINING_SPACING_MARK.toInt(),
                Character.ENCLOSING_MARK.toInt() -> Unit
                else -> if (character.isLetterOrDigit()) {
                    append(character)
                } else if (isNotEmpty() && last() != ' ') {
                    append(' ')
                }
            }
        }
        if (isNotEmpty() && last() == ' ') setLength(length - 1)
    }
}

private fun String.searchTokens(): Set<String> = split(' ').filter(String::isNotBlank).toSet()

internal data class CatalogSearchScope(val categoryId: String, val subcategoryId: String)

/** Category wheels are navigation context; a non-empty global query searches across them. */
internal fun catalogSearchScope(query: String, categoryId: String, subcategoryId: String) =
    if (query.isBlank()) CatalogSearchScope(categoryId, subcategoryId) else CatalogSearchScope("all", "all")

internal fun filterIndexedCatalog(
    indexedProfiles: List<IndexedCatalogProfile>,
    query: String,
    categoryId: String,
    subcategoryId: String,
    include: (PhotoProfile) -> Boolean = { true },
): List<PhotoProfile> {
    val normalizedQuery = normalizeCatalogSearch(query)
    val queryTokens = normalizedQuery.split(' ').filter { it.length >= 2 }
    if (normalizedQuery.isNotBlank() && queryTokens.isEmpty()) return emptyList()
    return indexedProfiles.mapIndexedNotNull { originalIndex, indexed ->
        if ((categoryId != "all" && indexed.categoryId != categoryId) ||
            (subcategoryId != "all" && indexed.subcategoryId != subcategoryId) ||
            !include(indexed.profile)
        ) return@mapIndexedNotNull null

        val score = when {
            queryTokens.isEmpty() -> 0
            indexed.nameSearchText == normalizedQuery -> 1_000
            indexed.nameSearchText.startsWith(normalizedQuery) -> 800
            queryTokens.all { term -> indexed.nameSearchTokens.any { it.startsWith(term) } } -> 700
            normalizedQuery.length >= 3 && indexed.nameSearchText.contains(normalizedQuery) -> 600
            categoryMatches(indexed, queryTokens) || subcategoryMatches(indexed, queryTokens) -> 300
            queryTokens.all { term -> indexed.tagSearchTokens.any { it == term || it.startsWith(term) } } -> 200
            else -> return@mapIndexedNotNull null
        }
        RankedCatalogResult(indexed.profile, score, originalIndex)
    }.sortedWith(compareByDescending<RankedCatalogResult> { it.score }.thenBy { it.originalIndex })
        .map(RankedCatalogResult::profile)
}

private data class RankedCatalogResult(val profile: PhotoProfile, val score: Int, val originalIndex: Int)

private fun categoryMatches(indexed: IndexedCatalogProfile, queryTokens: List<String>): Boolean {
    // The broad "personas y mascotas" bucket must not make every selfie match
    // a pet query. Permit the category to help rank profiles with direct pet
    // evidence in their name or relevant tags (for example "Mascotas" video).
    if (indexed.categoryId == CatalogMainCategory.PEOPLE.id && "mascotas" in queryTokens) {
        val hasPetEvidence = indexed.nameSearchTokens.any { it.startsWith("mascota") } ||
            indexed.tagSearchTokens.any { it.startsWith("mascota") }
        if (!hasPetEvidence) return false
    }
    return queryTokens.all { term -> indexed.categorySearchTokens.any { it == term || it.startsWith(term) } }
}

private fun subcategoryMatches(indexed: IndexedCatalogProfile, queryTokens: List<String>): Boolean {
    return indexed.subcategorySearchTokens.isNotEmpty() && queryTokens.all { term ->
        indexed.subcategorySearchTokens.any { it == term || it.startsWith(term) }
    }
}

/** The same favorite filter control is used by the full and floating profile catalogs. */
@Composable
internal fun CatalogFavoritesButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(
        if (selected) R.string.library_filter_favorites_clear else R.string.library_filter_favorites_show,
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = description
            this.selected = selected
            role = Role.Button
            onClick(label = description) {
                onClick()
                true
            }
        },
        label = {
            Text(
                if (selected) "♥" else "♡",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        },
    )
}

/** Identical advanced-filter actions for the main catalog and the compact floating catalog. */
@Composable
internal fun CatalogAdvancedFilters(
    cameraFacing: String,
    onCameraFacingChange: (String) -> Unit,
    lens: String,
    lensLabel: @Composable (String) -> String,
    onLensChange: (String) -> Unit,
    scope: String,
    onScopeChange: (String) -> Unit,
    alphabetical: Boolean,
    onRecommendedSort: () -> Unit,
    onNameSort: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.library_camera_filter), style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = onReset) { Text(stringResource(R.string.filters_reset), maxLines = 1, softWrap = false) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL" to R.string.camera_facing_all, "REAR" to R.string.camera_facing_rear, "FRONT" to R.string.camera_facing_front)
                .forEach { (value, label) ->
                    FilterChip(selected = cameraFacing == value, onClick = { onCameraFacingChange(value) }, label = { Text(stringResource(label)) })
                }
        }
        Text(stringResource(R.string.library_lens_recommended), style = MaterialTheme.typography.labelSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all", "main", "ultra-wide", "telephoto", "macro").forEach { value ->
                FilterChip(selected = lens == value, onClick = { onLensChange(value) }, label = {
                    Text(if (value == "all") stringResource(R.string.camera_lens_all) else lensLabel(value))
                })
            }
        }
        Text(stringResource(R.string.library_scope_title), style = MaterialTheme.typography.labelSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to R.string.library_scope_all, "custom" to R.string.library_scope_custom)
                .forEach { (value, label) ->
                    FilterChip(selected = scope == value, onClick = { onScopeChange(value) }, label = { Text(stringResource(label)) })
                }
        }
        Text(stringResource(R.string.library_sort_title), style = MaterialTheme.typography.labelSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = !alphabetical, onClick = onRecommendedSort, label = { Text(stringResource(R.string.library_sort_recommended)) })
            FilterChip(selected = alphabetical, onClick = onNameSort, label = { Text(stringResource(R.string.library_sort_name)) })
        }
    }
}

/** Catalog lens filters describe recommended phone-camera lenses, never camera facing. */
internal fun profileMatchesRecommendedLens(profile: PhotoProfile, lensId: String): Boolean {
    if (lensId == "all") return true
    val recommendations = buildList {
        profile.lensRecommendation?.let(::add)
        profile.accessories.mapNotNullTo(this) { it.recommendedPhoneLens.takeIf(String::isNotBlank) }
    }
    return recommendations.any { lensId in recommendedLensIds(it) }
}

internal fun hasRecommendedPhoneLens(profile: PhotoProfile): Boolean =
    displayableLensRecommendation(profile) != null ||
        profile.accessories.any { recommendedLensIds(it.recommendedPhoneLens).isNotEmpty() }

internal fun displayableLensRecommendation(profile: PhotoProfile): String? =
    profile.lensRecommendation?.takeIf { recommendedLensIds(it).isNotEmpty() }

internal fun recommendedLensIds(value: String): Set<String> = value
    .split('|', ',', ';', '/')
    .mapNotNull { token ->
        when (token.trim().lowercase().replace('_', '-').replace(' ', '-')) {
            "main", "main-camera", "principal", "principal-1x", "1x" -> "main"
            "wide", "ultra-wide", "ultrawide", "ultra-gran-angular" -> "ultra-wide"
            "telephoto", "tele", "teleobjetivo" -> "telephoto"
            "macro", "macro-lens" -> "macro"
            else -> null // camera-facing metadata such as front-available is not a lens
        }
    }
    .toSet()


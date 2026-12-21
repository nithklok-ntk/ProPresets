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

/** Shared, precomputed catalog metadata used by the main and floating profile browsers. */
internal data class IndexedCatalogProfile(
    val profile: PhotoProfile,
    val categoryId: String,
    val subcategoryId: String?,
    val searchText: String,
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

internal fun indexCatalogProfiles(
    profiles: List<PhotoProfile>,
    subcategoryIds: Map<String, String>,
): List<IndexedCatalogProfile> = profiles.map { profile ->
    val searchText = buildString {
        append(profile.name).append(' ').append(profile.description).append(' ')
        append(profile.categoryId).append(' ').append(profile.modality.name).append(' ')
        append(profile.captureType.name).append(' ').append(profile.intent).append(' ')
        append(profile.subcategoryId.orEmpty()).append(' ')
        profile.accessories.forEach { accessory ->
            append(accessory.name).append(' ').append(accessory.brand).append(' ')
            append(accessory.model).append(' ').append(accessory.typeCode).append(' ')
            append(accessory.observations).append(' ')
        }
        profile.tags.forEach { append(it).append(' ') }
        profile.recommendedConditions.forEach { append(it).append(' ') }
    }.lowercase()
    IndexedCatalogProfile(
        profile = profile,
        categoryId = profile.mainCatalogCategory().id,
        subcategoryId = profile.subcategoryId
            ?: subcategoryIds[ManualGuideV2Store.sourceProfileId(profile) ?: profile.id],
        searchText = searchText,
    )
}

internal fun filterIndexedCatalog(
    indexedProfiles: List<IndexedCatalogProfile>,
    query: String,
    categoryId: String,
    subcategoryId: String,
    include: (PhotoProfile) -> Boolean = { true },
): List<PhotoProfile> {
    val needle = query.trim().lowercase()
    return indexedProfiles.asSequence()
        .filter { indexed ->
            (categoryId == "all" || indexed.categoryId == categoryId) &&
                (subcategoryId == "all" || indexed.subcategoryId == subcategoryId) &&
                (needle.isBlank() || indexed.searchText.contains(needle)) &&
                include(indexed.profile)
        }
        .map(IndexedCatalogProfile::profile)
        .toList()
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


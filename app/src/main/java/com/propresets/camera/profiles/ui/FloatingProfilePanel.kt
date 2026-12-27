package com.propresets.camera.profiles.ui

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.foundation.Image

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.layout.ContentScale
import androidx.core.content.edit
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.propresets.camera.FloatingPanelAction
import com.propresets.camera.FloatingPanelMode
import com.propresets.camera.FloatingPanelTransitions
import com.propresets.camera.R
import com.propresets.camera.profiles.ProfileRepository
import com.propresets.camera.profiles.CameraLaunchContext
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameterKeys
import kotlinx.coroutines.flow.collect
import java.util.UUID

private enum class FloatingMode(val label: Int) {
    PHOTO(R.string.catalog_photo),
    VIDEO(R.string.catalog_video),
    SLOW_MOTION(R.string.capture_slow_motion),
    TIME_LAPSE(R.string.catalog_time_lapse),
}

private const val OVERLAY_SELECTED_PROFILE_ID = "floating_selected_profile_id"

@Composable
fun FloatingProfilePanel(
    repository: ProfileRepository,
    showManualRecommendations: Boolean,
    initialContext: CameraLaunchContext?,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onLayoutChange: (Float, Float, Float, Float) -> Unit,
    onLockChange: (Boolean) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onResetPosition: () -> Unit,
    panelWidth: Dp,
    panelMaxHeight: Dp,
    initialWidthScale: Float,
    initialHeightScale: Float,
    initialOpacity: Float,
    initialScale: Float,
    initiallyLocked: Boolean,
) {
    val context = LocalContext.current
    val overlayPreferences = remember(context) { context.getSharedPreferences("manual_floating_menu", 0) }
    val profilePreferences = remember(context) { context.getSharedPreferences("profile_quality_preferences", 0) }
    val sharedCatalogState = (context.applicationContext as com.propresets.camera.ProPresetsApplication).catalogUiState
    var recentIds by rememberSaveable(context) {
        mutableStateOf(profilePreferences.getString(RECENT_PROFILES_KEY, "").orEmpty().split('|').filter(String::isNotBlank).distinct())
    }
    val application = context.applicationContext as com.propresets.camera.ProPresetsApplication
    val profiles by application.catalogProfiles.collectAsState()
    val requestId = initialContext?.requestId.orEmpty()
    var modeName by rememberSaveable(requestId) { mutableStateOf(initialContext?.modeId ?: FloatingMode.PHOTO.name) }
    var query by rememberSaveable(requestId) { mutableStateOf(initialContext?.filters?.query.orEmpty()) }
    var scopeFilter by rememberSaveable(requestId) { mutableStateOf(initialContext?.filters?.scopeId?.takeIf { it == "custom" } ?: "all") }
    var favoritesOnly by rememberSaveable(requestId) { mutableStateOf(initialContext?.filters?.favoritesOnly ?: false) }
    var category by rememberSaveable(requestId) { mutableStateOf(initialContext?.categoryId ?: "all") }
    var subcategory by rememberSaveable(requestId) { mutableStateOf(initialContext?.subcategoryId ?: "all") }
    var facingFilter by rememberSaveable(requestId) { mutableStateOf(initialContext?.filters?.cameraFacingId ?: "ALL") }
    var lensFilter by rememberSaveable(requestId) { mutableStateOf(initialContext?.filters?.lensId ?: "all") }
    var alphabetical by rememberSaveable(requestId) { mutableStateOf(initialContext?.filters?.alphabetical ?: false) }
    var selectedId by rememberSaveable(requestId) { mutableStateOf(initialContext?.profileId) }
    var floatingEditorProfile by remember(requestId) { mutableStateOf<PhotoProfile?>(null) }
    var comparisonSelectionMode by remember(requestId) { mutableStateOf(false) }
    var comparisonOpen by remember(requestId) { mutableStateOf(false) }
    var comparisonProfileIds by remember(requestId) { mutableStateOf(emptyList<String>()) }
    val profileCopyNameTemplate = stringResource(R.string.profile_copy_name)
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var widthScale by rememberSaveable { mutableFloatStateOf(initialWidthScale) }
    var heightScale by rememberSaveable { mutableFloatStateOf(initialHeightScale) }
    var opacity by rememberSaveable { mutableFloatStateOf(initialOpacity) }
    var scale by rememberSaveable { mutableFloatStateOf(initialScale) }
    var dragLocked by rememberSaveable { mutableStateOf(initiallyLocked) }
    val scope = rememberCoroutineScope()
    val mode = FloatingMode.entries.firstOrNull { it.name == modeName } ?: FloatingMode.PHOTO
    val modeProfiles = remember(profiles, mode) { profiles.filter { it.matches(mode) } }
    val modeFacingProfiles = remember(modeProfiles, facingFilter) {
        modeProfiles.filter { it.matchesCameraFacingFilter(facingFilter) }
    }
    val subcategoryIds by ManualGuideV2Store.subcategoryIds.collectAsState()
    val indexedCatalog by produceState(
        initialValue = emptyList(),
        key1 = profiles,
        key2 = subcategoryIds,
    ) {
        value = withContext(Dispatchers.Default) { SharedCatalogIndex.get(profiles, subcategoryIds) }
    }
    val categories = remember(modeFacingProfiles) { catalogMainCategoriesFor(modeFacingProfiles) }
    LaunchedEffect(categories, profiles.isNotEmpty()) {
        if (profiles.isEmpty()) return@LaunchedEffect
        if (category != "all" && categories.none { it.id == category }) {
            category = "all"
            subcategory = "all"
        }
    }
    val subcategories = remember(modeFacingProfiles, category, subcategoryIds) {
        modeFacingProfiles
            .filter { category == "all" || it.mainCatalogCategory().id == category }
            .mapNotNull { subcategoryIds[ManualGuideV2Store.sourceProfileId(it) ?: it.id] }
            .distinct()
            .sorted()
    }
    LaunchedEffect(subcategories, profiles.isNotEmpty(), subcategoryIds) {
        if (profiles.isEmpty() || subcategoryIds.isEmpty()) return@LaunchedEffect
        if (subcategory != "all" && subcategory !in subcategories) subcategory = "all"
    }
    val needle = remember(query) { query.trim() }
    val searchScope = catalogSearchScope(needle, category, subcategory)
    val matching = remember(indexedCatalog, mode, searchScope, scopeFilter, favoritesOnly, facingFilter, lensFilter, needle) {
        filterIndexedCatalog(indexedCatalog, needle, searchScope.categoryId, searchScope.subcategoryId) { profile ->
            profile.matches(mode) &&
                (scopeFilter != "custom" || !profile.isFactory) &&
                profile.matchesCameraFacingFilter(facingFilter) &&
                profileMatchesRecommendedLens(profile, lensFilter) &&
                (!favoritesOnly || profile.isFavorite)
        }
    }
    val visible = remember(matching, alphabetical, query) {
        if (alphabetical && query.isBlank()) matching.sortedBy { it.name.lowercase() } else matching
    }
    val visibleIds = remember(visible) { visible.map(PhotoProfile::id) }
    LaunchedEffect(visibleIds) {
        if (visibleIds.isEmpty()) return@LaunchedEffect
        if (selectedId !in visibleIds) selectedId = visibleIds.firstOrNull()
    }
    val selected = visible.firstOrNull { it.id == selectedId } ?: visible.firstOrNull()
    LaunchedEffect(selected?.id) {
        selected?.id?.let { overlayPreferences.edit { putString(OVERLAY_SELECTED_PROFILE_ID, it) } }
    }
    val closePanelDescription = stringResource(R.string.overlay_close_panel)
    val filtersDescription = stringResource(R.string.overlay_filters)
    val resizeDescription = stringResource(R.string.overlay_resize)
    val settingsDescription = stringResource(R.string.overlay_settings)
    val minimizeDescription = stringResource(R.string.overlay_minimize)
    val movePanelDescription = stringResource(R.string.overlay_move_panel)

    val density = LocalDensity.current
    val latestWidthScale = rememberUpdatedState(widthScale)
    val latestHeightScale = rememberUpdatedState(heightScale)
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale)) {
    ProPresetsTheme(mode = sharedCatalogState.themeMode) {
        Surface(
            modifier = Modifier.width(panelWidth * widthScale),
            shape = RoundedCornerShape(17.dp),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, V21Glass.edge),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
        ) {
            Box(
                Modifier
                    .background(Brush.linearGradient(listOf(LocalGlassAppearance.current.surface, LocalGlassAppearance.current.background))),
            ) {
                Column(
                    Modifier
                        .heightIn(max = panelMaxHeight * heightScale)
                        .fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.pro_presets_logo),
                            contentDescription = stringResource(R.string.brand_name),
                            modifier = Modifier.padding(start = 8.dp).size(34.dp),
                            contentScale = ContentScale.Fit,
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { settingsExpanded = !settingsExpanded }, modifier = Modifier.semantics { contentDescription = settingsDescription }) { Text("⚙") }
                        IconButton(onClick = onMinimize, modifier = Modifier.semantics { contentDescription = minimizeDescription }) { Text("−") }
                        Box(
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    if (!dragLocked) {
                                        change.consume()
                                        onDrag(dragAmount.x, dragAmount.y)
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⠿", color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { contentDescription = movePanelDescription })
                        }
                        IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = closePanelDescription }) {
                            Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    when {
                        floatingEditorProfile != null -> ProfileEditorScreen(
                            profile = requireNotNull(floatingEditorProfile),
                            catalogProfiles = profiles,
                            onCancel = { floatingEditorProfile = null },
                            onSave = { changed ->
                                val previous = floatingEditorProfile
                                val saved = runCatching { repository.saveCustomProfile(changed) }.isSuccess
                                if (saved) {
                                    if (previous?.customArtworkKey != changed.customArtworkKey) {
                                        ProfileArtworkFiles.deleteIfUnreferenced(context, previous?.customArtworkKey, profiles, changed.id)
                                    }
                                    floatingEditorProfile = null
                                    modeName = when (changed.captureType) {
                                        ProfileCaptureType.TIME_LAPSE -> FloatingMode.TIME_LAPSE.name
                                        ProfileCaptureType.SLOW_MOTION -> FloatingMode.SLOW_MOTION.name
                                        else -> if (changed.modality == ProfileModality.VIDEO) FloatingMode.VIDEO.name else FloatingMode.PHOTO.name
                                    }
                                    query = ""
                                    scopeFilter = "all"
                                    favoritesOnly = false
                                    category = "all"
                                    subcategory = "all"
                                    facingFilter = "ALL"
                                    lensFilter = "all"
                                    alphabetical = false
                                    selectedId = changed.id
                                }
                                saved
                            },
                            onDelete = { profileId ->
                                val oldArtworkKey = floatingEditorProfile?.customArtworkKey
                                val deleted = runCatching { repository.deleteCustomProfile(profileId) }.getOrDefault(false)
                                if (deleted) {
                                    ProfileArtworkFiles.deleteIfUnreferenced(context, oldArtworkKey, profiles, profileId)
                                    recentIds = recentIds.filterNot { it == profileId }
                                    profilePreferences.edit { putString(RECENT_PROFILES_KEY, recentIds.joinToString("|")) }
                                    if (selectedId == profileId) selectedId = null
                                    floatingEditorProfile = null
                                    onSearchFocusChange(false)
                                }
                                deleted
                            },
                            allowDelete = profiles.any { it.id == floatingEditorProfile?.id && !it.isFactory },
                            inlineDeleteConfirmation = true,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        comparisonOpen -> ProfileComparisonScreen(
                            profiles = comparisonProfileIds.take(2).mapNotNull { id -> profiles.firstOrNull { it.id == id } },
                            allProfiles = profiles,
                            catalogUiState = sharedCatalogState,
                            onReplaceProfile = { slot, profileId ->
                                val next = comparisonProfileIds.toMutableList()
                                if (slot in next.indices && profileId !in next.filterIndexed { index, _ -> index != slot }) {
                                    next[slot] = profileId
                                    comparisonProfileIds = next
                                }
                            },
                            onBack = { comparisonOpen = false; comparisonSelectionMode = true },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        else -> Column(
                            Modifier.weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 9.dp, vertical = 8.dp)
                                .padding(bottom = 44.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                        if (settingsExpanded) {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.overlay_appearance), style = MaterialTheme.typography.titleSmall)
                                    ManualTextScaleControl(
                                        value = scale,
                                        compact = true,
                                        titleResource = R.string.overlay_scale,
                                        onValueChange = {
                                            scale = it
                                            onLayoutChange(widthScale, heightScale, opacity, scale)
                                        },
                                    )
                                    Text(stringResource(R.string.overlay_opacity), style = MaterialTheme.typography.labelSmall)
                                    Slider(opacity, onValueChange = {
                                        opacity = it
                                        onLayoutChange(widthScale, heightScale, opacity, scale)
                                    }, valueRange = 0.55f..1f)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(stringResource(R.string.overlay_lock_position), style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = dragLocked, onCheckedChange = {
                                            dragLocked = it
                                            onLockChange(it)
                                        })
                                    }
                                    TextButton(onClick = onResetPosition) { Text(stringResource(R.string.overlay_reset_position)) }
                                }
                            }
                        }
                        V21ModeSelector(FloatingMode.entries.map { item ->
                            V21ModeOption(stringResource(item.label), item == mode) {
                                modeName = item.name
                                category = "all"
                                subcategory = "all"
                                selectedId = null
                            }
                        })
                        Text(
                            stringResource(R.string.catalog_category_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        V21FilterWheel(
                            options = listOf(V21WheelOption("all", stringResource(R.string.category_all), isAll = true)) +
                                categories.map { V21WheelOption(it.id, stringResource(it.label)) },
                            selectedKey = category,
                            onSelect = {
                                if (category != it) {
                                    category = it
                                    subcategory = "all"
                                    selectedId = null
                                }
                            },
                            accessibilityLabel = stringResource(R.string.catalog_category_title),
                        )
                        Text(
                            stringResource(R.string.catalog_subcategory_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        V21FilterWheel(
                            options = listOf(V21WheelOption("all", stringResource(R.string.subcategory_any), isAll = true)) +
                                subcategories.map { V21WheelOption(it, subcategoryLabel(it)) },
                            selectedKey = subcategory,
                            onSelect = {
                                if (subcategory != it) {
                                    subcategory = it
                                    selectedId = null
                                }
                            },
                            accessibilityLabel = stringResource(R.string.catalog_subcategory_title),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            CatalogSearchField(
                                query = query,
                                onQueryChange = { query = it },
                                modifier = Modifier.weight(1f),
                                onFocusChange = onSearchFocusChange,
                            )
                            FilterChip(
                                selected = filtersExpanded,
                                onClick = { filtersExpanded = !filtersExpanded },
                                label = { Text(stringResource(R.string.library_filters)) },
                                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = filtersDescription },
                            )
                            CatalogFavoritesButton(
                                selected = favoritesOnly,
                                onClick = { favoritesOnly = !favoritesOnly },
                            )
                        }
                        if (filtersExpanded) {
                            CatalogAdvancedFilters(
                                cameraFacing = facingFilter,
                                onCameraFacingChange = { facingFilter = it },
                                lens = lensFilter,
                                lensLabel = { lens -> lensLabel(lens)?.let { stringResource(it) } ?: humanizeFilterLabel(lens) },
                                onLensChange = { lensFilter = it },
                                scope = scopeFilter,
                                onScopeChange = { scopeFilter = it },
                                alphabetical = alphabetical,
                                onRecommendedSort = { alphabetical = false },
                                onNameSort = { alphabetical = !alphabetical },
                                onReset = {
                                    query = ""; category = "all"; subcategory = "all"; scopeFilter = "all"; favoritesOnly = false
                                    facingFilter = "ALL"; lensFilter = "all"; alphabetical = false; selectedId = null
                                },
                            )
                        }
                        Text(stringResource(R.string.overlay_profiles_count, visible.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (visible.isEmpty()) {
                            Text(stringResource(R.string.library_empty), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodySmall)
                        } else {
                            FloatingV21ProfileCoverflow(
                                    profiles = visible,
                                    selectedProfileId = selected?.id,
                                    onProfileSelected = { profileId ->
                                        selectedId = profileId
                                        overlayPreferences.edit { putString(OVERLAY_SELECTED_PROFILE_ID, profileId) }
                                        val updatedRecentIds = updateRecentProfileIds(recentIds, profileId)
                                        recentIds = updatedRecentIds
                                        profilePreferences.edit { putString(RECENT_PROFILES_KEY, updatedRecentIds.joinToString("|")) }
                                    },
                                    onFavorite = { profile -> scope.launch { repository.setFavorite(profile.id, !profile.isFavorite) } },
                                    modifier = Modifier.fillMaxWidth(),
                            )
                            selected?.let { profile ->
                                Text(profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.overlay_recommended_values), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                if (showManualRecommendations) {
                                    ManualProfileRecommendations(profile, compact = true)
                                } else {
                                    profile.parameters.forEach { parameter ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(stringResource(overlayParameterLabel(parameter.key)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(overlayParameterValue(parameter), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
                Box(Modifier.align(Alignment.BottomEnd), contentAlignment = Alignment.Center) {
                    val densityValue = LocalDensity.current.density
                    Surface(
                        modifier = Modifier.padding(4.dp).size(52.dp)
                            .semantics { contentDescription = resizeDescription }
                            .pointerInput(panelWidth, panelMaxHeight) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    widthScale = (latestWidthScale.value + drag.x / densityValue / panelWidth.value).coerceIn(0.75f, 1.15f)
                                    heightScale = (latestHeightScale.value + drag.y / densityValue / panelMaxHeight.value).coerceIn(0.65f, 1.15f)
                                    onLayoutChange(widthScale, heightScale, opacity, scale)
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = LocalGlassAppearance.current.surface.copy(alpha = .8f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, V21Glass.edge),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("↘", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
        }
    }
    }
}
}

@Composable
fun FloatingProfileOverlay(
    repository: ProfileRepository,
    showManualRecommendations: Boolean,
    initialContext: CameraLaunchContext?,
    onClose: () -> Unit,
    onMinimizedChange: (Boolean) -> Unit,
    onMove: (Float, Float) -> Unit,
    onLayoutChange: (Float, Float, Float, Float) -> Unit,
    onLockChange: (Boolean) -> Unit,
    onResetPosition: () -> Unit,
    panelWidth: Dp,
    panelMaxHeight: Dp,
    initialWidthScale: Float,
    initialHeightScale: Float,
    initialOpacity: Float,
    initialScale: Float,
    initiallyLocked: Boolean,
    onSearchFocusChange: (Boolean) -> Unit,
) {
    var minimized by rememberSaveable(initialContext?.requestId) { mutableStateOf(true) }
    val panelStateHolder = rememberSaveableStateHolder()
    var dragLocked by rememberSaveable { mutableStateOf(initiallyLocked) }
    LaunchedEffect(initialContext?.requestId) {
        onMinimizedChange(true)
    }
    if (minimized) {
        ProPresetsTheme(mode = (LocalContext.current.applicationContext as com.propresets.camera.ProPresetsApplication).catalogUiState.themeMode) {
            Surface(
                onClick = { minimized = false; onMinimizedChange(false) },
                modifier = Modifier.size(64.dp).pointerInput(dragLocked) {
                    detectDragGestures { change, dragAmount ->
                        if (!dragLocked) {
                            change.consume()
                            onMove(dragAmount.x, dragAmount.y)
                        }
                    }
                },
                shape = CircleShape,
                color = Color(0xF2121820),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.pro_presets_logo),
                        contentDescription = stringResource(R.string.overlay_open_panel),
                        modifier = Modifier.size(48.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
    } else {
        panelStateHolder.SaveableStateProvider("floating-profile-panel") {
        FloatingProfilePanel(
            repository = repository,
            showManualRecommendations = showManualRecommendations,
            initialContext = initialContext,
            onClose = onClose,
            onMinimize = { minimized = true; onMinimizedChange(true) },
            onDrag = onMove,
            onLayoutChange = onLayoutChange,
            onLockChange = { locked -> dragLocked = locked; onLockChange(locked) },
            onResetPosition = onResetPosition,
            panelWidth = panelWidth,
            panelMaxHeight = panelMaxHeight,
            initialWidthScale = initialWidthScale,
            initialHeightScale = initialHeightScale,
            initialOpacity = initialOpacity,
            initialScale = initialScale,
            initiallyLocked = dragLocked,
            onSearchFocusChange = onSearchFocusChange,
        )
        }
    }
}

/** Same catalog composable and process-scoped navigation used by the full Activity. */
@Composable
internal fun UnifiedFloatingCatalog(
    repository: ProfileRepository,
    state: CatalogUiState,
    panelWidth: Dp,
    panelMaxHeight: Dp,
    initialWidthScale: Float,
    initialHeightScale: Float,
    initialOpacity: Float,
    initiallyLocked: Boolean,
    initiallyCollapsed: Boolean = false,
    onMove: (Float, Float) -> Unit,
    onLayoutChange: (Float, Float, Float) -> Unit,
    onLockChange: (Boolean) -> Unit,
    onResetPosition: () -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onWindowCollapsedChange: (Boolean) -> Unit,
    onReturnToFull: () -> Unit,
    onClose: () -> Unit,
    onOpenCamera: () -> Unit,
    cameraLaunchNotice: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { context.getSharedPreferences("profile_quality_preferences", 0) }
    val profileCopyNameTemplate = stringResource(R.string.profile_copy_name)
    val recentIds = remember(context) {
        preferences.getString(RECENT_PROFILES_KEY, "").orEmpty().split('|').filter(String::isNotBlank).distinct()
    }
    var panelMode by rememberSaveable { mutableStateOf(if (initiallyCollapsed) FloatingPanelMode.MINIMIZED else FloatingPanelMode.EXPANDED) }
    val collapsed = panelMode == FloatingPanelMode.MINIMIZED
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var locked by rememberSaveable { mutableStateOf(initiallyLocked) }
    var widthScale by rememberSaveable { mutableFloatStateOf(initialWidthScale) }
    var heightScale by rememberSaveable { mutableFloatStateOf(initialHeightScale) }
    var opacity by rememberSaveable { mutableFloatStateOf(initialOpacity) }
    val latestWidth = rememberUpdatedState(widthScale)
    val latestHeight = rememberUpdatedState(heightScale)
    val systemDensity = LocalDensity.current
    val density = systemDensity.density
    var floatingEditorProfile by remember { mutableStateOf<PhotoProfile?>(null) }
    var comparisonSelectionMode by remember { mutableStateOf(false) }
    var comparisonOpen by remember { mutableStateOf(false) }
    var comparisonProfileIds by remember { mutableStateOf(emptyList<String>()) }
    val profiles = state.profiles

    if (collapsed) {
        Surface(
            onClick = { panelMode = FloatingPanelTransitions.apply(panelMode, FloatingPanelAction.TAP_MINIMIZED); onWindowCollapsedChange(false) },
            modifier = Modifier.sizeIn(minWidth = 64.dp, minHeight = 52.dp).pointerInput(locked) {
                detectDragGestures { change, drag ->
                    if (!locked) { change.consume(); onMove(drag.x, drag.y) }
                }
            },
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF2121820),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, V21Glass.edge),
        ) {
            Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.pro_presets_logo),
                    contentDescription = stringResource(R.string.overlay_open_panel),
                    modifier = Modifier.size(40.dp), contentScale = ContentScale.Fit,
                )
            }
        }
        return
    }

    val selectedMode = CatalogMode.entries.firstOrNull { it.name == state.modeName } ?: CatalogMode.PHOTO
    CompositionLocalProvider(
        LocalDensity provides Density(systemDensity.density, manualScaledFontScale(systemDensity.fontScale, state.textScale)),
    ) {
    Surface(
        modifier = Modifier.width(panelWidth * widthScale).heightIn(max = panelMaxHeight * heightScale),
        shape = RoundedCornerShape(17.dp),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, V21Glass.edge),
        shadowElevation = 12.dp,
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(LocalGlassAppearance.current.surface, LocalGlassAppearance.current.background)))) {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.pro_presets_logo),
                        contentDescription = stringResource(R.string.brand_name),
                        modifier = Modifier.padding(start = 8.dp).size(34.dp), contentScale = ContentScale.Fit,
                    )
                    Text(
                        stringResource(R.string.brand_name),
                        modifier = Modifier.weight(1f).padding(start = 6.dp),
                        color = LocalGlassAppearance.current.text,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { settingsExpanded = !settingsExpanded }) { Text("⚙") }
                    IconButton(onClick = { panelMode = FloatingPanelTransitions.apply(panelMode, FloatingPanelAction.MINIMIZE); onWindowCollapsedChange(true) }) { Text("−") }
                    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pointerInput(locked) {
                        detectDragGestures { change, drag -> if (!locked) { change.consume(); onMove(drag.x, drag.y) } }
                    }, contentAlignment = Alignment.Center) { Text("⠿", color = MaterialTheme.colorScheme.primary) }
                    IconButton(onClick = { panelMode = FloatingPanelTransitions.apply(panelMode, FloatingPanelAction.OPEN_APP); onReturnToFull() }) { Text("↗") }
                    IconButton(onClick = { panelMode = FloatingPanelTransitions.apply(panelMode, FloatingPanelAction.CLOSE); onClose() }) { Text("×") }
                }
                if (cameraLaunchNotice) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = LocalGlassAppearance.current.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Text(
                            text = stringResource(R.string.camera_open_manual_with_overlay),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (settingsExpanded) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ManualTextScaleControl(
                            value = state.textScale,
                            compact = true,
                            onValueChange = { value ->
                                state.textScale = clampManualTextScale(value)
                                preferences.edit { putFloat(MAIN_TEXT_SCALE_PREFERENCE_KEY, state.textScale) }
                            },
                        )
                        Text(stringResource(R.string.overlay_width), style = MaterialTheme.typography.labelSmall)
                        Slider(widthScale, onValueChange = { widthScale = it; onLayoutChange(widthScale, heightScale, opacity) }, valueRange = 0.75f..1.15f)
                        Text(stringResource(R.string.overlay_height), style = MaterialTheme.typography.labelSmall)
                        Slider(heightScale, onValueChange = { heightScale = it; onLayoutChange(widthScale, heightScale, opacity) }, valueRange = 0.65f..1.15f)
                        Text(stringResource(R.string.overlay_opacity), style = MaterialTheme.typography.labelSmall)
                        Slider(opacity, onValueChange = { opacity = it; onLayoutChange(widthScale, heightScale, opacity) }, valueRange = 0.55f..1f)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.overlay_lock_position), style = MaterialTheme.typography.bodySmall)
                            Switch(locked, onCheckedChange = { locked = it; onLockChange(it) })
                        }
                        TextButton(onClick = onResetPosition) { Text(stringResource(R.string.overlay_reset_position)) }
                    }
                }
                when {
                    floatingEditorProfile != null -> ProfileEditorScreen(
                        profile = requireNotNull(floatingEditorProfile),
                        catalogProfiles = state.profiles,
                        onCancel = { floatingEditorProfile = null; onSearchFocusChange(false) },
                        onSave = { changed ->
                            val previous = floatingEditorProfile
                            val saved = runCatching { repository.saveCustomProfile(changed) }.isSuccess
                            if (saved) {
                                if (previous?.customArtworkKey != changed.customArtworkKey) {
                                    ProfileArtworkFiles.deleteIfUnreferenced(context, previous?.customArtworkKey, state.profiles, changed.id)
                                }
                                floatingEditorProfile = null
                                onSearchFocusChange(false)
                                state.modeName = when (changed.captureType) {
                                    ProfileCaptureType.TIME_LAPSE -> CatalogMode.TIME_LAPSE.name
                                    ProfileCaptureType.SLOW_MOTION -> CatalogMode.SLOW_MOTION.name
                                    else -> if (changed.modality == ProfileModality.VIDEO) CatalogMode.VIDEO.name else CatalogMode.PHOTO.name
                                }
                                state.query = ""
                                state.scopeId = "all"
                                state.favoritesOnly = false
                                state.categoryId = "all"
                                state.subcategoryId = "all"
                                state.cameraFacingId = "ALL"
                                state.lensId = "all"
                                state.alphabetical = false
                                state.selectedProfileId = changed.id
                            }
                            saved
                        },
                        onDelete = { profileId ->
                            val artworkKey = floatingEditorProfile?.customArtworkKey
                            val deleted = runCatching { repository.deleteCustomProfile(profileId) }.getOrDefault(false)
                            if (deleted) {
                                ProfileArtworkFiles.deleteIfUnreferenced(context, artworkKey, state.profiles, profileId)
                                state.selectedProfileId = null
                                floatingEditorProfile = null
                                onSearchFocusChange(false)
                            }
                            deleted
                        },
                        allowDelete = state.profiles.any { it.id == floatingEditorProfile?.id && !it.isFactory },
                        inlineDeleteConfirmation = true,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    comparisonOpen -> ProfileComparisonScreen(
                        profiles = comparisonProfileIds.take(2).mapNotNull { id -> state.profiles.firstOrNull { it.id == id } },
                        allProfiles = state.profiles,
                        catalogUiState = state,
                        onReplaceProfile = { slot, profileId ->
                            val next = comparisonProfileIds.toMutableList()
                            if (slot in next.indices && profileId !in next.filterIndexed { index, _ -> index != slot }) {
                                next[slot] = profileId
                                comparisonProfileIds = next
                            }
                        },
                        onBack = { comparisonOpen = false; comparisonSelectionMode = true },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    else -> ProfileLibraryScreen(
                        profiles = state.profiles,
                        catalogMode = selectedMode,
                        onCatalogModeChange = { state.modeName = it.name },
                        modifier = Modifier.weight(1f),
                        onSelectProfile = { id -> state.selectedProfileId = id },
                        onCatalogProfileSelected = { state.selectedProfileId = it },
                        catalogUiState = state,
                        compact = true,
                        onSearchFocusChange = onSearchFocusChange,
                        onOpenCamera = { profileId -> profileId?.let { state.selectedProfileId = it }; onOpenCamera() },
                        onFavorite = { profile, favorite -> scope.launch { repository.setFavorite(profile.id, favorite) } },
                        onCreateProfile = {
                            onSearchFocusChange(true)
                            floatingEditorProfile = createManualCustomProfile(profiles.size)
                        },
                        onEditProfile = { profile ->
                            if (!profile.isFactory) {
                                onSearchFocusChange(true)
                                floatingEditorProfile = profile
                            }
                        },
                        onDuplicateProfile = { profile ->
                            onSearchFocusChange(true)
                            floatingEditorProfile = profile.duplicateAsCustom(
                                newId = newUniqueCustomProfileId(profiles),
                                newName = profileCopyNameTemplate.replace("%1\$s", profile.name),
                                nowEpochMillis = System.currentTimeMillis(),
                            )
                        },
                        comparisonSelectionMode = comparisonSelectionMode,
                        comparisonProfileIds = comparisonProfileIds.toSet(),
                        onBeginComparison = {
                            onSearchFocusChange(true)
                            comparisonProfileIds = emptyList()
                            comparisonSelectionMode = true
                            comparisonOpen = false
                        },
                        onCancelComparison = {
                            comparisonSelectionMode = false
                            comparisonProfileIds = emptyList()
                            onSearchFocusChange(false)
                        },
                        onToggleComparisonProfile = { profileId ->
                            comparisonProfileIds = when {
                                profileId in comparisonProfileIds -> comparisonProfileIds - profileId
                                comparisonProfileIds.size < 2 -> comparisonProfileIds + profileId
                                else -> comparisonProfileIds
                            }
                        },
                        onCompareSelected = {
                            if (comparisonProfileIds.size == 2) {
                                comparisonSelectionMode = false
                                comparisonOpen = true
                            }
                        },
                        onReturnToFull = onReturnToFull,
                        recentProfileIds = recentIds,
                    )
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(44.dp).pointerInput(panelWidth, panelMaxHeight) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        widthScale = (latestWidth.value + drag.x / density / panelWidth.value).coerceIn(0.75f, 1.15f)
                        heightScale = (latestHeight.value + drag.y / density / panelMaxHeight.value).coerceIn(0.65f, 1.15f)
                        onLayoutChange(widthScale, heightScale, opacity)
                    }
                }, shape = RoundedCornerShape(12.dp), color = LocalGlassAppearance.current.surface.copy(alpha = .8f),
                border = androidx.compose.foundation.BorderStroke(1.dp, V21Glass.edge),
            ) { Box(contentAlignment = Alignment.Center) { Text("↘", color = MaterialTheme.colorScheme.primary) } }
        }
    }
    }
}

private fun PhotoProfile.matches(mode: FloatingMode): Boolean = when (mode) {
    FloatingMode.PHOTO -> modality == ProfileModality.PHOTO
    FloatingMode.VIDEO -> modality == ProfileModality.VIDEO && captureType != ProfileCaptureType.TIME_LAPSE && captureType != ProfileCaptureType.SLOW_MOTION
    FloatingMode.SLOW_MOTION -> captureType == ProfileCaptureType.SLOW_MOTION
    FloatingMode.TIME_LAPSE -> captureType == ProfileCaptureType.TIME_LAPSE
}

private fun overlayParameterLabel(key: String): Int = when (key) {
    ProfileParameterKeys.ISO -> R.string.parameter_iso
    ProfileParameterKeys.SHUTTER_SPEED -> R.string.parameter_shutter
    ProfileParameterKeys.EXPOSURE_COMPENSATION -> R.string.parameter_ev
    ProfileParameterKeys.WHITE_BALANCE -> R.string.parameter_wb
    ProfileParameterKeys.FOCUS_MODE -> R.string.parameter_focus_mode
    ProfileParameterKeys.FOCUS_DISTANCE -> R.string.parameter_focus_distance
    ProfileParameterKeys.LENS -> R.string.parameter_lens
    ProfileParameterKeys.APERTURE -> R.string.parameter_aperture
    ProfileParameterKeys.VIDEO_RESOLUTION -> R.string.capability_video_resolution
    ProfileParameterKeys.CAPTURE_FPS -> R.string.parameter_capture_fps
    ProfileParameterKeys.PLAYBACK_FPS -> R.string.parameter_playback_fps
    ProfileParameterKeys.ASPECT_RATIO -> R.string.parameter_aspect_ratio
    ProfileParameterKeys.VIDEO_FORMAT -> R.string.manual_rec_format
    ProfileParameterKeys.HDR -> R.string.manual_rec_hdr
    ProfileParameterKeys.STABILIZATION -> R.string.manual_rec_stabilization
    ProfileParameterKeys.CODEC -> R.string.manual_rec_codec
    ProfileParameterKeys.BITRATE -> R.string.parameter_bitrate
    ProfileParameterKeys.BIT_DEPTH -> R.string.manual_rec_bit_depth
    ProfileParameterKeys.COLOR_SPACE -> R.string.manual_rec_color_space
    ProfileParameterKeys.LOG_PROFILE -> R.string.manual_rec_log
    ProfileParameterKeys.AUDIO -> R.string.manual_rec_audio
    ProfileParameterKeys.TIME_LAPSE_INTERVAL -> R.string.capability_time_lapse_interval
    ProfileParameterKeys.CAPTURE_DURATION -> R.string.manual_rec_duration
    ProfileParameterKeys.TIME_LAPSE_SPEED -> R.string.manual_rec_speed
    ProfileParameterKeys.ND_FILTER -> R.string.accessory_type_nd_filter
    ProfileParameterKeys.TELEPROMPTER -> R.string.parameter_teleprompter
    else -> R.string.parameter_other
}

@Composable
private fun overlayParameterValue(parameter: com.propresets.camera.profiles.model.ProfileParameter): String = when (val value = parameter.value) {
    is com.propresets.camera.profiles.model.ParameterValue.Numeric -> "${value.value} ${value.unit}"
    is com.propresets.camera.profiles.model.ParameterValue.NumericRange -> "${value.minimum}–${value.maximum} ${value.unit}"
    is com.propresets.camera.profiles.model.ParameterValue.Choice -> value.code
    is com.propresets.camera.profiles.model.ParameterValue.Toggle -> stringResource(if (value.enabled) R.string.value_on else R.string.value_off)
    null -> stringResource(R.string.state_auto)
}

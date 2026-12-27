package com.propresets.camera.profiles.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.content.edit
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.propresets.camera.OverlayPermissionDialogState
import com.propresets.camera.NativeCameraAppChoice
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.propresets.camera.R
import com.propresets.camera.calibration.CalibrationRepository
import com.propresets.camera.profiles.ProfileRepository
import com.propresets.camera.profiles.adapter.AndroidCameraTargetFactory
import com.propresets.camera.profiles.application.ProfileApplicationPlanner
import com.propresets.camera.profiles.application.ProfileCapabilityReadiness
import com.propresets.camera.profiles.application.ProfileCapabilityDomainFit
import com.propresets.camera.profiles.application.ProfileRelationshipReadiness
import com.propresets.camera.profiles.catalog.FactoryProfileAdaptationCatalog
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import com.propresets.camera.profiles.catalog.ManualGuideV2
import com.propresets.camera.profiles.data.transfer.ProfileTransferCodec
import com.propresets.camera.profiles.model.CameraCapabilityScope
import com.propresets.camera.profiles.model.CapabilityRuntimeKind
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.selectedVariant
import com.propresets.camera.profiles.model.ProfileCategoryIds
import com.propresets.camera.profiles.model.ProfileAccessory
import com.propresets.camera.profiles.model.ProfileAccessoryTypes
import com.propresets.camera.profiles.model.ProfileCameraFacing
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import com.propresets.camera.profiles.model.ProfileVersion
import com.propresets.camera.profiles.model.preserveCustomProfileIdentity
import com.propresets.camera.profiles.model.ProfileQualityPriority
import com.propresets.camera.profiles.model.UserQualityPreference
import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.model.withEditedParameters
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.ui.ProfileArtworkFiles
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.abs

private enum class MainSection(val title: Int, val symbol: String, val primaryTab: Boolean = true) {
    HOME(R.string.nav_explore, "⌕", primaryTab = false),
    PROFILES(R.string.nav_profiles, "▤"),
    FAVORITES(R.string.nav_favorites, "♡", primaryTab = false),
    TOOLS(R.string.nav_tools, "⚙"),
    CALIBRATION(R.string.nav_calibration, "⌁", primaryTab = false),
    SETTINGS(R.string.nav_settings, "⋯"),
    HELP(R.string.help_title, "?", primaryTab = false),
    ABOUT(R.string.about_title, "i", primaryTab = false),
}

internal enum class CatalogMode(val label: Int, val subtitle: Int) {
    PHOTO(R.string.catalog_photo, R.string.library_subtitle_photo),
    VIDEO(R.string.catalog_video, R.string.library_subtitle_video),
    TIME_LAPSE(R.string.catalog_time_lapse, R.string.library_subtitle_time_lapse),
    SLOW_MOTION(R.string.capture_slow_motion, R.string.library_subtitle_slow_motion),
}

/** Keep short result sets readable; virtual cycles only help when there are three or more cards. */
internal fun profileCarouselItemCount(profileCount: Int): Int = when {
    profileCount <= 0 -> 0
    profileCount < 3 -> profileCount
    else -> profileCount * 5
}

internal fun profileCarouselInitialIndex(profileCount: Int): Int =
    if (profileCount >= 3) profileCount * 2 else 0

private const val PROFILE_DETAILS_CHANGED = "profile.details"
private const val PROFILE_QUALITY_PREFERENCES = PROFILE_PREFERENCES_FILE
private const val FLOATING_PANEL_PREFERENCES = "manual_floating_menu"
private const val MAIN_SELECTED_PROFILE_KEY = "main_catalog_selected_profile_id"

internal fun createManualCustomProfile(sortOrder: Int): PhotoProfile {
    val now = System.currentTimeMillis()
    return PhotoProfile(
        id = UUID.randomUUID().toString(),
        name = "Mi perfil",
        categoryId = ProfileCategoryIds.GENERAL,
        description = "Perfil personalizado.",
        intent = "Define el resultado que quieres conseguir.",
        recommendedConditions = emptyList(),
        warnings = emptyList(),
        tripodRecommendation = null,
        lensRecommendation = null,
        adaptationRules = emptyList(),
        parameters = emptyList(),
        isFactory = false,
        factoryVersion = null,
        derivedFromFactoryId = null,
        isFavorite = false,
        sortOrder = sortOrder,
        createdAtEpochMillis = now,
        updatedAtEpochMillis = now,
    )
}

internal fun newUniqueCustomProfileId(existing: List<PhotoProfile>): String {
    val existingIds = existing.asSequence().map(PhotoProfile::id).toHashSet()
    return generateSequence { UUID.randomUUID().toString() }.first { it !in existingIds }
}

private data class ComparisonSearchProfile(
    val profile: PhotoProfile,
    val searchIndex: String,
)

private data class ComparisonCategoryGroup(
    val category: CatalogMainCategory,
    val subcategories: List<Pair<String, List<ComparisonSearchProfile>>>,
)

private sealed interface ComparisonPickerRow {
    val key: String
    data class Category(val value: CatalogMainCategory) : ComparisonPickerRow {
        override val key = "category-${value.id}"
    }
    data class Subcategory(val categoryId: String, val value: String) : ComparisonPickerRow {
        override val key = "subcategory-$categoryId-$value"
    }
    data class Profile(val value: ComparisonSearchProfile) : ComparisonPickerRow {
        override val key = "profile-${value.profile.id}"
    }
}
private const val APP_THEME_PREFERENCE_KEY = "app_theme"
private const val REDUCE_MOTION_PREFERENCE_KEY = "reduce_motion"
internal const val MAIN_TEXT_SCALE_PREFERENCE_KEY = "main_text_scale"
internal const val MANUAL_TEXT_SCALE_MIN = 0.85f
internal const val MANUAL_TEXT_SCALE_MAX = 1.75f
internal val MANUAL_TEXT_SCALE_PRESETS = listOf(0.85f, 1.00f, 1.15f, 1.30f, 1.50f, 1.75f)

internal fun clampManualTextScale(value: Float): Float = value.coerceIn(MANUAL_TEXT_SCALE_MIN, MANUAL_TEXT_SCALE_MAX)

internal fun manualScaledFontScale(systemFontScale: Float, appTextScale: Float): Float =
    systemFontScale * clampManualTextScale(appTextScale)

private data class ParameterDraft(
    val key: String,
    val state: ParameterState,
    val valueText: String,
    val unit: String,
    val numeric: Boolean,
    val toggle: Boolean = false,
)

private data class VariantDraft(
    val id: String,
    val name: String,
    val condition: String,
    val caution: String,
    val parameters: List<ParameterDraft>,
    val original: CaptureVariant? = null,
)

private data class OverlayPermissionPromptSpec(
    val title: Int,
    val message: Int,
    val primaryLabel: Int,
    val primaryAction: () -> Unit,
)

@Composable
fun ProPresetsApp(
    repository: ProfileRepository,
    catalogUiState: CatalogUiState,
    calibrationRepository: CalibrationRepository,
    experimentalEdition: Boolean,
    mainPanelLaunchKey: Int,
    cameraVersion: String?,
    serviceStatus: String,
    accessibilityEnabled: Boolean,
    serviceConnected: Boolean,
    serviceConnecting: Boolean,
    manualMode: Boolean,
    lastConnection: String,
    lastServiceError: String,
    xiaomiFamily: Boolean,
    camera2Report: String,
    camera2Loading: Boolean,
    overlayPermissionDialog: OverlayPermissionDialogState,
    cameraAppChoices: List<NativeCameraAppChoice>,
    onSelectCameraApp: (NativeCameraAppChoice) -> Unit,
    onCancelCameraAppSelection: () -> Unit,
    onOpenCamera: () -> Unit,
    onEnableFloatingPanel: () -> Unit,
    onOpenGeneralSettings: () -> Unit,
    onContinueWithoutFloatingPanel: () -> Unit,
    onRetryOverlayPanel: () -> Unit,
    onCancelOverlayPermission: () -> Unit,
    onResetFloatingPosition: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleManualMode: () -> Unit,
    onRefreshService: () -> Unit,
    onInspectCamera2: () -> Unit,
) {
    var section by rememberSaveable(mainPanelLaunchKey) { mutableStateOf(MainSection.PROFILES) }
    val catalogModeName = catalogUiState.modeName
    val catalogMode = CatalogMode.entries.firstOrNull { it.name == catalogModeName } ?: CatalogMode.PHOTO
    // The detail screen is transient navigation, not an app launch destination.
    // Keep the last selected ID in the existing repository preference for camera
    // context transfer, but do not restore the detail route after Activity recreation.
    var selectedProfileId by remember(mainPanelLaunchKey) { mutableStateOf<String?>(null) }
    var editorProfile by remember(mainPanelLaunchKey) { mutableStateOf<PhotoProfile?>(null) }
    var comparisonSelectionMode by rememberSaveable(mainPanelLaunchKey) { mutableStateOf(false) }
    var comparisonProfileIds by rememberSaveable(mainPanelLaunchKey) { mutableStateOf(emptyList<String>()) }
    var comparisonOpen by rememberSaveable(mainPanelLaunchKey) { mutableStateOf(false) }
    val context = LocalContext.current
    val profileCopyNameTemplate = stringResource(R.string.profile_copy_name)
    val qualityPreferences = remember(context) {
        context.getSharedPreferences(PROFILE_QUALITY_PREFERENCES, 0)
    }
    val floatingPanelPreferences = remember(context) {
        context.getSharedPreferences(FLOATING_PANEL_PREFERENCES, 0)
    }
    var reduceMotion by rememberSaveable {
        mutableStateOf(qualityPreferences.getBoolean(REDUCE_MOTION_PREFERENCE_KEY, false))
    }
    LaunchedEffect(qualityPreferences) {
        catalogUiState.textScale = clampManualTextScale(
            qualityPreferences.getFloat(
                MAIN_TEXT_SCALE_PREFERENCE_KEY,
                floatingPanelPreferences.getFloat("text_scale", catalogUiState.textScale),
            ),
        )
    }
    val mainTextScale = catalogUiState.textScale
    var recentlyViewedProfileIds by remember(context) {
        mutableStateOf(qualityPreferences.getString(RECENT_PROFILES_KEY, "").orEmpty()
            .split('|').filter(String::isNotBlank).distinct().take(RECENT_PROFILES_LIMIT))
    }
    val lifecycleOwner = remember(context) { context as? LifecycleOwner }
    val refreshRecentProfiles = rememberUpdatedState {
        recentlyViewedProfileIds = qualityPreferences.getString(RECENT_PROFILES_KEY, "").orEmpty()
            .split('|').filter(String::isNotBlank).distinct().take(RECENT_PROFILES_LIMIT)
    }
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshRecentProfiles.value()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val onViewProfile: (String) -> Unit = { profileId ->
        val updatedRecentIds = updateRecentProfileIds(recentlyViewedProfileIds, profileId)
        recentlyViewedProfileIds = updatedRecentIds
        qualityPreferences.edit { putString(RECENT_PROFILES_KEY, updatedRecentIds.joinToString("|")) }
        floatingPanelPreferences.edit { putString(MAIN_SELECTED_PROFILE_KEY, profileId) }
        selectedProfileId = profileId
        catalogUiState.selectedProfileId = profileId
    }
    val openCameraForSelection: (String?) -> Unit = { profileId ->
        profileId?.let { catalogUiState.selectedProfileId = it }
        onOpenCamera()
    }
    val themeMode = catalogUiState.themeMode
    val qualityPreference = UserQualityPreference.AUTOMATIC
    val scope = rememberCoroutineScope()
    val application = context.applicationContext as com.propresets.camera.ProPresetsApplication
    val profiles by application.catalogProfiles.collectAsState()
    LaunchedEffect(profiles) {
        if (profiles.isNotEmpty()) {
            val mainSelection = floatingPanelPreferences.getString(MAIN_SELECTED_PROFILE_KEY, null)
            if (mainSelection != null && profiles.none { it.id == mainSelection }) {
                floatingPanelPreferences.edit { remove(MAIN_SELECTED_PROFILE_KEY) }
            }
        }
    }
    LaunchedEffect(catalogUiState.pendingProfileAction?.requestId, profiles) {
        val request = catalogUiState.pendingProfileAction ?: return@LaunchedEffect
        if (profiles.isEmpty()) return@LaunchedEffect
        val source = profiles.firstOrNull { it.id == request.profileId }
        when (request.action) {
            CatalogProfileAction.CREATE -> {
                editorProfile = createManualCustomProfile(profiles.size)
                selectedProfileId = null
                section = MainSection.PROFILES
            }
            CatalogProfileAction.EDIT -> if (source != null && !source.isFactory) {
                editorProfile = source
                selectedProfileId = null
                section = MainSection.PROFILES
            }
            CatalogProfileAction.DUPLICATE -> if (source != null) {
                editorProfile = source.duplicateAsCustom(
                    newId = newUniqueCustomProfileId(profiles),
                    newName = profileCopyNameTemplate.replace("%1\$s", source.name),
                    nowEpochMillis = System.currentTimeMillis(),
                )
                selectedProfileId = null
                section = MainSection.PROFILES
            }
            CatalogProfileAction.BEGIN_COMPARISON -> {
                comparisonSelectionMode = true
                comparisonProfileIds = emptyList()
                comparisonOpen = false
                selectedProfileId = null
                section = MainSection.PROFILES
            }
        }
        catalogUiState.pendingProfileAction = null
    }
    var profileTransferStatusKind by rememberSaveable { mutableStateOf("") }
    var profileTransferCount by rememberSaveable { mutableIntStateOf(0) }
    var profileTransferError by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        if (section == MainSection.HOME || section == MainSection.FAVORITES) section = MainSection.PROFILES
    }
    val exportProfilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val json = withContext(Dispatchers.IO) {
                    val customProfiles = profiles.filterNot(PhotoProfile::isFactory)
                    val artwork = customProfiles.mapNotNull { profile ->
                        val artworkKey = profile.customArtworkKey ?: return@mapNotNull null
                        val file = requireNotNull(ProfileArtworkFiles.fileFor(context, artworkKey)) {
                            "No se encontró la imagen personalizada de ${profile.name}; no se exportó el perfil para evitar perderla."
                        }
                        require(file.length() <= ProfileTransferCodec.MAX_ARTWORK_BYTES) { "La imagen de ${profile.name} supera el límite de exportación." }
                        profile.id to file.readBytes()
                    }.toMap()
                    ProfileTransferCodec.encodeWithArtwork(customProfiles, artwork)
                }
                withContext(Dispatchers.IO) {
                    val bytes = json.toByteArray(Charsets.UTF_8)
                    require(bytes.size <= ProfileTransferCodec.MAX_JSON_BYTES) { "El archivo supera el tamaño máximo permitido." }
                    val output = requireNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "No se pudo abrir el destino." }
                    output.use { it.write(bytes) }
                }
            }
            if (result.isSuccess) {
                profileTransferStatusKind = "exported"
                profileTransferError = ""
            } else {
                profileTransferStatusKind = "error"
                profileTransferError = result.exceptionOrNull()?.message.orEmpty()
            }
        }
    }
    val importProfilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val importedItems = withContext(Dispatchers.IO) {
                    val input = requireNotNull(context.contentResolver.openInputStream(uri)) { "No se pudo abrir el archivo." }
                    val bytes = input.use { stream ->
                        val buffer = ByteArray(8192)
                        val output = ByteArrayOutputStream()
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= ProfileTransferCodec.MAX_JSON_BYTES) { "El archivo supera el tamaño máximo permitido." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                    ProfileTransferCodec.decodeWithArtwork(String(bytes, Charsets.UTF_8))
                }
                val createdArtworkKeys = mutableListOf<String>()
                try {
                    val imported = withContext(Dispatchers.IO) {
                        importedItems.map { item ->
                            val key = item.artworkBytes?.let { ProfileArtworkFiles.importBytes(context, it).also(createdArtworkKeys::add) }
                            item.profile.copy(customArtworkKey = key)
                        }
                    }
                    repository.importCustomProfiles(imported)
                    imported.size
                } catch (error: Throwable) {
                    createdArtworkKeys.forEach { ProfileArtworkFiles.fileFor(context, it)?.delete() }
                    throw error
                }
            }
            if (result.isSuccess) {
                profileTransferStatusKind = "imported"
                profileTransferCount = result.getOrThrow()
                profileTransferError = ""
            } else {
                profileTransferStatusKind = "error"
                profileTransferError = result.exceptionOrNull()?.message.orEmpty()
            }
        }
    }
    val profileTransferStatus = when (profileTransferStatusKind) {
        "exported" -> stringResource(R.string.profile_export_success)
        "imported" -> stringResource(R.string.profile_import_success, profileTransferCount)
        "error" -> stringResource(R.string.profile_transfer_failed, profileTransferError)
        else -> null
    }
    BackHandler(enabled = comparisonOpen || selectedProfileId != null || editorProfile != null || section in setOf(MainSection.CALIBRATION, MainSection.SETTINGS, MainSection.HELP, MainSection.ABOUT)) {
        when {
            comparisonOpen -> comparisonOpen = false
            editorProfile != null -> editorProfile = null
            selectedProfileId != null -> selectedProfileId = null
            section == MainSection.ABOUT -> section = MainSection.SETTINGS
            section == MainSection.HELP || section == MainSection.CALIBRATION -> section = MainSection.TOOLS
            else -> section = MainSection.PROFILES
        }
    }

    val selectedProfile = profiles.firstOrNull { it.id == selectedProfileId }
    var profileVersions by remember(selectedProfileId) { mutableStateOf(emptyList<ProfileVersion>()) }
    LaunchedEffect(selectedProfileId, repository) {
        val id = selectedProfileId
        if (id == null) {
            profileVersions = emptyList()
        } else {
            repository.observeProfileVersions(id).collect { profileVersions = it }
        }
    }
    val onCreateProfile = { editorProfile = createManualCustomProfile(profiles.size) }

    val systemDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            systemDensity.density,
            manualScaledFontScale(systemDensity.fontScale, mainTextScale),
        ),
    ) {
    ProPresetsTheme(mode = themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LocalGlassAppearance.current.background,
            contentColor = LocalGlassAppearance.current.text,
        ) {
        V21Backdrop {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
        val navigationSection = when (section) {
            MainSection.CALIBRATION, MainSection.HELP -> MainSection.TOOLS
            MainSection.ABOUT -> MainSection.SETTINGS
            else -> section
        }
        Scaffold(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
                V21BottomBar(
                    options = listOf(
                        V21NavigationOption(MainSection.PROFILES.name, stringResource(MainSection.PROFILES.title), "▤"),
                        V21NavigationOption(MainSection.TOOLS.name, stringResource(MainSection.TOOLS.title), "◈"),
                        V21NavigationOption(MainSection.SETTINGS.name, stringResource(MainSection.SETTINGS.title), "⚙"),
                    ),
                    selectedKey = navigationSection.name,
                    onSelect = { key ->
                        selectedProfileId = null
                        editorProfile = null
                        section = MainSection.entries.firstOrNull { it.name == key } ?: MainSection.PROFILES
                    },
                )
            },
        ) { contentPadding ->
            when {
                comparisonOpen -> ProfileComparisonScreen(
                    profiles = comparisonProfileIds.take(2).mapNotNull { id -> profiles.firstOrNull { it.id == id } },
                    allProfiles = profiles,
                    catalogUiState = catalogUiState,
                    onReplaceProfile = { slot, profileId ->
                        val next = comparisonProfileIds.toMutableList()
                        if (slot in next.indices && profileId !in next.filterIndexed { index, _ -> index != slot }) {
                            next[slot] = profileId
                            comparisonProfileIds = next
                        }
                    },
                    onBack = { comparisonOpen = false },
                    modifier = Modifier.padding(contentPadding),
                )
                editorProfile != null -> ProfileEditorScreen(
                    profile = editorProfile!!,
                    catalogProfiles = profiles,
                    onCancel = { editorProfile = null },
                    onSave = { changed ->
                        val saved = runCatching { repository.saveCustomProfile(changed) }.isSuccess
                        if (saved) {
                            if (editorProfile?.customArtworkKey != changed.customArtworkKey) {
                                ProfileArtworkFiles.deleteIfUnreferenced(context, editorProfile?.customArtworkKey, profiles, changed.id)
                            }
                            editorProfile = null
                            selectedProfileId = changed.id
                            catalogUiState.selectedProfileId = changed.id
                            floatingPanelPreferences.edit { putString(MAIN_SELECTED_PROFILE_KEY, changed.id) }
                            section = MainSection.PROFILES
                        }
                        saved
                    },
                    onDelete = { profileId ->
                        val oldArtworkKey = editorProfile?.customArtworkKey
                        val deleted = runCatching { repository.deleteCustomProfile(profileId) }.getOrDefault(false)
                        if (deleted) {
                            ProfileArtworkFiles.deleteIfUnreferenced(context, oldArtworkKey, profiles, profileId)
                            val updatedRecentIds = recentlyViewedProfileIds.filterNot { it == profileId }
                            recentlyViewedProfileIds = updatedRecentIds
                            qualityPreferences.edit { putString(RECENT_PROFILES_KEY, updatedRecentIds.joinToString("|")) }
                            editorProfile = null
                            selectedProfileId = null
                            catalogUiState.selectedProfileId = null
                            section = MainSection.PROFILES
                        }
                        deleted
                    },
                    allowDelete = profiles.any { it.id == editorProfile?.id && !it.isFactory },
                    modifier = Modifier.padding(contentPadding),
                )
                selectedProfile != null -> ProfileDetailScreen(
                    profile = selectedProfile,
                    showManualGuidance = !experimentalEdition,
                    experimentalEdition = experimentalEdition,
                    versions = profileVersions,
                    cameraVersion = cameraVersion,
                    qualityPreference = qualityPreference,
                    onBack = { selectedProfileId = null },
                    onOpenCamera = openCameraForSelection,
                    onOpenFloatingOverlay = { profileId -> openCameraForSelection(profileId) },
                    onFavorite = { profile, favorite ->
                        scope.launch { repository.setFavorite(profile.id, favorite) }
                    },
                    onRestoreVersion = { versionId ->
                        repository.restoreProfileVersion(selectedProfile.id, versionId)
                    },
                    onDeleteProfile = { profileId ->
                        val removedArtworkKey = selectedProfile.customArtworkKey
                        val deleted = runCatching { repository.deleteCustomProfile(profileId) }.getOrDefault(false)
                        if (deleted) {
                            ProfileArtworkFiles.deleteIfUnreferenced(context, removedArtworkKey, profiles, profileId)
                            val updatedRecentIds = recentlyViewedProfileIds.filterNot { it == profileId }
                            recentlyViewedProfileIds = updatedRecentIds
                            qualityPreferences.edit { putString(RECENT_PROFILES_KEY, updatedRecentIds.joinToString("|")) }
                        }
                        deleted
                    },
                    onEdit = { profile ->
                        if (!profile.isFactory) {
                            selectedProfileId = null
                            editorProfile = profile
                        }
                    },
                    onDuplicate = { profile ->
                        selectedProfileId = null
                        editorProfile = profile.duplicateAsCustom(
                            newId = newUniqueCustomProfileId(profiles),
                            newName = profileCopyNameTemplate.replace("%1\$s", profile.name),
                            nowEpochMillis = System.currentTimeMillis(),
                        )
                    },
                    modifier = Modifier.padding(contentPadding),
                )
                else -> when (section) {
                    MainSection.HOME -> HomeScreen(
                        profiles = profiles,
                        catalogMode = catalogMode,
                        onCatalogModeChange = { catalogUiState.modeName = it.name },
                        reduceMotion = reduceMotion,
                        onOpenProfiles = { section = MainSection.PROFILES },
                        onSelectProfile = onViewProfile,
                        onCatalogProfileSelected = { profileId ->
                            catalogUiState.selectedProfileId = profileId
                            floatingPanelPreferences.edit { putString(MAIN_SELECTED_PROFILE_KEY, profileId) }
                        },
                        onFavorite = { profile, favorite ->
                            scope.launch { repository.setFavorite(profile.id, favorite) }
                        },
                        onOpenCamera = { openCameraForSelection(null) },
                        onCreateProfile = onCreateProfile,
                        onEditProfile = { profile ->
                            if (!profile.isFactory) {
                                selectedProfileId = null
                                editorProfile = profile
                                section = MainSection.PROFILES
                            }
                        },
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.PROFILES -> ProfileLibraryScreen(
                        profiles = profiles,
                        catalogMode = catalogMode,
                        onCatalogModeChange = { catalogUiState.modeName = it.name },
                        reduceMotion = reduceMotion,
                        onSelectProfile = onViewProfile,
                        onCatalogProfileSelected = { profileId ->
                            catalogUiState.selectedProfileId = profileId
                            floatingPanelPreferences.edit { putString(MAIN_SELECTED_PROFILE_KEY, profileId) }
                        },
                        catalogUiState = catalogUiState,
                        onOpenCamera = openCameraForSelection,
                        recentProfileIds = recentlyViewedProfileIds,
                        onFavorite = { profile, favorite ->
                            scope.launch { repository.setFavorite(profile.id, favorite) }
                        },
                        onCreateProfile = onCreateProfile,
                        onEditProfile = { profile ->
                            if (!profile.isFactory) {
                                selectedProfileId = null
                                editorProfile = profile
                                section = MainSection.PROFILES
                            }
                        },
                        onDuplicateProfile = { profile ->
                            selectedProfileId = null
                            editorProfile = profile.duplicateAsCustom(
                                newUniqueCustomProfileId(profiles),
                                profileCopyNameTemplate.replace("%1\$s", profile.name),
                                System.currentTimeMillis(),
                            )
                            section = MainSection.PROFILES
                        },
                        comparisonSelectionMode = comparisonSelectionMode,
                        comparisonProfileIds = comparisonProfileIds.toSet(),
                        onBeginComparison = {
                            comparisonSelectionMode = true
                            comparisonProfileIds = emptyList()
                        },
                        onCancelComparison = {
                            comparisonSelectionMode = false
                            comparisonProfileIds = emptyList()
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
                        // The library is the complete catalog. New users may have no custom
                        // profiles yet, so defaulting this destination to Personalizado produced
                        // an empty screen on first use.
                        initialOriginFilter = "all",
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.FAVORITES -> ProfileLibraryScreen(
                        profiles = profiles,
                        catalogMode = catalogMode,
                        onCatalogModeChange = { catalogUiState.modeName = it.name },
                        reduceMotion = reduceMotion,
                        onSelectProfile = onViewProfile,
                        onCatalogProfileSelected = { profileId ->
                            catalogUiState.selectedProfileId = profileId
                            floatingPanelPreferences.edit { putString(MAIN_SELECTED_PROFILE_KEY, profileId) }
                        },
                        catalogUiState = catalogUiState,
                    onOpenCamera = openCameraForSelection,
                        recentProfileIds = recentlyViewedProfileIds,
                        onFavorite = { profile, favorite -> scope.launch { repository.setFavorite(profile.id, favorite) } },
                        onCreateProfile = onCreateProfile,
                        onEditProfile = { profile ->
                            if (!profile.isFactory) {
                                selectedProfileId = null
                                editorProfile = profile
                                section = MainSection.PROFILES
                            }
                        },
                        onDuplicateProfile = { profile ->
                            selectedProfileId = null
                            editorProfile = profile.duplicateAsCustom(
                                newUniqueCustomProfileId(profiles),
                                profileCopyNameTemplate.replace("%1\$s", profile.name),
                                System.currentTimeMillis(),
                            )
                            section = MainSection.PROFILES
                        },
                        comparisonSelectionMode = comparisonSelectionMode,
                        comparisonProfileIds = comparisonProfileIds.toSet(),
                        onBeginComparison = { comparisonSelectionMode = true; comparisonProfileIds = emptyList() },
                        onCancelComparison = { comparisonSelectionMode = false; comparisonProfileIds = emptyList() },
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
                        initialFavoritesOnly = true,
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.TOOLS -> ToolsScreen(
                        onOpenHelp = { section = MainSection.HELP },
                        onOpenCalibration = { section = MainSection.CALIBRATION },
                        experimentalEdition = experimentalEdition,
                        onImportProfiles = { importProfilesLauncher.launch(arrayOf("application/json", "text/*")) },
                        onExportProfiles = { exportProfilesLauncher.launch("pro-presets-perfiles.json") },
                        transferStatus = profileTransferStatus,
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.CALIBRATION -> CalibrationEditionContent(
                        calibrationRepository = calibrationRepository,
                        serviceConnected = serviceConnected && !manualMode,
                    onOpenCamera = { openCameraForSelection(null) },
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.SETTINGS -> SettingsScreen(
                        experimentalEdition = experimentalEdition,
                        cameraVersion = cameraVersion,
                        serviceStatus = serviceStatus,
                        accessibilityEnabled = accessibilityEnabled,
                        serviceConnected = serviceConnected,
                        serviceConnecting = serviceConnecting,
                        manualMode = manualMode,
                        lastConnection = lastConnection,
                        lastServiceError = lastServiceError,
                        xiaomiFamily = xiaomiFamily,
                        camera2Report = camera2Report,
                        camera2Loading = camera2Loading,
                        qualityPreference = qualityPreference,
                        mainTextScale = mainTextScale,
                        themeMode = themeMode,
                        reduceMotion = reduceMotion,
                        onThemeModeChange = { mode ->
                            catalogUiState.themeMode = mode
                            qualityPreferences.edit { putString(APP_THEME_PREFERENCE_KEY, mode.name) }
                        },
                        onReduceMotionChange = { enabled ->
                            reduceMotion = enabled
                            qualityPreferences.edit { putBoolean(REDUCE_MOTION_PREFERENCE_KEY, enabled) }
                        },
                        onMainTextScaleChange = { value ->
                            catalogUiState.textScale = clampManualTextScale(value)
                            qualityPreferences.edit { putFloat(MAIN_TEXT_SCALE_PREFERENCE_KEY, catalogUiState.textScale) }
                        },
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenFloatingOverlay = { openCameraForSelection(null) },
                        onResetFloatingPosition = onResetFloatingPosition,
                        onToggleManualMode = onToggleManualMode,
                        onRefreshService = onRefreshService,
                        onInspectCamera2 = onInspectCamera2,
                        onOpenAbout = { section = MainSection.ABOUT },
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.HELP -> HelpCenterScreen(
                        onBack = { section = MainSection.TOOLS },
                        modifier = Modifier.padding(contentPadding),
                    )
                    MainSection.ABOUT -> AboutScreen(
                        onBack = { section = MainSection.SETTINGS },
                        modifier = Modifier.padding(contentPadding),
                    )
                }
            }
        }
        if (overlayPermissionDialog != OverlayPermissionDialogState.HIDDEN) {
            val prompt = when (overlayPermissionDialog) {
                OverlayPermissionDialogState.INTRO -> OverlayPermissionPromptSpec(
                    R.string.overlay_optional_permission_title,
                    R.string.overlay_optional_permission_message,
                    R.string.overlay_optional_permission_enable,
                    onEnableFloatingPanel,
                )
                OverlayPermissionDialogState.NOT_GRANTED -> OverlayPermissionPromptSpec(
                    R.string.overlay_optional_permission_not_granted_title,
                    R.string.overlay_optional_permission_not_granted_message,
                    R.string.overlay_optional_permission_try_again,
                    onEnableFloatingPanel,
                )
                OverlayPermissionDialogState.SETTINGS_UNAVAILABLE -> OverlayPermissionPromptSpec(
                    R.string.overlay_optional_permission_settings_unavailable_title,
                    R.string.overlay_optional_permission_settings_unavailable_message,
                    R.string.overlay_optional_permission_open_android_settings,
                    onOpenGeneralSettings,
                )
                OverlayPermissionDialogState.ATTACH_FAILED -> OverlayPermissionPromptSpec(
                    R.string.overlay_optional_permission_attach_failed_title,
                    R.string.overlay_optional_permission_attach_failed_message,
                    R.string.overlay_optional_permission_retry_panel,
                    onRetryOverlayPanel,
                )
                OverlayPermissionDialogState.HIDDEN -> error("Hidden dialog is not rendered")
            }
            AlertDialog(
                onDismissRequest = onCancelOverlayPermission,
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text(stringResource(prompt.title)) },
                text = { Text(stringResource(prompt.message)) },
                confirmButton = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onCancelOverlayPermission) {
                            Text(stringResource(R.string.overlay_optional_permission_cancel))
                        }
                        TextButton(onClick = prompt.primaryAction) { Text(stringResource(prompt.primaryLabel)) }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onContinueWithoutFloatingPanel) {
                        Text(stringResource(R.string.overlay_optional_permission_continue_without))
                    }
                },
            )
        }
        if (cameraAppChoices.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = onCancelCameraAppSelection,
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                title = { Text(stringResource(R.string.camera_picker_title)) },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(stringResource(R.string.camera_picker_message))
                        cameraAppChoices.forEach { choice ->
                            TextButton(onClick = { onSelectCameraApp(choice) }, modifier = Modifier.fillMaxWidth()) {
                                Text(choice.label, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onCancelCameraAppSelection) { Text(stringResource(R.string.overlay_optional_permission_cancel)) }
                },
            )
        }
        }
        }
    }
}
}
}

@Composable
private fun HomeScreen(
    profiles: List<PhotoProfile>,
    catalogMode: CatalogMode,
    onCatalogModeChange: (CatalogMode) -> Unit,
    reduceMotion: Boolean,
    onOpenProfiles: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onCatalogProfileSelected: (String) -> Unit,
    onFavorite: (PhotoProfile, Boolean) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onCreateProfile: () -> Unit,
    onEditProfile: (PhotoProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("all") }
    var facingFilter by rememberSaveable { mutableStateOf("ALL") }
    LaunchedEffect(catalogMode) { selectedCategory = "all" }
    val selectedFacing = ProfileCameraFacing.entries.firstOrNull { it.name == facingFilter }
    val modeProfiles = profiles.filter { profile ->
        profile.matchesCatalogMode(catalogMode) &&
            (selectedFacing == null || ProfileCameraFacing.ANY in profile.compatibleCameraFacings || selectedFacing in profile.compatibleCameraFacings) &&
            (searchQuery.isBlank() || listOf(profile.name, profile.description, profile.intent, profile.categoryId, profile.tags.joinToString(" "))
                .any { it.contains(searchQuery.trim(), ignoreCase = true) })
    }
    val visibleProfiles = modeProfiles.filter { selectedCategory == "all" || selectedCategory == it.mainCatalogCategory().id }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            V21BrandHeader(onOpenCamera = { onOpenCamera(null) })
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.library_search)) },
                singleLine = true,
            )
        }
        item {
            V21ModeSelector(CatalogMode.entries.map { mode ->
                V21ModeOption(stringResource(mode.label), catalogMode == mode) { onCatalogModeChange(mode) }
            })
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to R.string.camera_facing_all, "REAR" to R.string.camera_facing_rear, "FRONT" to R.string.camera_facing_front)
                    .forEach { (facing, label) ->
                        FilterChip(selected = facingFilter == facing, onClick = { facingFilter = facing }, label = { Text(stringResource(label)) })
                    }
            }
        }
        item {
            V21FilterWheel(
                options = listOf(V21WheelOption("all", stringResource(R.string.category_all), isAll = true)) +
                    catalogMainCategoriesFor(modeProfiles).map { V21WheelOption(it.id, stringResource(it.label)) },
                selectedKey = selectedCategory,
                onSelect = { selectedCategory = it },
                accessibilityLabel = stringResource(R.string.catalog_category_title),
            )
        }
        item {
            Text(stringResource(R.string.catalog_mode_count, visibleProfiles.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
            key(catalogMode, selectedCategory, searchQuery) {
                FeaturedProfileCarousel(
                    profiles = visibleProfiles,
                    onSelectProfile = onSelectProfile,
                    onCatalogProfileSelected = onCatalogProfileSelected,
                    onFavorite = onFavorite,
                    onEditProfile = onEditProfile,
                    reduceMotion = reduceMotion,
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_favorites), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onOpenProfiles) { Text(stringResource(R.string.home_see_all)) }
            }
        }
        val favorites = profiles.filter(PhotoProfile::isFavorite).take(3)
        if (favorites.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.home_no_favorites), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(favorites, key = PhotoProfile::id) { profile ->
                ProfileCard(
                    profile,
                    onClick = { onSelectProfile(profile.id) },
                    onFavorite = { onFavorite(profile, !profile.isFavorite) },
                    onEdit = if (profile.isFactory) null else ({ onEditProfile(profile) }),
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.home_library_count, profiles.size), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.catalog_browse), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CatalogMode.entries.forEach { mode ->
                            FilterChip(
                                selected = catalogMode == mode,
                                onClick = { onCatalogModeChange(mode) },
                                label = { Text(stringResource(mode.label)) },
                            )
                        }
                    }
                    val modeCount = profiles.count { it.matchesCatalogMode(catalogMode) }
                    Text(stringResource(R.string.catalog_mode_count, modeCount), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenProfiles) { Text(stringResource(R.string.catalog_view_mode, stringResource(catalogMode.label))) }
                        OutlinedButton(onClick = onCreateProfile) { Text(stringResource(R.string.profile_create)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedProfileCarousel(
    profiles: List<PhotoProfile>,
    onSelectProfile: (String) -> Unit,
    onCatalogProfileSelected: (String) -> Unit,
    onFavorite: (PhotoProfile, Boolean) -> Unit,
    onEditProfile: (PhotoProfile) -> Unit,
    reduceMotion: Boolean,
) {
    var selectedId by remember(profiles) { mutableStateOf(profiles.firstOrNull()?.id) }
    LaunchedEffect(profiles) {
        if (profiles.none { it.id == selectedId }) selectedId = profiles.firstOrNull()?.id
    }
    LaunchedEffect(selectedId) {
        selectedId?.let(onCatalogProfileSelected)
    }
    V21ProfileCoverflow(
        profiles = profiles,
        selectedProfileId = selectedId,
        onProfileSelected = { selectedId = it; onCatalogProfileSelected(it) },
        onOpenProfile = onSelectProfile,
        onFavorite = { profile -> onFavorite(profile, !profile.isFavorite) },
        onEditCustom = onEditProfile,
        reduceMotion = reduceMotion,
        modifier = Modifier.fillMaxWidth(),
    )
    val selected = profiles.firstOrNull { it.id == selectedId } ?: return
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(selected.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        selected.parameters.take(4).forEach { parameter ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    stringResource(parameterLabel(parameter.key)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(parameterDisplay(parameter), fontWeight = FontWeight.Medium)
            }
        }
    }
}
@Composable
private fun ToolsScreen(
    onOpenHelp: () -> Unit,
    onOpenCalibration: () -> Unit,
    experimentalEdition: Boolean,
    onImportProfiles: () -> Unit,
    onExportProfiles: () -> Unit,
    transferStatus: String?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text(stringResource(R.string.nav_tools), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_transfer_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.profile_transfer_summary), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onImportProfiles) { Text(stringResource(R.string.profile_import)) }
                        OutlinedButton(onClick = onExportProfiles) { Text(stringResource(R.string.profile_export)) }
                    }
                    transferStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (experimentalEdition) item {
            GlassCard(onClick = onOpenCalibration, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.nav_calibration), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.tools_calibration_summary), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            GlassCard(onClick = onOpenHelp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.help_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.help_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun ProfileLibraryScreen(
    profiles: List<PhotoProfile>,
    catalogMode: CatalogMode,
    onCatalogModeChange: (CatalogMode) -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    onSelectProfile: (String) -> Unit,
    onCatalogProfileSelected: (String) -> Unit,
    catalogUiState: CatalogUiState,
    compact: Boolean = false,
    onSearchFocusChange: (Boolean) -> Unit = {},
    onOpenCamera: (String?) -> Unit,
    onFavorite: (PhotoProfile, Boolean) -> Unit,
    onCreateProfile: () -> Unit,
    onEditProfile: (PhotoProfile) -> Unit,
    onDuplicateProfile: (PhotoProfile) -> Unit,
    comparisonSelectionMode: Boolean,
    comparisonProfileIds: Set<String>,
    onBeginComparison: () -> Unit,
    onCancelComparison: () -> Unit,
    onToggleComparisonProfile: (String) -> Unit,
    onCompareSelected: () -> Unit,
    onReturnToFull: () -> Unit = {},
    recentProfileIds: List<String>,
    initialFavoritesOnly: Boolean = false,
    initialOriginFilter: String = "all",
) {
    val scope = rememberCoroutineScope()
    val query = catalogUiState.query
    val mainCategoryFilter = catalogUiState.categoryId
    val scopeFilter = catalogUiState.scopeId
    val favoritesOnly = catalogUiState.favoritesOnly
    val nameSort = catalogUiState.alphabetical
    val selectedSubcategory = catalogUiState.subcategoryId
    val moreFiltersExpanded = catalogUiState.filtersExpanded
    val cameraFacingFilter = catalogUiState.cameraFacingId
    val lensFilter = catalogUiState.lensId
    val moreActionsDescription = stringResource(R.string.catalog_more_actions)
    var lastCatalogMode by remember { mutableStateOf(catalogMode) }
    var actionsExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(initialFavoritesOnly, initialOriginFilter) {
        if (initialFavoritesOnly) catalogUiState.favoritesOnly = true
        else if (initialOriginFilter == "custom") catalogUiState.scopeId = "custom"
    }
    val subcategoryIds by ManualGuideV2Store.subcategoryIds.collectAsState()
    LaunchedEffect(catalogMode) {
        if (lastCatalogMode != catalogMode) {
            catalogUiState.modeName = catalogMode.name
            catalogUiState.categoryId = "all"
            catalogUiState.subcategoryId = "all"
            catalogUiState.lensId = "all"
            catalogUiState.selectedProfileId = null
            lastCatalogMode = catalogMode
        }
    }
    val selectedFacing = ProfileCameraFacing.entries.firstOrNull { it.name == cameraFacingFilter }
    val modeAndFacingProfiles = remember(profiles, catalogMode, selectedFacing) {
        profiles.filter { profile ->
            profile.matchesCatalogMode(catalogMode) &&
                (selectedFacing == null || ProfileCameraFacing.ANY in profile.compatibleCameraFacings || selectedFacing in profile.compatibleCameraFacings)
        }
    }
    val availableMainCategories = remember(modeAndFacingProfiles) { catalogMainCategoriesFor(modeAndFacingProfiles) }
    val subcategoryOptions = remember(modeAndFacingProfiles, mainCategoryFilter, subcategoryIds) {
        modeAndFacingProfiles
            .filter { mainCategoryFilter == "all" || it.mainCatalogCategory().id == mainCategoryFilter }
            .mapNotNull { profile -> profile.subcategoryId ?: subcategoryIds[ManualGuideV2Store.sourceProfileId(profile) ?: profile.id] }
            .distinct()
            .sorted()
    }
    LaunchedEffect(subcategoryOptions) {
        if (selectedSubcategory != "all" && selectedSubcategory !in subcategoryOptions) catalogUiState.subcategoryId = "all"
    }
    val indexedCatalog by produceState(
        initialValue = emptyList(),
        key1 = profiles,
        key2 = subcategoryIds,
    ) {
        value = withContext(Dispatchers.Default) { SharedCatalogIndex.get(profiles, subcategoryIds) }
    }
    val needle = remember(query) { query.trim() }
    val searchScope = catalogSearchScope(needle, mainCategoryFilter, selectedSubcategory)
    val filtered = remember(
        indexedCatalog, catalogMode, selectedFacing, mainCategoryFilter, selectedSubcategory,
        lensFilter, scopeFilter, favoritesOnly, needle, nameSort, subcategoryIds,
    ) { filterIndexedCatalog(
        indexedProfiles = indexedCatalog,
        query = needle,
        categoryId = searchScope.categoryId,
        subcategoryId = searchScope.subcategoryId,
    ) { profile ->
        val matchesMode = profile.matchesCatalogMode(catalogMode)
        val matchesFacing = selectedFacing == null || ProfileCameraFacing.ANY in profile.compatibleCameraFacings ||
            selectedFacing in profile.compatibleCameraFacings
        val matchesLens = profileMatchesRecommendedLens(profile, lensFilter)
        val matchesScope = when (scopeFilter) {
            "custom" -> !profile.isFactory
            else -> true
        }
        matchesMode && matchesFacing && matchesLens && matchesScope && (!favoritesOnly || profile.isFavorite)
    }.let { matching ->
        when {
            query.isNotBlank() -> matching
            nameSort -> matching.sortedBy { profile -> profile.name.lowercase() }
            else -> matching
        }
    }
    }
    val filteredIds = remember(filtered) { filtered.map(PhotoProfile::id) }
    val selectedCatalogProfileId = catalogUiState.selectedProfileId
    LaunchedEffect(filteredIds) {
        // The search index is prepared off the UI thread. Keep the existing
        // selection while that background result is pending instead of briefly
        // clearing it and resetting the user's selected profile.
        if (indexedCatalog.isEmpty() && profiles.isNotEmpty()) return@LaunchedEffect
        if (selectedCatalogProfileId !in filteredIds) catalogUiState.selectedProfileId = filtered.firstOrNull()?.id
    }
    val selectedCatalogProfile = remember(filtered, selectedCatalogProfileId) {
        filtered.firstOrNull { it.id == selectedCatalogProfileId } ?: filtered.firstOrNull()
    }
    LaunchedEffect(selectedCatalogProfile?.id) {
        selectedCatalogProfile?.id?.let(onCatalogProfileSelected)
    }
    val catalogListState = rememberLazyListState()
    LaunchedEffect(compact) {
        if (!compact) return@LaunchedEffect
        // The overlay opens on the source profile, so bring that selected card
        // into view immediately instead of leaving it below the filter controls.
        snapshotFlow { catalogUiState.selectedProfileId }.first { it != null }
        snapshotFlow { catalogListState.layoutInfo.totalItemsCount }.first { it > COMPACT_PROFILE_CAROUSEL_ITEM_INDEX }
        catalogListState.scrollToItem(COMPACT_PROFILE_CAROUSEL_ITEM_INDEX)
    }
    LazyColumn(
        state = catalogListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (!compact) item {
            V21BrandHeader(
                onOpenCamera = { if (compact) onReturnToFull() else onOpenCamera(selectedCatalogProfile?.id) },
                actionLabel = if (compact) R.string.overlay_return_to_app else null,
                compact = compact,
            )
        }
        item {
            V21ModeSelector(CatalogMode.entries.map { mode ->
                V21ModeOption(stringResource(mode.label), catalogMode == mode) { onCatalogModeChange(mode) }
            })
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                    Text(stringResource(R.string.catalog_category_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    V21FilterWheel(
                        options = listOf(V21WheelOption("all", stringResource(R.string.category_all), isAll = true)) +
                            availableMainCategories.map { V21WheelOption(it.id, stringResource(it.label)) },
                        selectedKey = mainCategoryFilter,
                        onSelect = { key -> catalogUiState.categoryId = key; catalogUiState.subcategoryId = "all" },
                        accessibilityLabel = stringResource(R.string.catalog_category_title),
                    )
                    Text(stringResource(R.string.catalog_subcategory_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    V21FilterWheel(
                        options = listOf(V21WheelOption("all", stringResource(R.string.subcategory_any), isAll = true)) +
                            subcategoryOptions.map { V21WheelOption(it, subcategoryLabel(it)) },
                        selectedKey = selectedSubcategory,
                        onSelect = { catalogUiState.subcategoryId = it },
                        accessibilityLabel = stringResource(R.string.catalog_subcategory_title),
                    )
                    BoxWithConstraints {
                      val stackedSearch = if (compact) maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.35f
                          else maxWidth < 350.dp || LocalDensity.current.fontScale >= 1.35f
                      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (stackedSearch) CatalogSearchField(
                            query = query, onQueryChange = { catalogUiState.query = it },
                            modifier = Modifier.fillMaxWidth(), onFocusChange = onSearchFocusChange,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!stackedSearch) CatalogSearchField(
                            query = query, onQueryChange = { catalogUiState.query = it },
                            modifier = Modifier.weight(1f), onFocusChange = onSearchFocusChange,
                        )
                        if (compact) {
                            val appearance = LocalGlassAppearance.current
                            val filterLabel = stringResource(R.string.library_filters)
                            Surface(
                                onClick = { catalogUiState.filtersExpanded = !moreFiltersExpanded },
                                shape = RoundedCornerShape(11.dp),
                                color = if (moreFiltersExpanded) appearance.accent.copy(alpha = .24f) else appearance.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, appearance.selectedBorder),
                                modifier = Modifier.semantics { contentDescription = filterLabel; selected = moreFiltersExpanded },
                            ) {
                                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                    Text("☷", color = appearance.text, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        } else FilterChip(
                            selected = moreFiltersExpanded,
                            onClick = { catalogUiState.filtersExpanded = !moreFiltersExpanded },
                            label = { Text(stringResource(R.string.library_filters)) },
                        )
                        CatalogFavoritesButton(
                            selected = favoritesOnly,
                            onClick = { catalogUiState.favoritesOnly = !favoritesOnly },
                        )
                        if (!comparisonSelectionMode) {
                            Box {
                                Surface(
                                    onClick = { actionsExpanded = !actionsExpanded },
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (actionsExpanded) LocalGlassAppearance.current.accent.copy(alpha = .24f) else LocalGlassAppearance.current.surface,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, LocalGlassAppearance.current.selectedBorder),
                                    modifier = Modifier.semantics {
                                        contentDescription = moreActionsDescription
                                    },
                                ) {
                                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                        Text("⋮", style = MaterialTheme.typography.titleLarge, color = LocalGlassAppearance.current.text)
                                    }
                                }
                            }
                        }
                        }
                      }
                    }
                    // A Compose popup is a separate window. Keep compact actions
                    // inside the overlay window so touches cannot reach the camera.
                    if (actionsExpanded && !comparisonSelectionMode) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GlassMenuAction(stringResource(R.string.profile_create), "+") {
                                actionsExpanded = false; onCreateProfile()
                            }
                            GlassMenuAction(stringResource(R.string.profile_compare_short), "⇄") {
                                actionsExpanded = false; onBeginComparison()
                            }
                            selectedCatalogProfile?.takeUnless(PhotoProfile::isFactory)?.let { editable ->
                                GlassMenuAction(stringResource(R.string.profile_edit), "✎") {
                                    actionsExpanded = false; onEditProfile(editable)
                                }
                            }
                        }
                    }
                    if (moreFiltersExpanded) CatalogAdvancedFilters(
                        cameraFacing = cameraFacingFilter,
                        onCameraFacingChange = { catalogUiState.cameraFacingId = it },
                        lens = lensFilter,
                        lensLabel = { lens -> lensLabel(lens)?.let { stringResource(it) } ?: humanizeFilterLabel(lens) },
                        onLensChange = { catalogUiState.lensId = it },
                        scope = scopeFilter,
                        onScopeChange = { catalogUiState.scopeId = it },
                        alphabetical = nameSort,
                        onRecommendedSort = { catalogUiState.alphabetical = false },
                        onNameSort = { catalogUiState.alphabetical = !nameSort },
                        onReset = {
                            catalogUiState.query = ""; catalogUiState.categoryId = "all"; catalogUiState.subcategoryId = "all"; catalogUiState.scopeId = "all"
                            catalogUiState.favoritesOnly = false; catalogUiState.alphabetical = false; catalogUiState.lensId = "all"; catalogUiState.cameraFacingId = "ALL"
                        },
                    )
            }
        }
        item {
            if (comparisonSelectionMode) {
                if (compact) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.profile_compare_selection_count, comparisonProfileIds.size), style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onCancelComparison) { Text(stringResource(R.string.action_cancel)) }
                            Button(onClick = onCompareSelected, enabled = comparisonProfileIds.size == 2) { Text(stringResource(R.string.profile_compare_short)) }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.profile_compare_selection_count, comparisonProfileIds.size), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = onCancelComparison) { Text(stringResource(R.string.action_cancel)) }
                        Button(onClick = onCompareSelected, enabled = comparisonProfileIds.size == 2) { Text(stringResource(R.string.profile_compare_short)) }
                    }
                }
            }
        }
        item {
            Text(
                stringResource(R.string.catalog_category_count, filtered.size),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (filtered.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.library_empty), Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            item(key = "profile-carousel") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    V21ProfileCoverflow(
                        profiles = filtered,
                        selectedProfileId = selectedCatalogProfile?.id,
                        panel = compact,
                        onProfileSelected = {
                            catalogUiState.selectedProfileId = it
                            onCatalogProfileSelected(it)
                        },
                        onOpenProfile = null,
                        onFavorite = { profile -> onFavorite(profile, !profile.isFavorite) },
                        onEditCustom = onEditProfile,
                        reduceMotion = reduceMotion,
                        comparisonMode = comparisonSelectionMode,
                        comparisonSelected = comparisonProfileIds,
                        onToggleComparison = onToggleComparisonProfile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    selectedCatalogProfile?.let { profile ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                var selectedActionsExpanded by remember(profile.id) { mutableStateOf(false) }
                                val actionsDescription = stringResource(R.string.profile_actions)
                                Box(Modifier.fillMaxWidth()) {
                                    ManualProfileInlineDetails(profile, catalogUiState, compact) {
                                        if (selectedActionsExpanded) {
                                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (!profile.isFactory) GlassMenuAction(stringResource(R.string.profile_edit), "✎") {
                                                    selectedActionsExpanded = false; onEditProfile(profile)
                                                }
                                                GlassMenuAction(stringResource(R.string.profile_duplicate), "⧉") {
                                                    selectedActionsExpanded = false; onDuplicateProfile(profile)
                                                }
                                            }
                                        }
                                    }
                                    Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).zIndex(1f),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(11.dp),
                                            color = if (selectedActionsExpanded) LocalGlassAppearance.current.accent.copy(alpha = .24f) else LocalGlassAppearance.current.surface,
                                            border = androidx.compose.foundation.BorderStroke(1.dp, LocalGlassAppearance.current.selectedBorder),
                                        ) {
                                            IconButton(
                                                onClick = { selectedActionsExpanded = !selectedActionsExpanded },
                                                modifier = Modifier.semantics {
                                                    contentDescription = actionsDescription
                                                },
                                            ) { Text("⋮", color = V21Glass.text) }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { if (compact) onReturnToFull() else onOpenCamera(profile.id) },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(stringResource(if (compact) R.string.overlay_return_to_app else R.string.profile_open_camera_manual))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val COMPACT_PROFILE_CAROUSEL_ITEM_INDEX = 5

@Composable
private fun GlassMenuAction(label: String, symbol: String, onClick: () -> Unit) {
    val appearance = LocalGlassAppearance.current
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = appearance.surface,
        contentColor = appearance.text,
        border = androidx.compose.foundation.BorderStroke(1.dp, appearance.selectedBorder),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(symbol, color = appearance.accent, style = MaterialTheme.typography.titleMedium)
            Text(label, color = appearance.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ProfileCard(
    profile: PhotoProfile,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    comparisonSelected: Boolean = false,
    onToggleComparison: (() -> Unit)? = null,
) {
    val editDescription = stringResource(R.string.profile_edit)
    val favoriteActionDescription = stringResource(
        if (profile.isFavorite) R.string.favorite_remove else R.string.favorite_add,
    )
    val subcategoryIds by ManualGuideV2Store.subcategoryIds.collectAsState()
    val sourceId = ManualGuideV2Store.sourceProfileId(profile) ?: profile.id
    val subcategory = profile.subcategoryId ?: subcategoryIds[sourceId]
    val subtitle = if (subcategory != null) subcategoryLabel(subcategory) else stringResource(profile.mainCatalogCategory().label)
    GlassCard(onClick = onClick, modifier = modifier.fillMaxWidth(), selected = comparisonSelected) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                ProfileArtwork(profile.id, profile.name, customArtworkKey = profile.customArtworkKey, fallbackFactoryArtworkId = profile.derivedFromFactoryId, artworkScale = profile.artworkScale, artworkOffsetX = profile.artworkOffsetX, artworkOffsetY = profile.artworkOffsetY)
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.12f))))
                        .padding(start = 7.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    onEdit?.let { edit ->
                        IconButton(onClick = edit, modifier = Modifier.semantics {
                            contentDescription = editDescription
                        }) { Text("✎", color = Color.White, style = MaterialTheme.typography.titleMedium) }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = onFavorite,
                        modifier = Modifier
                            .semantics {
                                contentDescription = favoriteActionDescription
                            },
                    ) {
                        Text(if (profile.isFavorite) "★" else "☆", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }
                onToggleComparison?.let { toggle ->
                    TextButton(
                        onClick = toggle,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
                    ) {
                        Text(
                            stringResource(if (comparisonSelected) R.string.profile_compare_selected else R.string.profile_compare_select),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            Text(profile.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CatalogCategoryCard(
    label: String,
    count: Int,
    favoriteCount: Int,
    icon: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(icon, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.catalog_category_count, count), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (favoriteCount > 0) Text(stringResource(R.string.catalog_category_favorites, favoriteCount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private suspend fun LazyListState.animateItemToCenter(index: Int) {
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) scrollToItem(index)
    centerCurrentItem(index, animated = true)
}

private suspend fun LazyListState.centerCurrentItem(index: Int, animated: Boolean) {
    val visibleItem = snapshotFlow { layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } }
        .filterNotNull()
        .first()
    val layout = layoutInfo
    val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
    val delta = (visibleItem.offset + visibleItem.size / 2 - viewportCenter).toFloat()
    if (animated) animateScrollBy(delta) else scrollBy(delta)
}

@Composable
private fun ProfileDetailScreen(
    profile: PhotoProfile,
    showManualGuidance: Boolean,
    experimentalEdition: Boolean,
    versions: List<ProfileVersion>,
    cameraVersion: String?,
    qualityPreference: UserQualityPreference,
    onBack: () -> Unit,
    onOpenCamera: (String) -> Unit,
    onOpenFloatingOverlay: (String?) -> Unit,
    onFavorite: (PhotoProfile, Boolean) -> Unit,
    onRestoreVersion: suspend (Long) -> Boolean,
    onEdit: (PhotoProfile) -> Unit,
    onDuplicate: (PhotoProfile) -> Unit,
    onDeleteProfile: suspend (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val scope = rememberCoroutineScope()
    val target = remember(cameraVersion) { AndroidCameraTargetFactory.detect(context, cameraVersion) }
    val planner = remember { ProfileApplicationPlanner() }
    val plan = remember(profile, target, planner) { target?.let { planner.plan(profile, it) } }
    val adaptationSpec = remember(profile) { FactoryProfileAdaptationCatalog.specificationFor(profile) }
    val adaptation = remember(profile, target, adaptationSpec, planner, qualityPreference) {
        target?.let { camera ->
            planner.assessCapabilities(
                profile = profile,
                specification = adaptationSpec,
                facts = emptyList(),
                scope = CameraCapabilityScope(
                    manufacturer = camera.manufacturer,
                    deviceModelCode = camera.deviceModelCode,
                    systemBuild = camera.systemBuild,
                    cameraPackage = requireNotNull(camera.cameraPackage),
                    cameraVersion = camera.cameraVersion,
                    cameraId = null,
                    cameraFacing = camera.activeCameraFacing,
                    lensId = camera.activeLensId,
                    modeId = null,
                    runtimeKind = if (camera.isSimulation) {
                        CapabilityRuntimeKind.SIMULATED_CAMERA_FIXTURE
                    } else {
                        CapabilityRuntimeKind.PHYSICAL_CAMERA
                    },
                ),
                qualityPreference = qualityPreference,
            )
        }
    }
    var versionToRestore by remember(profile.id) { mutableStateOf<ProfileVersion?>(null) }
    var restoreFailed by remember(profile.id) { mutableStateOf(false) }
    var deleteConfirmation by remember(profile.id) { mutableStateOf(false) }
    var deleteFailed by remember(profile.id) { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ProfileArtwork(profile.id, profile.name, customArtworkKey = profile.customArtworkKey, fallbackFactoryArtworkId = profile.derivedFromFactoryId, artworkScale = profile.artworkScale, artworkOffsetX = profile.artworkOffsetX, artworkOffsetY = profile.artworkOffsetY)
            TextButton(onClick = onBack) { Text("‹  ${stringResource(R.string.action_back)}") }
            Text(profile.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(captureTypeLabel(profile.captureType)), color = MaterialTheme.colorScheme.primary)
            Text(stringResource(profileCameraScopeLabel(profile)), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(categoryLabel(profile.categoryId)), color = MaterialTheme.colorScheme.primary)
            if (profile.tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    profile.tags.forEachIndexed { index, tag ->
                        if (index > 0) Text("·")
                        val label = tagLabel(tag)
                        Text(
                            if (label == null) tag.replace('-', ' ') else stringResource(label),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Text(profile.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { InfoCard(title = stringResource(R.string.profile_intent), body = profile.intent) }
        item { ManualProfileParameterSection(profile) }
        if (showManualGuidance) {
            item { ManualProfileRecommendations(profile) }
        }
        if (profile.recommendedConditions.isNotEmpty()) {
            item { BulletCard(stringResource(R.string.profile_conditions), profile.recommendedConditions) }
        }
        if (profile.warnings.isNotEmpty()) {
            item { BulletCard(stringResource(R.string.profile_warnings), profile.warnings) }
        }
        item {
            InfoCard(
                title = stringResource(R.string.profile_compatibility),
                body = when {
                    plan == null -> stringResource(R.string.profile_camera_unknown)
                    plan.compatibility.physicallyValidated -> stringResource(R.string.profile_xiaomi_compatibility)
                    else -> stringResource(R.string.profile_manual_compatibility)
                },
            )
        }
        if (adaptationSpec.alternatives.isNotEmpty()) {
            item {
                BulletCard(
                    title = stringResource(R.string.profile_adaptation_alternatives),
                    lines = adaptationSpec.alternatives.map { alternative ->
                        stringResource(
                            R.string.profile_adaptation_alternative_item,
                            stringResource(parameterLabel(alternative.functionId)),
                            stringResource(alternativeChoiceLabel(alternative.choiceCode)),
                            stringResource(alternativeRationaleLabel(alternative.rationaleCode)),
                        )
                    },
                )
            }
        }
        item {
            val adaptiveBody = when {
                adaptationSpec.capabilityNeeds.isEmpty() -> stringResource(R.string.profile_adaptation_no_needs)
                adaptation == null -> stringResource(R.string.profile_adaptation_camera_unknown)
                else -> stringResource(
                    R.string.profile_adaptation_evidence,
                    adaptation.needs.size,
                    adaptation.needs.count { it.readbackVerified },
                    adaptation.needs.count { it.readiness == ProfileCapabilityReadiness.AUTOMATION_CANDIDATE },
                )
            }
            InfoCard(title = stringResource(R.string.profile_adaptation_status), body = adaptiveBody)
            adaptation?.let { assessment ->
                val priorities = assessment.resolvedQualityPriorities.map { priority ->
                    stringResource(qualityPriorityLabel(priority))
                }.joinToString()
                Text(
                    stringResource(R.string.profile_quality_priorities, priorities),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (assessment.needs.isNotEmpty()) {
                    BulletCard(
                        title = stringResource(R.string.profile_adaptation_need_domains),
                        lines = assessment.needs.map { need ->
                            "${stringResource(capabilityFunctionLabel(need.functionId))}: " +
                                stringResource(capabilityDomainFitLabel(need.domainFit))
                        },
                    )
                }
            }
            val relationshipLines = adaptation?.relationships?.map { relationship ->
                stringResource(
                    R.string.profile_relationship_item,
                    stringResource(capabilityFunctionLabel(relationship.firstFunctionId)),
                    stringResource(capabilityFunctionLabel(relationship.secondFunctionId)),
                    stringResource(relationshipReadinessLabel(relationship.readiness)),
                )
            } ?: adaptationSpec.constraints.map { relationship ->
                stringResource(
                    R.string.profile_relationship_item,
                    stringResource(capabilityFunctionLabel(relationship.firstFunctionId)),
                    stringResource(capabilityFunctionLabel(relationship.secondFunctionId)),
                    stringResource(R.string.relationship_camera_unidentified),
                )
            }
            val relationshipLinesWithContext = if (adaptation != null && adaptationSpec.constraints.isNotEmpty()) {
                relationshipLines.orEmpty() + stringResource(R.string.relationship_camera_unidentified)
            } else {
                relationshipLines.orEmpty()
            }
            if (relationshipLinesWithContext.isNotEmpty()) {
                BulletCard(stringResource(R.string.profile_relationships_title), relationshipLinesWithContext)
            }
        }
        if (!profile.isFactory) {
            item { Text(stringResource(R.string.profile_history_title), style = MaterialTheme.typography.titleLarge) }
            if (versions.isEmpty()) {
                item { Text(stringResource(R.string.profile_history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(versions, key = ProfileVersion::id) { version ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.profile_history_version, version.versionNumber), fontWeight = FontWeight.SemiBold)
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
                                    .format(Date(version.createdAtEpochMillis)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val changedLabels = version.changedKeys.map { key ->
                                if (key == PROFILE_DETAILS_CHANGED) stringResource(R.string.profile_history_details_changed)
                                else stringResource(parameterLabel(key))
                            }
                            Text(
                                if (changedLabels.isEmpty()) stringResource(R.string.profile_history_initial)
                                else stringResource(R.string.profile_history_changed, changedLabels.joinToString()),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (showManualGuidance) ManualProfileRecommendations(version.snapshot, compact = true)
                            OutlinedButton(onClick = { versionToRestore = version }) {
                                Text(stringResource(R.string.profile_history_restore))
                            }
                        }
                    }
                }
            }
            if (restoreFailed) {
                item { Text(stringResource(R.string.profile_history_restore_failed), color = MaterialTheme.colorScheme.error) }
            }
        }
        if (profile.tripodRecommendation != null) item { InfoCard(stringResource(R.string.profile_tripod), profile.tripodRecommendation) }
        displayableLensRecommendation(profile)?.let { recommendedLens -> item {
            InfoCard(stringResource(R.string.profile_lens), recommendedLensDisplay(recommendedLens))
        } }
        if (profile.accessories.isNotEmpty()) item {
            BulletCard(stringResource(R.string.profile_accessories), profile.accessories.map { accessory ->
                listOf(stringResource(accessoryTypeLabel(accessory.typeCode)), accessory.name, accessory.brand, accessory.model,
                    accessory.statedMagnification.takeIf(String::isNotBlank)?.let { "×$it" },
                    accessory.workingDistance.takeIf(String::isNotBlank)?.let { "${stringResource(R.string.accessory_working_distance)}: $it" },
                    accessory.recommendedPhoneLens.takeIf(String::isNotBlank)?.let { lens ->
                        val value = lensLabel(lens)?.let { stringResource(it) } ?: lens.replace('-', ' ').replace('_', ' ')
                        "${stringResource(R.string.accessory_phone_lens)}: $value"
                    },
                    accessory.observations, accessory.calibrationNotes)
                    .filterNotNull().filter(String::isNotBlank).joinToString(" · ")
            })
        }
        if (profile.adaptationRules.isNotEmpty()) item { BulletCard(stringResource(R.string.profile_adaptations), profile.adaptationRules) }
        item {
            InfoCard(
                title = stringResource(R.string.profile_application_status),
                body = plan?.executableParameters?.takeIf { it.isNotEmpty() }?.joinToString { it.key }
                    ?.let { stringResource(R.string.profile_iso_ready, it) }
                    ?: stringResource(R.string.profile_application_manual),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onFavorite(profile, !profile.isFavorite) }) {
                    Text(stringResource(if (profile.isFavorite) R.string.favorite_remove else R.string.favorite_add))
                }
                if (!profile.isFactory) Button(onClick = { onEdit(profile) }) {
                    Text(stringResource(R.string.profile_edit))
                }
                OutlinedButton(onClick = { onDuplicate(profile) }) {
                    Text(stringResource(R.string.profile_duplicate))
                }
            }
            if (!profile.isFactory) {
                OutlinedButton(
                    onClick = { deleteConfirmation = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.profile_delete)) }
                if (deleteFailed) Text(stringResource(R.string.profile_delete_failed), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { onOpenCamera(profile.id) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.profile_open_camera_manual))
            }
            OutlinedButton(
                onClick = { onOpenFloatingOverlay(if (experimentalEdition) null else profile.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.overlay_launch))
            }
            Text(stringResource(R.string.profile_values_are_suggestions), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    versionToRestore?.let { version ->
        AlertDialog(
            onDismissRequest = { versionToRestore = null },
            title = { Text(stringResource(R.string.profile_history_restore_title)) },
            text = { Text(stringResource(R.string.profile_history_restore_confirm, version.versionNumber)) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val restored = runCatching { onRestoreVersion(version.id) }.getOrDefault(false)
                        restoreFailed = !restored
                        if (restored) versionToRestore = null
                    }
                }) { Text(stringResource(R.string.profile_history_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { versionToRestore = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (deleteConfirmation) {
        AlertDialog(
            onDismissRequest = { deleteConfirmation = false },
            title = { Text(stringResource(R.string.profile_delete_title)) },
            text = { Text(stringResource(R.string.profile_delete_confirm, profile.name)) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val deleted = runCatching { onDeleteProfile(profile.id) }.getOrDefault(false)
                        deleteFailed = !deleted
                        deleteConfirmation = false
                        if (deleted) onBack()
                    }
                }) { Text(stringResource(R.string.profile_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmation = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
internal fun ProfileComparisonScreen(
    profiles: List<PhotoProfile>,
    allProfiles: List<PhotoProfile>,
    catalogUiState: CatalogUiState,
    onReplaceProfile: (slot: Int, profileId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val guides by ManualGuideV2Store.guides.collectAsState()
    val subcategories by ManualGuideV2Store.subcategoryIds.collectAsState()
    // Both comparison columns draw from the same catalog. Build the expensive text index and
    // category/subcategory groups once, rather than twice when the comparison screen opens.
    val pickerGroups = remember(allProfiles, subcategories) {
        allProfiles.asSequence()
            .map { profile ->
                ComparisonSearchProfile(
                    profile = profile,
                    searchIndex = buildString {
                        append(profile.name).append(' ')
                        append(profile.description).append(' ')
                        append(profile.intent).append(' ')
                        append(profile.categoryId).append(' ')
                        profile.tags.forEach { append(it).append(' ') }
                    }.lowercase(),
                )
            }
            .groupBy { it.profile.mainCatalogCategory() }
            .entries.sortedBy { it.key.ordinal }
            .map { (category, categoryProfiles) ->
                ComparisonCategoryGroup(
                    category = category,
                    subcategories = categoryProfiles.groupBy { indexed ->
                        val profile = indexed.profile
                        (profile.subcategoryId ?: subcategories[ManualGuideV2Store.sourceProfileId(profile) ?: profile.id]).orEmpty()
                    }.entries.sortedBy { it.key }.map { it.key to it.value },
                )
            }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹  ${stringResource(R.string.action_back)}") }
            Text(stringResource(R.string.profile_compare_title_manual), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.profile_compare_manual_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                profiles.take(2).forEachIndexed { index, profile ->
                    ComparisonProfileColumn(
                        profile = profile,
                        catalogUiState = catalogUiState,
                        pickerGroups = pickerGroups,
                        excludedId = profiles.getOrNull(1 - index)?.id,
                        guide = guides[ManualGuideV2Store.sourceProfileId(profile) ?: profile.id],
                        onReplaceProfile = { onReplaceProfile(index, it) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonProfileColumn(
    profile: PhotoProfile,
    catalogUiState: CatalogUiState,
    pickerGroups: List<ComparisonCategoryGroup>,
    excludedId: String?,
    guide: ManualGuideV2?,
    onReplaceProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val variant = profile.selectedVariant(catalogUiState.variantId(profile.id))
    val displayedProfile = variant?.let { profile.copy(parameters = it.parameters) } ?: profile
    val guideSections = listOf(
        R.string.manual_guide_primary to guide?.primary.orEmpty(),
        R.string.manual_guide_advanced to guide?.advanced.orEmpty(),
        R.string.manual_guide_manufacturer to guide?.manufacturerOptions.orEmpty(),
    )
    val guideKeys = guideSections.flatMap { (_, rows) -> rows.flatMap { it.profileParameterKeys() + listOfNotNull(it.parameterReference) } }.toSet()
    val otherParameters = displayedProfile.parameters.filterNot { it.key in guideKeys }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ComparisonProfilePicker(
            profile = profile,
            groups = pickerGroups,
            excludedId = excludedId,
            onSelect = onReplaceProfile,
            modifier = Modifier.fillMaxWidth(),
        )
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ProfileArtwork(profile.id, profile.name, customArtworkKey = profile.customArtworkKey, fallbackFactoryArtworkId = profile.derivedFromFactoryId, artworkScale = profile.artworkScale, artworkOffsetX = profile.artworkOffsetX, artworkOffsetY = profile.artworkOffsetY)
                Text(profile.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(captureTypeLabel(profile.captureType)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(categoryLabel(profile.categoryId)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(profileCameraScopeLabel(profile)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                profile.description.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (profile.variants.any { it.solarFilterRequired } && !catalogUiState.solarFilterConfirmed(profile.id)) {
            Text("Confirma el filtro solar certificado en el perfil antes de consultar sus valores.")
            return@Column
        }
        variant?.let { Text(it.name, style = MaterialTheme.typography.labelLarge) }
        guide?.objective?.takeIf(String::isNotBlank)?.let {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(it, Modifier.padding(9.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        guideSections.forEach { (title, rows) ->
            if (rows.isNotEmpty()) {
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                rows.distinctBy { it.key }.forEach { originalRow ->
                    val row = originalRow.resolveFromProfile(displayedProfile, variant != null)
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(row.recommendation.ifBlank { stringResource(R.string.profile_compare_not_applicable) }, style = MaterialTheme.typography.bodySmall)
                            (if (variant != null && variant.id != profile.variants.firstOrNull()?.id) variant.condition else row.condition)
                                .takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            row.fallback.takeIf(String::isNotBlank)?.let { Text("${stringResource(R.string.manual_guide_alternative)} $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
        if (otherParameters.isNotEmpty()) {
            Text(stringResource(R.string.profile_compare_parameters_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            otherParameters.forEach { parameter ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(stringResource(parameterLabel(parameter.key)), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(parameterDisplay(parameter), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        val notes = listOfNotNull(
            guide?.adjustment?.takeIf(String::isNotBlank),
            guide?.compatibilityNote?.takeIf(String::isNotBlank),
            guide?.cameraVariantsNote?.takeIf(String::isNotBlank),
        )
        if (notes.isNotEmpty()) BulletCard(stringResource(R.string.manual_guide_alternatives), notes)
        if (profile.recommendedConditions.isNotEmpty()) BulletCard(stringResource(R.string.profile_conditions), profile.recommendedConditions)
        if (profile.warnings.isNotEmpty()) BulletCard(stringResource(R.string.profile_warnings), profile.warnings)
    }
}

@Composable
private fun ComparisonProfilePicker(
    profile: PhotoProfile,
    groups: List<ComparisonCategoryGroup>,
    excludedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(profile.id) { mutableStateOf(false) }
    var query by remember(profile.id) { mutableStateOf("") }
    // Filter only the cached strings on each keystroke. The two selectors share the same index,
    // and category/subcategory labels stay informational rather than selectable.
    val visibleCategoryGroups = remember(groups, excludedId, query) {
        val needle = query.trim().lowercase()
        groups.mapNotNull { group ->
            val visibleSubcategories = group.subcategories.mapNotNull { (subcategory, candidates) ->
                val matches = candidates.filter {
                    it.profile.id != excludedId && (needle.isBlank() || needle in it.searchIndex)
                }
                if (matches.isEmpty()) null else subcategory to matches
            }
            if (visibleSubcategories.isEmpty()) null else group.category to visibleSubcategories
        }
    }
    val visibleRows = remember(visibleCategoryGroups) {
        buildList {
            visibleCategoryGroups.forEach { (category, subcategoryGroups) ->
                add(ComparisonPickerRow.Category(category))
                subcategoryGroups.forEach { (subcategory, candidates) ->
                    add(ComparisonPickerRow.Subcategory(category.id, subcategory))
                    candidates.forEach { add(ComparisonPickerRow.Profile(it)) }
                }
            }
        }
    }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(profile.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (expanded) Popup(
            alignment = Alignment.TopStart,
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = true, dismissOnClickOutside = true),
        ) {
            Surface(
                modifier = Modifier.widthIn(min = 260.dp, max = 340.dp).heightIn(min = 320.dp, max = 520.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
            ) {
            Column(Modifier.fillMaxSize().padding(vertical = 4.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    label = { Text(stringResource(R.string.library_search_short)) },
                    singleLine = true,
                )
                LazyColumn(Modifier.weight(1f)) {
                    items(visibleRows, key = ComparisonPickerRow::key) { row ->
                        when (row) {
                            is ComparisonPickerRow.Category -> {
                            Text(
                                stringResource(row.value.label),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            }
                            is ComparisonPickerRow.Subcategory -> {
                                Text(
                                    if (row.value.isBlank()) stringResource(R.string.compare_uncategorized)
                                    else stringResource(R.string.compare_subcategory_heading, subcategoryLabel(row.value)),
                                    modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 4.dp, bottom = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            is ComparisonPickerRow.Profile -> {
                                val option = row.value.profile
                                DropdownMenuItem(
                                    text = { Text(option.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        ProfileArtwork(
                                            profileId = option.id,
                                            profileName = option.name,
                                            fallbackFactoryArtworkId = option.derivedFromFactoryId,
                                            modifier = Modifier.size(24.dp),
                                            forceAspectRatio = false,
                                            fillWidth = false,
                                            customArtworkKey = option.customArtworkKey,
                                            artworkScale = option.artworkScale,
                                            artworkOffsetX = option.artworkOffsetX,
                                            artworkOffsetY = option.artworkOffsetY,
                                        )
                                    },
                                    onClick = { onSelect(option.id); expanded = false; query = "" },
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
internal fun ProfileEditorScreen(
    profile: PhotoProfile,
    catalogProfiles: List<PhotoProfile>,
    onCancel: () -> Unit,
    onSave: suspend (PhotoProfile) -> Boolean,
    onDelete: suspend (String) -> Boolean,
    allowDelete: Boolean,
    inlineDeleteConfirmation: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var name by remember(profile.id) { mutableStateOf(profile.name) }
    var description by remember(profile.id) { mutableStateOf(profile.description) }
    var intent by remember(profile.id) { mutableStateOf(profile.intent) }
    var category by remember(profile.id) { mutableStateOf(profile.categoryId) }
    val subcategoryGuideIds by ManualGuideV2Store.subcategoryIds.collectAsState()
    val existingSubcategory = profile.subcategoryId
        ?: subcategoryGuideIds[ManualGuideV2Store.sourceProfileId(profile) ?: profile.id]
    var subcategory by remember(profile.id) { mutableStateOf(existingSubcategory) }
    var modality by remember(profile.id) { mutableStateOf(profile.modality) }
    var captureType by remember(profile.id) { mutableStateOf(profile.captureType) }
    var cameraFacing by remember(profile.id) { mutableStateOf(profile.requiredCameraFacing ?: profile.preferredCameraFacing) }
    var tagsText by remember(profile.id) { mutableStateOf(profile.tags.joinToString(", ")) }
    var conditionsText by remember(profile.id) { mutableStateOf(profile.recommendedConditions.joinToString("\n")) }
    var warningsText by remember(profile.id) { mutableStateOf(profile.warnings.joinToString("\n")) }
    var adaptationsText by remember(profile.id) { mutableStateOf(profile.adaptationRules.joinToString("\n")) }
    var error by remember(profile.id) { mutableStateOf(false) }
    var saved by remember(profile.id) { mutableStateOf(false) }
    var deleteConfirmation by remember(profile.id) { mutableStateOf(false) }
    var deleteFailed by remember(profile.id) { mutableStateOf(false) }
    var customArtworkKey by remember(profile.id) { mutableStateOf(profile.customArtworkKey) }
    var artworkScale by remember(profile.id) { mutableFloatStateOf(profile.artworkScale) }
    var artworkOffsetX by remember(profile.id) { mutableFloatStateOf(profile.artworkOffsetX) }
    var artworkOffsetY by remember(profile.id) { mutableFloatStateOf(profile.artworkOffsetY) }
    var artworkError by remember(profile.id) { mutableStateOf<String?>(null) }
    var modalityMenuExpanded by remember { mutableStateOf(false) }
    var captureTypeMenuExpanded by remember { mutableStateOf(false) }
    var cameraFacingMenuExpanded by remember { mutableStateOf(false) }
    var addMenuExpanded by remember { mutableStateOf(false) }
    var accessoryMenuExpanded by remember { mutableStateOf(false) }
    val deleteActionLabel = stringResource(R.string.profile_delete)
    val parameterDrafts = remember(profile.id) { mutableStateListOf<ParameterDraft>().apply { addAll(profile.parameters.map(::draftFrom)) } }
    val variantDrafts = remember(profile.id) {
        mutableStateListOf<VariantDraft>().apply {
            addAll(profile.variants.map { VariantDraft(it.id, it.name, it.condition, it.caution, it.parameters.map(::draftFrom), it) })
        }
    }
    var editingVariant by remember(profile.id) { mutableStateOf<String?>(null) }
    editingVariant?.let { id ->
        VariantEditorDialog(id, variantDrafts, onUpdated = { updated ->
            if (variantDrafts.firstOrNull()?.id == updated.id) {
                parameterDrafts.clear()
                parameterDrafts.addAll(updated.parameters)
            }
        }) { editingVariant = null }
    }
    val accessoryDrafts = remember(profile.id) { mutableStateListOf<ProfileAccessory>().apply { addAll(profile.accessories) } }
    val scope = rememberCoroutineScope()
    val editorListState = rememberLazyListState()
    LaunchedEffect(deleteConfirmation, inlineDeleteConfirmation) {
        if (deleteConfirmation && inlineDeleteConfirmation) {
            editorListState.animateScrollToItem((editorListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
        }
    }
    val importArtwork: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                val previousDraft = customArtworkKey
                val result = runCatching { withContext(Dispatchers.IO) { ProfileArtworkFiles.importFromUri(context, uri) } }
                result.onSuccess { key ->
                    customArtworkKey = key
                    artworkError = null
                    if (previousDraft != null && previousDraft != profile.customArtworkKey) ProfileArtworkFiles.discardDraft(context, previousDraft)
                }.onFailure { artworkError = it.message ?: "No se pudo cargar la imagen." }
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> importArtwork(uri) }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> importArtwork(uri) }
    val cancelEditor = {
        if (customArtworkKey != profile.customArtworkKey) ProfileArtworkFiles.discardDraft(context, customArtworkKey)
        onCancel()
    }
    val confirmDeleteProfile: () -> Unit = {
        scope.launch {
            val deleted = runCatching { onDelete(profile.id) }.getOrDefault(false)
            deleteFailed = !deleted
            deleteConfirmation = false
            if (deleted) cancelEditor()
        }
    }
    val usedKeys = parameterDrafts.map(ParameterDraft::key).toSet()
    val availableKeys = editableParameterKeysFor(captureType).filterNot(usedKeys::contains)
    val availableSubcategories = remember(catalogProfiles, category, subcategoryGuideIds) {
        val retainedCustomSubcategory = profile.subcategoryId.takeIf {
            category == profile.categoryId || category == profile.mainCatalogCategory().id
        }
        catalogProfiles.asSequence()
            .filter { it.mainCatalogCategory().id == category || it.categoryId == category }
            .mapNotNull { candidate ->
                candidate.subcategoryId
                    ?: subcategoryGuideIds[ManualGuideV2Store.sourceProfileId(candidate) ?: candidate.id]
            }
            .plus(listOfNotNull(retainedCustomSubcategory))
            .distinct()
            .sorted()
            .toList()
    }
    LaunchedEffect(category, availableSubcategories) {
        if (subcategory != null && subcategory !in availableSubcategories) subcategory = null
    }

    LazyColumn(
        state = editorListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TextButton(onClick = cancelEditor) { Text("‹  ${stringResource(R.string.action_cancel)}") }
            Text(stringResource(R.string.editor_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.editor_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_name)) }, singleLine = true) }
        item { OutlinedTextField(description, { description = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_description)) }, minLines = 2) }
        item { OutlinedTextField(intent, { intent = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_intent)) }, minLines = 2) }
        item {
            BoxMenu(
                label = stringResource(modalityLabel(modality)),
                expanded = modalityMenuExpanded,
                onExpand = { modalityMenuExpanded = true },
                onDismiss = { modalityMenuExpanded = false },
                options = listOf(ProfileModality.PHOTO to R.string.catalog_photo, ProfileModality.VIDEO to R.string.catalog_video),
                onSelect = { selected ->
                    modality = selected
                    captureType = if (selected == ProfileModality.PHOTO) ProfileCaptureType.STILL
                    else if (captureType == ProfileCaptureType.STILL) ProfileCaptureType.STANDARD_VIDEO else captureType
                    modalityMenuExpanded = false
                },
                title = stringResource(R.string.profile_modality),
            )
        }
        if (modality == ProfileModality.VIDEO) {
            item {
                BoxMenu(
                    label = stringResource(captureTypeLabel(captureType)),
                    expanded = captureTypeMenuExpanded,
                    onExpand = { captureTypeMenuExpanded = true },
                    onDismiss = { captureTypeMenuExpanded = false },
                    options = listOf(
                        ProfileCaptureType.STANDARD_VIDEO to R.string.capture_standard_video,
                        ProfileCaptureType.PROFESSIONAL_VIDEO to R.string.capture_professional_video,
                        ProfileCaptureType.SLOW_MOTION to R.string.capture_slow_motion,
                        ProfileCaptureType.TIME_LAPSE to R.string.catalog_time_lapse,
                    ),
                    onSelect = { selected -> captureType = selected; captureTypeMenuExpanded = false },
                    title = stringResource(R.string.profile_capture_type),
                )
            }
        }
        item {
            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profile_tags)) },
                supportingText = { Text(stringResource(R.string.profile_tags_help)) },
                singleLine = true,
            )
        }
        item {
            CategoryPicker(category, onSelect = { category = it })
        }
        item { SubcategoryPicker(subcategory, availableSubcategories, onSelect = { subcategory = it }) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_representative_image), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.profile_representative_image_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ProfileArtwork(
                        profile.id, profile.name, customArtworkKey = customArtworkKey, fallbackFactoryArtworkId = profile.derivedFromFactoryId,
                        artworkScale = artworkScale, artworkOffsetX = artworkOffsetX, artworkOffsetY = artworkOffsetY,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text(stringResource(R.string.profile_choose_gallery))
                        }
                        OutlinedButton(onClick = { documentPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp")) }) {
                            Text(stringResource(R.string.profile_choose_files))
                        }
                        if (customArtworkKey != null) TextButton(onClick = {
                            if (customArtworkKey != profile.customArtworkKey) ProfileArtworkFiles.discardDraft(context, customArtworkKey)
                            customArtworkKey = null
                            artworkScale = 1f; artworkOffsetX = 0f; artworkOffsetY = 0f
                        }) { Text(stringResource(R.string.profile_remove_image)) }
                    }
                    Text(stringResource(R.string.profile_crop_zoom), style = MaterialTheme.typography.labelSmall)
                    Slider(artworkScale, onValueChange = { artworkScale = it }, valueRange = 1f..2.5f)
                    Text(stringResource(R.string.profile_crop_horizontal), style = MaterialTheme.typography.labelSmall)
                    Slider(artworkOffsetX, onValueChange = { artworkOffsetX = it }, valueRange = -0.45f..0.45f)
                    Text(stringResource(R.string.profile_crop_vertical), style = MaterialTheme.typography.labelSmall)
                    Slider(artworkOffsetY, onValueChange = { artworkOffsetY = it }, valueRange = -0.45f..0.45f)
                    artworkError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.editor_compatibility_notes), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.editor_lines_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(conditionsText, { conditionsText = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_conditions)) }, minLines = 2)
                    OutlinedTextField(warningsText, { warningsText = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_warnings)) }, minLines = 2)
                    OutlinedTextField(adaptationsText, { adaptationsText = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_adaptations)) }, minLines = 2)
                }
            }
        }
        item {
            BoxMenu(
                label = stringResource(cameraFacingLabel(cameraFacing)),
                expanded = cameraFacingMenuExpanded,
                onExpand = { cameraFacingMenuExpanded = true },
                onDismiss = { cameraFacingMenuExpanded = false },
                options = ProfileCameraFacing.entries.map { it to cameraFacingLabel(it) },
                onSelect = { cameraFacing = it; cameraFacingMenuExpanded = false },
                title = stringResource(R.string.profile_camera_scope),
            )
        }
        item {
            Text(stringResource(R.string.profile_accessories), style = MaterialTheme.typography.titleLarge)
            if (accessoryDrafts.isEmpty()) {
                Text(stringResource(R.string.accessory_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(accessoryDrafts, key = ProfileAccessory::id) { accessory ->
            val index = accessoryDrafts.indexOfFirst { it.id == accessory.id }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(accessoryTypeLabel(accessory.typeCode)), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { if (index >= 0) accessoryDrafts.removeAt(index) }) { Text(stringResource(R.string.accessory_remove)) }
                    }
                    OutlinedTextField(accessory.name, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(name = value) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.accessory_name)) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(accessory.brand, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(brand = value) }, Modifier.weight(1f), label = { Text(stringResource(R.string.accessory_brand)) }, singleLine = true)
                        OutlinedTextField(accessory.model, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(model = value) }, Modifier.weight(1f), label = { Text(stringResource(R.string.accessory_model)) }, singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(accessory.statedMagnification, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(statedMagnification = value) }, Modifier.weight(1f), label = { Text(stringResource(R.string.accessory_magnification)) }, singleLine = true)
                        OutlinedTextField(accessory.workingDistance, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(workingDistance = value) }, Modifier.weight(1f), label = { Text(stringResource(R.string.accessory_working_distance)) }, singleLine = true)
                    }
                    OutlinedTextField(accessory.recommendedPhoneLens, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(recommendedPhoneLens = value) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.accessory_phone_lens)) }, singleLine = true)
                    OutlinedTextField(accessory.observations, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(observations = value) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.accessory_observations)) }, minLines = 2)
                    OutlinedTextField(accessory.calibrationNotes, { value -> if (index >= 0) accessoryDrafts[index] = accessory.copy(calibrationNotes = value) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.accessory_calibration)) }, minLines = 2)
                }
            }
        }
        item {
            Box {
                OutlinedButton(onClick = { accessoryMenuExpanded = true }) { Text(stringResource(R.string.accessory_add)) }
                DropdownMenu(expanded = accessoryMenuExpanded, onDismissRequest = { accessoryMenuExpanded = false }) {
                    listOf(
                        ProfileAccessoryTypes.MACRO_LENS, ProfileAccessoryTypes.TELEPHOTO, ProfileAccessoryTypes.TELESCOPE,
                        ProfileAccessoryTypes.ND_FILTER, ProfileAccessoryTypes.POLARIZER, ProfileAccessoryTypes.TRIPOD,
                        ProfileAccessoryTypes.LIGHTING, ProfileAccessoryTypes.CUSTOM,
                    ).forEach { type -> DropdownMenuItem(
                        text = { Text(stringResource(accessoryTypeLabel(type))) },
                        onClick = {
                            accessoryDrafts += ProfileAccessory(id = UUID.randomUUID().toString(), typeCode = type)
                            accessoryMenuExpanded = false
                        },
                    ) }
                }
            }
        }
        item {
            Text(stringResource(R.string.profile_parameters), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.editor_parameter_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Text("Configuraciones alternativas", style = MaterialTheme.typography.titleMedium)
            variantDrafts.forEach { variant ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(variant.name, Modifier.weight(1f))
                    TextButton(onClick = { editingVariant = variant.id }) { Text("Editar") }
                    TextButton(onClick = {
                        if (variantDrafts.size < 32) variantDrafts += variant.copy(id = UUID.randomUUID().toString(), name = variant.name + " (copia)")
                    }) { Text("Duplicar") }
                    TextButton(enabled = variantDrafts.size > 1, onClick = {
                        val wasFirst = variantDrafts.firstOrNull()?.id == variant.id
                        variantDrafts.remove(variant)
                        if (wasFirst) variantDrafts.firstOrNull()?.let {
                            parameterDrafts.clear()
                            parameterDrafts.addAll(it.parameters)
                        }
                    }) { Text("Eliminar") }
                }
            }
            TextButton(enabled = variantDrafts.size < 32, onClick = {
                val id = UUID.randomUUID().toString()
                variantDrafts += VariantDraft(id, "Alternativa", "", "", parameterDrafts.toList())
                editingVariant = id
            }) { Text("Añadir alternativa") }
        }
        val groups = parameterDrafts.groupBy { parameterGroup(it.key) }
        groups.forEach { (group, drafts) ->
            item(key = "group-$group") { Text(stringResource(group), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
            items(drafts, key = ParameterDraft::key) { draft ->
                val index = parameterDrafts.indexOfFirst { it.key == draft.key }
                ParameterEditorRow(
                    draft = draft,
                    onChange = { replacement -> if (index >= 0) parameterDrafts[index] = replacement },
                    onRemove = { if (index >= 0) parameterDrafts.removeAt(index) },
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { addMenuExpanded = true }, enabled = availableKeys.isNotEmpty()) { Text(stringResource(R.string.editor_add_parameter)) }
                DropdownMenu(expanded = addMenuExpanded, onDismissRequest = { addMenuExpanded = false }) {
                    availableKeys.forEach { key ->
                        DropdownMenuItem(
                            text = { Text(stringResource(parameterLabel(key))) },
                            onClick = {
                                parameterDrafts += ParameterDraft(key, ParameterState.UNCHANGED, "", unitFor(key), isNumericKey(key), isToggleKey(key))
                                addMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }
        if (error) item { Text(stringResource(R.string.editor_save_error), color = MaterialTheme.colorScheme.error) }
        if (saved) item { Text(stringResource(R.string.editor_saved), color = MaterialTheme.colorScheme.primary) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = cancelEditor, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        val changed = runCatching {
                            val now = System.currentTimeMillis()
                            preserveCustomProfileIdentity(profile, profile.copy(
                                name = name.trim(),
                                categoryId = category,
                                subcategoryId = subcategory,
                                description = description.trim(),
                                intent = intent.trim(),
                                recommendedConditions = conditionsText.toLines(),
                                warnings = warningsText.toLines(),
                                adaptationRules = adaptationsText.toLines(),
                                modality = modality,
                                captureType = if (modality == ProfileModality.PHOTO) ProfileCaptureType.STILL else captureType,
                                preferredCameraFacing = cameraFacing,
                                requiredCameraFacing = cameraFacing.takeUnless { it == ProfileCameraFacing.ANY },
                                compatibleCameraFacings = if (cameraFacing == ProfileCameraFacing.ANY) setOf(ProfileCameraFacing.ANY) else setOf(cameraFacing),
                                customArtworkKey = customArtworkKey,
                                artworkScale = artworkScale,
                                artworkOffsetX = artworkOffsetX,
                                artworkOffsetY = artworkOffsetY,
                                tags = tagsText.split(',').map { it.trim().lowercase().replace(Regex("\\s+"), "-") }
                                    .filter(String::isNotBlank).distinct(),
                                accessories = accessoryDrafts.toList(),
                                parameters = parameterDrafts.map(ParameterDraft::toDomain),
                                defaultVariantId = profile.defaultVariantId?.takeIf { id -> variantDrafts.any { it.id == id } }
                                    ?: variantDrafts.firstOrNull()?.id,
                                variants = variantDrafts.mapIndexed { index, variant ->
                                    val values = (if (index == 0) parameterDrafts else variant.parameters).map(ParameterDraft::toDomain)
                                    val original = variant.original ?: CaptureVariant(variant.id, variant.name, variant.condition, values)
                                    original.withEditedParameters(values).copy(
                                        id = variant.id, name = variant.name, condition = variant.condition,
                                        caution = if (original.parameters == values) variant.caution else original.withEditedParameters(values).caution,
                                    )
                                },
                                updatedAtEpochMillis = now,
                            ), now)
                        }.getOrNull()
                        if (changed == null) {
                            error = true
                        } else {
                            scope.launch {
                                val success = runCatching { onSave(changed) }.getOrDefault(false)
                                error = !success
                                saved = success
                            }
                        }
                    },
                    enabled = name.isNotBlank() && description.isNotBlank() && intent.isNotBlank() &&
                        parameterDrafts.all { it.state != ParameterState.MANUAL || it.valueText.isNotBlank() },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.action_save)) }
            }
        }
        if (allowDelete && !profile.isFactory) {
            item {
                if (inlineDeleteConfirmation && deleteConfirmation) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.profile_delete_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.profile_delete_confirm, profile.name), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (deleteFailed) Text(stringResource(R.string.profile_delete_failed), color = MaterialTheme.colorScheme.error)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { deleteConfirmation = false }, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                                Button(
                                    onClick = confirmDeleteProfile,
                                    modifier = Modifier.weight(1f),
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                ) { Text(stringResource(R.string.profile_delete)) }
                            }
                        }
                    }
                } else {
                    if (deleteFailed) {
                        Text(stringResource(R.string.profile_delete_failed), color = MaterialTheme.colorScheme.error)
                    }
                    if (inlineDeleteConfirmation) {
                        Text(
                            text = deleteActionLabel,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) { deleteConfirmation = true }
                                .semantics { contentDescription = deleteActionLabel }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                        )
                    } else {
                        TextButton(onClick = { deleteConfirmation = true }) {
                            Text(deleteActionLabel, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    if (deleteConfirmation && allowDelete && !profile.isFactory && !inlineDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { deleteConfirmation = false },
            title = { Text(stringResource(R.string.profile_delete_title)) },
            text = { Text(stringResource(R.string.profile_delete_confirm, profile.name)) },
            confirmButton = {
                Button(onClick = {
                    confirmDeleteProfile()
                }) { Text(stringResource(R.string.profile_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmation = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ParameterEditorRow(draft: ParameterDraft, onChange: (ParameterDraft) -> Unit, onRemove: () -> Unit) {
    var menuExpanded by remember(draft.key) { mutableStateOf(false) }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(parameterLabel(draft.key)), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                BoxMenu(
                    label = stringResource(stateLabel(draft.state)),
                    expanded = menuExpanded,
                    onExpand = { menuExpanded = true },
                    onDismiss = { menuExpanded = false },
                    options = ParameterState.entries.map { it to stateLabel(it) },
                    onSelect = { state ->
                        onChange(draft.copy(state = state))
                        menuExpanded = false
                    },
                )
                TextButton(onClick = onRemove) { Text("×") }
            }
            if (draft.state == ParameterState.MANUAL) {
                if (draft.toggle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.editor_value), Modifier.weight(1f))
                        Switch(checked = draft.valueText.toBooleanStrictOrNull() == true, onCheckedChange = { onChange(draft.copy(valueText = it.toString())) })
                    }
                } else {
                    OutlinedTextField(
                        value = draft.valueText,
                        onValueChange = { onChange(draft.copy(valueText = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.editor_value)) },
                        suffix = { if (draft.unit.isNotBlank() && draft.unit != ProfileParameterUnits.NONE) Text(draft.unit) },
                        supportingText = { if (draft.numeric) Text(stringResource(R.string.editor_range_value_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = if (draft.numeric) KeyboardType.Decimal else KeyboardType.Text),
                    )
                }
            }
        }
    }
}

@Composable
private fun VariantEditorDialog(id: String, variantDrafts: androidx.compose.runtime.snapshots.SnapshotStateList<VariantDraft>, onUpdated: (VariantDraft) -> Unit, onClose: () -> Unit) {
        val original = variantDrafts.firstOrNull { it.id == id }
        if (original != null) {
            var draft by remember(id) { mutableStateOf(original) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = onClose,
                title = { Text("Editar alternativa") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(draft.name, { draft = draft.copy(name = it) }, label = { Text("Nombre") })
                        OutlinedTextField(draft.condition, { draft = draft.copy(condition = it) }, label = { Text("Condición") })
                        OutlinedTextField(draft.caution, { draft = draft.copy(caution = it) }, label = { Text("Advertencia") })
                        draft.parameters.forEachIndexed { index, parameter ->
                            ParameterEditorRow(parameter, { replacement ->
                                draft = draft.copy(parameters = draft.parameters.toMutableList().apply { this[index] = replacement })
                            }, { draft = draft.copy(parameters = draft.parameters.filterIndexed { i, _ -> i != index }) })
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = draft.name.isNotBlank() && runCatching { draft.parameters.map(ParameterDraft::toDomain) }.isSuccess,
                        onClick = {
                            val index = variantDrafts.indexOfFirst { it.id == id }
                            if (index >= 0) variantDrafts[index] = draft
                            onUpdated(draft)
                            onClose()
                        }) { Text("Aceptar") }
                },
                dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
}

@Composable
private fun CategoryPicker(value: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    BoxMenu(
        label = stringResource(categoryLabel(value)),
        expanded = expanded,
        onExpand = { expanded = true },
        onDismiss = { expanded = false },
        options = listOf(
            ProfileCategoryIds.NATURE_LANDSCAPES to R.string.catalog_main_nature,
            ProfileCategoryIds.ASTRONOMY_V2 to R.string.catalog_main_astronomy,
            ProfileCategoryIds.CITY_ARCHITECTURE to R.string.catalog_main_urban,
            ProfileCategoryIds.PEOPLE_PETS to R.string.catalog_main_people,
            ProfileCategoryIds.VEHICLES_TRAVEL to R.string.catalog_main_travel,
            ProfileCategoryIds.MACRO_DETAILS to R.string.catalog_main_macro,
            ProfileCategoryIds.CREATIVE_EFFECTS to R.string.catalog_main_creative,
            ProfileCategoryIds.EVERYDAY_PROFESSIONAL to R.string.catalog_main_everyday,
            ProfileCategoryIds.ASTROPHOTOGRAPHY to R.string.category_astro,
            ProfileCategoryIds.NATURE to R.string.category_nature,
            ProfileCategoryIds.MACRO to R.string.tag_macro,
            ProfileCategoryIds.GENERAL to R.string.category_general,
        ),
        onSelect = { onSelect(it); expanded = false },
        title = stringResource(R.string.profile_category),
    )
}

@Composable
private fun SubcategoryPicker(value: String?, options: List<String>, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(
                "${stringResource(R.string.profile_subcategory)}: ${value?.let { subcategoryLabel(it) } ?: stringResource(R.string.profile_subcategory_none)}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.profile_subcategory_none)) },
                onClick = { onSelect(null); expanded = false },
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(subcategoryLabel(option)) },
                    onClick = { onSelect(option); expanded = false },
                )
            }
        }
    }
}

@Composable
private fun <T> BoxMenu(
    label: String,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    options: List<Pair<T, Int>>,
    onSelect: (T) -> Unit,
    title: String? = null,
) {
    Column {
        if (title != null) Text(title, style = MaterialTheme.typography.labelLarge)
        Box {
            TextButton(onClick = onExpand) { Text(label) }
            DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
                options.forEach { (value, labelId) ->
                    DropdownMenuItem(text = { Text(stringResource(labelId)) }, onClick = { onSelect(value) })
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    experimentalEdition: Boolean,
    cameraVersion: String?,
    serviceStatus: String,
    accessibilityEnabled: Boolean,
    serviceConnected: Boolean,
    serviceConnecting: Boolean,
    manualMode: Boolean,
    lastConnection: String,
    lastServiceError: String,
    xiaomiFamily: Boolean,
    camera2Report: String,
    camera2Loading: Boolean,
    qualityPreference: UserQualityPreference,
    mainTextScale: Float,
    themeMode: AppThemeMode,
    reduceMotion: Boolean,
    onOpenFloatingOverlay: (String?) -> Unit,
    onResetFloatingPosition: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onMainTextScaleChange: (Float) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleManualMode: () -> Unit,
    onRefreshService: () -> Unit,
    onInspectCamera2: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var qualityMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var themeMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var preferencesExpanded by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val overlayPreferences = remember(context) {
        context.getSharedPreferences("manual_floating_menu", android.content.Context.MODE_PRIVATE)
    }
    var overlayWidthScale by rememberSaveable { mutableFloatStateOf(overlayPreferences.getFloat("width_scale", 1f).coerceIn(0.75f, 1.15f)) }
    var overlayHeightScale by rememberSaveable { mutableFloatStateOf(overlayPreferences.getFloat("height_scale", 1f).coerceIn(0.65f, 1.15f)) }
    var overlayOpacity by rememberSaveable { mutableFloatStateOf(overlayPreferences.getFloat("opacity", 1f).coerceIn(0.55f, 1f)) }
    var overlayLocked by rememberSaveable { mutableStateOf(overlayPreferences.getBoolean("locked", false)) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.overlay_launch), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.overlay_settings_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.overlay_width), style = MaterialTheme.typography.labelSmall)
                    Slider(overlayWidthScale, onValueChange = {
                        overlayWidthScale = it
                        overlayPreferences.edit { putFloat("width_scale", it) }
                    }, valueRange = 0.75f..1.15f)
                    Text(stringResource(R.string.overlay_height), style = MaterialTheme.typography.labelSmall)
                    Slider(overlayHeightScale, onValueChange = {
                        overlayHeightScale = it
                        overlayPreferences.edit { putFloat("height_scale", it) }
                    }, valueRange = 0.65f..1.15f)
                    Text(stringResource(R.string.overlay_opacity), style = MaterialTheme.typography.labelSmall)
                    Slider(overlayOpacity, onValueChange = {
                        overlayOpacity = it
                        overlayPreferences.edit { putFloat("opacity", it) }
                    }, valueRange = 0.55f..1f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.overlay_lock_position), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Switch(checked = overlayLocked, onCheckedChange = {
                            overlayLocked = it
                            overlayPreferences.edit { putBoolean("locked", it) }
                        })
                    }
                    OutlinedButton(onClick = {
                        overlayPreferences.edit { remove("x"); remove("y") }
                        onResetFloatingPosition()
                    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.overlay_reset_position)) }
                    Button(onClick = { onOpenFloatingOverlay(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.overlay_test_button))
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(8.dp)) {
                    TextButton(onClick = { preferencesExpanded = !preferencesExpanded }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (preferencesExpanded) R.string.preferences_hide else R.string.preferences_show), modifier = Modifier.fillMaxWidth())
                    }
                    if (preferencesExpanded) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.appearance_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Box {
                                OutlinedButton(onClick = { themeMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(when (themeMode) {
                                        AppThemeMode.SYSTEM -> R.string.appearance_system
                                        AppThemeMode.DARK -> R.string.appearance_dark
                                        AppThemeMode.LIGHT -> R.string.appearance_light
                                        else -> appearanceLabel(mode = themeMode)
                                    }))
                                }
                                DropdownMenu(expanded = themeMenuExpanded, onDismissRequest = { themeMenuExpanded = false }) {
                                    (listOf(AppThemeMode.DARK) + AppThemeMode.entries.filter { it !in setOf(AppThemeMode.SYSTEM, AppThemeMode.DARK, AppThemeMode.LIGHT) }).forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(when (mode) {
                                                AppThemeMode.SYSTEM -> R.string.appearance_system
                                                AppThemeMode.DARK -> R.string.appearance_dark
                                                AppThemeMode.LIGHT -> R.string.appearance_light
                                                else -> appearanceLabel(mode)
                                            })) },
                                            onClick = { themeMenuExpanded = false; onThemeModeChange(mode) },
                                        )
                                    }
                                }
                            }
                            ManualTextScaleControl(
                                value = mainTextScale,
                                compact = false,
                                onValueChange = onMainTextScaleChange,
                            )
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.reduce_motion_title), style = MaterialTheme.typography.titleSmall)
                                    Text(stringResource(R.string.reduce_motion_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = reduceMotion, onCheckedChange = onReduceMotionChange)
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.about_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (experimentalEdition) item { InfoCard(stringResource(R.string.settings_service), serviceStatus) }
        if (experimentalEdition) {
        item { InfoCard(stringResource(R.string.service_permission_title), stringResource(if (accessibilityEnabled) R.string.service_permission_granted else R.string.service_permission_disabled)) }
        item { InfoCard(stringResource(R.string.service_connection_title), stringResource(when {
            serviceConnected -> R.string.service_connected
            serviceConnecting -> R.string.service_connecting
            else -> R.string.service_disconnected
        })) }
        item { InfoCard(stringResource(R.string.service_last_connection_title), lastConnection) }
        item { InfoCard(stringResource(R.string.service_last_error_title), lastServiceError) }
        item { InfoCard(stringResource(R.string.service_automation_title), stringResource(if (accessibilityEnabled && serviceConnected && !manualMode) R.string.service_automation_available else R.string.service_automation_unavailable)) }
        item { InfoCard(stringResource(R.string.service_manual_title), stringResource(R.string.service_manual_available)) }
        item { InfoCard(stringResource(R.string.settings_camera), cameraVersion ?: stringResource(R.string.camera_missing)) }
        if (!accessibilityEnabled) {
            item { Button(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_accessibility_activate)) } }
        }
        if (accessibilityEnabled && !serviceConnected && !manualMode) {
            item { OutlinedButton(onClick = onRefreshService, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.service_check_again)) } }
        }
        item { OutlinedButton(onClick = onToggleManualMode, modifier = Modifier.fillMaxWidth()) { Text(stringResource(if (manualMode) R.string.service_use_automation else R.string.service_use_manual)) } }
        if (xiaomiFamily) item {
            InfoCard(stringResource(R.string.xiaomi_service_title), stringResource(R.string.xiaomi_service_steps))
        }
        item {
            OutlinedButton(onClick = onInspectCamera2, enabled = !camera2Loading, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (camera2Loading) R.string.camera2_inspecting else R.string.camera2_inspect))
            }
        }
        if (camera2Report.isNotBlank()) item { InfoCard(stringResource(R.string.settings_camera2_result), camera2Report) }
        }
    }
}

@Composable
internal fun ManualTextScaleControl(
    value: Float,
    compact: Boolean,
    titleResource: Int = R.string.manual_text_size_title,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp)) {
        Text(stringResource(titleResource), style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Slider(
            value = clampManualTextScale(value),
            onValueChange = { onValueChange(clampManualTextScale(it)) },
            valueRange = MANUAL_TEXT_SCALE_MIN..MANUAL_TEXT_SCALE_MAX,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MANUAL_TEXT_SCALE_PRESETS.forEach { preset ->
                TextButton(onClick = { onValueChange(preset) }) {
                    Text("${(preset * 100).toInt()}%", color = if (kotlin.math.abs(value - preset) < 0.01f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = { onValueChange(1f) }) { Text(stringResource(R.string.manual_text_size_reset)) }
        }
        Text(
            stringResource(R.string.manual_text_size_preview, (value * 100).toInt()),
            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BulletCard(title: String, lines: List<String>) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            lines.forEach { line -> Text("•  $line", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private fun categoryLabel(category: String): Int = when (category) {
    "astronomia" -> R.string.catalog_main_astronomy
    "naturaleza-paisajes" -> R.string.catalog_main_nature
    "ciudad-arquitectura" -> R.string.catalog_main_urban
    "personas-mascotas" -> R.string.catalog_main_people
    "vehiculos-viajes" -> R.string.catalog_main_travel
    "macro-detalles" -> R.string.catalog_main_macro
    "creatividad-efectos" -> R.string.catalog_main_creative
    "cotidiano-profesional" -> R.string.catalog_main_everyday
    ProfileCategoryIds.ASTROPHOTOGRAPHY -> R.string.category_astro
    ProfileCategoryIds.NATURE -> R.string.category_nature
    ProfileCategoryIds.MACRO -> R.string.tag_macro
    else -> R.string.category_general
}

private fun accessoryTypeLabel(typeCode: String): Int = when (typeCode) {
    ProfileAccessoryTypes.MACRO_LENS -> R.string.accessory_type_macro_lens
    ProfileAccessoryTypes.TELEPHOTO -> R.string.accessory_type_telephoto
    ProfileAccessoryTypes.TELESCOPE -> R.string.accessory_type_telescope
    ProfileAccessoryTypes.ND_FILTER -> R.string.accessory_type_nd_filter
    ProfileAccessoryTypes.POLARIZER -> R.string.accessory_type_polarizer
    ProfileAccessoryTypes.TRIPOD -> R.string.accessory_type_tripod
    ProfileAccessoryTypes.LIGHTING -> R.string.accessory_type_lighting
    else -> R.string.accessory_type_custom
}

private fun modalityLabel(modality: ProfileModality): Int = when (modality) {
    ProfileModality.PHOTO -> R.string.catalog_photo
    ProfileModality.VIDEO -> R.string.catalog_video
}

private fun cameraFacingLabel(facing: ProfileCameraFacing): Int = when (facing) {
    ProfileCameraFacing.ANY -> R.string.camera_facing_all
    ProfileCameraFacing.FRONT -> R.string.camera_facing_front
    ProfileCameraFacing.REAR -> R.string.camera_facing_rear
}

internal fun lensLabel(value: String): Int? = when (value.trim().lowercase().replace('_', '-')) {
    "main" -> R.string.value_lens_main
    "wide", "ultra-wide", "ultrawide" -> R.string.camera_lens_ultra_wide
    "macro" -> R.string.value_lens_macro
    "telephoto" -> R.string.value_lens_telephoto
    else -> null
}

@Composable
internal fun recommendedLensDisplay(value: String): String {
    val labels = mutableListOf<String>()
    for (lens in recommendedLensIds(value)) {
        labels += lensLabel(lens)?.let { stringResource(it) } ?: humanizeFilterLabel(lens)
    }
    return labels.joinToString(" / ").ifBlank { humanizeFilterLabel(value) }
}

private fun profileCameraScopeLabel(profile: PhotoProfile): Int = when {
    ProfileCameraFacing.ANY in profile.compatibleCameraFacings || profile.compatibleCameraFacings.size > 1 ->
        R.string.profile_camera_scope_both
    ProfileCameraFacing.FRONT in profile.compatibleCameraFacings -> R.string.profile_camera_scope_front
    else -> R.string.profile_camera_scope_rear
}

private fun captureTypeLabel(type: ProfileCaptureType): Int = when (type) {
    ProfileCaptureType.STILL -> R.string.catalog_photo
    ProfileCaptureType.STANDARD_VIDEO -> R.string.capture_standard_video
    ProfileCaptureType.PROFESSIONAL_VIDEO -> R.string.capture_professional_video
    ProfileCaptureType.SLOW_MOTION -> R.string.capture_slow_motion
    ProfileCaptureType.TIME_LAPSE -> R.string.catalog_time_lapse
}

internal fun tagLabel(tag: String): Int? = when (tag) {
    "astro" -> R.string.tag_astro
    "nature" -> R.string.tag_nature
    "city" -> R.string.tag_city
    "portrait" -> R.string.tag_portrait
    "movement" -> R.string.tag_movement
    "specialized" -> R.string.tag_specialized
    "professional" -> R.string.tag_professional
    "travel" -> R.string.tag_travel
    "macro" -> R.string.tag_macro
    "day" -> R.string.filter_day
    "night" -> R.string.filter_night
    "blue-hour" -> R.string.filter_blue_hour
    "interior" -> R.string.filter_interior
    "tripod" -> R.string.filter_tripod
    "handheld" -> R.string.filter_handheld
    "subject-still" -> R.string.filter_subject_still
    "subject-moving" -> R.string.filter_subject_moving
    "external-lens" -> R.string.filter_external_lens
    "no-external-lens" -> R.string.filter_no_external_lens
    "events" -> R.string.tag_events
    "food-product" -> R.string.tag_food_product
    "creative-effects" -> R.string.tag_creative_effects
    "weather" -> R.string.tag_weather
    "selfie" -> R.string.tag_front_selfies
    "front-travel" -> R.string.tag_front_travel
    "front-content" -> R.string.tag_front_content
    "front-vlog" -> R.string.tag_front_vlog
    "front-creator" -> R.string.tag_front_creator
    "front-creative" -> R.string.tag_front_creative
    "front-activities" -> R.string.tag_front_activities
    else -> null
}

@Composable
internal fun subcategoryLabel(value: String): String =
    tagLabel(value)?.let { stringResource(it) } ?: humanizeFilterLabel(value)

@Composable
internal fun humanizeFilterLabel(value: String): String = value
    .replace('-', ' ')
    .replace('_', ' ')
    .trim()
    .replaceFirstChar { it.titlecase() }

private fun categoryIcon(category: String): String = when (category) {
    ProfileCategoryIds.ASTRONOMY_V2 -> "✦"
    ProfileCategoryIds.NATURE_LANDSCAPES -> "△"
    ProfileCategoryIds.CITY_ARCHITECTURE -> "▥"
    ProfileCategoryIds.PEOPLE_PETS -> "●"
    ProfileCategoryIds.VEHICLES_TRAVEL -> "↗"
    ProfileCategoryIds.MACRO_DETAILS -> "✿"
    ProfileCategoryIds.CREATIVE_EFFECTS -> "✧"
    ProfileCategoryIds.EVERYDAY_PROFESSIONAL -> "▤"
    ProfileCategoryIds.ASTROPHOTOGRAPHY -> "✦"
    ProfileCategoryIds.NATURE -> "△"
    ProfileCategoryIds.MACRO -> "✿"
    ProfileCategoryIds.GENERAL -> "▤"
    "all" -> "▦"
    "astro" -> "✦"
    "nature" -> "△"
    "city" -> "▥"
    "macro" -> "✿"
    "portrait" -> "●"
    "movement" -> "↗"
    "specialized" -> "◉"
    "professional" -> "▤"
    "travel" -> "↗"
    "events" -> "◉"
    "food-product" -> "◇"
    "creative-effects" -> "✧"
    "weather" -> "☼"
    "selfie" -> "☺"
    "front-travel" -> "↗"
    "front-content", "front-creator" -> "●"
    "front-vlog" -> "▶"
    "front-creative" -> "✧"
    "front-activities" -> "⌁"
    else -> "◌"
}

internal fun PhotoProfile.matchesCatalogMode(mode: CatalogMode): Boolean = when (mode) {
    CatalogMode.PHOTO -> modality == ProfileModality.PHOTO
    CatalogMode.VIDEO -> modality == ProfileModality.VIDEO && captureType in setOf(ProfileCaptureType.STANDARD_VIDEO, ProfileCaptureType.PROFESSIONAL_VIDEO)
    CatalogMode.TIME_LAPSE -> captureType == ProfileCaptureType.TIME_LAPSE
    CatalogMode.SLOW_MOTION -> captureType == ProfileCaptureType.SLOW_MOTION
}

private fun catalogCategories(mode: CatalogMode): List<Pair<String, Int>> = when (mode) {
    CatalogMode.PHOTO -> listOf(
        "astro" to R.string.tag_astro,
        "nature" to R.string.tag_nature,
        "macro" to R.string.tag_macro,
        "city" to R.string.tag_city,
        "portrait" to R.string.tag_portrait,
        "movement" to R.string.tag_movement,
        "specialized" to R.string.tag_specialized,
        "events" to R.string.tag_events,
        "food-product" to R.string.tag_food_product,
        "creative-effects" to R.string.tag_creative_effects,
        "weather" to R.string.tag_weather,
        "selfie" to R.string.tag_front_selfies,
        "front-travel" to R.string.tag_front_travel,
        "front-content" to R.string.tag_front_content,
    )
    CatalogMode.VIDEO -> listOf(
        "astro" to R.string.tag_astro,
        "nature" to R.string.tag_nature,
        "macro" to R.string.tag_macro,
        "city" to R.string.tag_city,
        "portrait" to R.string.tag_portrait,
        "movement" to R.string.tag_movement,
        "professional" to R.string.tag_professional,
        "travel" to R.string.tag_travel,
        "events" to R.string.tag_events,
        "food-product" to R.string.tag_food_product,
        "creative-effects" to R.string.tag_creative_effects,
        "weather" to R.string.tag_weather,
        "front-vlog" to R.string.tag_front_vlog,
        "front-creator" to R.string.tag_front_creator,
        "front-creative" to R.string.tag_front_creative,
    )
    CatalogMode.TIME_LAPSE -> listOf(
        "astro" to R.string.tag_astro,
        "nature" to R.string.tag_nature,
        "city" to R.string.tag_city,
        "macro" to R.string.tag_macro,
        "creative-effects" to R.string.tag_creative_effects,
        "events" to R.string.tag_events,
        "weather" to R.string.tag_weather,
        "front-activities" to R.string.tag_front_activities,
        "front-travel" to R.string.tag_front_travel,
    )
    CatalogMode.SLOW_MOTION -> listOf(
        "movement" to R.string.tag_movement,
        "professional" to R.string.tag_professional,
        "front-creative" to R.string.tag_front_creative,
    )
}

internal fun parameterLabel(key: String): Int = when (key) {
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

private fun appearanceLabel(mode: AppThemeMode): Int = when (mode) {
    AppThemeMode.SYSTEM -> R.string.appearance_system
    AppThemeMode.LIGHT -> R.string.appearance_light
    AppThemeMode.DARK -> R.string.appearance_dark
        AppThemeMode.OBSIDIANA -> R.string.theme_obsidiana
    AppThemeMode.COSMOS -> R.string.theme_cosmos
    AppThemeMode.NATURALEZA -> R.string.theme_naturaleza
    AppThemeMode.GOLDEN -> R.string.theme_golden
    AppThemeMode.NEON -> R.string.theme_neon
    AppThemeMode.CINEMA -> R.string.theme_cinema
    AppThemeMode.MONO -> R.string.theme_mono
    AppThemeMode.ADVENTURE -> R.string.theme_adventure
}

private fun qualityPriorityLabel(priority: ProfileQualityPriority): Int = when (priority) {
    ProfileQualityPriority.IMAGE_DETAIL -> R.string.quality_priority_detail
    ProfileQualityPriority.MOTION_RENDERING -> R.string.quality_priority_motion
    ProfileQualityPriority.LOW_LIGHT -> R.string.quality_priority_low_light
    ProfileQualityPriority.COLOR_FIDELITY -> R.string.quality_priority_color
    ProfileQualityPriority.TEMPORAL_STABILITY -> R.string.quality_priority_temporal
    ProfileQualityPriority.FILE_SIZE -> R.string.quality_priority_file_size
    ProfileQualityPriority.PERFORMANCE -> R.string.quality_priority_performance
    ProfileQualityPriority.RELIABILITY -> R.string.quality_priority_reliability
}

private fun alternativeChoiceLabel(choiceCode: String): Int = when (choiceCode) {
    "native_lens_matching_profile_framing" -> R.string.profile_alternative_native_lens
    else -> R.string.profile_alternative_review_manually
}

private fun alternativeRationaleLabel(rationaleCode: String): Int = when (rationaleCode) {
    "confirm_framing_and_detail_in_preview" -> R.string.profile_alternative_preview_rationale
    else -> R.string.profile_alternative_generic_rationale
}

private fun capabilityFunctionLabel(functionId: String): Int = when (functionId) {
    ProfileParameterKeys.ISO -> R.string.parameter_iso
    ProfileParameterKeys.SHUTTER_SPEED -> R.string.parameter_shutter
    ProfileParameterKeys.WHITE_BALANCE -> R.string.parameter_wb
    ProfileParameterKeys.FOCUS_MODE -> R.string.parameter_focus_mode
    "video.output_resolution" -> R.string.capability_video_resolution
    "video.frame_rate" -> R.string.capability_video_frame_rate
    "time_lapse.interval" -> R.string.capability_time_lapse_interval
    "time_lapse.output_fps" -> R.string.capability_time_lapse_output_fps
    "video.capture_mode" -> R.string.capability_video_capture_mode
    else -> R.string.parameter_other
}

private fun relationshipReadinessLabel(readiness: ProfileRelationshipReadiness): Int = when (readiness) {
    ProfileRelationshipReadiness.UNKNOWN -> R.string.relationship_readiness_unknown
    ProfileRelationshipReadiness.NOT_AVAILABLE_IN_CURRENT_MODE -> R.string.relationship_not_available
    ProfileRelationshipReadiness.CAMERA_CONTROL_NOT_EXPOSED -> R.string.relationship_control_not_exposed
    ProfileRelationshipReadiness.COMBINATION_REQUIRES_DEVICE_CHECK -> R.string.relationship_requires_device_check
    ProfileRelationshipReadiness.EMULATED_ONLY -> R.string.relationship_emulated_only
    ProfileRelationshipReadiness.SIMULATED_ONLY -> R.string.relationship_simulated_only
    ProfileRelationshipReadiness.CAMERA_FACING_UNKNOWN -> R.string.relationship_camera_facing_unknown
    ProfileRelationshipReadiness.CAMERA_FACING_MISMATCH -> R.string.relationship_camera_facing_mismatch
}

private fun capabilityDomainFitLabel(fit: ProfileCapabilityDomainFit): Int = when (fit) {
    ProfileCapabilityDomainFit.NOT_REQUESTED -> R.string.capability_domain_not_requested
    ProfileCapabilityDomainFit.MATCHED -> R.string.capability_domain_matched
    ProfileCapabilityDomainFit.PARTIALLY_MATCHED -> R.string.capability_domain_partial
    ProfileCapabilityDomainFit.NOT_MATCHED -> R.string.capability_domain_not_matched
    ProfileCapabilityDomainFit.UNKNOWN -> R.string.capability_domain_unknown
    ProfileCapabilityDomainFit.SIMULATED_ONLY -> R.string.capability_domain_simulated
}

private fun stateLabel(state: ParameterState): Int = when (state) {
    ParameterState.AUTO -> R.string.state_auto
    ParameterState.MANUAL -> R.string.state_manual
    ParameterState.UNCHANGED -> R.string.state_unchanged
    ParameterState.UNSUPPORTED -> R.string.state_unsupported
    ParameterState.UNKNOWN -> R.string.state_unknown
}

@Composable
internal fun parameterDisplay(parameter: ProfileParameter): String {
    val value = when (val stored = parameter.value) {
        is ParameterValue.Numeric -> {
            val formatted = if (stored.unit == ProfileParameterUnits.SECONDS && stored.value > 0.0 && stored.value < 1.0) {
                val denominator = (1.0 / stored.value).roundToInt()
                if (denominator > 0) "1/$denominator" else formatNumeric(stored.value)
            } else formatNumeric(stored.value)
            listOf(formatted, stored.unit.takeUnless { it == ProfileParameterUnits.NONE }.orEmpty())
                .filter(String::isNotBlank)
                .joinToString(" ")
        }
        is ParameterValue.NumericRange -> "${formatNumeric(stored.minimum)}–${formatNumeric(stored.maximum)} ${stored.unit}"
        is ParameterValue.Choice -> choiceDisplay(parameter.key, stored.code)
        is ParameterValue.Toggle -> stringResource(if (stored.enabled) R.string.value_on else R.string.value_off)
        null -> null
    }
    return when {
        parameter.state == ParameterState.AUTO -> stringResource(R.string.state_auto)
        parameter.state == ParameterState.UNCHANGED -> stringResource(R.string.state_unchanged)
        value != null -> value
        else -> stringResource(stateLabel(parameter.state))
    }
}

@Composable
private fun choiceDisplay(key: String, code: String): String {
    val readable = when (key to code) {
        ProfileParameterKeys.LENS to "wide" -> if (androidx.compose.ui.platform.LocalLocale.current.language == "es") "Gran angular" else "Wide"
        ProfileParameterKeys.LENS to "front_available" -> if (androidx.compose.ui.platform.LocalLocale.current.language == "es") "Frontal disponible" else "Front if available"
        ProfileParameterKeys.VIDEO_RESOLUTION to "native" -> if (androidx.compose.ui.platform.LocalLocale.current.language == "es") "Nativa" else "Native"
        ProfileParameterKeys.VIDEO_FORMAT to "jpeg" -> "JPEG"
        ProfileParameterKeys.CODEC to "h264" -> "H.264"
        ProfileParameterKeys.HDR to "sdr" -> "SDR"
        else -> null
    }
    if (readable != null) return readable
    val label = when (key) {
        ProfileParameterKeys.WHITE_BALANCE -> when (code) {
            "daylight" -> R.string.value_daylight
            "cloudy" -> R.string.value_cloudy
            else -> null
        }
        ProfileParameterKeys.FOCUS_MODE -> when (code) {
            "far" -> R.string.value_focus_far
            else -> null
        }
        ProfileParameterKeys.LENS -> when (code) {
            "main" -> R.string.value_lens_main
            "telephoto" -> R.string.value_lens_telephoto
            "macro" -> R.string.value_lens_macro
            else -> null
        }
        else -> null
    }
    return label?.let { stringResource(it) } ?: code
}

private fun formatNumeric(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

private fun String.toLines(): List<String> = lineSequence().map(String::trim).filter(String::isNotBlank).toList()

private fun draftFrom(parameter: ProfileParameter) = ParameterDraft(
    key = parameter.key,
    state = parameter.state,
    valueText = when (val value = parameter.value) {
        is ParameterValue.Numeric -> value.value.toString()
        is ParameterValue.NumericRange -> "${value.minimum}..${value.maximum}"
        is ParameterValue.Choice -> value.code
        is ParameterValue.Toggle -> value.enabled.toString()
        null -> ""
    },
    unit = when (val value = parameter.value) {
        is ParameterValue.Numeric -> value.unit
        is ParameterValue.NumericRange -> value.unit
        else -> unitFor(parameter.key)
    },
    numeric = parameter.value is ParameterValue.Numeric || parameter.value is ParameterValue.NumericRange || isNumericKey(parameter.key),
    toggle = parameter.value is ParameterValue.Toggle || isToggleKey(parameter.key),
)

private fun ParameterDraft.toDomain(): ProfileParameter {
    val value = when {
        state != ParameterState.MANUAL -> null
        toggle -> ParameterValue.Toggle(valueText.toBooleanStrict())
        numeric && ".." in valueText -> valueText.split("..", limit = 2).let { parts ->
            ParameterValue.NumericRange(parts[0].trim().toDouble(), parts[1].trim().toDouble(), unit.ifBlank { ProfileParameterUnits.NONE })
        }
        numeric -> ParameterValue.Numeric(valueText.toDouble(), unit.ifBlank { ProfileParameterUnits.NONE })
        else -> ParameterValue.Choice(valueText.trim())
    }
    return ProfileParameter(key = key, state = state, value = value)
}

private fun isNumericKey(key: String) = key in setOf(
    ProfileParameterKeys.ISO,
    ProfileParameterKeys.SHUTTER_SPEED,
    ProfileParameterKeys.EXPOSURE_COMPENSATION,
    ProfileParameterKeys.FOCUS_DISTANCE,
    ProfileParameterKeys.APERTURE,
    ProfileParameterKeys.CAPTURE_FPS,
    ProfileParameterKeys.PLAYBACK_FPS,
    ProfileParameterKeys.BITRATE,
    ProfileParameterKeys.TIME_LAPSE_INTERVAL,
    ProfileParameterKeys.CAPTURE_DURATION,
    ProfileParameterKeys.TIME_LAPSE_SPEED,
    ProfileParameterKeys.ND_FILTER,
)

private fun isToggleKey(key: String) = key in setOf(
    ProfileParameterKeys.HDR,
    ProfileParameterKeys.STABILIZATION,
    ProfileParameterKeys.LOG_PROFILE,
    ProfileParameterKeys.AUDIO,
    ProfileParameterKeys.TELEPROMPTER,
)

private fun unitFor(key: String) = when (key) {
    ProfileParameterKeys.ISO -> ProfileParameterUnits.NONE
    ProfileParameterKeys.SHUTTER_SPEED -> ProfileParameterUnits.SECONDS
    ProfileParameterKeys.EXPOSURE_COMPENSATION -> ProfileParameterUnits.EXPOSURE_VALUE
    ProfileParameterKeys.FOCUS_DISTANCE -> ProfileParameterUnits.METERS
    ProfileParameterKeys.APERTURE -> ProfileParameterUnits.F_NUMBER
    ProfileParameterKeys.CAPTURE_FPS, ProfileParameterKeys.PLAYBACK_FPS -> ProfileParameterUnits.FRAMES_PER_SECOND
    ProfileParameterKeys.BITRATE -> ProfileParameterUnits.MEGABITS_PER_SECOND
    ProfileParameterKeys.TIME_LAPSE_INTERVAL, ProfileParameterKeys.CAPTURE_DURATION -> ProfileParameterUnits.SECONDS
    ProfileParameterKeys.TIME_LAPSE_SPEED -> ProfileParameterUnits.MULTIPLIER
    ProfileParameterKeys.ND_FILTER -> ProfileParameterUnits.STOPS
    else -> ProfileParameterUnits.NONE
}

private fun parameterGroup(key: String) = when (key) {
    ProfileParameterKeys.ISO, ProfileParameterKeys.SHUTTER_SPEED, ProfileParameterKeys.EXPOSURE_COMPENSATION -> R.string.editor_exposure
    ProfileParameterKeys.WHITE_BALANCE -> R.string.editor_color
    ProfileParameterKeys.FOCUS_MODE, ProfileParameterKeys.FOCUS_DISTANCE -> R.string.editor_focus
    ProfileParameterKeys.LENS, ProfileParameterKeys.APERTURE, ProfileParameterKeys.ND_FILTER -> R.string.editor_optics
    ProfileParameterKeys.VIDEO_RESOLUTION, ProfileParameterKeys.CAPTURE_FPS, ProfileParameterKeys.PLAYBACK_FPS,
    ProfileParameterKeys.ASPECT_RATIO, ProfileParameterKeys.VIDEO_FORMAT, ProfileParameterKeys.HDR,
    ProfileParameterKeys.STABILIZATION, ProfileParameterKeys.CODEC, ProfileParameterKeys.BITRATE,
    ProfileParameterKeys.BIT_DEPTH, ProfileParameterKeys.COLOR_SPACE, ProfileParameterKeys.LOG_PROFILE,
    ProfileParameterKeys.AUDIO, ProfileParameterKeys.TELEPROMPTER, ProfileParameterKeys.TIME_LAPSE_INTERVAL,
    ProfileParameterKeys.CAPTURE_DURATION, ProfileParameterKeys.TIME_LAPSE_SPEED -> R.string.editor_video
    else -> R.string.editor_other
}

private val editableParameterKeys = listOf(
    ProfileParameterKeys.ISO,
    ProfileParameterKeys.SHUTTER_SPEED,
    ProfileParameterKeys.EXPOSURE_COMPENSATION,
    ProfileParameterKeys.WHITE_BALANCE,
    ProfileParameterKeys.FOCUS_MODE,
    ProfileParameterKeys.FOCUS_DISTANCE,
    ProfileParameterKeys.LENS,
    ProfileParameterKeys.APERTURE,
    ProfileParameterKeys.VIDEO_RESOLUTION,
    ProfileParameterKeys.CAPTURE_FPS,
    ProfileParameterKeys.PLAYBACK_FPS,
    ProfileParameterKeys.ASPECT_RATIO,
    ProfileParameterKeys.VIDEO_FORMAT,
    ProfileParameterKeys.HDR,
    ProfileParameterKeys.STABILIZATION,
    ProfileParameterKeys.CODEC,
    ProfileParameterKeys.BITRATE,
    ProfileParameterKeys.BIT_DEPTH,
    ProfileParameterKeys.COLOR_SPACE,
    ProfileParameterKeys.LOG_PROFILE,
    ProfileParameterKeys.AUDIO,
    ProfileParameterKeys.TIME_LAPSE_INTERVAL,
    ProfileParameterKeys.CAPTURE_DURATION,
    ProfileParameterKeys.TIME_LAPSE_SPEED,
    ProfileParameterKeys.ND_FILTER,
    ProfileParameterKeys.TELEPROMPTER,
)

internal fun editableParameterKeysFor(captureType: ProfileCaptureType): List<String> = when (captureType) {
    ProfileCaptureType.STILL -> editableParameterKeys.filterNot {
        it in setOf(ProfileParameterKeys.PLAYBACK_FPS, ProfileParameterKeys.CAPTURE_FPS,
            ProfileParameterKeys.CODEC, ProfileParameterKeys.BITRATE,
            ProfileParameterKeys.BIT_DEPTH, ProfileParameterKeys.COLOR_SPACE, ProfileParameterKeys.LOG_PROFILE,
            ProfileParameterKeys.AUDIO, ProfileParameterKeys.TIME_LAPSE_INTERVAL, ProfileParameterKeys.CAPTURE_DURATION,
            ProfileParameterKeys.TIME_LAPSE_SPEED, ProfileParameterKeys.TELEPROMPTER)
    }
    ProfileCaptureType.TIME_LAPSE -> editableParameterKeys.filterNot { it == ProfileParameterKeys.TELEPROMPTER }
    ProfileCaptureType.SLOW_MOTION -> editableParameterKeys.filterNot {
        it in setOf(ProfileParameterKeys.TIME_LAPSE_INTERVAL,
            ProfileParameterKeys.CAPTURE_DURATION, ProfileParameterKeys.TIME_LAPSE_SPEED)
    }
    ProfileCaptureType.STANDARD_VIDEO, ProfileCaptureType.PROFESSIONAL_VIDEO -> editableParameterKeys.filterNot {
        it in setOf(ProfileParameterKeys.PLAYBACK_FPS, ProfileParameterKeys.TIME_LAPSE_INTERVAL,
            ProfileParameterKeys.CAPTURE_DURATION, ProfileParameterKeys.TIME_LAPSE_SPEED)
    }
}

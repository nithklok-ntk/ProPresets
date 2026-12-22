package com.propresets.camera.profiles.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.propresets.camera.R
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import com.propresets.camera.profiles.model.PhotoProfile
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.interaction.DragInteraction
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

internal object V21Glass {
    val background = Color(0xFF030810)
    val text = Color(0xFFEAF5FF)
    val muted = Color(0xFFC4CDD7)
    val edge = Color(0x668ACBFA)
    val glass = Brush.linearGradient(
        listOf(Color(0x249DD9FF), Color(0x2016354C), Color(0x195CA8DC)),
    )
    val modeSurface = Color(0x5512334C)
    val filterSelected = Brush.linearGradient(listOf(Color(0xFFD9F3FF), Color(0xFF63B5E7)))
    val allInactive = Color(0xFF8ED9FF)
    val navSurface = Color(0xED071625)
    val navEdge = Color(0x6662B7EF)
    val navActive = Color(0x441E7EAF)
    val navText = Color(0xFFBDEEFF)
    val card = Color(0x18DBE7FA)
    val cardActive = Color(0x20E3EDFA)
    val cardEdge = Color(0x2CFFFFFF)
    val cardActiveEdge = Color(0x87FFFFFF)
    val cyan = Color(0xFF8EE6FF)

    fun pageBrush(width: Float, height: Float): Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF071522), Color(0xFF030910), Color(0xFF07131F)),
        start = androidx.compose.ui.geometry.Offset(0f, 0f),
        end = androidx.compose.ui.geometry.Offset(width * 0.45f, height),
    )
}

@Composable
internal fun V21Backdrop(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(V21Glass.background)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(V21Glass.pageBrush(size.width, size.height))
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x8817405A), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.1f),
                    radius = size.maxDimension * 0.56f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x660D3655), Color.Transparent),
                    center = Offset(size.width, size.height * 0.48f),
                    radius = size.maxDimension * 0.52f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x55164766), Color.Transparent),
                    center = Offset(0f, size.height * 0.8f),
                    radius = size.maxDimension * 0.48f,
                ),
            )
        }
        content()
    }
}

@Composable
internal fun V21BrandHeader(onOpenCamera: () -> Unit, modifier: Modifier = Modifier, actionLabel: Int? = null) {
    val narrowViewport = LocalConfiguration.current.screenWidthDp <= 350
    Box(modifier.fillMaxWidth()) {
      val logoSize = if (narrowViewport) 54.dp else 66.dp
      Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
          color = Color.Transparent,
          border = BorderStroke(1.dp, Color(0x3383C9F3)),
          shadowElevation = 8.dp,
      ) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF030A13), Color(0xFF071522), Color(0xFF0A2134))))
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.pro_presets_logo),
                contentDescription = stringResource(R.string.brand_name),
                modifier = Modifier.size(logoSize),
                contentScale = ContentScale.Fit,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.app_name), color = Color(0xFFD6EAFF), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.home_tagline), color = V21Glass.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                onClick = onOpenCamera,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(11.dp),
                color = Color.Transparent,
                contentColor = V21Glass.text,
                border = BorderStroke(1.dp, Color(0x558ACBFA)),
            ) {
                Text(stringResource(actionLabel ?: R.string.camera_open), Modifier.padding(horizontal = 9.dp, vertical = 7.dp), fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
      }
    }
}

internal data class V21NavigationOption(val key: String, val label: String, val icon: String)

@Composable
internal fun V21BottomBar(
    options: List<V21NavigationOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = V21Glass.navSurface,
        contentColor = V21Glass.text,
        border = BorderStroke(1.dp, V21Glass.navEdge),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        shadowElevation = 16.dp,
    ) {
        Row(
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val selected = option.key == selectedKey
                Column(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .then(if (selected) Modifier.background(V21Glass.navActive) else Modifier)
                        .semantics {
                            contentDescription = option.label
                            role = Role.Tab
                            this.selected = selected
                        }
                        .clickable { onSelect(option.key) }
                        .padding(horizontal = 2.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(option.icon, color = if (selected) V21Glass.navText else V21Glass.muted, fontSize = 19.sp, lineHeight = 20.sp)
                    Text(
                        option.label,
                        color = if (selected) V21Glass.navText else V21Glass.muted,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal data class V21ModeOption(val label: String, val selected: Boolean, val onSelect: () -> Unit)

@Composable
internal fun V21ModeSelector(options: List<V21ModeOption>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp))
            .background(V21Glass.modeSurface)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .clip(shape)
                    .then(if (option.selected) Modifier.background(
                        Brush.linearGradient(listOf(Color(0xFFE5F5FF), Color(0xFF91C8E9), Color(0xFF429BD0), Color(0xFF9CE4FF))),
                    ) else Modifier)
                    .clickable(onClick = option.onSelect)
                    .semantics {
                        contentDescription = option.label
                        role = Role.Button
                        selected = option.selected
                    }
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option.label,
                    color = if (option.selected) Color.White else V21Glass.text,
                    fontSize = 11.sp,
                    fontWeight = if (option.selected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal data class V21WheelOption(val key: String, val label: String, val isAll: Boolean = false)

/** Center-snapping, virtually circular filter wheel. Logical options remain unique. */
@Composable
internal fun V21FilterWheel(
    options: List<V21WheelOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    accessibilityLabel: String? = null,
) {
    if (options.isEmpty()) return
    val keys = remember(options) { options.map(V21WheelOption::key) }
    val cycle = options.size >= 2
    val virtualCount = if (cycle) options.size * 5 else options.size
    val selectedLogicalIndex = options.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val initialIndex = if (cycle) options.size * 2 + selectedLogicalIndex else selectedLogicalIndex
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    var programmaticScroll by remember(state) { mutableStateOf(false) }
    val latestOptions = rememberUpdatedState(options)
    val latestOnSelect = rememberUpdatedState(onSelect)
    val centered by remember(state, keys) {
        derivedStateOf {
            val info = state.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }
        }
    }

    LaunchedEffect(keys, selectedKey, virtualCount) {
        val logical = keys.indexOf(selectedKey).coerceAtLeast(0)
        val target = if (cycle) options.size * 2 + logical else logical
        programmaticScroll = true
        try {
            val layoutReady = withTimeoutOrNull(2_000) {
                snapshotFlow { state.layoutInfo.totalItemsCount }.first { it == virtualCount }
            } != null
            if (layoutReady) {
                for (attempt in 0 until 3) {
                    state.scrollToItem(target)
                    centerLazyItem(state, target, animated = false)
                    val centeredOnTarget = withTimeoutOrNull(750) {
                        snapshotFlow { centered?.index }.first { it == target }
                    } != null
                    if (centeredOnTarget) break
                }
            }
        } finally {
            programmaticScroll = false
        }
    }
    LaunchedEffect(state, virtualCount, keys) {
        var observedUserScroll = false
        var lastDispatchedKey: String? = null
        snapshotFlow { state.isScrollInProgress to centered?.index }
            .distinctUntilChanged()
            .collect { (scrolling, index) ->
                if (scrolling) {
                    if (!programmaticScroll) observedUserScroll = true
                    val candidateIndex = index
                    val candidateKey = candidateIndex?.let { keys.getOrNull(it % keys.size) }
                    if (observedUserScroll && !programmaticScroll && candidateIndex != null &&
                        candidateKey != null && candidateKey != lastDispatchedKey
                    ) {
                        // Snap flings may remain active well after the centered option
                        // has stopped changing. Apply the stable center promptly so the
                        // dependent catalog and subcategory wheel do not lag behind it.
                        delay(120)
                        if (observedUserScroll && !programmaticScroll && state.isScrollInProgress &&
                            centered?.index == candidateIndex
                        ) {
                            latestOnSelect.value(candidateKey)
                            lastDispatchedKey = candidateKey
                        }
                    }
                    return@collect
                }
                // snapshotFlow emits the initial idle position. Treating it as a user
                // selection can overwrite a tap before its centering animation starts.
                if (!observedUserScroll) return@collect
                observedUserScroll = false
                val nearest = index ?: return@collect
                if (cycle && (nearest < options.size || nearest >= options.size * 4)) {
                    val target = nearest + if (nearest < options.size) options.size * 2 else -options.size * 2
                    state.scrollToItem(target)
                    centerLazyItem(state, target, animated = false)
                }
                val currentOptions = latestOptions.value
                val currentKey = keys.getOrNull(nearest % keys.size)
                if (currentOptions.isNotEmpty() && currentKey != null) {
                    if (currentKey != lastDispatchedKey) latestOnSelect.value(currentKey)
                }
                lastDispatchedKey = null
            }
    }

    val selectedOption = options.getOrNull((centered?.index ?: initialIndex) % keys.size) ?: options.first()
    BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).semantics {
            accessibilityLabel?.let { contentDescription = "$it: ${selectedOption.label}" }
        },
    ) {
        val chipWidth = 132.dp
        val sidePadding = ((maxWidth - chipWidth) / 2).coerceAtLeast(0.dp)
        LazyRow(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
        ) {
            items(count = virtualCount, key = { virtual -> "$virtual:${keys[virtual % keys.size]}" }) { virtualIndex ->
                val option = options[virtualIndex % options.size]
                val isActive = centered?.index == virtualIndex
                val selectOption = {
                    // selectedKey drives the canonical recenter effect above. Starting a
                    // second scroll here races that effect and can leave the wheel on a
                    // different option than the one the user tapped.
                    latestOnSelect.value(option.key)
                    Unit
                }
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier.width(chipWidth).height(36.dp)
                        .shadow(if (option.isAll && !isActive) 5.dp else 0.dp, shape)
                        .clip(shape)
                        .then(
                            when {
                                isActive && option.isAll -> Modifier.background(V21Glass.filterSelected)
                                isActive -> Modifier.background(V21Glass.navActive)
                                else -> Modifier
                            },
                        )
                        .border(
                            BorderStroke(
                            if (isActive || option.isAll) 1.dp else 0.7.dp,
                            when {
                                isActive -> Color(0xFFA9E8FF)
                                option.isAll -> V21Glass.allInactive
                                else -> Color(0x556BA9D3)
                            },
                            ),
                            shape,
                        )
                        .selectable(
                            selected = isActive,
                            role = Role.RadioButton,
                            onClick = selectOption,
                        )
                        .semantics {
                            accessibilityLabel?.let { contentDescription = "$it: ${option.label}" }
                        },
                    contentAlignment = Alignment.Center,
                    ) {
                    Text(
                        if (option.isAll) "✦  ${option.label}" else option.label,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp),
                        color = if (isActive) Color.White else if (option.isAll) Color(0xFFD5F3FF) else V21Glass.text,
                        fontSize = 11.sp,
                        fontWeight = if (option.isAll || isActive) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Box(Modifier.align(Alignment.CenterStart).width(24.dp).height(48.dp).background(
            Brush.horizontalGradient(listOf(Color(0x88071321), Color.Transparent)),
        ))
        Box(Modifier.align(Alignment.CenterEnd).width(24.dp).height(48.dp).background(
            Brush.horizontalGradient(listOf(Color.Transparent, Color(0x88071321))),
        ))
    }
}

/** Shared V21 coverflow used by Home, catalog and the manual floating panel. */
@Composable
internal fun V21ProfileCoverflow(
    profiles: List<PhotoProfile>,
    selectedProfileId: String?,
    onProfileSelected: (String) -> Unit,
    onOpenProfile: ((String) -> Unit)?,
    onFavorite: (PhotoProfile) -> Unit,
    onEditCustom: (PhotoProfile) -> Unit = {},
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    panel: Boolean = false,
    comparisonMode: Boolean = false,
    comparisonSelected: Set<String> = emptySet(),
    onToggleComparison: ((String) -> Unit)? = null,
    independentNavigation: Boolean = false,
) {
    if (profiles.isEmpty()) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(17.dp),
            color = V21Glass.card,
            border = BorderStroke(1.dp, V21Glass.cardEdge),
        ) { Text(stringResource(R.string.library_empty), Modifier.padding(18.dp), color = V21Glass.muted) }
        return
    }
    val ids = remember(profiles) { profiles.map(PhotoProfile::id) }
    val subcategoryIds by ManualGuideV2Store.subcategoryIds.collectAsState()
    val initialLogical = ids.indexOf(selectedProfileId).coerceAtLeast(0)
    val count = profiles.size
    val initial = if (count >= 3) count * 2 + initialLogical else initialLogical
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val density = LocalDensity.current.density
    val currentDensity = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    var userScrollArmed by remember(state, ids) { mutableStateOf(false) }
    val viewportWidth = LocalConfiguration.current.screenWidthDp.dp
    val centerIndex by remember(state, ids) {
        derivedStateOf {
            val layout = state.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val narrow = viewportWidth <= 350.dp
        val width = when {
            panel -> minOf(if (narrow) 158.dp else 174.dp, maxWidth)
            narrow -> 180.dp
            else -> (viewportWidth * 0.57f).coerceIn(180.dp, 218.dp)
        }
        val overlap = if (panel) 24.dp else 30.dp
        val artworkHeight = if (panel) 122.dp else if (narrow) 132.dp else 144.dp
        val baseCardHeight = if (panel) 190.dp else if (narrow) 205.dp else 218.dp
        val textWidthPx = with(currentDensity) { (width - 12.dp).roundToPx() }
        val cardText = profiles.map { profile ->
            val sourceId = ManualGuideV2Store.sourceProfileId(profile) ?: profile.id
            val subcategory = profile.subcategoryId ?: subcategoryIds[sourceId]
            profile.name to (if (subcategory != null) subcategoryLabel(subcategory)
                else stringResource(profile.mainCatalogCategory().label))
        }
        val requiredTextHeight = remember(cardText, textWidthPx, currentDensity.fontScale) {
            var largest = 0.dp
            cardText.forEach { (name, subtitle) ->
                val nameLayout = textMeasurer.measure(
                    name,
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    constraints = Constraints(maxWidth = textWidthPx),
                )
                val subtitleLayout = textMeasurer.measure(
                    subtitle,
                    style = TextStyle(fontSize = 11.sp),
                    constraints = Constraints(maxWidth = textWidthPx),
                )
                val measured = with(currentDensity) {
                    nameLayout.size.height.toDp() + subtitleLayout.size.height.toDp()
                }
                if (measured > largest) largest = measured
            }
            largest
        }
        val cardHeight = maxOf(baseCardHeight, artworkHeight + requiredTextHeight + 24.dp)
        val baseCarouselHeight = if (panel) 236.dp else if (narrow) 255.dp else 268.dp
        val height = maxOf(baseCarouselHeight, cardHeight * 1.16f + 18.dp)
        LaunchedEffect(ids, selectedProfileId, independentNavigation) {
            if (independentNavigation) {
                val total = profileCarouselItemCount(count)
                if (total == 0) return@LaunchedEffect
                snapshotFlow { state.layoutInfo.totalItemsCount }.first { it == total }
                val logical = ids.indexOf(selectedProfileId).coerceAtLeast(0)
                val target = if (count >= 3) count * 2 + logical else logical
                val current = centerIndex?.takeIf { it in 0 until total }?.let { ids[it % count] }
                if (current == selectedProfileId) return@LaunchedEffect
                state.scrollToItem(target)
                centerLazyItem(state, target, animated = false)
                return@LaunchedEffect
            }
            val logical = ids.indexOf(selectedProfileId).coerceAtLeast(0)
            val index = if (count >= 3) count * 2 + logical else logical
            state.scrollToItem(index)
            centerLazyItem(state, index, animated = false)
        }
        LaunchedEffect(state, independentNavigation) {
            if (!independentNavigation) return@LaunchedEffect
            state.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) userScrollArmed = true
            }
        }
        LaunchedEffect(ids, independentNavigation) {
            if (!independentNavigation) return@LaunchedEffect
            snapshotFlow { state.isScrollInProgress to centerIndex }
                .distinctUntilChanged()
                .collect { (scrolling, nearest) ->
                    if (scrolling || !userScrollArmed) return@collect
                    userScrollArmed = false
                    val index = nearest ?: return@collect
                    if (count < 1) return@collect
                    if (count >= 3 && (index < count || index >= count * 4)) {
                        val target = index + if (index < count) count * 2 else -count * 2
                        state.scrollToItem(target)
                        centerLazyItem(state, target, animated = false)
                    }
                    onProfileSelected(ids[index % count])
                }
        }
        LaunchedEffect(ids, state.isScrollInProgress, centerIndex) {
            if (independentNavigation) return@LaunchedEffect
            if (count < 3 || state.isScrollInProgress) return@LaunchedEffect
            val nearest = centerIndex ?: return@LaunchedEffect
            if (nearest < count || nearest >= count * 4) {
                val target = nearest + if (nearest < count) count * 2 else -count * 2
                state.scrollToItem(target)
                centerLazyItem(state, target, animated = false)
            }
        }
        LaunchedEffect(ids, state.isScrollInProgress, centerIndex) {
            if (independentNavigation) return@LaunchedEffect
            if (state.isScrollInProgress) return@LaunchedEffect
            val index = centerIndex ?: return@LaunchedEffect
            onProfileSelected(profiles[index % count].id)
        }
        LazyRow(
            state = state,
            modifier = Modifier.fillMaxWidth().height(height),
            contentPadding = PaddingValues(horizontal = ((maxWidth - width) / 2).coerceAtLeast(0.dp)),
            horizontalArrangement = Arrangement.spacedBy(-overlap * 2),
            verticalAlignment = Alignment.CenterVertically,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
        ) {
            items(count = profileCarouselItemCount(count), key = { virtual -> "${ids[virtual % count]}:$virtual" }) { virtualIndex ->
                val profile = profiles[virtualIndex % count]
                val sourceId = ManualGuideV2Store.sourceProfileId(profile) ?: profile.id
                val subcategory = profile.subcategoryId ?: subcategoryIds[sourceId]
                val subtitle = if (subcategory != null) {
                    subcategoryLabel(subcategory)
                } else {
                    stringResource(profile.mainCatalogCategory().label)
                }
                val centered = centerIndex == virtualIndex
                val favoriteDescription = stringResource(if (profile.isFavorite) R.string.favorite_remove else R.string.favorite_add)
                Surface(
                    onClick = {
                        when {
                            comparisonMode && onToggleComparison != null -> onToggleComparison(profile.id)
                            centered && onOpenProfile != null -> onOpenProfile(profile.id)
                            centered -> onProfileSelected(profile.id)
                            else -> {
                                scope.launch {
                                    centerLazyItem(state, virtualIndex, animated = true)
                                    onProfileSelected(profile.id)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .width(width)
                        .height(cardHeight)
                        .graphicsLayer {
                            val layout = state.layoutInfo
                            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                            val item = layout.visibleItemsInfo.firstOrNull { it.index == virtualIndex }
                            val visibleWidth = item?.size?.toFloat() ?: with(density) { width.toPx() }
                            val step = (visibleWidth - with(density) { overlap.toPx() * 2 }).coerceAtLeast(1f)
                            val distance = item?.let { ((it.offset + it.size / 2f) - viewportCenter) / step } ?: 0f
                            val side = distance.coerceIn(-1f, 1f)
                            val progress = abs(side)
                            val scale = 1.16f - (0.28f * progress)
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - (0.51f * progress)
                            rotationY = if (reduceMotion) 0f else -side * 25f
                            translationY = with(density) { 6.dp.toPx() * progress }
                            cameraDistance = 740f * density
                        }
                        .zIndex(5f - abs((centerIndex ?: virtualIndex) - virtualIndex).toFloat()),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(17.dp),
                    color = if (centered) V21Glass.cardActive else V21Glass.card,
                    contentColor = V21Glass.text,
                    border = BorderStroke(1.dp, if (centered) V21Glass.cardActiveEdge else V21Glass.cardEdge),
                    shadowElevation = 0.dp,
                ) {
                    Box(Modifier.fillMaxSize().padding(6.dp)) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.fillMaxWidth().height(artworkHeight).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))) {
                                ProfileArtwork(
                                    profile.id, profile.name, Modifier.fillMaxSize(), forceAspectRatio = false,
                                    customArtworkKey = profile.customArtworkKey,
                                    fallbackFactoryArtworkId = profile.derivedFromFactoryId,
                                    artworkScale = profile.artworkScale,
                                    artworkOffsetX = profile.artworkOffsetX,
                                    artworkOffsetY = profile.artworkOffsetY,
                                )
                                androidx.compose.material3.IconButton(
                                    onClick = { onFavorite(profile) },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(if (panel) 32.dp else 38.dp).semantics {
                                        contentDescription = favoriteDescription
                                    },
                                ) {
                                    Text(if (profile.isFavorite) "♥" else "♡", color = if (profile.isFavorite) V21Glass.cyan else Color.White, fontSize = 21.sp)
                                }
                                if (!profile.isFactory) {
                                    val editDescription = stringResource(R.string.profile_edit)
                                    androidx.compose.material3.IconButton(
                                        onClick = { onEditCustom(profile) },
                                        modifier = Modifier.align(Alignment.TopStart).padding(3.dp)
                                            .size(48.dp)
                                            .semantics { contentDescription = editDescription },
                                    ) {
                                        Text("✎", color = Color.White, fontSize = 18.sp)
                                    }
                                }
                            }
                            Text(profile.name, color = V21Glass.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                subtitle,
                                color = V21Glass.muted,
                                fontSize = 11.sp,
                            )
                        }
                        if (comparisonMode && onToggleComparison != null) {
                            Surface(
                                onClick = { onToggleComparison(profile.id) },
                                modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(9.dp),
                                color = Color(0xCC071321),
                                contentColor = V21Glass.text,
                                border = BorderStroke(1.dp, V21Glass.edge),
                            ) {
                                Text(
                                    stringResource(if (profile.id in comparisonSelected) R.string.profile_compare_selected else R.string.profile_compare_select),
                                    Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }
                    if (comparisonMode) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                            color = Color(0xD0071321),
                            contentColor = V21Glass.text,
                            border = BorderStroke(1.dp, V21Glass.edge),
                        ) {
                            Text(
                                if (profile.id in comparisonSelected) "✓ ${stringResource(R.string.profile_compare_selected)}"
                                else "+ ${stringResource(R.string.profile_compare_select)}",
                                Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Floating catalog keeps its own carousel state and only publishes the selected profile ID. */
@Composable
internal fun FloatingV21ProfileCoverflow(
    profiles: List<PhotoProfile>,
    selectedProfileId: String?,
    onProfileSelected: (String) -> Unit,
    onFavorite: (PhotoProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    V21ProfileCoverflow(
        profiles = profiles,
        selectedProfileId = selectedProfileId,
        onProfileSelected = onProfileSelected,
        onOpenProfile = null,
        onFavorite = onFavorite,
        modifier = modifier,
        panel = true,
        independentNavigation = true,
    )
}

private suspend fun centerLazyItem(state: LazyListState, index: Int, animated: Boolean) {
    if (state.layoutInfo.visibleItemsInfo.none { it.index == index }) state.scrollToItem(index)
    val item = withTimeoutOrNull(1_500) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } }
            .filterNotNull()
            .first()
    } ?: return
    val viewportCenter = (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2
    val delta = item.offset + item.size / 2 - viewportCenter
    if (animated) state.animateScrollBy(delta.toFloat()) else state.scrollBy(delta.toFloat())
}

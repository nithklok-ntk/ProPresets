package com.propresets.camera

import android.graphics.PixelFormat
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.catalog.ManualCatalogV2Provider
import com.propresets.camera.profiles.data.RoomProfileRepository
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.ProfileRepository
import com.propresets.camera.profiles.ui.CatalogFavoritesButton
import com.propresets.camera.profiles.ui.FloatingProfilePanel
import com.propresets.camera.profiles.ui.FloatingProfileOverlay
import com.propresets.camera.profiles.ui.ProPresetsTheme
import com.propresets.camera.profiles.ui.FloatingV21ProfileCoverflow
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.CameraLaunchContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

/** QA-only host for interaction experiments inside an actual Android overlay window. */
class FloatingPanelLabActivity : ComponentActivity() {
    companion object {
        const val EXTRA_INITIAL_SCENARIO = "qa_initial_scenario"
    }

    private val profileRepository: ProfileRepository by lazy {
        RoomProfileRepository(ProfileDatabase.getInstance(applicationContext).profileDao()) {
            ManualCatalogV2Provider.load(applicationContext)
        }
    }
    private var overlayView: ComposeView? = null
    private var windowManager: WindowManager? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var baseWidthPx = 0
    private var baseHeightPx = 0
    private var widthScale = 1f
    private var heightScale = 1f
    private var cameraLaunchAttempted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val status = TextView(this).apply {
            text = "Laboratorio flotante QA"
            contentDescription = "lab.activity.starting"
        }
        setContentView(status)
        if (!Settings.canDrawOverlays(this)) {
            status.text = "Permiso de superposición no concedido"
            status.contentDescription = "lab.activity.overlay_blocked"
            return
        }

        val density = resources.displayMetrics.density
        baseWidthPx = (320f * density).toInt()
        baseHeightPx = (590f * density).toInt()
        val initialScenario = FloatingLabScenario.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_INITIAL_SCENARIO) }
            ?: FloatingLabScenario.L1
        if (initialScenario == FloatingLabScenario.L8) {
            widthScale = 1f
            heightScale = 1f
            getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit()
                .remove("camera_package")
                .remove("camera_error")
                .putFloat("width_scale", 1f)
                .putFloat("height_scale", 1f)
                .putBoolean("minimized", true)
                .apply()
        }
        val view = ComposeView(this).apply {
            setViewTreeOwner(this, "androidx.lifecycle.ViewTreeLifecycleOwner", "androidx.lifecycle.LifecycleOwner", this@FloatingPanelLabActivity)
            setViewTreeOwner(this, "androidx.savedstate.ViewTreeSavedStateRegistryOwner", "androidx.savedstate.SavedStateRegistryOwner", this@FloatingPanelLabActivity)
            setViewTreeOwner(this, "androidx.lifecycle.ViewTreeViewModelStoreOwner", "androidx.lifecycle.ViewModelStoreOwner", this@FloatingPanelLabActivity)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                ProPresetsTheme {
                    FloatingPanelLabOverlay(
                        repository = profileRepository,
                        onClose = ::closeLab,
                        onMove = ::moveOverlay,
                        onResize = ::resizeOverlay,
                        onLayoutChange = ::updatePanelLayout,
                        onMinimizedChange = { minimized ->
                            resizeLabOverlay(minimized)
                            if (minimized && initialScenario == FloatingLabScenario.L8 && !cameraLaunchAttempted) {
                                cameraLaunchAttempted = true
                                launchNativeCameraForLab()
                            }
                        },
                        initialScenario = initialScenario,
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            baseWidthPx,
            baseHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels - baseWidthPx - (12 * density).toInt()).coerceAtLeast(0)
            y = (72 * density).toInt()
        }
        try {
            val manager = getSystemService(WINDOW_SERVICE) as WindowManager
            manager.addView(view, params)
            overlayView = view
            windowManager = manager
            layoutParams = params
            status.text = "Ventana overlay QA activa"
            status.contentDescription = "lab.activity.ready"
        } catch (error: SecurityException) {
            status.text = "Android rechazó la ventana overlay QA"
            status.contentDescription = "lab.activity.overlay_blocked"
        } catch (error: WindowManager.BadTokenException) {
            status.text = "Android rechazó el token de ventana QA"
            status.contentDescription = "lab.activity.overlay_blocked"
        }
    }

    private fun moveOverlay(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val manager = windowManager ?: return
        val params = layoutParams ?: return
        val metrics = resources.displayMetrics
        params.x = (params.x + dx.toInt()).coerceIn(0, (metrics.widthPixels - view.width).coerceAtLeast(0))
        params.y = (params.y + dy.toInt()).coerceIn(0, (metrics.heightPixels - view.height).coerceAtLeast(0))
        runCatching { manager.updateViewLayout(view, params) }
        getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit()
            .putInt("window_x", params.x)
            .putInt("window_y", params.y)
            .apply()
    }

    private fun resizeOverlay(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val manager = windowManager ?: return
        val params = layoutParams ?: return
        val density = resources.displayMetrics.density
        widthScale = (widthScale + dx / density / 320f).coerceIn(0.72f, 1.15f)
        heightScale = (heightScale + dy / density / 590f).coerceIn(0.72f, 1.08f)
        params.width = (baseWidthPx * widthScale).toInt()
        params.height = (baseHeightPx * heightScale).toInt()
        params.x = params.x.coerceIn(0, (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0))
        runCatching { manager.updateViewLayout(view, params) }
        getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit()
            .putInt("window_width", params.width)
            .putInt("window_height", params.height)
            .putInt("window_x", params.x)
            .apply()
    }

    private fun updatePanelLayout(widthScale: Float, heightScale: Float, opacity: Float, scale: Float) {
        val view = overlayView ?: return
        val manager = windowManager ?: return
        val params = layoutParams ?: return
        params.width = (baseWidthPx * widthScale.coerceIn(0.72f, 1.15f)).toInt()
        params.height = (baseHeightPx * heightScale.coerceIn(0.72f, 1.08f)).toInt()
        params.x = params.x.coerceIn(0, (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0))
        view.alpha = opacity.coerceIn(0.55f, 1f)
        runCatching { manager.updateViewLayout(view, params) }
        getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit()
            .putFloat("width_scale", widthScale.coerceIn(0.72f, 1.15f))
            .putFloat("height_scale", heightScale.coerceIn(0.72f, 1.08f))
            .apply()
    }

    private fun resizeLabOverlay(minimized: Boolean) {
        val view = overlayView ?: return
        val manager = windowManager ?: return
        val params = layoutParams ?: return
        val density = resources.displayMetrics.density
        params.width = if (minimized) (64f * density).toInt() else (baseWidthPx * widthScale).toInt()
        params.height = if (minimized) (64f * density).toInt() else (baseHeightPx * heightScale).toInt()
        params.x = params.x.coerceIn(0, (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0))
        runCatching { manager.updateViewLayout(view, params) }
        getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit().putBoolean("minimized", minimized).apply()
    }

    private fun launchNativeCameraForLab() {
        val camera = AuthorizedCameraStore.resolveDefaultCamera(this)
        if (camera == null) {
            getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit().putString("camera_error", "No hay cámara nativa predeterminada resoluble").apply()
            return
        }
        getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit()
            .putString("camera_package", camera.packageName)
            .remove("camera_error")
            .apply()
        runCatching { startActivity(camera.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { error ->
                getSharedPreferences("floating_panel_lab", MODE_PRIVATE).edit()
                    .putString("camera_error", error.javaClass.simpleName)
                    .apply()
            }
    }

    private fun closeLab() {
        removeOverlay()
        finish()
    }

    private fun removeOverlay() {
        val view = overlayView
        val manager = windowManager
        if (view != null && manager != null) runCatching { manager.removeView(view) }
        overlayView = null
        windowManager = null
        layoutParams = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    private fun setViewTreeOwner(view: android.view.View, treeOwnerClassName: String, ownerInterfaceName: String, owner: Any) {
        val ownerInterface = Class.forName(ownerInterfaceName)
        Class.forName(treeOwnerClassName)
            .getMethod("set", android.view.View::class.java, ownerInterface)
            .invoke(null, view, owner)
    }
}

internal enum class FloatingLabScenario(val title: String) {
    L1("L1"),
    L2("L2"),
    L3("L3"),
    L4("L4 V21"),
    L5("L5"),
    L6("L6"),
    L7("L7"),
    L8("L8"),
}

internal data class FloatingLabState(
    val mode: String = "Fotografía",
    val category: String = "Todas",
    val subcategory: String = "Todas",
    val selectedProfileId: String? = null,
)

internal sealed interface FloatingLabEvent {
    data class SelectMode(val value: String) : FloatingLabEvent
    data class SelectCategory(val value: String) : FloatingLabEvent
    data class SelectSubcategory(val value: String) : FloatingLabEvent
    data class SelectProfile(val id: String) : FloatingLabEvent
}

internal fun reduceFloatingLabState(state: FloatingLabState, event: FloatingLabEvent): FloatingLabState = when (event) {
    is FloatingLabEvent.SelectMode -> state.copy(mode = event.value, category = "Todas", subcategory = "Todas", selectedProfileId = null)
    is FloatingLabEvent.SelectCategory -> state.copy(category = event.value, subcategory = "Todas", selectedProfileId = null)
    is FloatingLabEvent.SelectSubcategory -> state.copy(subcategory = event.value, selectedProfileId = null)
    is FloatingLabEvent.SelectProfile -> state.copy(selectedProfileId = event.id)
}

@Composable
private fun FloatingPanelLabOverlay(
    repository: ProfileRepository,
    onClose: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onResize: (Float, Float) -> Unit,
    onLayoutChange: (Float, Float, Float, Float) -> Unit,
    onMinimizedChange: (Boolean) -> Unit,
    initialScenario: FloatingLabScenario,
) {
    var scenario by remember { mutableStateOf(initialScenario) }
    var tapCount by remember { mutableIntStateOf(0) }
    var selectionCount by remember { mutableIntStateOf(0) }
    var lastPointer by remember { mutableStateOf("ninguno") }
    var pointerEvents by remember { mutableIntStateOf(0) }
    var toggleSelected by remember { mutableStateOf(false) }
    var horizontalSelected by remember { mutableIntStateOf(0) }
    var labState by remember { mutableStateOf(FloatingLabState()) }
    val horizontalScroll = rememberScrollState()
    val verticalList = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val cards = remember { (0 until 5).map { "lab-profile-$it" } }
    val cardState = rememberLazyListState(initialFirstVisibleItemIndex = cards.size * 2)
    val cardCenter by remember {
        derivedStateOf {
            val layout = cardState.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
        }
    }
    var selectedCard by remember { mutableIntStateOf(2) }
    var cardUserScroll by remember { mutableStateOf(false) }
    val v21Profiles = remember { FactoryProfileCatalog.profiles.take(5) }
    var v21SelectedId by remember { mutableStateOf(v21Profiles.getOrNull(2)?.id) }
    LaunchedEffect(cardState, cards) {
        snapshotFlow { cardState.isScrollInProgress to cardCenter }
            .distinctUntilChanged()
            .collect { (scrolling, center) ->
                if (scrolling) {
                    cardUserScroll = true
                } else if (cardUserScroll) {
                    cardUserScroll = false
                    center?.let { selectedCard = it % cards.size }
                }
            }
    }

    fun recordPointer(target: String, action: String) {
        pointerEvents += 1
        lastPointer = "$target:$action"
    }

    if (scenario == FloatingLabScenario.L6 || scenario == FloatingLabScenario.L7 || scenario == FloatingLabScenario.L8) {
        val context = if (scenario == FloatingLabScenario.L7 || scenario == FloatingLabScenario.L8) {
            CameraLaunchContext(
                requestId = "lab-l7-${System.currentTimeMillis()}",
                modeId = "PHOTO",
                categoryId = "astronomy",
                subcategoryId = "luna",
                profileId = "factory.full-moon",
            )
        } else {
            CameraLaunchContext(
                requestId = "lab-l6-${System.currentTimeMillis()}",
                modeId = "PHOTO",
                categoryId = "all",
                subcategoryId = "all",
                profileId = null,
            )
        }
        if (scenario == FloatingLabScenario.L8) {
            FloatingProfileOverlay(
                repository = repository,
                showManualRecommendations = true,
                initialContext = context,
                onClose = onClose,
                onMinimizedChange = onMinimizedChange,
                onMove = onMove,
                onLayoutChange = onLayoutChange,
                onLockChange = {},
                onResetPosition = {},
                panelWidth = 320.dp,
                panelMaxHeight = 590.dp,
                initialWidthScale = 1f,
                initialHeightScale = 1f,
                initialOpacity = 1f,
                initialScale = 1f,
                initiallyLocked = false,
                onSearchFocusChange = {},
            )
        } else FloatingProfilePanel(
            repository = repository,
            showManualRecommendations = true,
            initialContext = context,
            onClose = onClose,
            onMinimize = { onMinimizedChange(true) },
            onDrag = onMove,
            onLayoutChange = onLayoutChange,
            onLockChange = {},
            onSearchFocusChange = {},
            onResetPosition = {},
            panelWidth = 320.dp,
            panelMaxHeight = 590.dp,
            initialWidthScale = 1f,
            initialHeightScale = 1f,
            initialOpacity = 1f,
            initialScale = 1f,
            initiallyLocked = false,
        )
        return
    }

    Surface(
        modifier = Modifier.fillMaxSize().semantics { contentDescription = "lab.overlay.root" },
        shape = RoundedCornerShape(18.dp),
        color = Color(0xF20A1724),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color(0xFF63D6FF)),
        shadowElevation = 14.dp,
    ) {
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f)
                        .semantics { contentDescription = "lab.handle.move" }
                        .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { recordPointer("move", "DOWN") },
                            onDragEnd = { recordPointer("move", "UP") },
                            onDragCancel = { recordPointer("move", "CANCEL") },
                        ) { change, amount ->
                            change.consume()
                            recordPointer("move", "MOVE")
                            onMove(amount.x, amount.y)
                        }
                    },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Laboratorio overlay · QA", style = MaterialTheme.typography.titleSmall)
                    Text("Desliza aquí para mover", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EC5DA))
                }
                Button(onClick = onClose, modifier = Modifier.semantics { contentDescription = "lab.close" }) { Text("Cerrar") }
            }
            Text(
                "Eventos: $pointerEvents · Último: $lastPointer",
                modifier = Modifier.semantics { contentDescription = "lab.events.$pointerEvents.$lastPointer" },
                style = MaterialTheme.typography.labelSmall,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .semantics { contentDescription = "lab.scenario.strip" },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FloatingLabScenario.entries.forEach { item ->
                    FilterChip(
                        selected = scenario == item,
                        onClick = { scenario = item },
                        label = { Text(item.title) },
                        modifier = Modifier.semantics { contentDescription = "lab.scenario.${item.name}" },
                    )
                }
            }
            Text(
                "Escenario ${scenario.name}",
                modifier = Modifier.semantics { contentDescription = "lab.scenario.current.${scenario.name}" },
                style = MaterialTheme.typography.labelSmall,
            )
            when (scenario) {
                FloatingLabScenario.L1 -> {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { tapCount += 1 },
                            modifier = Modifier.fillMaxWidth().observeLabPointer("button", ::recordPointer)
                                .semantics { contentDescription = "lab.button.simple" },
                        ) { Text("Pulsar · $tapCount", Modifier.semantics { contentDescription = "lab.tap.count.$tapCount" }) }
                        Text("Seleccionable: ${if (toggleSelected) "sí" else "no"} · $selectionCount", modifier = Modifier.semantics {
                            contentDescription = "lab.selection.state.$toggleSelected.$selectionCount"
                        })
                        FilterChip(
                            selected = toggleSelected,
                            onClick = { toggleSelected = !toggleSelected; selectionCount += 1 },
                            label = { Text("Control seleccionable") },
                            modifier = Modifier.observeLabPointer("selectable", ::recordPointer)
                                .semantics { contentDescription = "lab.selectable" },
                        )
                        Text("Lista horizontal · offset ${horizontalScroll.value}", modifier = Modifier.semantics {
                            contentDescription = "lab.horizontal.offset.${horizontalScroll.value}"
                        })
                        Text("Elemento: $horizontalSelected", modifier = Modifier.semantics {
                            contentDescription = "lab.horizontal.selected.$horizontalSelected"
                        })
                        Row(
                            Modifier.fillMaxWidth().height(54.dp).horizontalScroll(horizontalScroll)
                                .observeLabPointer("horizontal", ::recordPointer)
                                .semantics { contentDescription = "lab.horizontal.strip" },
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            repeat(10) { index ->
                                FilterChip(
                                    selected = horizontalSelected == index,
                                    onClick = { horizontalSelected = index },
                                    label = { Text("H$index") },
                                    modifier = Modifier.semantics { contentDescription = "lab.horizontal.item.$index" },
                                )
                            }
                        }
                        Text("Lista vertical · fila ${verticalList.firstVisibleItemIndex}", modifier = Modifier.semantics {
                            contentDescription = "lab.vertical.position.${verticalList.firstVisibleItemIndex}.${verticalList.firstVisibleItemScrollOffset}"
                        })
                        LazyColumn(
                            state = verticalList,
                            modifier = Modifier.fillMaxWidth().height(124.dp).observeLabPointer("vertical", ::recordPointer)
                                .semantics { contentDescription = "lab.vertical.list" },
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            contentPadding = PaddingValues(4.dp),
                        ) {
                            items((0 until 12).toList()) { index ->
                                Text("Fila vertical $index", Modifier.fillMaxWidth().background(Color(0xFF14293A), RoundedCornerShape(7.dp)).padding(8.dp))
                            }
                        }
                        Text("Controles y superficie de scroll", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Text("↘ Redimensionar", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EC5DA))
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier.size(48.dp).observeLabPointer("resize", ::recordPointer)
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { recordPointer("resize", "DOWN") },
                                        onDragEnd = { recordPointer("resize", "UP") },
                                        onDragCancel = { recordPointer("resize", "CANCEL") },
                                    ) { change, amount ->
                                        change.consume()
                                        recordPointer("resize", "MOVE")
                                        onResize(amount.x, amount.y)
                                    }
                                }
                                .semantics { contentDescription = "lab.handle.resize" },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF163A52),
                            border = BorderStroke(1.dp, Color(0xFF63D6FF)),
                        ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("↘") } }
                    }
                }
                FloatingLabScenario.L2 -> {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Modalidad", style = MaterialTheme.typography.labelLarge)
                        LabChoiceRow(listOf("Fotografía", "Vídeo", "Time-lapse", "Cámara lenta"), labState.mode) { labState = reduceFloatingLabState(labState, FloatingLabEvent.SelectMode(it)) }
                        Text("Categoría", style = MaterialTheme.typography.labelLarge)
                        LabChoiceRow(listOf("Todas", "Astronomía", "Naturaleza", "Ciudad"), labState.category) { labState = reduceFloatingLabState(labState, FloatingLabEvent.SelectCategory(it)) }
                        Text("Subcategoría", style = MaterialTheme.typography.labelLarge)
                        LabChoiceRow(listOf("Todas", "Luna", "Nocturno", "Agua"), labState.subcategory) { labState = reduceFloatingLabState(labState, FloatingLabEvent.SelectSubcategory(it)) }
                        Text("Perfil", style = MaterialTheme.typography.labelLarge)
                        LabChoiceRow(listOf("lab-profile-a", "lab-profile-b", "lab-profile-c"), labState.selectedProfileId.orEmpty()) {
                            labState = reduceFloatingLabState(labState, FloatingLabEvent.SelectProfile(it))
                        }
                        Text(
                            "${labState.mode} / ${labState.category} / ${labState.subcategory} / ${labState.selectedProfileId ?: "sin perfil"}",
                            modifier = Modifier.semantics {
                                contentDescription = "lab.state.${labState.mode}.${labState.category}.${labState.subcategory}.${labState.selectedProfileId ?: "none"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                FloatingLabScenario.L3 -> {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Cinco tarjetas livianas · navegación circular", style = MaterialTheme.typography.bodySmall)
                        Text("Seleccionada: ${cards[selectedCard].removePrefix("lab-profile-")}", modifier = Modifier.semantics {
                            contentDescription = "lab.card.selected.${cards[selectedCard]}"
                        })
                        Text("Centro: ${cardCenter ?: "ninguno"}", modifier = Modifier.semantics {
                            contentDescription = "lab.card.center.${cardCenter ?: "none"}"
                        })
                        Text("Posición: ${cardState.firstVisibleItemIndex}", modifier = Modifier.semantics {
                            contentDescription = "lab.card.position.${cardState.firstVisibleItemIndex}"
                        })
                        LazyRow(
                            state = cardState,
                            modifier = Modifier.fillMaxWidth().height(168.dp)
                                .semantics { contentDescription = "lab.cards.row" },
                            contentPadding = PaddingValues(horizontal = 78.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(25, key = { "lab-card-$it" }) { virtualIndex ->
                                val cardId = cards[virtualIndex % cards.size]
                                Surface(
                                    onClick = {
                                        val target = cards.size * 2 + (virtualIndex % cards.size)
                                        scope.launch {
                                            cardState.animateScrollToItem(target)
                                            selectedCard = target % cards.size
                                        }
                                    },
                                    modifier = Modifier.width(150.dp).height(144.dp)
                                        .semantics { contentDescription = "lab.card.$cardId.$virtualIndex" },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedCard == virtualIndex % cards.size) Color(0xFF155477) else Color(0xFF14293A),
                                    border = BorderStroke(1.dp, Color(0xFF4CA9CF)),
                                ) {
                                    Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                        Text(cardId, style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }
                        Text("Desliza o pulsa una tarjeta lateral", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EC5DA))
                    }
                }
                FloatingLabScenario.L4 -> {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("V21 Coverflow · perfiles locales existentes", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Seleccionada: ${v21SelectedId.orEmpty()}",
                            modifier = Modifier.semantics { contentDescription = "lab.v21.selected.${v21SelectedId.orEmpty()}" },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FloatingV21ProfileCoverflow(
                            profiles = v21Profiles,
                            selectedProfileId = v21SelectedId,
                            onProfileSelected = { v21SelectedId = it },
                            onFavorite = {},
                            modifier = Modifier.semantics { contentDescription = "lab.v21.carousel" },
                        )
                    }
                }
                FloatingLabScenario.L5 -> {
                    val realProfiles by androidx.compose.runtime.produceState(initialValue = emptyList<PhotoProfile>(), repository) {
                        repository.ensureFactoryProfiles()
                        repository.observeProfiles().collect { value = it }
                    }
                    var favoritesOnly by remember { mutableStateOf(false) }
                    var sampleIds by remember { mutableStateOf(emptyList<String>()) }
                    var targetId by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(realProfiles) {
                        if (sampleIds.isEmpty() && realProfiles.isNotEmpty()) {
                            val candidates = realProfiles.filterNot(PhotoProfile::isFavorite).take(7).ifEmpty { realProfiles.take(7) }
                            sampleIds = candidates.map(PhotoProfile::id)
                            targetId = candidates.firstOrNull { !it.isFavorite }?.id ?: candidates.firstOrNull()?.id
                        }
                    }
                    val sample = remember(realProfiles, sampleIds) {
                        sampleIds.mapNotNull { id -> realProfiles.firstOrNull { it.id == id } }
                    }
                    val visible = remember(sample, favoritesOnly) { if (favoritesOnly) sample.filter { it.isFavorite } else sample }
                    val selectedProfile = sample.firstOrNull { it.id == targetId } ?: sample.firstOrNull()
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            "Catálogo real: ${realProfiles.size} · visibles: ${visible.size}",
                            modifier = Modifier.semantics { contentDescription = "lab.l5.count.${realProfiles.size}.visible.${visible.size}" },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            "Perfil: ${selectedProfile?.id.orEmpty()} · favorito: ${selectedProfile?.isFavorite ?: false}",
                            modifier = Modifier.semantics { contentDescription = "lab.l5.selected.${selectedProfile?.id.orEmpty()}.favorite.${selectedProfile?.isFavorite ?: false}" },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CatalogFavoritesButton(
                                selected = favoritesOnly,
                                onClick = { favoritesOnly = !favoritesOnly },
                                modifier = Modifier.semantics { contentDescription = "lab.l5.favorites-filter" },
                            )
                        }
                        if (visible.isNotEmpty()) {
                            FloatingV21ProfileCoverflow(
                                profiles = visible,
                                selectedProfileId = targetId,
                                onProfileSelected = { targetId = it },
                                onFavorite = { profile -> scope.launch { repository.setFavorite(profile.id, !profile.isFavorite) } },
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "lab.l5.carousel" },
                            )
                        } else {
                            Text("Sin favoritos visibles", modifier = Modifier.semantics { contentDescription = "lab.l5.empty" })
                        }
                    }
                }
        FloatingLabScenario.L6, FloatingLabScenario.L7, FloatingLabScenario.L8 -> Unit
            }
        }
    }
}

@Composable
private fun LabChoiceRow(values: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        values.forEach { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(value) },
                modifier = Modifier.semantics { contentDescription = "lab.state.choice.$value" },
            )
        }
    }
}

private fun Modifier.observeLabPointer(target: String, record: (String, String) -> Unit): Modifier = pointerInput(target) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        record(target, "DOWN")
        var pressed = true
        while (pressed) {
            val event = awaitPointerEvent()
            if (event.type == PointerEventType.Move) record(target, "MOVE")
            pressed = event.changes.any { it.pressed }
        }
        record(target, "UP")
    }
}

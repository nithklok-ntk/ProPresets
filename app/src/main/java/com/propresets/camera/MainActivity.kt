package com.propresets.camera

import android.content.ComponentName
import android.content.ActivityNotFoundException
import android.content.Intent
import android.accessibilityservice.AccessibilityServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.os.Handler
import android.os.Looper
import android.graphics.PixelFormat
import android.widget.Toast
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityManager
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.propresets.camera.profiles.ProfileRepository
import com.propresets.camera.profiles.data.RoomProfileRepository
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.catalog.ManualCatalogV2Provider
import com.propresets.camera.calibration.data.RoomCalibrationRepository
import com.propresets.camera.profiles.ui.ProPresetsApp
import com.propresets.camera.profiles.ui.UnifiedFloatingCatalog
import com.propresets.camera.profiles.ui.ProPresetsTheme
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val mainPanelLaunchKey = mutableIntStateOf(0)
    private val experimentalEdition: Boolean by lazy { resources.getBoolean(R.bool.experimental_edition) }
    private lateinit var profileRepository: ProfileRepository
    private var overlayView: ComposeView? = null
    private var overlayWindowManager: WindowManager? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var overlayPermissionPending = false
    private var overlayCameraLaunchScheduled = false
    private val overlayPermissionDialogState = mutableStateOf(OverlayPermissionDialogState.HIDDEN)
    private val cameraAppChoices = mutableStateOf<List<NativeCameraAppChoice>>(emptyList())
    private val cameraLaunchNoticeVisible = mutableStateOf(false)
    private val overlayDragLocked = mutableStateOf(false)
    private val overlayWidthScale = mutableFloatStateOf(1f)
    private val overlayHeightScale = mutableFloatStateOf(1f)
    private val overlayOpacity = mutableFloatStateOf(1f)
    private var overlayBaseWidthPx = 0
    private val overlayPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finishOverlayPermissionRequest()
    }
    private val camera2Executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val camera2Report = mutableStateOf("")
    private val camera2Loading = mutableStateOf(false)
    private val serviceStatus = mutableStateOf("")
    private val serviceState = mutableStateOf(AccessibilityServiceState.DISABLED)
    private val accessibilityEnabled = mutableStateOf(false)
    private val serviceConnected = mutableStateOf(false)
    private val serviceConnecting = mutableStateOf(false)
    private val manualMode = mutableStateOf(false)
    private val lastConnection = mutableStateOf("")
    private val lastServiceError = mutableStateOf("")
    private val xiaomiFamily = isXiaomiFamily(Build.MANUFACTURER, Build.BRAND)
    private val cameraVersion = mutableStateOf<String?>(null)
    private val serviceStatusHandler = Handler(Looper.getMainLooper())
    private val connectionWait = Runnable {
        serviceConnecting.value = false
        refreshServiceStatus()
    }
    private val serviceStateListener: () -> Unit = { runOnUiThread { refreshServiceStatus() } }
    private val serviceSettingsObserver = object : ContentObserver(serviceStatusHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) = refreshServiceStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraVersion.value = AuthorizedCameraStore.detectVersion(this)
        profileRepository = RoomProfileRepository(
            ProfileDatabase.getInstance(applicationContext).profileDao(),
        ) { ManualCatalogV2Provider.load(applicationContext) }
        val calibrationRepository = RoomCalibrationRepository(
            ProfileDatabase.getInstance(applicationContext).calibrationDao(),
        )
        setContentView(ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ProPresetsApp(
                    repository = profileRepository,
                    catalogUiState = (application as ProPresetsApplication).catalogUiState,
                    calibrationRepository = calibrationRepository,
                    experimentalEdition = experimentalEdition,
                    mainPanelLaunchKey = mainPanelLaunchKey.intValue,
                    cameraVersion = cameraVersion.value,
                    serviceStatus = serviceStatus.value,
                    accessibilityEnabled = accessibilityEnabled.value,
                    serviceConnected = serviceConnected.value,
                    serviceConnecting = serviceConnecting.value,
                    manualMode = manualMode.value,
                    lastConnection = lastConnection.value,
                    lastServiceError = lastServiceError.value,
                    xiaomiFamily = xiaomiFamily,
                    camera2Report = camera2Report.value,
                    camera2Loading = camera2Loading.value,
                    overlayPermissionDialog = overlayPermissionDialogState.value,
                    cameraAppChoices = cameraAppChoices.value,
                    onSelectCameraApp = ::launchSelectedCameraApp,
                    onCancelCameraAppSelection = { cameraAppChoices.value = emptyList() },
                    onOpenCamera = { openCamera() },
                    onEnableFloatingPanel = { launchOverlayPermissionSettings() },
                    onOpenGeneralSettings = { launchOverlayPermissionSettings(generalSettingsOnly = true) },
                    onContinueWithoutFloatingPanel = ::continueWithoutFloatingPanel,
                    onRetryOverlayPanel = ::retryOverlayPanel,
                    onCancelOverlayPermission = { overlayPermissionDialogState.value = OverlayPermissionDialogState.HIDDEN },
                    onResetFloatingPosition = ::resetFloatingPosition,
                    onOpenAccessibilitySettings = ::openAccessibilitySettings,
                    onToggleManualMode = { AccessibilityServiceRuntime.setManualMode(this@MainActivity, !manualMode.value) },
                    onRefreshService = { refreshServiceStatus(allowConnectionWait = true) },
                    onInspectCamera2 = ::inspectCamera2,
                )
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // The launcher may resume this task without recreating its Activity.
        // Reset transient navigation then, while keeping the saved camera context.
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            mainPanelLaunchKey.intValue += 1
        }
    }

    override fun onStart() {
        super.onStart()
        if (experimentalEdition) {
            contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), false, serviceSettingsObserver)
            contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, serviceSettingsObserver)
            AccessibilityServiceRuntime.addListener(serviceStateListener)
            refreshServiceStatus(allowConnectionWait = true)
        }
    }

    override fun onStop() {
        if (experimentalEdition) {
            AccessibilityServiceRuntime.removeListener(serviceStateListener)
            contentResolver.unregisterContentObserver(serviceSettingsObserver)
            serviceStatusHandler.removeCallbacks(connectionWait)
            serviceConnecting.value = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        removeFloatingOverlay()
        camera2Executor.shutdownNow()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        finishOverlayPermissionRequest()
        if (overlayView != null && !Settings.canDrawOverlays(this)) {
            removeFloatingOverlay()
            Toast.makeText(this, R.string.overlay_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    private fun requestFloatingOverlay() {
        if (Settings.canDrawOverlays(this)) {
            showOverlayAndOpenCamera()
            return
        }
        val overlayPrefs = getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE)
        if (overlayPermissionPending || overlayPrefs.getBoolean(OVERLAY_PERMISSION_PENDING, false)) return
        overlayPermissionDialogState.value = OverlayPermissionDialogState.INTRO
    }

    private fun launchOverlayPermissionSettings(generalSettingsOnly: Boolean = false) {
        overlayPermissionDialogState.value = OverlayPermissionDialogState.HIDDEN
        val overlayPrefs = getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE)
        overlayPermissionPending = true
        overlayPrefs.edit { putBoolean(OVERLAY_PERMISSION_PENDING, true) }
        val routes = if (generalSettingsOnly) {
            listOf(OverlaySettingsPlan.generalSettingsRoute())
        } else {
            OverlaySettingsPlan.routes(packageName)
        }
        val route = OverlaySettingsPlan.launch(routes) { candidate ->
            val intent = Intent(candidate.action).apply {
                candidate.dataUri?.let { data = Uri.parse(it) }
            }
            runCatching { overlayPermissionLauncher.launch(intent) }
                .fold({ NativeCameraAttempt.Started }, { NativeCameraAttempt.Failed(it.javaClass.simpleName) })
        }
        if (route == null) {
            overlayPermissionPending = false
            overlayPrefs.edit { putBoolean(OVERLAY_PERMISSION_PENDING, false) }
            overlayPermissionDialogState.value = OverlayPermissionDialogState.SETTINGS_UNAVAILABLE
        }
    }

    private fun finishOverlayPermissionRequest() {
        val prefs = getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE)
        val pending = overlayPermissionPending || prefs.getBoolean(OVERLAY_PERMISSION_PENDING, false)
        val completion = OverlayPermissionGate.complete(pending, Settings.canDrawOverlays(this))
        if (completion == OverlayPermissionCompletion.NoPendingRequest) return
        overlayPermissionPending = false
        prefs.edit { putBoolean(OVERLAY_PERMISSION_PENDING, false) }
        when (completion) {
            OverlayPermissionCompletion.ShowOverlayThenLaunch -> {
                overlayPermissionDialogState.value = OverlayPermissionDialogState.HIDDEN
                showOverlayAndOpenCamera()
            }
            OverlayPermissionCompletion.KeepAppOpen -> overlayPermissionDialogState.value = OverlayPermissionDialogState.NOT_GRANTED
            OverlayPermissionCompletion.NoPendingRequest -> Unit
        }
    }
    private fun showOverlayAndOpenCamera() {
        if (overlayView?.isAttachedToWindow == false) removeFloatingOverlay()
        if (overlayView == null) {
            val manager = getSystemService(WINDOW_SERVICE) as WindowManager
            val metrics = resources.displayMetrics
            val density = metrics.density
            val panelWidthDp = minOf(316f, (metrics.widthPixels / density - 24f).coerceAtLeast(220f))
            val panelMaxHeightDp = minOf(520f, (metrics.heightPixels / density - 96f).coerceAtLeast(180f))
            overlayBaseWidthPx = (panelWidthDp * density).toInt()
            val overlayPrefs = getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE)
            overlayWidthScale.floatValue = overlayPrefs.getFloat(OVERLAY_WIDTH_SCALE, 1f).coerceIn(0.75f, 1.15f)
            overlayHeightScale.floatValue = overlayPrefs.getFloat(OVERLAY_HEIGHT_SCALE, 1f).coerceIn(0.65f, 1.15f)
            overlayOpacity.floatValue = overlayPrefs.getFloat(OVERLAY_OPACITY, 1f).coerceIn(0.55f, 1f)
            overlayDragLocked.value = overlayPrefs.getBoolean(OVERLAY_LOCKED, false)
            val hostOwner = OverlayLifecycleOwner().also { it.createAndStart() }
            val view = ComposeView(this).apply {
                setViewTreeOwner(
                    this,
                    "androidx.lifecycle.ViewTreeLifecycleOwner",
                    "androidx.lifecycle.LifecycleOwner",
                    hostOwner,
                )
                setViewTreeOwner(
                    this,
                    "androidx.savedstate.ViewTreeSavedStateRegistryOwner",
                    "androidx.savedstate.SavedStateRegistryOwner",
                    hostOwner,
                )
                setViewTreeOwner(
                    this,
                    "androidx.lifecycle.ViewTreeViewModelStoreOwner",
                    "androidx.lifecycle.ViewModelStoreOwner",
                    hostOwner,
                )
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    ProPresetsTheme {
                        UnifiedFloatingCatalog(
                            repository = profileRepository,
                            state = (application as ProPresetsApplication).catalogUiState,
                            panelWidth = panelWidthDp.dp,
                            panelMaxHeight = panelMaxHeightDp.dp,
                            initialWidthScale = overlayWidthScale.floatValue,
                            initialHeightScale = overlayHeightScale.floatValue,
                            initialOpacity = overlayOpacity.floatValue,
                            initiallyLocked = overlayDragLocked.value,
                            initiallyCollapsed = true,
                            onMove = ::moveFloatingOverlay,
                            onLayoutChange = ::updateFloatingLayout,
                            onLockChange = { locked ->
                                overlayDragLocked.value = locked
                                overlayPrefs.edit { putBoolean(OVERLAY_LOCKED, locked) }
                            },
                            onResetPosition = ::resetFloatingPosition,
                            onSearchFocusChange = ::setFloatingSearchFocus,
                            onWindowCollapsedChange = { collapsed ->
                                if (collapsed) setFloatingSearchFocus(false)
                                resizeFloatingOverlay(collapsed)
                            },
                            onReturnToFull = ::returnToFullInterface,
                            onClose = ::removeFloatingOverlay,
                            onOpenCamera = ::launchNativeCamera,
                            cameraLaunchNotice = cameraLaunchNoticeVisible.value,
                        )
                    }
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                val saved = getSharedPreferences("manual_floating_menu", MODE_PRIVATE)
                width = (overlayBaseWidthPx * overlayWidthScale.floatValue).toInt()
                x = saved.getInt("x", (metrics.widthPixels - width - (12 * density).toInt()).coerceAtLeast(0))
                y = saved.getInt("y", (96 * density).toInt())
            }
            try {
                manager.addView(view, params)
                overlayWindowManager = manager
                overlayView = view
                overlayLayoutParams = params
                overlayLifecycleOwner = hostOwner
                view.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
                    if (!hasFocus && (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) {
                        setFloatingSearchFocus(false)
                    }
                }
                view.alpha = overlayOpacity.floatValue
                resizeFloatingOverlay(minimized = true)
            } catch (error: RuntimeException) {
                Log.e(TAG, "Unable to attach floating overlay", error)
                if (overlayView === view) removeFloatingOverlay() else {
                    runCatching { manager.removeView(view) }
                    hostOwner.destroy()
                }
                Toast.makeText(this, R.string.overlay_attach_failed, Toast.LENGTH_LONG).show()
                overlayPermissionDialogState.value = OverlayPermissionDialogState.ATTACH_FAILED
                return
            }
        }
        val attachedView = overlayView ?: return
        openCameraAfterOverlayAttached(attachedView)
    }

    private fun openCameraAfterOverlayAttached(view: ComposeView) {
        if (overlayCameraLaunchScheduled) return
        overlayCameraLaunchScheduled = true
        fun launchWhenReady() {
            view.post {
                overlayCameraLaunchScheduled = false
                if (overlayView !== view) return@post
                if (!view.isAttachedToWindow) {
                    removeFloatingOverlay()
                    Toast.makeText(this, R.string.overlay_attach_failed, Toast.LENGTH_LONG).show()
                    return@post
                }
                if (!Settings.canDrawOverlays(this)) {
                    removeFloatingOverlay()
                    cameraLaunchNoticeVisible.value = true
                    Toast.makeText(this, R.string.overlay_permission_denied, Toast.LENGTH_LONG).show()
                    return@post
                }
                launchNativeCamera()
            }
        }
        if (view.isAttachedToWindow) {
            launchWhenReady()
        } else {
            val listener = object : android.view.View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: android.view.View) {
                    v.removeOnAttachStateChangeListener(this)
                    launchWhenReady()
                }

                override fun onViewDetachedFromWindow(v: android.view.View) {
                    overlayCameraLaunchScheduled = false
                    v.removeOnAttachStateChangeListener(this)
                }
            }
            view.addOnAttachStateChangeListener(listener)
        }
    }

    private fun moveFloatingOverlay(deltaX: Float, deltaY: Float) {
        if (overlayDragLocked.value) return
        val manager = overlayWindowManager ?: return
        val view = overlayView ?: return
        val params = overlayLayoutParams ?: return
        val metrics = resources.displayMetrics
        val density = metrics.density
        val viewWidth = view.width.takeIf { it > 0 } ?: (316 * density).toInt()
        val viewHeight = view.height.takeIf { it > 0 } ?: (520 * density).toInt()
        val maxX = (metrics.widthPixels - viewWidth).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - viewHeight).coerceAtLeast((32 * density).toInt())
        params.x = (params.x + deltaX.toInt()).coerceIn(0, maxX)
        params.y = (params.y + deltaY.toInt()).coerceIn((32 * density).toInt(), maxY)
        runCatching { manager.updateViewLayout(view, params) }
        getSharedPreferences("manual_floating_menu", MODE_PRIVATE).edit {
            putInt("x", params.x)
            putInt("y", params.y)
        }
    }

    private fun updateFloatingLayout(widthScale: Float, heightScale: Float, opacity: Float) {
        val safeWidth = widthScale.coerceIn(0.75f, 1.15f)
        val safeHeight = heightScale.coerceIn(0.65f, 1.15f)
        val safeOpacity = opacity.coerceIn(0.55f, 1f)
        getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE).edit {
            putFloat(OVERLAY_WIDTH_SCALE, safeWidth)
            putFloat(OVERLAY_HEIGHT_SCALE, safeHeight)
            putFloat(OVERLAY_OPACITY, safeOpacity)
        }
        overlayWidthScale.floatValue = safeWidth
        overlayHeightScale.floatValue = safeHeight
        overlayOpacity.floatValue = safeOpacity
        val view = overlayView ?: return
        val params = overlayLayoutParams ?: return
        val manager = overlayWindowManager ?: return
        params.width = (overlayBaseWidthPx * safeWidth).toInt()
        params.x = params.x.coerceIn(0, (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0))
        view.alpha = safeOpacity
        runCatching { manager.updateViewLayout(view, params) }
    }

    private fun resizeFloatingOverlay(minimized: Boolean) {
        val view = overlayView ?: return
        val params = overlayLayoutParams ?: return
        val manager = overlayWindowManager ?: return
        val density = resources.displayMetrics.density
        params.width = if (minimized) (64f * density).toInt() else (overlayBaseWidthPx * overlayWidthScale.floatValue).toInt()
        params.x = params.x.coerceIn(0, (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0))
        runCatching { manager.updateViewLayout(view, params) }
    }

    private fun resetFloatingPosition() {
        val view = overlayView ?: return
        val params = overlayLayoutParams ?: return
        val manager = overlayWindowManager ?: return
        val density = resources.displayMetrics.density
        val viewWidth = view.width.takeIf { it > 0 } ?: params.width
        params.x = (resources.displayMetrics.widthPixels - viewWidth - (12 * density).toInt()).coerceAtLeast(0)
        params.y = (96 * density).toInt()
        getSharedPreferences("manual_floating_menu", MODE_PRIVATE).edit {
            putInt("x", params.x)
            putInt("y", params.y)
        }
        runCatching { manager.updateViewLayout(view, params) }
    }

    private fun removeFloatingOverlay() {
        val manager = overlayWindowManager
        val view = overlayView
        if (manager != null && view != null) runCatching { manager.removeView(view) }
        overlayLifecycleOwner?.destroy()
        overlayLifecycleOwner = null
        overlayView = null
        overlayWindowManager = null
        overlayLayoutParams = null
        overlayCameraLaunchScheduled = false
    }

    private fun returnToFullInterface() {
        removeFloatingOverlay()
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }

    private fun inspectCamera2() {
        if (camera2Loading.value) return
        camera2Loading.value = true
        camera2Executor.execute {
            val report = runCatching { Camera2CapabilityInspector(this).inspect().toDisplayText() }
                .getOrElse { getString(R.string.camera2_inspection_failed) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                camera2Report.value = report
                camera2Loading.value = false
            }
        }
    }

    private fun setViewTreeOwner(view: android.view.View, treeOwnerClassName: String, ownerInterfaceName: String, owner: Any) {
        val ownerInterface = Class.forName(ownerInterfaceName)
        Class.forName(treeOwnerClassName)
            .getMethod("set", android.view.View::class.java, ownerInterface)
            .invoke(null, view, owner)
    }

    private fun refreshServiceStatus(allowConnectionWait: Boolean = false) {
        if (!experimentalEdition) {
            serviceStatus.value = getString(R.string.service_manual_available)
            accessibilityEnabled.value = false
            serviceConnected.value = false
            serviceConnecting.value = false
            manualMode.value = true
            return
        }
        // Keep the component lookup independent of the class symbol: the real
        // AccessibilityService is compiled only into the experimental flavor.
        val expectedService = ComponentName(packageName, "com.propresets.camera.CameraProbeService")
        val accessibilityGloballyEnabled = Settings.Secure.getInt(
            contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0,
        ) == 1
        val exactComponentEnabled = isExactAccessibilityComponentEnabled(
            Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            expectedService.packageName,
            expectedService.className,
        )
        val managerListsComponent = (getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info -> info.resolveInfo?.serviceInfo?.let { ComponentName(it.packageName, it.name) == expectedService } == true }
        val permissionEnabled = accessibilityGloballyEnabled && exactComponentEnabled
        if (managerListsComponent != exactComponentEnabled) {
            Log.w(TAG, "accessibility_enabled_list_mismatch exactSetting=$exactComponentEnabled managerList=$managerListsComponent")
        }
        accessibilityEnabled.value = permissionEnabled
        manualMode.value = AccessibilityServiceRuntime.manualMode(this)
        serviceConnected.value = AccessibilityServiceRuntime.connected
        if (serviceConnected.value) {
            serviceStatusHandler.removeCallbacks(connectionWait)
            serviceConnecting.value = false
        } else if (allowConnectionWait && permissionEnabled && !manualMode.value) {
            serviceConnecting.value = true
            serviceStatusHandler.removeCallbacks(connectionWait)
            serviceStatusHandler.postDelayed(connectionWait, CONNECTION_GRACE_MS)
        }
        if (!permissionEnabled || manualMode.value) serviceConnecting.value = false
        serviceState.value = resolveAccessibilityServiceState(
            authorized = permissionEnabled,
            connected = serviceConnected.value,
            connecting = serviceConnecting.value,
            manualMode = manualMode.value,
        )
        serviceStatus.value = getString(when (serviceState.value) {
            AccessibilityServiceState.ENABLED_CONNECTED -> R.string.probe_active
            AccessibilityServiceState.ENABLED_CONNECTING -> R.string.probe_connecting
            AccessibilityServiceState.ENABLED_DISCONNECTED -> R.string.probe_disconnected
            AccessibilityServiceState.DISABLED -> R.string.probe_inactive
            AccessibilityServiceState.MANUAL_MODE -> R.string.probe_manual_mode
        })
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.i(TAG, "status_refresh pid=${android.os.Process.myPid()} runtime=${System.identityHashCode(AccessibilityServiceRuntime)} authorized=$permissionEnabled connected=${AccessibilityServiceRuntime.connected} managerListed=$managerListsComponent manual=${manualMode.value} state=${serviceState.value}")
        }
        val connectedAt = AccessibilityServiceRuntime.lastConnectedAt(this)
        lastConnection.value = if (connectedAt > 0L) {
            java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(connectedAt))
        } else getString(R.string.probe_never_connected)
        lastServiceError.value = AccessibilityServiceRuntime.lastError(this)?.let { getString(R.string.probe_last_error, it) }
            ?: getString(R.string.probe_no_error)
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openCamera() {
        requestFloatingOverlay()
    }

    private fun continueWithoutFloatingPanel() {
        overlayPermissionDialogState.value = OverlayPermissionDialogState.HIDDEN
        launchNativeCamera()
    }

    private fun retryOverlayPanel() {
        overlayPermissionDialogState.value = OverlayPermissionDialogState.HIDDEN
        if (Settings.canDrawOverlays(this)) showOverlayAndOpenCamera() else launchOverlayPermissionSettings()
    }

    private fun setFloatingSearchFocus(focused: Boolean) {
        val view = overlayView ?: return
        val params = overlayLayoutParams ?: return
        val manager = overlayWindowManager ?: return
        val flags = if (focused) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (params.flags == flags) return
        params.flags = flags
        params.softInputMode = if (focused) WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE else WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        runCatching { manager.updateViewLayout(view, params) }
    }

    private fun launchNativeCamera() {
        refreshServiceStatus()
        cameraLaunchNoticeVisible.value = false
        val standard = NativeCameraLaunchPlan.launch(NativeCameraLaunchPlan.routes(), ::attemptCameraRoute)
        if (standard is NativeCameraLaunchOutcome.Requested) {
            recordCameraLaunchRequest(standard.route)
            return
        }

        val dynamic = detectDynamicCameraApps()
        val standardIntents = NativeCameraLaunchPlan.routes().map(::cameraIntent)
        val resolvedDefault = standardIntents.asSequence().mapNotNull { intent ->
            runCatching { packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }.getOrNull()
        }.firstOrNull()
        when (val selection = NativeCameraLaunchPlan.chooseCandidate(dynamic, resolvedDefault)) {
            is CameraCandidateSelection.Launch -> if (attemptCameraChoice(selection.candidate)) return
            is CameraCandidateSelection.AskUser -> {
                cameraAppChoices.value = selection.candidates
                return
            }
            CameraCandidateSelection.None -> Unit
        }

        val oemCandidates = cameraPackageRoutes()
        when (val selection = NativeCameraLaunchPlan.chooseCandidate(oemCandidates, resolvedDefault)) {
            is CameraCandidateSelection.Launch -> if (attemptCameraChoice(selection.candidate)) return
            is CameraCandidateSelection.AskUser -> {
                cameraAppChoices.value = selection.candidates
                return
            }
            CameraCandidateSelection.None -> Unit
        }
        cameraLaunchNoticeVisible.value = overlayView?.isAttachedToWindow == true && Settings.canDrawOverlays(this)
        Log.w(TAG, "No native camera route accepted; standardFailures=${(standard as? NativeCameraLaunchOutcome.Unavailable)?.failures?.map { it.second }.orEmpty()}")
        Toast.makeText(this, if (cameraLaunchNoticeVisible.value) R.string.camera_open_manual_with_overlay else R.string.camera_open_error, Toast.LENGTH_LONG).show()
    }

    private fun recordCameraLaunchRequest(route: NativeCameraRoute) {
        Log.i(TAG, "Native camera start request accepted; visible camera state is not verified")
        val targetPackage = route.packageName?.takeIf { it != this.packageName }
        val version = targetPackage?.let { AuthorizedCameraStore.detectVersion(this, it) }
        if (targetPackage != null && version != null) {
            AuthorizedCameraStore.authorize(this, targetPackage, version)
            cameraVersion.value = version
        }
        if (experimentalEdition && (!accessibilityEnabled.value || !serviceConnected.value || manualMode.value)) Toast.makeText(this, R.string.camera_open_manual_only, Toast.LENGTH_LONG).show()
    }

    private fun cameraIntent(route: NativeCameraRoute): Intent = Intent(route.action).apply {
        route.category?.let(::addCategory)
    }

    @Suppress("DEPRECATION")
    private fun detectDynamicCameraApps(): List<NativeCameraAppChoice> {
        val packageManager = packageManager
        val candidates = NativeCameraLaunchPlan.routes().flatMap { route ->
            val intent = cameraIntent(route)
            val matches = runCatching {
                packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            }.onFailure { error ->
                Log.w(TAG, "Camera intent query failed for ${route.action}/${route.category ?: "none"}", error)
            }.getOrDefault(emptyList())
            matches.mapNotNull { resolveInfo ->
                val activity = resolveInfo.activityInfo ?: return@mapNotNull null
                val appInfo = runCatching { packageManager.getApplicationInfo(activity.packageName, 0) }.getOrNull()
                    ?: return@mapNotNull null
                val permissionAllowed = activity.permission.isNullOrBlank() || checkSelfPermission(activity.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (!CameraPackageCatalog.isEligible(appInfo.enabled, activity.enabled, activity.exported, permissionAllowed) || activity.packageName == this.packageName) return@mapNotNull null
                val system = appInfo.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val label = runCatching { resolveInfo.loadLabel(packageManager).toString() }.getOrNull()
                    ?: runCatching { packageManager.getApplicationLabel(appInfo).toString() }.getOrDefault(activity.packageName)
                NativeCameraAppChoice(
                    packageName = activity.packageName,
                    label = label,
                    action = route.action,
                    category = route.category,
                    activityName = activity.name,
                    systemApplication = system,
                )
            }
        }.distinctBy { it.packageName to it.activityName }
        return candidates
    }

    private fun cameraPackageRoutes(): List<NativeCameraAppChoice> {
        val candidates = CameraPackageCatalog.candidates(assets, Build.MANUFACTURER, Build.BRAND)
        return candidates.mapNotNull { candidatePackage ->
            if (candidatePackage == packageName) return@mapNotNull null
            val appInfo = runCatching { packageManager.getApplicationInfo(candidatePackage, 0) }.getOrNull()
                ?: return@mapNotNull null
            val isSystem = appInfo.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (!appInfo.enabled || !isSystem) return@mapNotNull null
            val intent = runCatching { packageManager.getLaunchIntentForPackage(candidatePackage) }.getOrNull()
                ?: return@mapNotNull null
            val activity = runCatching {
                @Suppress("DEPRECATION")
                packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            }.getOrNull() ?: return@mapNotNull null
            val permissionAllowed = activity.permission.isNullOrBlank() || checkSelfPermission(activity.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!CameraPackageCatalog.isEligible(appInfo.enabled, activity.enabled, activity.exported, permissionAllowed) || activity.packageName != candidatePackage) return@mapNotNull null
            val label = runCatching { packageManager.getApplicationLabel(appInfo).toString() }.getOrDefault(candidatePackage)
            NativeCameraAppChoice(
                packageName = candidatePackage,
                label = label,
                action = intent.action ?: Intent.ACTION_MAIN,
                category = intent.categories?.firstOrNull(),
                activityName = activity.name,
                systemApplication = true,
            )
        }.distinctBy { it.packageName to it.activityName }
    }

    private fun launchSelectedCameraApp(candidate: NativeCameraAppChoice) {
        cameraAppChoices.value = emptyList()
        if (!attemptCameraChoice(candidate)) {
            cameraLaunchNoticeVisible.value = overlayView?.isAttachedToWindow == true && Settings.canDrawOverlays(this)
            Toast.makeText(this, if (cameraLaunchNoticeVisible.value) R.string.camera_open_manual_with_overlay else R.string.camera_open_error, Toast.LENGTH_LONG).show()
        }
    }

    private fun attemptCameraChoice(candidate: NativeCameraAppChoice): Boolean {
        val route = NativeCameraRoute(candidate.action, candidate.category, candidate.packageName, candidate.activityName)
        return when (val result = attemptCameraRoute(route)) {
            NativeCameraAttempt.Started -> {
                recordCameraLaunchRequest(route)
                true
            }
            is NativeCameraAttempt.Failed -> false
        }
    }

    private fun attemptCameraRoute(route: NativeCameraRoute): NativeCameraAttempt {
        val intent = cameraIntent(route).apply {
            route.packageName?.let { targetPackage ->
                if (route.activityName != null) setClassName(targetPackage, route.activityName) else setPackage(targetPackage)
            }
        }
        return try {
            startActivity(intent)
            NativeCameraAttempt.Started
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Native camera route unavailable: ${route.action}/${route.category ?: "none"}/${route.packageName ?: "implicit"}")
            NativeCameraAttempt.Failed(error.javaClass.simpleName)
        } catch (error: SecurityException) {
            Log.w(TAG, "Native camera route rejected: ${route.action}/${route.category ?: "none"}/${route.packageName ?: "implicit"}")
            NativeCameraAttempt.Failed(error.javaClass.simpleName)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Native camera route failed: ${route.action}/${route.category ?: "none"}/${route.packageName ?: "implicit"}", error)
            NativeCameraAttempt.Failed(error.javaClass.simpleName)
        }
    }

    private companion object {
        const val TAG = "ProPresetsStatus"
        const val CONNECTION_GRACE_MS = 1_500L
        const val OVERLAY_PREFERENCES = "manual_floating_menu"
        const val OVERLAY_WIDTH_SCALE = "width_scale"
        const val OVERLAY_HEIGHT_SCALE = "height_scale"
        const val OVERLAY_OPACITY = "opacity"
        const val OVERLAY_LOCKED = "locked"
        const val OVERLAY_PERMISSION_PENDING = "permission_pending"
    }
}

private class OverlayLifecycleOwner : SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle get() = lifecycleRegistry
    override val savedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    fun createAndStart() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        if (lifecycleRegistry.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_STOP)
        }
        if (lifecycleRegistry.currentState != androidx.lifecycle.Lifecycle.State.DESTROYED) {
            lifecycleRegistry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_DESTROY)
        }
        viewModelStore.clear()
    }
}

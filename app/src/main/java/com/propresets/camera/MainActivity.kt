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
import androidx.core.net.toUri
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
    private var cameraWasLaunchedForOverlay = false
    private val overlayDragLocked = mutableStateOf(false)
    private val overlayWidthScale = mutableFloatStateOf(1f)
    private val overlayHeightScale = mutableFloatStateOf(1f)
    private val overlayOpacity = mutableFloatStateOf(1f)
    private var overlayBaseWidthPx = 0
    private val overlayPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!overlayPermissionPending) return@registerForActivityResult
        overlayPermissionPending = false
        getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE).edit {
            putBoolean(OVERLAY_PERMISSION_DECIDED, true)
        }
        if (Settings.canDrawOverlays(this)) {
            showOverlayAndOpenCamera()
        } else {
            Toast.makeText(this, R.string.overlay_permission_denied, Toast.LENGTH_LONG).show()
            launchNativeCamera()
        }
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
                    onOpenCamera = { openCamera() },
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
        if (cameraWasLaunchedForOverlay) {
            cameraWasLaunchedForOverlay = false
            removeFloatingOverlay()
        }
    }

    private fun requestFloatingOverlay(explicitRequest: Boolean = false) {
        if (Settings.canDrawOverlays(this)) {
            showOverlayAndOpenCamera()
            return
        }
        val overlayPrefs = getSharedPreferences(OVERLAY_PREFERENCES, MODE_PRIVATE)
        if (overlayPrefs.getBoolean(OVERLAY_PERMISSION_DECIDED, false) && !explicitRequest) {
            launchNativeCamera()
            return
        }
        overlayPermissionPending = true
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = "package:$packageName".toUri()
        }
        runCatching { overlayPermissionLauncher.launch(intent) }
            .onFailure {
                overlayPermissionPending = false
                overlayPrefs.edit { putBoolean(OVERLAY_PERMISSION_DECIDED, true) }
                Toast.makeText(this, R.string.overlay_permission_denied, Toast.LENGTH_LONG).show()
                launchNativeCamera()
            }
    }

    private fun showOverlayAndOpenCamera() {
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
                view.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
                    if (!hasFocus && (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) {
                        setFloatingSearchFocus(false)
                    }
                }
                overlayWindowManager = manager
                overlayView = view
                overlayLayoutParams = params
                overlayLifecycleOwner = hostOwner
                view.alpha = overlayOpacity.floatValue
                resizeFloatingOverlay(minimized = true)
            } catch (_: SecurityException) {
                hostOwner.destroy()
                Toast.makeText(this, R.string.overlay_permission_denied, Toast.LENGTH_LONG).show()
                return
            } catch (_: WindowManager.BadTokenException) {
                hostOwner.destroy()
                Toast.makeText(this, R.string.overlay_permission_denied, Toast.LENGTH_LONG).show()
                return
            }
        }
        launchNativeCamera()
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
        requestFloatingOverlay(explicitRequest = false)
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
        val xiaomiVersion = XiaomiCamera.installedVersion(this).takeIf { xiaomiFamily }
        if (xiaomiVersion != null) {
            for (intent in XiaomiCamera.launchIntents(this)) {
                try {
                    startActivity(intent)
                    cameraWasLaunchedForOverlay = overlayView != null
                    AuthorizedCameraStore.authorize(this, XiaomiCamera.PACKAGE, xiaomiVersion)
                    cameraVersion.value = xiaomiVersion
                    if (experimentalEdition && (!accessibilityEnabled.value || !serviceConnected.value || manualMode.value)) Toast.makeText(this, R.string.camera_open_manual_only, Toast.LENGTH_LONG).show()
                    return
                } catch (_: ActivityNotFoundException) {
                    // Some camera versions only expose the launcher activity.
                } catch (_: SecurityException) {
                    // The activity can be present and unavailable to third-party apps.
                }
            }
        }
        val camera = AuthorizedCameraStore.resolveDefaultCamera(this)
        if (camera != null) {
            try {
                startActivity(camera.intent)
                cameraWasLaunchedForOverlay = overlayView != null
                AuthorizedCameraStore.authorize(this, camera.packageName, camera.versionName)
                cameraVersion.value = camera.versionName
                if (experimentalEdition && (!accessibilityEnabled.value || !serviceConnected.value || manualMode.value)) Toast.makeText(this, R.string.camera_open_manual_only, Toast.LENGTH_LONG).show()
                return
            } catch (_: ActivityNotFoundException) {
                // The default camera can disappear between resolution and launch.
            } catch (_: SecurityException) {
                // Respect Android restrictions for camera launch intents.
            }
        }
        Toast.makeText(this, R.string.camera_open_error, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val TAG = "ProPresetsStatus"
        const val CONNECTION_GRACE_MS = 1_500L
        const val OVERLAY_PREFERENCES = "manual_floating_menu"
        const val OVERLAY_WIDTH_SCALE = "width_scale"
        const val OVERLAY_HEIGHT_SCALE = "height_scale"
        const val OVERLAY_OPACITY = "opacity"
        const val OVERLAY_LOCKED = "locked"
        const val OVERLAY_PERMISSION_DECIDED = "permission_decided"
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

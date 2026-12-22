package com.propresets.camera

/** Public Android launch routes, deliberately independent of OEM package names. */
internal data class NativeCameraRoute(
    val action: String,
    val category: String? = null,
    val packageName: String? = null,
    val activityName: String? = null,
)

data class NativeCameraAppChoice(
    val packageName: String,
    val label: String,
    val action: String,
    val category: String?,
    val activityName: String,
    val systemApplication: Boolean,
)

internal sealed interface CameraCandidateSelection {
    data object None : CameraCandidateSelection
    data class Launch(val candidate: NativeCameraAppChoice) : CameraCandidateSelection
    data class AskUser(val candidates: List<NativeCameraAppChoice>) : CameraCandidateSelection
}

internal sealed interface NativeCameraAttempt {
    data object Started : NativeCameraAttempt
    data class Failed(val exceptionName: String) : NativeCameraAttempt
}

internal sealed interface NativeCameraLaunchOutcome {
    data class Requested(val route: NativeCameraRoute) : NativeCameraLaunchOutcome
    data class Unavailable(val failures: List<Pair<NativeCameraRoute, String>>) : NativeCameraLaunchOutcome
}

internal object NativeCameraLaunchPlan {
    const val STILL_CAMERA_ACTION = "android.media.action.STILL_IMAGE_CAMERA"
    const val MAIN_ACTION = "android.intent.action.MAIN"
    const val CAMERA_APP_CATEGORY = "android.intent.category.APP_CAMERA"

    fun routes(): List<NativeCameraRoute> = listOf(
        NativeCameraRoute(STILL_CAMERA_ACTION),
        NativeCameraRoute(MAIN_ACTION, CAMERA_APP_CATEGORY),
    )

    fun chooseCandidate(
        candidates: List<NativeCameraAppChoice>,
        resolvedDefaultPackage: String?,
        explicitlySelectedPackage: String? = null,
    ): CameraCandidateSelection {
        val valid = candidates.distinctBy { it.packageName to it.activityName }
        if (valid.isEmpty()) return CameraCandidateSelection.None
        explicitlySelectedPackage?.let { selected ->
            valid.firstOrNull { it.packageName == selected }?.let { return CameraCandidateSelection.Launch(it) }
        }
        resolvedDefaultPackage?.let { defaultPackage ->
            valid.firstOrNull { it.packageName == defaultPackage }?.let { return CameraCandidateSelection.Launch(it) }
        }
        val systemCandidates = valid.filter(NativeCameraAppChoice::systemApplication)
        if (systemCandidates.size == 1) return CameraCandidateSelection.Launch(systemCandidates.single())
        return CameraCandidateSelection.AskUser(if (systemCandidates.isNotEmpty()) systemCandidates else valid)
    }

    fun launch(
        routes: List<NativeCameraRoute>,
        attempt: (NativeCameraRoute) -> NativeCameraAttempt,
    ): NativeCameraLaunchOutcome {
        val failures = mutableListOf<Pair<NativeCameraRoute, String>>()
        for (route in routes) {
            when (val result = attempt(route)) {
                NativeCameraAttempt.Started -> return NativeCameraLaunchOutcome.Requested(route)
                is NativeCameraAttempt.Failed -> failures += route to result.exceptionName
            }
        }
        return NativeCameraLaunchOutcome.Unavailable(failures)
    }

    fun launchWithFallback(
        primaryRoutes: List<NativeCameraRoute>,
        fallbackRoutes: () -> List<NativeCameraRoute>,
        attempt: (NativeCameraRoute) -> NativeCameraAttempt,
    ): NativeCameraLaunchOutcome {
        return when (val primary = launch(primaryRoutes, attempt)) {
            is NativeCameraLaunchOutcome.Requested -> primary
            is NativeCameraLaunchOutcome.Unavailable -> when (val fallback = launch(fallbackRoutes(), attempt)) {
                is NativeCameraLaunchOutcome.Requested -> fallback
                is NativeCameraLaunchOutcome.Unavailable -> NativeCameraLaunchOutcome.Unavailable(primary.failures + fallback.failures)
            }
        }
    }

    /** Tries public camera-opening routes only; it never requests taking a photo. */
    fun launch(attempt: (NativeCameraRoute) -> NativeCameraAttempt): NativeCameraLaunchOutcome {
        return launch(routes(), attempt)
    }
}

internal sealed interface OverlayPermissionCompletion {
    data object NoPendingRequest : OverlayPermissionCompletion
    data object ShowOverlayThenLaunch : OverlayPermissionCompletion
    data object KeepAppOpen : OverlayPermissionCompletion
}

internal object OverlayPermissionGate {
    fun complete(pending: Boolean, canDrawOverlays: Boolean): OverlayPermissionCompletion = when {
        !pending -> OverlayPermissionCompletion.NoPendingRequest
        canDrawOverlays -> OverlayPermissionCompletion.ShowOverlayThenLaunch
        else -> OverlayPermissionCompletion.KeepAppOpen
    }
}

enum class OverlayPermissionDialogState { HIDDEN, INTRO, NOT_GRANTED, SETTINGS_UNAVAILABLE, ATTACH_FAILED }

internal data class OverlaySettingsRoute(val action: String, val dataUri: String? = null)

internal object OverlaySettingsPlan {
    const val MANAGE_OVERLAY_ACTION = "android.settings.action.MANAGE_OVERLAY_PERMISSION"
    const val GENERAL_SETTINGS_ACTION = "android.settings.SETTINGS"

    fun routes(packageName: String): List<OverlaySettingsRoute> = listOf(
        OverlaySettingsRoute(MANAGE_OVERLAY_ACTION, "package:$packageName"),
        OverlaySettingsRoute(MANAGE_OVERLAY_ACTION),
        OverlaySettingsRoute(GENERAL_SETTINGS_ACTION),
    )

    fun generalSettingsRoute() = OverlaySettingsRoute(GENERAL_SETTINGS_ACTION)

    fun launch(
        routes: List<OverlaySettingsRoute>,
        attempt: (OverlaySettingsRoute) -> NativeCameraAttempt,
    ): OverlaySettingsRoute? {
        for (route in routes) {
            if (attempt(route) == NativeCameraAttempt.Started) return route
        }
        return null
    }
}

internal enum class FloatingPanelMode { MINIMIZED, EXPANDED, REMOVED }
internal enum class FloatingPanelAction { TAP_MINIMIZED, MINIMIZE, OPEN_APP, CLOSE }

internal object FloatingPanelTransitions {
    fun apply(current: FloatingPanelMode, action: FloatingPanelAction): FloatingPanelMode = when (action) {
        FloatingPanelAction.TAP_MINIMIZED -> if (current == FloatingPanelMode.MINIMIZED) FloatingPanelMode.EXPANDED else current
        FloatingPanelAction.MINIMIZE -> if (current == FloatingPanelMode.EXPANDED) FloatingPanelMode.MINIMIZED else current
        FloatingPanelAction.OPEN_APP, FloatingPanelAction.CLOSE -> FloatingPanelMode.REMOVED
    }
}

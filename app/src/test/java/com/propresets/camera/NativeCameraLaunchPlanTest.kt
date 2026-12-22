package com.propresets.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeCameraLaunchPlanTest {
    @Test
    fun stillCameraIsTriedFirstAndNoCaptureIntentIsUsed() {
        assertEquals(
            listOf(
                NativeCameraLaunchPlan.STILL_CAMERA_ACTION to null,
                NativeCameraLaunchPlan.MAIN_ACTION to NativeCameraLaunchPlan.CAMERA_APP_CATEGORY,
            ),
            NativeCameraLaunchPlan.routes().map { it.action to it.category },
        )
        assertTrue(NativeCameraLaunchPlan.routes().none { it.action == "android.media.action.IMAGE_CAPTURE" })
    }

    @Test
    fun fallsBackToCameraAppWhenStillCameraRouteFails() {
        val attempted = mutableListOf<NativeCameraRoute>()
        val result = NativeCameraLaunchPlan.launch { route ->
            attempted += route
            if (route.action == NativeCameraLaunchPlan.STILL_CAMERA_ACTION) {
                NativeCameraAttempt.Failed("ActivityNotFoundException")
            } else {
                NativeCameraAttempt.Started
            }
        }
        assertEquals(2, attempted.size)
        assertEquals(NativeCameraLaunchPlan.MAIN_ACTION, (result as NativeCameraLaunchOutcome.Requested).route.action)
    }

    @Test
    fun canonicalAliasesMatchKnownBrandsAndLeaveUnknownBrandsForStandardDetection() {
        assertTrue(CameraPackageCatalog.matchesAlias("samsung", "Samsung", "SM-A166M"))
        assertTrue(CameraPackageCatalog.matchesAlias("pixel", "Google", "Pixel 8"))
        assertTrue(!CameraPackageCatalog.matchesAlias("honor", "Unknown", "Device"))
    }

    @Test
    fun candidateSelectionPrefersDefaultThenSingleSystemAndAsksForAmbiguousApps() {
        val systemA = NativeCameraAppChoice("system.a", "Camera A", "a", null, "A", true)
        val systemB = NativeCameraAppChoice("system.b", "Camera B", "b", null, "B", true)
        val userApp = NativeCameraAppChoice("user.camera", "Camera User", "u", null, "U", false)
        assertEquals(CameraCandidateSelection.Launch(systemB), NativeCameraLaunchPlan.chooseCandidate(listOf(systemA, systemB), "system.b"))
        assertEquals(CameraCandidateSelection.Launch(systemA), NativeCameraLaunchPlan.chooseCandidate(listOf(systemA), null))
        assertEquals(CameraCandidateSelection.AskUser(listOf(systemA, systemB)), NativeCameraLaunchPlan.chooseCandidate(listOf(systemA, systemB), null))
        assertEquals(CameraCandidateSelection.AskUser(listOf(userApp)), NativeCameraLaunchPlan.chooseCandidate(listOf(userApp), null))
        assertEquals(CameraCandidateSelection.None, NativeCameraLaunchPlan.chooseCandidate(emptyList(), null))
    }

    @Test
    fun candidateSelectionUsesExplicitChoiceWhenPresentAndEligibilityRejectsUnsafeEntries() {
        val systemA = NativeCameraAppChoice("system.a", "Camera A", "a", null, "A", true)
        val systemB = NativeCameraAppChoice("system.b", "Camera B", "b", null, "B", true)
        assertEquals(CameraCandidateSelection.Launch(systemA), NativeCameraLaunchPlan.chooseCandidate(listOf(systemA, systemB), "system.b", "system.a"))
        assertTrue(CameraPackageCatalog.isEligible(true, true, true, true))
        assertTrue(!CameraPackageCatalog.isEligible(false, true, true, true))
        assertTrue(!CameraPackageCatalog.isEligible(true, true, false, true))
        assertTrue(!CameraPackageCatalog.isEligible(true, true, true, false))
    }

    @Test
    fun reportsAllRouteFailuresWithoutClaimingLaunch() {
        val result = NativeCameraLaunchPlan.launch { NativeCameraAttempt.Failed("SecurityException") }
        val unavailable = result as NativeCameraLaunchOutcome.Unavailable
        assertEquals(2, unavailable.failures.size)
        assertTrue(unavailable.failures.all { it.second == "SecurityException" })
    }

    @Test
    fun packageFallbackRunsOnlyAfterEveryStandardRouteFails() {
        val packageRoute = NativeCameraRoute("android.intent.action.MAIN", "android.intent.category.LAUNCHER", "com.hihonor.camera", "CameraActivity")
        val attempted = mutableListOf<NativeCameraRoute>()
        val result = NativeCameraLaunchPlan.launchWithFallback(
            primaryRoutes = NativeCameraLaunchPlan.routes(),
            fallbackRoutes = { listOf(packageRoute) },
            attempt = { route ->
                attempted += route
                if (route == packageRoute) NativeCameraAttempt.Started else NativeCameraAttempt.Failed("ActivityNotFoundException")
            },
        )
        assertEquals(3, attempted.size)
        assertEquals(packageRoute, (result as NativeCameraLaunchOutcome.Requested).route)
    }

    @Test
    fun fallbackIsNotEvaluatedAfterAStandardRouteIsAccepted() {
        var fallbackEvaluated = false
        val result = NativeCameraLaunchPlan.launchWithFallback(
            primaryRoutes = NativeCameraLaunchPlan.routes(),
            fallbackRoutes = { fallbackEvaluated = true; emptyList() },
            attempt = { NativeCameraAttempt.Started },
        )
        assertTrue(!fallbackEvaluated)
        assertEquals(NativeCameraLaunchPlan.STILL_CAMERA_ACTION, (result as NativeCameraLaunchOutcome.Requested).route.action)
    }
    @Test
    fun minimizedTapExpandsPanelAndOnlyExplicitActionsRemoveIt() {
        val expanded = FloatingPanelTransitions.apply(FloatingPanelMode.MINIMIZED, FloatingPanelAction.TAP_MINIMIZED)
        assertEquals(FloatingPanelMode.EXPANDED, expanded)
        assertEquals(FloatingPanelMode.MINIMIZED, FloatingPanelTransitions.apply(expanded, FloatingPanelAction.MINIMIZE))
        assertEquals(FloatingPanelMode.REMOVED, FloatingPanelTransitions.apply(expanded, FloatingPanelAction.OPEN_APP))
        assertEquals(FloatingPanelMode.REMOVED, FloatingPanelTransitions.apply(expanded, FloatingPanelAction.CLOSE))
    }

    @Test
    fun permissionReturnIsConsumedOnlyOnceAndDeniedPermissionKeepsAppVisible() {
        assertEquals(OverlayPermissionCompletion.ShowOverlayThenLaunch, OverlayPermissionGate.complete(true, true))
        assertEquals(OverlayPermissionCompletion.KeepAppOpen, OverlayPermissionGate.complete(true, false))
        assertEquals(OverlayPermissionCompletion.NoPendingRequest, OverlayPermissionGate.complete(false, true))
    }

    @Test
    fun overlaySettingsUsePackageThenGenericActionThenGeneralSettings() {
        assertEquals(
            listOf(
                OverlaySettingsRoute(OverlaySettingsPlan.MANAGE_OVERLAY_ACTION, "package:com.propresets.camera.qa"),
                OverlaySettingsRoute(OverlaySettingsPlan.MANAGE_OVERLAY_ACTION),
                OverlaySettingsRoute(OverlaySettingsPlan.GENERAL_SETTINGS_ACTION),
            ),
            OverlaySettingsPlan.routes("com.propresets.camera.qa"),
        )
    }

    @Test
    fun overlaySettingsFallbackContinuesAfterUnavailableSpecificRoute() {
        val attempted = mutableListOf<OverlaySettingsRoute>()
        val result = OverlaySettingsPlan.launch(OverlaySettingsPlan.routes("com.propresets.camera.qa")) { route ->
            attempted += route
            if (route.dataUri == null) NativeCameraAttempt.Started else NativeCameraAttempt.Failed("ActivityNotFoundException")
        }
        assertEquals(2, attempted.size)
        assertEquals(OverlaySettingsPlan.MANAGE_OVERLAY_ACTION, result?.action)
        assertEquals(null, result?.dataUri)
    }

    @Test
    fun allOverlaySettingsRoutesFailWithoutPretendingPermissionWasGranted() {
        val attempted = mutableListOf<OverlaySettingsRoute>()
        val result = OverlaySettingsPlan.launch(OverlaySettingsPlan.routes("com.propresets.camera.qa")) {
            attempted += it
            NativeCameraAttempt.Failed("ActivityNotFoundException")
        }
        assertEquals(null, result)
        assertEquals(OverlaySettingsPlan.routes("com.propresets.camera.qa"), attempted)
        assertEquals(OverlayPermissionCompletion.KeepAppOpen, OverlayPermissionGate.complete(true, false))
    }

    @Test
    fun generalSettingsCanBeOfferedDirectlyAfterFallbackInstructions() {
        assertEquals(
            OverlaySettingsRoute(OverlaySettingsPlan.GENERAL_SETTINGS_ACTION),
            OverlaySettingsPlan.generalSettingsRoute(),
        )
    }
}

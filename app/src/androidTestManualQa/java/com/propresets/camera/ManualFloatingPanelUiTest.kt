package com.propresets.camera

import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.graphics.Rect
import android.provider.Settings
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.propresets.camera.profiles.ui.CatalogMode
import com.propresets.camera.profiles.model.ProfileCategoryIds
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.data.RoomProfileRepository
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.model.duplicateAsCustom
import java.io.File
import java.util.regex.Pattern
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises only the manual QA overlay and its camera launch; it never touches camera controls. */
@RunWith(AndroidJUnit4::class)
class ManualFloatingPanelUiTest {
    @Test
    fun floatingFiltersCaptureResetBesideCameraHeading() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))
        try {
            launchMainActivity(instrumentation)
            openProfileCatalog(device, packageName, context)
            clickCameraOpenAction(device, packageName, context)
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            val bubble = device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))), 5_000)
                ?: throw AssertionError("Floating panel button was not visible")
            bubble.click()
            var panel = waitForOverlayBounds(device, packageName, 4_000)
                ?: throw AssertionError("Floating panel bounds were unavailable")
            repeat(4) {
                device.executeShellCommand(
                    "input swipe ${panel.left + 18} ${panel.top + (panel.height() * 0.18f).toInt()} " +
                        "${panel.left + 18} ${panel.top + (panel.height() * 0.82f).toInt()} 300",
                )
                SystemClock.sleep(250)
                panel = waitForOverlayBounds(device, packageName, 1_000) ?: panel
            }
            val filtersLabel = context.getString(R.string.library_filters)
            val beforeFilterHierarchy = File(testEvidenceDirectory(), "floating-filters-before.xml")
            device.dumpWindowHierarchy(beforeFilterHierarchy)
            assertTrue("Could not tap the visible Filters control", clickFromTextHierarchyBounds(device, beforeFilterHierarchy, filtersLabel))
            device.waitForIdle()
            val resetText = context.getString(R.string.filters_reset)
            assertTrue("Camera filter heading did not appear", waitForText(device, packageName, context.getString(R.string.library_camera_filter), 2_000))
            assertTrue("Reset filters did not appear in the expanded filters", waitForText(device, packageName, resetText, 2_000))
            val evidence = File(testEvidenceDirectory(), "floating-filters-reset-top.png")
            assertTrue("Filter layout screenshot was not captured", device.takeScreenshot(evidence) && evidence.length() > 0)
            val reset = device.findObject(By.pkg(packageName).text(resetText))
            val filterHeading = device.findObject(By.pkg(packageName).text(context.getString(R.string.library_camera_filter)))
            assertNotNull("Reset filters must be exposed in the visible filter row", reset)
            assertNotNull("Camera heading must be exposed in the visible filter row", filterHeading)
            assertTrue("Reset filters should be on the Camera heading row", kotlin.math.abs(requireNotNull(reset).visibleBounds.centerY() - requireNotNull(filterHeading).visibleBounds.centerY()) <= 34)
            assertTrue("Reset filters should be placed at the upper right", requireNotNull(reset).visibleBounds.centerX() > panel.centerX())
            assertTrue("Filter panel should remain over the native camera", nativeCameraActivityPresent(device))
        } finally {
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_close_panel)))?.clickClickableAncestor()
            }
        }
    }

    @Test
    fun floatingEditorDeletesOnlyTheTemporaryCustomProfile() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        val repository = RoomProfileRepository(ProfileDatabase.getInstance(context).profileDao())
        val tempProfile = FactoryProfileCatalog.profiles.first().duplicateAsCustom(
            newId = "qa-delete-${UUID.randomUUID()}",
            newName = "QA temporary delete ${UUID.randomUUID()}",
            nowEpochMillis = System.currentTimeMillis(),
        )
        runBlocking { repository.saveCustomProfile(tempProfile) }
        val catalogState = (context.applicationContext as ProPresetsApplication).catalogUiState

        try {
            launchMainActivity(instrumentation)
            openProfileCatalog(device, packageName, context)
            catalogState.modeName = CatalogMode.PHOTO.name
            catalogState.query = ""
            catalogState.categoryId = "all"
            catalogState.subcategoryId = "all"
            catalogState.scopeId = "all"
            catalogState.favoritesOnly = false
            catalogState.cameraFacingId = "ALL"
            catalogState.lensId = "all"
            catalogState.alphabetical = false
            catalogState.selectedProfileId = null
            val search = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 4_000)
                ?: throw AssertionError("Profile search was not available for the temporary QA profile")
            search.click()
            search.setText(tempProfile.name)
            device.pressBack()
            assertTrue("Temporary QA profile was not found in the main catalog", waitForText(device, packageName, tempProfile.name, 4_000))
            clickTextAncestor(device, tempProfile.name)
            scrollMainToText(device, packageName, context.getString(R.string.camera_open))
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            val bubble = device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))), 5_000)
                ?: throw AssertionError("Floating panel button was not visible")
            bubble.click()
            val panel = waitForOverlayBounds(device, packageName, 4_000)
                ?: throw AssertionError("Floating panel bounds were unavailable")
            val actionScreenshot = File(testEvidenceDirectory(), "floating-editor-delete-profile-menu-before.png")
            val actionHierarchy = File(testEvidenceDirectory(), "floating-editor-delete-profile-menu-before.xml")
            device.waitForIdle()
            device.takeScreenshot(actionScreenshot)
            device.dumpWindowHierarchy(actionHierarchy)
            assertTrue("Profile action icon was not found in the visible overlay hierarchy", clickFromHierarchyBounds(
                device,
                actionHierarchy,
                context.getString(R.string.profile_actions),
            ))
            device.waitForIdle()
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-editor-delete-actions-open.png"))
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "floating-editor-delete-actions-open.xml"))
            assertTrue("Edit action did not appear after opening profile actions", waitForText(
                device,
                packageName,
                context.getString(R.string.profile_edit),
                3_000,
            ))
            clickTextAncestor(device, context.getString(R.string.profile_edit))
            assertTrue("Edit did not open inside the floating window", waitForText(device, packageName, context.getString(R.string.editor_title), 5_000))

            val deleteLabel = context.getString(R.string.profile_delete)
            fun findDeleteAction(): UiObject2? = device.findObject(By.pkg(packageName).desc(deleteLabel))
                ?: device.findObject(By.pkg(packageName).text(deleteLabel))
            var deleteButton = findDeleteAction()
            for (step in 0 until 12) {
                if (deleteButton != null) break
                val bounds = waitForOverlayBounds(device, packageName, 1_000) ?: panel
                device.executeShellCommand(
                    "input swipe ${bounds.left + bounds.width() / 2} ${bounds.top + (bounds.height() * 0.82f).toInt()} " +
                        "${bounds.left + bounds.width() / 2} ${bounds.top + (bounds.height() * 0.20f).toInt()} 300",
                )
                SystemClock.sleep(200)
                deleteButton = findDeleteAction()
            }
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-editor-delete-button-search.png"))
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "floating-editor-delete-button-search.xml"))
            if (deleteButton != null) {
                assertTrue("Delete profile action was visible but not clickable", deleteButton.clickClickableAncestor())
            } else {
                // In the non-focusable overlay, this red TextButton is visibly rendered
                // but omitted from UiAutomator's hierarchy. Tap its measured bottom-left
                // location inside the current WindowManager bounds.
                val bounds = waitForOverlayBounds(device, packageName, 1_000) ?: panel
                assertTrue(
                    "Could not tap the visible red Delete profile action",
                    device.click(bounds.left + (bounds.width() * 0.21f).toInt(), bounds.top + (bounds.height() * 0.92f).toInt()),
                )
            }
            device.waitForIdle()
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-editor-delete-confirmation-after-tap.png"))
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "floating-editor-delete-confirmation-after-tap.xml"))
            assertTrue("Deletion confirmation was not shown", waitForText(device, packageName, context.getString(R.string.profile_delete_title), 2_000))
            val confirmButtons = device.findObjects(By.pkg(packageName).text(deleteLabel))
            assertTrue("Deletion confirmation button was missing", confirmButtons.isNotEmpty())
            assertTrue("Could not confirm deletion", confirmButtons.last().clickClickableAncestor())

            val deletionDeadline = SystemClock.elapsedRealtime() + 5_000
            var persisted = runBlocking { repository.getProfile(tempProfile.id) }
            while (persisted != null && SystemClock.elapsedRealtime() < deletionDeadline) {
                SystemClock.sleep(100)
                persisted = runBlocking { repository.getProfile(tempProfile.id) }
            }
            assertEquals("Confirmed deletion should remove the temporary custom profile from Room", null, persisted)
            assertTrue("The floating editor should return to the catalog while camera remains open", nativeCameraActivityPresent(device))
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-editor-delete-confirmed.png"))
        } finally {
            runBlocking { repository.deleteCustomProfile(tempProfile.id) }
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_close_panel)))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun floatingMoreActionsOpenCreateAndCompareFlows() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        fun openFloatingCatalog() {
            launchMainActivity(instrumentation)
            openProfileCatalog(device, packageName, context)
            scrollMainToText(device, packageName, context.getString(R.string.camera_open))
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            val bubble = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Floating panel button was not visible")
            bubble.click()
            var panel = waitForOverlayBounds(device, packageName, 4_000)
                ?: throw AssertionError("Floating panel bounds were unavailable")
            // Accessibility omits Compose wheel labels while this WindowManager
            // overlay is non-focusable. Scroll from its safe left gutter by measured
            // window bounds instead of looking for the inaccessible text node.
            repeat(4) {
                device.executeShellCommand(
                    "input swipe ${panel.left + 18} ${panel.top + (panel.height() * 0.18f).toInt()} " +
                        "${panel.left + 18} ${panel.top + (panel.height() * 0.82f).toInt()} 350",
                )
                SystemClock.sleep(300)
                panel = waitForOverlayBounds(device, packageName, 1_000) ?: panel
            }
        }

        fun returnCatalogControlsToView() {
            var panel = waitForOverlayBounds(device, packageName, 2_000)
                ?: throw AssertionError("Floating panel bounds were unavailable after leaving the editor")
            repeat(4) {
                device.executeShellCommand(
                    "input swipe ${panel.left + 18} ${panel.top + (panel.height() * 0.18f).toInt()} " +
                        "${panel.left + 18} ${panel.top + (panel.height() * 0.82f).toInt()} 300",
                )
                SystemClock.sleep(250)
                panel = waitForOverlayBounds(device, packageName, 1_000) ?: panel
            }
        }

        fun openMoreActions() {
            val actions = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.catalog_more_actions))),
                2_000,
            )
            if (actions != null) {
                val bounds = runCatching { actions.visibleBounds }.getOrNull()
                if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                    device.click(bounds.centerX(), bounds.centerY())
                    device.waitForIdle()
                    return
                }
            }
            if (actions != null && actions.isClickable) {
                actions.click()
                device.waitForIdle()
                return
            }
            val panel = waitForOverlayBounds(device, packageName, 2_000)
                ?: throw AssertionError("Floating panel bounds were unavailable for More actions")
            // Catalog actions sit beside the compact search/favorite controls.
            // The old lower coordinate now targets the per-profile action menu.
            val x = panel.left + (panel.width() * 0.91f).toInt()
            val y = panel.top + (panel.height() * 0.72f).toInt()
            assertTrue("Could not tap More actions in the floating catalog", device.click(x, y))
            device.waitForIdle()
            capturePanelScreenshot(device, "floating-more-actions-menu.png")
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "floating-more-actions-menu.xml"))
        }

        try {
            openFloatingCatalog()
            openMoreActions()
            assertTrue("Create profile action is missing from floating More actions", waitForText(device, packageName, context.getString(R.string.profile_create), 2_000))
            assertTrue("Compare action is missing from floating More actions", waitForText(device, packageName, context.getString(R.string.profile_compare_short), 2_000))
            capturePanelScreenshot(device, "floating-more-actions-menu-visible.png")
            clickTextAncestor(device, context.getString(R.string.profile_create))
            assertTrue("Create action did not open the editor in the floating panel", waitForText(device, packageName, context.getString(R.string.editor_title), 5_000))
            assertTrue("A new draft must not offer deletion", device.findObject(By.pkg(packageName).text(context.getString(R.string.profile_delete))) == null)
            assertTrue("Native camera activity should remain behind the floating editor", nativeCameraActivityPresent(device))
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-more-actions-create-editor.png"))
            val cancelEditor = device.wait(
                Until.findObject(By.pkg(packageName).textContains(context.getString(R.string.action_cancel))),
                2_000,
            ) ?: throw AssertionError("Floating editor's visible back/cancel control was missing")
            assertTrue("Floating editor cancel control was not clickable", cancelEditor.clickClickableAncestor())
            device.waitForIdle()
            assertTrue("Cancel should return to the floating catalog over camera", nativeCameraActivityPresent(device))

            returnCatalogControlsToView()
            openMoreActions()
            val compareLabel = context.getString(R.string.profile_compare_short)
            clickTextAncestor(device, compareLabel)
            assertTrue(
                "Compare action did not enter the shared two-profile selection flow",
                device.wait(
                    Until.findObject(By.pkg(packageName).text(context.getString(R.string.profile_compare_selection_count, 0))),
                    5_000,
                ) != null,
            )
            assertTrue("Native camera activity should remain behind comparison selection", nativeCameraActivityPresent(device))
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-more-actions-compare-selection.png"))
        } finally {
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).textContains(context.getString(R.string.action_cancel)))?.clickClickableAncestor()
                device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_close_panel)))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun qaAuditFloatingControlsRespondToWindowRelativeInput() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        clickTextAncestor(device, context.getString(R.string.camera_open))
        assertTrue("Native camera did not open", waitForCamera(device, 12_000))
        assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
        try {
            val bubble = device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))), 5_000)
                ?: throw AssertionError("Floating panel button was not visible")
            bubble.click()
            val panel = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("Expanded floating panel bounds were unavailable")
            // The overlay intentionally opens at the selected profile card. Move
            // its vertical viewport back to the filter controls before probing
            // category/mode gestures; a gesture at the same coordinates while
            // the carousel is still visible would test the wrong surface.
            val scrollX = panel.left + 18
            device.executeShellCommand(
                "input swipe $scrollX ${panel.top + (panel.height() * 0.28f).toInt()} $scrollX ${panel.top + (panel.height() * 0.78f).toInt()} 450",
            )
            device.waitForIdle()
            SystemClock.sleep(400)
            val initialCount = visibleOverlayProfileCount(device, packageName, panel, context)
            assertEquals("The clean floating catalog should start with the full photography catalog", 202, initialCount)
            val categoryNodeCount = device.findObjects(By.pkg(packageName).descContains(context.getString(R.string.catalog_category_title))).size
            val searchNodeCount = device.findObjects(By.pkg(packageName).clazz("android.widget.EditText")).size
            Log.i("QaAuditWindowInput", "before gesture panel=$panel count=$initialCount categoryNodes=$categoryNodeCount searchNodes=$searchNodeCount")
            capturePanelScreenshot(device, "qa-audit-window-relative-before.png")
            // After returning the vertical viewport to its start, the category
            // wheel occupies the upper third of this compact layout.
            // Screenshot-confirmed wheel center for the current compact panel
            // geometry; the window's accessibility root omits Compose wheel bounds.
            val categoryY = panel.top + (panel.height() * 0.25f).toInt()
            device.executeShellCommand("input swipe ${panel.left + (panel.width() * 0.82f).toInt()} $categoryY ${panel.left + (panel.width() * 0.18f).toInt()} $categoryY 450")
            val categoryDeadline = SystemClock.elapsedRealtime() + 5_000
            var categoryCount = visibleOverlayProfileCount(device, packageName, panel, context)
            while (categoryCount == initialCount && SystemClock.elapsedRealtime() < categoryDeadline) {
                SystemClock.sleep(100)
                categoryCount = visibleOverlayProfileCount(device, packageName, panel, context)
            }
            device.waitForIdle()
            capturePanelScreenshot(device, "qa-audit-window-relative-category.png")
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "qa-audit-window-relative-category.xml"))
            assertTrue("A window-relative horizontal gesture should change the selected category and visible profile count; before=$initialCount after=$categoryCount", categoryCount in 1 until initialCount)

            // Verify the opposite direction independently. Returning toward
            // "Todas" should restore a larger result set without relying on
            // UiAutomator's unfocused-overlay accessibility tree.
            device.executeShellCommand("input swipe ${panel.left + (panel.width() * 0.18f).toInt()} $categoryY ${panel.left + (panel.width() * 0.82f).toInt()} $categoryY 450")
            val reverseDeadline = SystemClock.elapsedRealtime() + 5_000
            var reverseCategoryCount = visibleOverlayProfileCount(device, packageName, panel, context)
            while (reverseCategoryCount <= categoryCount && SystemClock.elapsedRealtime() < reverseDeadline) {
                SystemClock.sleep(100)
                reverseCategoryCount = visibleOverlayProfileCount(device, packageName, panel, context)
            }
            capturePanelScreenshot(device, "qa-audit-window-relative-category-reverse.png")
            assertTrue(
                "The reverse category gesture should return toward the broader catalog; selected=$categoryCount reverse=$reverseCategoryCount",
                reverseCategoryCount > categoryCount && reverseCategoryCount <= initialCount,
            )

            // Locate the visible Compose mode label after the category gesture.
            // A fixed panel-relative coordinate can land under the pinned brand
            // header when the LazyColumn is not exactly at its initial offset.
            val modeX = panel.left + (panel.width() * 0.37f).toInt()
            val modeY = panel.top + (panel.height() * 0.11f).toInt()
            device.executeShellCommand("input tap $modeX $modeY")
            val videoDeadline = SystemClock.elapsedRealtime() + 5_000
            var videoCount = visibleOverlayProfileCount(device, packageName, panel, context)
            while (videoCount != 84 && SystemClock.elapsedRealtime() < videoDeadline) {
                SystemClock.sleep(100)
                videoCount = visibleOverlayProfileCount(device, packageName, panel, context)
            }
            capturePanelScreenshot(device, "qa-audit-window-relative-video.png")
            assertEquals("The window-relative Video mode tap should show the standard-video catalog", 84, videoCount)

            val currentPanel = waitForOverlayBounds(device, packageName, 2_000) ?: panel
            val searchX = currentPanel.left + (currentPanel.width() * 0.32f).toInt()
            val searchY = currentPanel.top + (currentPanel.height() * 0.55f).toInt()
            device.executeShellCommand("input tap $searchX $searchY")
            val searchField = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 3_000)
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "qa-audit-window-relative-search.xml"))
            assertTrue("Tapping the visible floating search field should expose an editable, focusable control", searchField != null)
            requireNotNull(searchField).setText("Luna llena")
            device.pressBack()
            val searchDeadline = SystemClock.elapsedRealtime() + 4_000
            var searchCount = visibleOverlayProfileCount(device, packageName, currentPanel, context)
            while (searchCount != 1 && SystemClock.elapsedRealtime() < searchDeadline) {
                SystemClock.sleep(100)
                searchCount = visibleOverlayProfileCount(device, packageName, currentPanel, context)
            }
            assertEquals("Floating search should filter to the matching profile", 1, searchCount)
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_close_panel)))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun categoryWheelHorizontalSwipeChangesSelectedCategoryAndVisibleProfiles() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        val search = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))), 8_000)
            ?: throw AssertionError("Profile search was not accessible")
        assertTrue("Profile search had no clickable field", search.clickClickableAncestor())
        val input = device.findObject(By.clazz("android.widget.EditText")) ?: throw AssertionError("Profile search input missing")
        input.setText("Luna llena")
        // UiDevice.pressBack dispatches through the active IME first; shell
        // KEYCODE_BACK can leave Gboard open and cover the profile action.
        device.pressBack()
        device.waitForIdle()
        val artwork = device.wait(
            Until.findObject(By.pkg(packageName).desc(context.getString(R.string.profile_artwork_description, "Luna llena"))),
            8_000,
        ) ?: throw AssertionError("Luna llena card was not visible")
        assertTrue("Luna llena card was not clickable", artwork.clickClickableAncestor())
        val mainEvidence = testEvidenceDirectory()
        device.takeScreenshot(File(mainEvidence, "selected-profile-before-camera.png"))
        device.dumpWindowHierarchy(File(mainEvidence, "selected-profile-before-camera.xml"))
        // This case verifies that the selected profile is transferred from the
        // main catalog. Use the persistent header entry point so the case does
        // not depend on scrolling past every recommendation row first.
        clickTextAncestor(device, context.getString(R.string.camera_open))

        try {
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
            val floatingButton = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Floating panel button was not visible")
            floatingButton.click()
            scrollMainToText(device, packageName, context.getString(R.string.catalog_category_title), towardBottom = false)
            val wheelEvidence = File(testEvidenceDirectory(), "wheel-transfer-accessibility.xml")
            device.dumpWindowHierarchy(wheelEvidence)
            Log.i(
                "WheelSemantics",
                "nodes=" + device.findObjects(By.pkg(packageName).descContains("Categoría"))
                    .joinToString { "desc=${it.contentDescription} bounds=${runCatching { it.visibleBounds }.getOrNull()}" },
            )
            assertTrue(
                "The selected profile context was not transferred",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_category_title), context.getString(R.string.category_all), 6_000),
            )

            val panel = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("Floating panel bounds were unavailable")
            val categoryWheel = device.findObjects(By.pkg(packageName).descContains("${context.getString(R.string.catalog_category_title)}: "))
                .firstOrNull { node -> runCatching { node.visibleBounds.width() >= (panel.width() * 0.8f).toInt() }.getOrDefault(false) }
                ?: throw AssertionError("Category wheel was not exposed in the accessibility tree")
            val bounds = categoryWheel.visibleBounds
            val countBefore = visibleOverlayProfileCount(device, packageName, panel, context)
            val swipeStartedAt = SystemClock.elapsedRealtime()
            Log.i("ManualWheelSwipe", "before category=${categoryWheel.contentDescription} bounds=$bounds count=$countBefore panel=$panel")

            device.swipe(
                bounds.centerX() + bounds.width() / 5,
                bounds.centerY(),
                bounds.centerX() - bounds.width() / 5,
                bounds.centerY(),
                22,
            )
            device.waitForIdle()
            val expectedCategory = context.getString(R.string.catalog_main_nature)
            val categoryChanged = waitForSelectedWheelOption(
                device,
                packageName,
                context.getString(R.string.catalog_category_title),
                expectedCategory,
                4_000,
            )
            // The wheel's selected label can become accessible before its settle
            // callback updates the catalog filter. Start this timeout after waiting
            // for the selected label so the two independent UI updates each get a
            // full, bounded response window.
            val countDeadline = SystemClock.elapsedRealtime() + 4_000
            var countAfter = visibleOverlayProfileCount(device, packageName, panel, context)
            while (countAfter == countBefore && SystemClock.elapsedRealtime() < countDeadline) {
                SystemClock.sleep(50)
                countAfter = visibleOverlayProfileCount(device, packageName, panel, context)
            }
            val responseMs = SystemClock.elapsedRealtime() - swipeStartedAt
            Log.i("ManualWheelSwipe", "after expected=$expectedCategory changed=$categoryChanged count=$countAfter responseMs=$responseMs")
            assertTrue(
                "A horizontal user swipe should select the next category; current=${visibleWheelSummary(device, packageName, context.getString(R.string.catalog_category_title))}",
                categoryChanged,
            )
            assertTrue("Changing category should change the floating profile count: before=$countBefore after=$countAfter", countAfter != countBefore)
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).text("×"))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun categoryWheelReverseSwipeChangesSelectedCategoryAndVisibleProfiles() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        val search = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))), 8_000)
            ?: throw AssertionError("Profile search was not accessible")
        assertTrue("Profile search had no clickable field", search.clickClickableAncestor())
        val input = device.findObject(By.clazz("android.widget.EditText")) ?: throw AssertionError("Profile search input missing")
        input.setText("Luna llena")
        device.pressBack()
        val artwork = device.wait(
            Until.findObject(By.pkg(packageName).desc(context.getString(R.string.profile_artwork_description, "Luna llena"))),
            8_000,
        ) ?: throw AssertionError("Luna llena card was not visible")
        assertTrue("Luna llena card was not clickable", artwork.clickClickableAncestor())
        scrollMainToText(device, packageName, context.getString(R.string.camera_open))

        try {
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
            val floatingButton = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Floating panel button was not visible")
            floatingButton.click()
            val catalogState = (context.applicationContext as ProPresetsApplication).catalogUiState
            assertEquals("The source context should begin on All", "all", catalogState.categoryId)
            val panel = waitForOverlayBounds(device, packageName, 3_000) ?: throw AssertionError("Floating panel bounds were unavailable")
            // The expanded panel preserves the selected-profile viewport. A
            // bounded downward swipe in its left content gutter returns the
            // compact catalog to its header without depending on hidden labels.
            val scrollX = panel.left + 18
            device.executeShellCommand("input swipe $scrollX ${panel.top + (panel.height() * 0.28f).toInt()} $scrollX ${panel.top + (panel.height() * 0.78f).toInt()} 450")
            device.waitForIdle()
            SystemClock.sleep(400)
            // Unfocused WindowManager overlays omit Compose semantics from the
            // UiAutomator tree although the wheel is visible. Use its measured
            // position in the actual overlay and independently observe the
            // production CatalogUiState rather than treating a missing node as
            // a failed gesture.
            val countBefore = visibleOverlayProfileCount(device, packageName, panel, context)
            val start = SystemClock.elapsedRealtime()
            val categoryY = panel.top + (panel.height() * 0.31f).toInt()
            device.executeShellCommand("input swipe ${panel.left + (panel.width() * 0.18f).toInt()} $categoryY ${panel.left + (panel.width() * 0.82f).toInt()} $categoryY 450")
            val categoryDeadline = SystemClock.elapsedRealtime() + 4_000
            while (catalogState.categoryId != "everyday-professional" && SystemClock.elapsedRealtime() < categoryDeadline) {
                SystemClock.sleep(50)
            }
            val changed = catalogState.categoryId == "everyday-professional"
            val countDeadline = SystemClock.elapsedRealtime() + 4_000
            var countAfter = visibleOverlayProfileCount(device, packageName, panel, context)
            while (countAfter == countBefore && SystemClock.elapsedRealtime() < countDeadline) {
                SystemClock.sleep(50)
                countAfter = visibleOverlayProfileCount(device, packageName, panel, context)
            }
            Log.i("ManualWheelSwipe", "reverse expected=everyday-professional actual=${catalogState.categoryId} changed=$changed countBefore=$countBefore countAfter=$countAfter responseMs=${SystemClock.elapsedRealtime() - start}")
            if (!changed || countAfter == countBefore) {
                device.executeShellCommand("screencap -p /data/local/tmp/pro-presets-reverse-wheel-failure.png")
            }
            assertTrue("A reverse horizontal swipe from All should wrap to Cotidiano y profesional; current=${catalogState.categoryId}", changed)
            assertEquals("The selected profile should not match the last category under its active search", 0, countAfter)
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).text("×"))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun deniedOverlayPermissionRequestsAndroidApprovalWithoutOpeningCamera() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("This path is only relevant while overlay access is denied", !Settings.canDrawOverlays(context))

        val monitor = instrumentation.addMonitor(
            IntentFilter(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            null,
            false,
        )
        try {
            launchMainActivity(instrumentation)
            openProfileCatalog(device, packageName, context)
            clickCameraOpenAction(device, packageName, context)

            assertTrue("Optional overlay introduction did not appear", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_title), 3_000))
            assertTrue("Enable option was missing", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_enable), 2_000))
            assertTrue("Continue without option was missing", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_continue_without), 2_000))
            assertTrue("Cancel option was missing", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_cancel), 2_000))
            assertEquals("The camera must not open before the user chooses", packageName, device.currentPackageName)
            clickTextAncestor(device, context.getString(R.string.overlay_optional_permission_enable))

            assertNotNull(
                "Opening the panel must delegate permission to Android settings",
                instrumentation.waitForMonitorWithTimeout(monitor, 8_000),
            )
            assertTrue("The native camera must remain closed before permission is granted", device.currentPackageName != "com.android.camera")
        } finally {
            instrumentation.removeMonitor(monitor)
            if (device.currentPackageName != packageName) device.pressBack()
        }
    }

    @Test
    fun grantingOverlayPermissionInAndroidSettingsResumesCameraAndPanel() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("This path is only relevant while overlay access is denied", !Settings.canDrawOverlays(context))

        val settingsMonitor = instrumentation.addMonitor(
            IntentFilter(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            null,
            false,
        )
        try {
            launchMainActivity(instrumentation)
            assertTrue(
                "The camera action did not become available after launching Pro Presets",
                waitForText(device, packageName, context.getString(R.string.camera_open), 10_000),
            )
            clickCameraOpenAction(device, packageName, context)
            assertTrue("Optional overlay introduction did not appear", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_title), 3_000))
            clickTextAncestor(device, context.getString(R.string.overlay_optional_permission_enable))
            assertNotNull(
                "The app did not open Android's overlay permission settings",
                instrumentation.waitForMonitorWithTimeout(settingsMonitor, 8_000),
            )

            val grantDeadline = SystemClock.elapsedRealtime() + 90_000
            while (!Settings.canDrawOverlays(context) && SystemClock.elapsedRealtime() < grantDeadline) {
                SystemClock.sleep(250)
            }
            assertTrue("The manually granted overlay permission was not observed", Settings.canDrawOverlays(context))
            val returnDeadline = SystemClock.elapsedRealtime() + 60_000
            while (
                device.currentPackageName != packageName &&
                device.currentPackageName !in detectableCameraPackages() &&
                SystemClock.elapsedRealtime() < returnDeadline
            ) {
                SystemClock.sleep(250)
            }
            assertTrue(
                "After granting access, return from Android settings to Pro Presets to resume the pending camera action",
                device.currentPackageName == packageName || device.currentPackageName in detectableCameraPackages(),
            )
            assertTrue("Returning from Android settings did not launch the native camera", waitForCamera(device, 12_000))
            assertTrue("Returning from Android settings did not attach the floating window", waitForQaOverlayWindow(device, packageName, 8_000))
            assertNotNull(
                "The minimized floating panel was not available after permission grant",
                device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))), 5_000),
            )
        } finally {
            instrumentation.removeMonitor(settingsMonitor)
            if (device.currentPackageName != packageName) device.pressBack()
        }
    }

    @Test
    fun cancelingOptionalOverlayPromptKeepsTheAppOpen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assumeTrue("This path is only relevant while overlay access is denied", !Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        clickCameraOpenAction(device, packageName, context)
        assertTrue("Optional overlay introduction did not appear", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_title), 3_000))
        clickTextAncestor(device, context.getString(R.string.overlay_optional_permission_cancel))
        device.waitForIdle()
        assertEquals("Cancel must leave Pro Presets in the foreground", packageName, device.currentPackageName)
        assertTrue("Cancel must not grant overlay access", !Settings.canDrawOverlays(context))
        assertTrue("Cancel must not create the floating window", waitForNoQaOverlayWindow(device, packageName, 1_000))
    }

    @Test
    fun continuingWithoutOverlayOpensCameraWithoutCreatingFloatingWindow() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assumeTrue("This path is only relevant while overlay access is denied", !Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        clickCameraOpenAction(device, packageName, context)
        assertTrue("Optional overlay introduction did not appear", waitForText(device, packageName, context.getString(R.string.overlay_optional_permission_title), 3_000))
        clickTextAncestor(device, context.getString(R.string.overlay_optional_permission_continue_without))
        assertTrue("Continuing without the panel should still launch the native camera", waitForCamera(device, 12_000))
        assertTrue("The no-panel choice must not grant overlay access", !Settings.canDrawOverlays(context))
        assertTrue("The no-panel choice must not create the floating window", waitForNoQaOverlayWindow(device, packageName, 2_000))
        device.pressBack()
        assertTrue("Returning from the camera should restore Pro Presets", waitForPackage(device, packageName, 5_000))
    }

    @Test
    fun selectedProfilePanelDragUpdatesWindowPosition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        val search = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))), 8_000)
            ?: throw AssertionError("Profile search was not accessible")
        assertTrue("Profile search had no clickable field", search.clickClickableAncestor())
        val input = device.findObject(By.clazz("android.widget.EditText")) ?: throw AssertionError("Profile search input missing")
        input.setText("Luna llena")
        device.pressBack()
        val artworkDescription = context.getString(R.string.profile_artwork_description, "Luna llena")
        val artwork = device.wait(Until.findObject(By.pkg(packageName).desc(artworkDescription)), 8_000)
            ?: throw AssertionError("Luna llena artwork was not visible")
        assertTrue("Luna llena card was not clickable", artwork.clickClickableAncestor())
        val state = (context.applicationContext as ProPresetsApplication).catalogUiState
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (state.selectedProfileId != "factory.full-moon" && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
        assertEquals(
            "Opening a profile must make it the current camera selection",
            "factory.full-moon",
            state.selectedProfileId,
        )
        scrollMainToText(device, packageName, context.getString(R.string.camera_open))

        try {
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
            val floatingButton = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Camera opening did not leave the floating panel minimized to its button")
            floatingButton.click()
            scrollMainToText(device, packageName, context.getString(R.string.catalog_category_title), towardBottom = false)
            assertTrue(
                "The transferred catalog context should retain the All category",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_category_title), context.getString(R.string.category_all), 6_000),
            )
            assertTrue(
                "The transferred catalog context should retain the All subcategory",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_subcategory_title), context.getString(R.string.subcategory_any), 6_000),
            )
            scrollMainToText(device, packageName, "Luna llena")
            val selectedArtworkCentered = waitForSelectedProfileArtwork(device, context, packageName, "Luna llena", "factory.full-moon", 10_000)
            val selectedArtworkBounds = device.findObjects(
                By.pkg(packageName).desc(context.getString(R.string.profile_artwork_description, "Luna llena")),
            ).joinToString { runCatching { it.visibleBounds.toShortString() }.getOrDefault("stale") }
            val floatingProfileId = state.selectedProfileId
            device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-context-result.png"))
            assertTrue(
                "Opening camera from the selected profile must center that same profile in the floating panel; selectedId=$floatingProfileId artwork=$selectedArtworkBounds panel=${waitForOverlayBounds(device, packageName, 500)}",
                selectedArtworkCentered,
            )
            val expandedBounds = waitForOverlayBounds(device, packageName, 5_000)
                ?: throw AssertionError("Expanded QA overlay did not expose a Compose root")
            assertTrue(
                "Panel opened minimized instead of showing the selected profile",
                expandedBounds.height() > (180 * context.resources.displayMetrics.density).toInt(),
            )
            val initialCapture = device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-panel-initial.png"))
            Log.i("ManualOverlayEvidence", "initialPanelScreenshot=$initialCapture directory=${testEvidenceDirectory().absolutePath}")
            val x = (device.displayWidth * 0.75f).toInt()
            device.swipe(x, (device.displayHeight * 0.68f).toInt(), x, (device.displayHeight * 0.48f).toInt(), 12)
            SystemClock.sleep(500)
            assertTrue(
                "Profile recommendation screenshot could not be captured",
                device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-panel-recommendations.png")),
            )
            device.swipe(x, (device.displayHeight * 0.48f).toInt(), x, (device.displayHeight * 0.68f).toInt(), 12)
            SystemClock.sleep(400)

            val panelRoot = device.wait(
                Until.findObject(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView")),
                5_000,
            ) ?: throw AssertionError("QA overlay root was not exposed in the accessibility tree")
            val panelBounds = panelRoot.visibleBounds
            assertTrue("QA overlay root had empty bounds: $panelBounds", panelBounds.width() > 0 && panelBounds.height() > 0)
            assertTrue(
                "Initial overlay coordinate screenshot could not be captured",
                device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-panel-before-drag.png")),
            )
            val handle = device.wait(Until.findObject(By.pkg(packageName).text("⠿")), 5_000)
                ?: throw AssertionError("Panel drag handle was not exposed")
            val originalBounds = handle.visibleBounds
            assertTrue("Panel drag handle was outside the visible screen", originalBounds.width() > 0 && originalBounds.height() > 0)
            // Drag toward the side with room for the whole window. The default panel opens near
            // the right edge, so choosing direction from the handle's center can test a clamped
            // no-op instead of the drag behavior.
            val roomLeft = panelBounds.left
            val roomRight = device.displayWidth - panelBounds.right
            val dragDirection = if (roomLeft >= roomRight) -1 else 1
            val availableRoom = maxOf(roomLeft, roomRight)
            val dragDistance = minOf(120, availableRoom - 16).coerceAtLeast(0)
            assertTrue(
                "Not enough window travel to test drag; panel=$panelBounds screen=${device.displayWidth}x${device.displayHeight}",
                dragDistance >= 16,
            )
            Log.i(
                "ManualOverlayDrag",
                "before panel=$panelBounds handle=$originalBounds roomLeft=$roomLeft roomRight=$roomRight direction=$dragDirection distance=$dragDistance saved=${overlayPosition(context)}",
            )
            val savedPositionBeforeDrag = overlayPosition(context)
            handle.drag(Point(originalBounds.centerX() + dragDirection * dragDistance, originalBounds.centerY()), 500)
            SystemClock.sleep(500)
            var movedRoot = device.findObject(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView"))
                ?: throw AssertionError("QA overlay root disappeared after drag")
            var movedPanelBounds = movedRoot.visibleBounds
            val afterUiAutomator = overlayPosition(context)
            Log.i("ManualOverlayDrag", "afterUiAutomator panel=$movedPanelBounds saved=$afterUiAutomator")
            if (movedPanelBounds.left == panelBounds.left && movedPanelBounds.top == panelBounds.top) {
                // UiObject2.drag can follow the accessibility drag path rather than delivering
                // the same touchscreen stream as a user. Compare it with Android's input tool
                // using the exact measured handle coordinates and a valid, unclamped endpoint.
                val startX = originalBounds.centerX()
                val endX = startX + dragDirection * dragDistance
                val y = originalBounds.centerY()
                device.executeShellCommand("input swipe $startX $y $endX $y 500")
                device.waitForIdle()
                SystemClock.sleep(500)
                movedRoot = device.findObject(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView"))
                    ?: throw AssertionError("QA overlay root disappeared after touchscreen injection")
                movedPanelBounds = movedRoot.visibleBounds
                Log.i(
                    "ManualOverlayDrag",
                    "afterTouchscreenInjection panel=$movedPanelBounds saved=${overlayPosition(context)}",
                )
            }
            assertTrue(
                "WindowManager position was not updated after the drag; before=$savedPositionBeforeDrag after=${overlayPosition(context)} accessibilityBoundsBefore=$panelBounds accessibilityBoundsAfter=$movedPanelBounds",
                overlayPosition(context) != savedPositionBeforeDrag,
            )
            assertTrue(
                "Post-drag coordinate screenshot could not be captured",
                device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-panel-after-drag.png")),
            )
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).text("×"))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun floatingCarouselCardTapAndReverseSwipesUpdateTheUnifiedSelection() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        val mainQueryApplied = prepareLunaDetailForFloatingTest(device, packageName, context)

        try {
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
            val floatingButton = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Floating button was not visible")
            floatingButton.click()
            assertTrue(
                "The launch context must select the source profile directly",
                waitForSelectedProfileArtwork(device, context, packageName, "Luna llena", "factory.full-moon", 6_000),
            )
            scrollMainToText(device, packageName, context.getString(R.string.catalog_category_title), towardBottom = false)
            assertTrue(
                "The transferred category must preserve All",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_category_title), context.getString(R.string.category_all), 4_000),
            )
            assertTrue(
                "The transferred subcategory must preserve All",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_subcategory_title), context.getString(R.string.subcategory_any), 4_000),
            )
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-context-initial.png"))
            val panel = waitForOverlayBounds(device, packageName, 3_000) ?: throw AssertionError("Floating panel bounds were unavailable")
            // CameraLaunchContext may carry an already-applied query. In that state
            // Compose hides the empty-field placeholder, so locate the actual input.
            val floatingSearch = device.wait(
                Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")),
                3_000,
            ) ?: throw AssertionError("Floating search input was not visible")
            assertTrue("Floating search field was not clickable", floatingSearch.clickClickableAncestor())
            val floatingInput = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 3_000)
                ?: throw AssertionError("Floating search input was not exposed")
            assertEquals(
                "The active main search filter must transfer atomically",
                if (mainQueryApplied) "Luna llena" else "",
                floatingInput.text.toString(),
            )
            floatingInput.setText("")
            device.pressBack()
            device.waitForIdle()

            val categoryOrder = listOf(
                context.getString(R.string.category_all), context.getString(R.string.catalog_main_nature),
                context.getString(R.string.catalog_main_astronomy), context.getString(R.string.catalog_main_urban),
                context.getString(R.string.catalog_main_people), context.getString(R.string.catalog_main_travel),
                context.getString(R.string.catalog_main_macro), context.getString(R.string.catalog_main_creative),
                context.getString(R.string.catalog_main_everyday),
            )
            val allCategoryCount = visibleOverlayProfileCount(device, packageName, panel, context)
            selectFloatingWheelOption(device, packageName, context.getString(R.string.catalog_main_astronomy), context.getString(R.string.catalog_category_title), categoryOrder, context.resources.displayMetrics.density)
            // Accessibility exposes the wheel's selected value, but Compose may
            // merge the neighboring subcategory chips and omit their individual
            // descriptions. Verify the dependent catalog changed before using it.
            val categoryDeadline = SystemClock.elapsedRealtime() + 8_000
            var astronomyCount = visibleOverlayProfileCount(device, packageName, panel, context)
            while (astronomyCount == allCategoryCount && SystemClock.elapsedRealtime() < categoryDeadline) {
                SystemClock.sleep(50)
                astronomyCount = visibleOverlayProfileCount(device, packageName, panel, context)
            }
            val astronomySubcategoryReady = astronomyCount in 1 until allCategoryCount
            if (!astronomySubcategoryReady) {
                val screenshot = runCatching {
                    device.executeShellCommand("screencap -p /sdcard/pro-presets-subcategory-gate.png")
                }.getOrDefault("capture failed")
                throw AssertionError(
                    "Astronomy should filter the floating catalog before navigating the subcategory wheel; " +
                        "count=$astronomyCount allCount=$allCategoryCount category=${visibleWheelSummary(device, packageName, context.getString(R.string.catalog_category_title))}; " +
                        "subcategory=${visibleWheelSummary(device, packageName, context.getString(R.string.catalog_subcategory_title))}; " +
                        "screenshot=$screenshot",
                )
            }
            val lunarSubcategories = listOf(context.getString(R.string.subcategory_any), "Espacio profundo", "Estrellas", "Fenomenos", "Luna", "Planetas")
            selectFloatingWheelOption(device, packageName, "Luna", context.getString(R.string.catalog_subcategory_title), lunarSubcategories, context.resources.displayMetrics.density)
            scrollMainToText(device, packageName, "Luna llena")

            // In the actual overlay, LazyRow's selected card merges its child
            // semantics and the partially covered neighboring title is not
            // reliably exposed to UiAutomator. Select the visible side-art
            // region using the panel's measured window bounds instead.
            val cardPanelBounds = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("The current floating panel bounds were unavailable before the card tap")
            val density = context.resources.displayMetrics.density
            // Anchor the gesture to the actually exposed neighboring card. A
            // fixed offset from the window bottom can land in the result-count
            // row instead of the carousel when the panel height changes.
            val adjacentArtwork = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.profile_artwork_description, "Luna creciente"))),
                3_000,
            ) ?: throw AssertionError("The adjacent lunar artwork was not visible before the card tap")
            val adjacentBounds = adjacentArtwork.visibleBounds
            val tapX = adjacentBounds.centerX()
            val tapY = adjacentBounds.centerY()
            assertTrue(
                "The adjacent artwork tap must target its visible area and avoid the resize handle: " +
                    "panel=$cardPanelBounds point=($tapX,$tapY)",
                tapX in cardPanelBounds.left until cardPanelBounds.right &&
                    tapY < cardPanelBounds.bottom - (64f * density).toInt(),
            )
            Log.i("ManualFloatingCarousel", "panel=$cardPanelBounds tap=($tapX,$tapY) filteredCount=$astronomyCount")
            device.executeShellCommand("screencap -p /sdcard/pro-presets-fullflow-card-before.png")
            assertTrue("Could not inject the adjacent artwork tap", tapUiPoint(device, tapX, tapY))
            val floatingPreferences = context.getSharedPreferences("manual_floating_menu", 0)
            val selectedDeadline = SystemClock.elapsedRealtime() + 4_000
            while (floatingPreferences.getString("main_catalog_selected_profile_id", null) != "factory.crescent-moon" &&
                SystemClock.elapsedRealtime() < selectedDeadline
            ) SystemClock.sleep(50)
            device.executeShellCommand("screencap -p /sdcard/pro-presets-fullflow-card-after.png")
            assertEquals("Selecting a floating catalog card must update the shared catalog selection", "factory.crescent-moon", floatingPreferences.getString("main_catalog_selected_profile_id", null))
            assertEquals(
                "The Activity and floating mode must share the selected profile in the unified interface",
                "factory.crescent-moon",
                floatingPreferences.getString("main_catalog_selected_profile_id", null),
            )
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-carousel-card-tap.png"))

            val carouselPanelBounds = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("The floating panel bounds were unavailable before carousel swipes")
            val carouselY = adjacentBounds.top + (10f * density).toInt()
            val swipeStartX = carouselPanelBounds.right - (50f * density).toInt()
            val swipeEndX = carouselPanelBounds.left + (50f * density).toInt()
            val selectionBeforeForwardSwipe = floatingPreferences.getString("main_catalog_selected_profile_id", null)
            device.executeShellCommand("input swipe $swipeStartX $carouselY $swipeEndX $carouselY 450")
            val forwardDeadline = SystemClock.elapsedRealtime() + 4_000
            while (floatingPreferences.getString("main_catalog_selected_profile_id", null) == selectionBeforeForwardSwipe &&
                SystemClock.elapsedRealtime() < forwardDeadline
            ) SystemClock.sleep(50)
            val selectionAfterForwardSwipe = floatingPreferences.getString("main_catalog_selected_profile_id", null)
            assertNotEquals("Forward carousel swipe must update selected profile", selectionBeforeForwardSwipe, selectionAfterForwardSwipe)

            val reverseStart = SystemClock.elapsedRealtime()
            device.executeShellCommand("input swipe $swipeEndX $carouselY $swipeStartX $carouselY 450")
            val reverseDeadline = SystemClock.elapsedRealtime() + 4_000
            while (floatingPreferences.getString("main_catalog_selected_profile_id", null) == selectionAfterForwardSwipe &&
                SystemClock.elapsedRealtime() < reverseDeadline
            ) SystemClock.sleep(50)
            assertNotEquals(
                "Reverse carousel swipe must update the shared selected profile",
                selectionAfterForwardSwipe,
                floatingPreferences.getString("main_catalog_selected_profile_id", null),
            )
            assertTrue("The unified catalog must keep a valid selected profile", floatingPreferences.getString("main_catalog_selected_profile_id", null)?.startsWith("factory.") == true)
            device.takeScreenshot(File(testEvidenceDirectory(), "floating-carousel-reverse-swipe.png"))
            Log.i("ManualFloatingCarousel", "sharedSelection cardTap=factory.crescent-moon forward=$selectionAfterForwardSwipe reverse=${floatingPreferences.getString("main_catalog_selected_profile_id", null)} responseMs=${SystemClock.elapsedRealtime() - reverseStart}")
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).text("×"))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun selectedProfilePanelKeepsActionsFixedAndCanResizeMinimizeRestoreCloseAndReopen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        openProfileCatalog(device, packageName, context)
        val search = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))), 8_000)
            ?: throw AssertionError("Profile search was not accessible")
        assertTrue("Profile search had no clickable field", search.clickClickableAncestor())
        val input = device.findObject(By.clazz("android.widget.EditText")) ?: throw AssertionError("Profile search input missing")
        input.setText("Luna llena")
        device.pressBack()
        val artworkDescription = context.getString(R.string.profile_artwork_description, "Luna llena")
        val artwork = device.wait(Until.findObject(By.pkg(packageName).desc(artworkDescription)), 8_000)
            ?: throw AssertionError("Luna llena artwork was not visible")
        assertTrue("Luna llena artwork was not clickable", artwork.clickClickableAncestor())
        scrollMainToText(device, packageName, context.getString(R.string.camera_open))

        try {
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
            val floatingButton = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Camera opening did not leave the floating panel minimized to its button")
            floatingButton.click()
            assertTrue(
                "The selected profile was not transferred before opening the floating catalog",
                waitForSelectedProfileArtwork(device, context, packageName, "Luna llena", "factory.full-moon", 6_000),
            )
            scrollMainToText(device, packageName, context.getString(R.string.library_search_short), towardBottom = false)
            val expandedBounds = waitForOverlayBounds(device, packageName, 5_000)
                ?: throw AssertionError("Expanded QA overlay did not expose a Compose root")
            assertTrue(
                "Panel did not expand after tapping the floating button; bounds=$expandedBounds density=${context.resources.displayMetrics.density}",
                expandedBounds.height() > (180 * context.resources.displayMetrics.density).toInt(),
            )
            capturePanelScreenshot(device, "manual-floating-panel-initial.png")
            val floatingSearch = device.wait(
                Until.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))),
                3_000,
            ) ?: throw AssertionError("Floating catalog search was not visible")
            assertTrue("Floating search field could not receive focus", floatingSearch.clickClickableAncestor())
            val floatingInput = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 3_000)
                ?: throw AssertionError("Floating search input was not exposed")
            floatingInput.setText("Luna llena")
            device.pressBack()
            device.waitForIdle()
            assertTrue(
                "Floating search result did not retain the Luna llena profile",
                device.wait(Until.hasObject(By.pkg(packageName).descContains("Luna llena")), 4_000),
            )
            assertTrue("Floating search did not filter out Luna creciente", device.findObject(By.pkg(packageName).text("Luna creciente")) == null)
            floatingInput.setText("")
            device.pressBack()
            device.waitForIdle()
            val boundsAfterSearch = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("Floating panel disappeared after search")
            device.swipe(
                boundsAfterSearch.centerX(),
                boundsAfterSearch.top + boundsAfterSearch.height() / 3,
                boundsAfterSearch.centerX(),
                boundsAfterSearch.top + boundsAfterSearch.height() * 3 / 4,
                16,
            )
            device.waitForIdle()

            val countWord = context.getString(R.string.overlay_profiles_count, 0).substringAfter(' ')
            fun visibleProfileCount(): Int {
                val panelBounds = waitForOverlayBounds(device, packageName, 2_000) ?: return -1
                return device.findObjects(By.pkg(packageName).textContains(countWord))
                    .firstOrNull { node ->
                        runCatching {
                            val bounds = node.visibleBounds
                            bounds.height() > 0 && panelBounds.contains(bounds.centerX(), bounds.centerY())
                        }.getOrDefault(false)
                    }
                    ?.text?.substringBefore(' ')?.toIntOrNull() ?: -1
            }
            val transferredCategory = context.getString(R.string.category_all)
            assertTrue(
                "The transferred catalog context must preserve the main panel's All selection",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_category_title), transferredCategory, 3_000) &&
                    waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_subcategory_title), context.getString(R.string.subcategory_any), 3_000),
            )
            val transferredContextCount = visibleProfileCount()
            assertTrue("The transferred category/subcategory should contain profiles", transferredContextCount > 0)
            val mainRecentPreferences = context.getSharedPreferences("profile_quality_preferences", 0)
            val mainRecentsBeforeFloatingSelection = mainRecentPreferences.getString("recent_profiles_v1", "")
            val categoryName = context.getString(R.string.catalog_main_astronomy)
            val categoryOrder = listOf(
                context.getString(R.string.category_all),
                context.getString(R.string.catalog_main_nature),
                context.getString(R.string.catalog_main_astronomy),
                context.getString(R.string.catalog_main_urban),
                context.getString(R.string.catalog_main_people),
                context.getString(R.string.catalog_main_travel),
                context.getString(R.string.catalog_main_macro),
                context.getString(R.string.catalog_main_creative),
                context.getString(R.string.catalog_main_everyday),
            )
            val allCategoryCount = visibleProfileCount()
            assertEquals("The cleared search should leave the transferred All catalog intact", transferredContextCount, allCategoryCount)
            selectFloatingWheelOption(device, packageName, categoryName, context.getString(R.string.catalog_category_title), categoryOrder, context.resources.displayMetrics.density)
            device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-after-category-choice.png"))
            val afterCategoryCount = visibleProfileCount()
            assertTrue(
                "Changing category must update the floating profile list: all=$allCategoryCount astronomy=$afterCategoryCount",
                afterCategoryCount in 0 until allCategoryCount,
            )
            val categoryCentered = waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_category_title), categoryName, 3_000)
            assertTrue(
                "The selected category should move to the center of its circular wheel; ${visibleWheelSummary(device, packageName, context.getString(R.string.catalog_category_title))}",
                categoryCentered,
            )
            val beforeSubcategoryCount = visibleProfileCount()
            val astronomySubcategoryOrder = listOf(
                context.getString(R.string.subcategory_any),
                "Espacio profundo",
                "Estrellas",
                "Fenomenos",
                "Luna",
                "Planetas",
            )
            selectFloatingWheelOption(device, packageName, "Luna", context.getString(R.string.catalog_subcategory_title), astronomySubcategoryOrder, context.resources.displayMetrics.density)
            device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-after-subcategory-choice.png"))
            device.dumpWindowHierarchy(File(testEvidenceDirectory(), "manual-floating-after-subcategory-choice.xml"))
            assertTrue(
                "The selected subcategory should move to the center of its circular wheel; ${visibleWheelSummary(device, packageName, context.getString(R.string.catalog_subcategory_title))}",
                waitForSelectedWheelOption(device, packageName, context.getString(R.string.catalog_subcategory_title), "Luna", 3_000),
            )
            val afterSubcategoryCount = visibleProfileCount()
            assertTrue("Changing subcategory did not update floating profiles: before=$beforeSubcategoryCount after=$afterSubcategoryCount", afterSubcategoryCount in 1 until beforeSubcategoryCount)
            val floatingPreferences = context.getSharedPreferences("manual_floating_menu", 0)
            val selectedProfileDeadline = SystemClock.elapsedRealtime() + 3_000
            while (SystemClock.elapsedRealtime() < selectedProfileDeadline &&
                floatingPreferences.getString("main_catalog_selected_profile_id", null) != "factory.full-moon"
            ) SystemClock.sleep(50)
            assertTrue(
                "Changing subcategory did not select a profile from the Luna subcategory",
                floatingPreferences.getString("main_catalog_selected_profile_id", null) == "factory.full-moon",
            )
            assertTrue(
                "Selecting a profile in the floating panel should update the saved history shared by both catalogs",
                mainRecentPreferences.getString("recent_profiles_v1", "").orEmpty().split('|').contains("factory.full-moon") &&
                    mainRecentPreferences.getString("recent_profiles_v1", "") != mainRecentsBeforeFloatingSelection,
            )
            assertTrue("The floating panel should show its logo at the upper left", device.hasObject(By.pkg(packageName).desc(context.getString(R.string.brand_name))))
            val fixedActions = listOf(
                R.string.overlay_settings,
                R.string.overlay_minimize,
                R.string.overlay_move_panel,
                R.string.overlay_close_panel,
            ).map { action ->
                val node = device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(action))), 3_000)
                    ?: throw AssertionError("The fixed top action row is missing ${context.getString(action)}")
                context.getString(action) to node.visibleBounds.top
            }.toMap()
            val searchSelector = By.pkg(packageName).text(context.getString(R.string.library_search_short))
            val searchBeforeScroll = device.findObject(searchSelector)
                ?: throw AssertionError("Search field was not present before scrolling the panel body")
            val searchTopBeforeScroll = searchBeforeScroll.visibleBounds.top
            val scrollX = expandedBounds.centerX()
            val scrollStartY = expandedBounds.top + expandedBounds.height() * 3 / 4
            val scrollEndY = expandedBounds.top + expandedBounds.height() / 2
            device.swipe(scrollX, scrollStartY, scrollX, scrollEndY, 18)
            device.waitForIdle()
            val closeAfterScroll = device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_close_panel)))
                ?: throw AssertionError("Scrolling the profile controls hid the fixed action row")
            val searchAfterScroll = device.findObject(searchSelector)
                ?: throw AssertionError("Search field disappeared after scrolling the panel body")
            assertTrue(
                "The panel content did not move during the scroll gesture: before=$searchTopBeforeScroll after=${searchAfterScroll.visibleBounds.top}",
                kotlin.math.abs(searchAfterScroll.visibleBounds.top - searchTopBeforeScroll) >= 20,
            )
            fixedActions.forEach { (label, top) ->
                val action = device.findObject(By.pkg(packageName).desc(label))
                    ?: throw AssertionError("Scrolling the panel hid the fixed action $label")
                assertTrue("The $label action should remain fixed while panel contents scroll", action.visibleBounds.top == top)
            }
            assertTrue("Search should share a row with the filter and favorites controls", waitForText(device, packageName, context.getString(R.string.library_search_short), 5_000) && device.hasObject(By.pkg(packageName).desc(context.getString(R.string.overlay_filters))) && device.hasObject(By.pkg(packageName).desc(context.getString(R.string.library_filter_favorites_show))))
            val searchBounds = device.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))).visibleBounds
            val filterBounds = device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_filters))).visibleBounds
            val favoriteBounds = device.findObject(By.pkg(packageName).desc(context.getString(R.string.library_filter_favorites_show))).visibleBounds
            assertTrue("Search, filters, and favorites should share one row", kotlin.math.abs(searchBounds.centerY() - filterBounds.centerY()) < 60 && kotlin.math.abs(searchBounds.centerY() - favoriteBounds.centerY()) < 60)
            clickDescriptionAtCenter(device, packageName, context.getString(R.string.library_filter_favorites_show))
            val favoritesActivated = device.wait(
                Until.hasObject(By.pkg(packageName).desc(context.getString(R.string.library_filter_favorites_clear))),
                3_000,
            )
            if (!favoritesActivated) {
                device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-favorites-not-activated.png"))
                val clearDescription = context.getString(R.string.library_filter_favorites_clear)
                val showDescription = context.getString(R.string.library_filter_favorites_show)
                val clearNodes = device.findObjects(By.pkg(packageName).desc(clearDescription))
                val showNodes = device.findObjects(By.pkg(packageName).desc(showDescription))
                val clearSummary = clearNodes.joinToString { node ->
                    runCatching { "${node.text}:${node.isSelected}:${node.visibleBounds.toShortString()}" }.getOrDefault("stale")
                }
                val showSummary = showNodes.joinToString { node ->
                    runCatching { "${node.text}:${node.isSelected}:${node.visibleBounds.toShortString()}" }.getOrDefault("stale")
                }
                Log.i(
                    "ManualFavoritesDiag",
                    "clearNodes=$clearSummary showNodes=$showSummary",
                )
                val hierarchyFile = File(testEvidenceDirectory(), "manual-floating-favorites-not-activated.xml")
                hierarchyFile.parentFile?.mkdirs()
                runCatching { device.dumpWindowHierarchy(hierarchyFile) }
                    .onFailure { Log.w("ManualFavoritesDiag", "hierarchy capture failed: ${it.javaClass.simpleName}: ${it.message}") }
            }
            assertTrue(
                "Favorites button did not expose the active filter state; " +
                    "visibleClear=${device.hasObject(By.pkg(packageName).desc(context.getString(R.string.library_filter_favorites_clear)))} " +
                    "visibleShow=${device.hasObject(By.pkg(packageName).desc(context.getString(R.string.library_filter_favorites_show)))} " +
                    "window=${waitForOverlayBounds(device, packageName, 500)}",
                favoritesActivated,
            )
            clickDescription(device, packageName, context.getString(R.string.library_filter_favorites_clear))
            clickDescription(device, packageName, context.getString(R.string.overlay_filters))
            assertTrue("Filter button did not reveal filter controls", waitForText(device, packageName, context.getString(R.string.camera_facing_all), 5_000))
            clickDescription(device, packageName, context.getString(R.string.overlay_filters))

            val resizeHandle = device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_resize))), 5_000)
                ?: throw AssertionError("Free resize handle was not visible at the panel's lower-right corner")
            val beforeResize = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("Overlay bounds were not available before resizing")
            val handleBounds = resizeHandle.visibleBounds
            val resizeX = if (beforeResize.width() < device.displayWidth * 0.8f) 24 else -24
            val resizeY = if (beforeResize.height() < device.displayHeight * 0.75f) 24 else -24
            resizeHandle.drag(Point(handleBounds.centerX() + resizeX, handleBounds.centerY() + resizeY), 500)
            device.waitForIdle()
            val afterResize = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("Overlay bounds were not available after resizing")
            assertTrue(
                "Dragging the lower-right corner should resize the panel freely: before=$beforeResize after=$afterResize",
                afterResize.width() != beforeResize.width() || afterResize.height() != beforeResize.height(),
            )
            val resizedHandle = device.wait(Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_resize))), 3_000)
                ?: throw AssertionError("Resize handle disappeared after the drag")
            val resizedHandleBounds = resizedHandle.visibleBounds
            resizedHandle.drag(Point(resizedHandleBounds.centerX() - resizeX, resizedHandleBounds.centerY() - resizeY), 500)
            device.waitForIdle()
            val restoredSize = waitForOverlayBounds(device, packageName, 3_000)
                ?: throw AssertionError("Overlay bounds were not available after restoring the size")
            assertTrue(
                "The inverse corner drag should restore the original dimensions: before=$beforeResize restored=$restoredSize",
                kotlin.math.abs(restoredSize.width() - beforeResize.width()) <= 8 &&
                    kotlin.math.abs(restoredSize.height() - beforeResize.height()) <= 12,
            )

            clickDescription(device, packageName, context.getString(R.string.overlay_minimize))
            val minimizedBounds = waitForOverlayWidthAtMost(
                device,
                packageName,
                (84 * context.resources.displayMetrics.density).toInt(),
                5_000,
            )
                ?: throw AssertionError("Minimization removed the QA overlay window")
            assertTrue("The minimized trigger should be an icon-sized square, not a full-width bar: $minimizedBounds", minimizedBounds.height() <= (84 * context.resources.displayMetrics.density).toInt())
            device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-panel-minimized.png"))
            assertTrue("The minimized floating trigger should expose an accessible icon action", device.hasObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))))
            clickDescription(device, packageName, context.getString(R.string.overlay_open_panel))
            val restoredBounds = waitForOverlayHeightGreaterThan(device, packageName, minimizedBounds.height(), 5_000)
                ?: throw AssertionError("Panel did not restore after tapping its logo")
            assertTrue("Restored panel did not retain its profile guidance", restoredBounds.height() > minimizedBounds.height())
            capturePanelScreenshot(device, "manual-floating-panel-restored.png")
            clickDescription(device, packageName, context.getString(R.string.overlay_close_panel))
            assertTrue("Closing did not remove the QA overlay", waitForNoQaOverlayWindow(device, packageName, 5_000))

            device.pressBack()
            assertTrue("Returning from camera did not restore Pro Presets QA", waitForPackage(device, packageName, 8_000))
            device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-panel-return-to-profile.png"))
            assertEquals("Selected profile was not retained", "factory.full-moon", (context.applicationContext as ProPresetsApplication).catalogUiState.selectedProfileId)

            scrollMainToText(device, packageName, context.getString(R.string.camera_open))
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Camera did not reopen from the selected profile", waitForCamera(device, 12_000))
            capturePanelScreenshot(device, "manual-floating-panel-reopened.png")
            clickDescription(device, packageName, context.getString(R.string.overlay_close_panel))
            assertTrue("Reopened QA panel did not close", waitForNoQaOverlayWindow(device, packageName, 5_000))
            device.pressBack()
            assertTrue("Pro Presets QA did not return to foreground", waitForPackage(device, packageName, 8_000))
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_close_panel)))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }

    @Test
    fun floatingCatalogUsesTheMainCatalogFilterActions() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertEquals("com.propresets.camera.qa", packageName)
        assumeTrue("Overlay behavior requires user-granted access; test never changes the permission", Settings.canDrawOverlays(context))

        launchMainActivity(instrumentation)
        prepareLunaDetailForFloatingTest(device, packageName, context)

        try {
            clickTextAncestor(device, context.getString(R.string.camera_open))
            assertTrue("Native camera did not open", waitForCamera(device, 12_000))
            assertTrue("QA overlay window was not registered", waitForQaOverlayWindow(device, packageName, 8_000))
            val floatingButton = device.wait(
                Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
                5_000,
            ) ?: throw AssertionError("Camera opening did not leave the floating panel minimized to its button")
            floatingButton.click()
            assertTrue(
                "The selected profile was not transferred before opening the floating catalog",
                waitForSelectedProfileArtwork(device, context, packageName, "Luna llena", "factory.full-moon", 6_000),
            )
            scrollMainToText(device, packageName, context.getString(R.string.library_search_short), towardBottom = false)
            // A restored/filtered profile can transfer a non-empty query, in which
            // case the placeholder label is absent even though the field is present.
            val floatingSearch = device.wait(
                Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")),
                3_000,
            ) ?: throw AssertionError("Floating search input was not available")
            assertTrue("Floating search field was not clickable", floatingSearch.clickClickableAncestor())
            val floatingInput = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 3_000)
                ?: throw AssertionError("Floating search input was not exposed")
            floatingInput.setText("")
            device.pressBack()
            device.waitForIdle()
            val favoritesPanel = waitForOverlayBounds(device, packageName, 2_000)
                ?: throw AssertionError("Floating panel bounds were unavailable before Favorites")
            val favoriteCountBefore = visibleOverlayProfileCount(device, packageName, favoritesPanel, context)
            clickDescriptionAtCenter(device, packageName, context.getString(R.string.library_filter_favorites_show))
            val favoritesActivated = device.wait(
                Until.hasObject(By.pkg(packageName).desc(context.getString(R.string.library_filter_favorites_clear))),
                3_000,
            )
            val countDeadline = SystemClock.elapsedRealtime() + 4_000
            var favoriteCountAfter = visibleOverlayProfileCount(device, packageName, favoritesPanel, context)
            while (favoriteCountAfter == favoriteCountBefore && SystemClock.elapsedRealtime() < countDeadline) {
                SystemClock.sleep(100)
                favoriteCountAfter = visibleOverlayProfileCount(device, packageName, favoritesPanel, context)
            }
            Log.i(
                "ManualFavoritesDiag",
                "countBefore=$favoriteCountBefore countAfter=$favoriteCountAfter activeDescription=$favoritesActivated",
            )
            if (!favoritesActivated) {
                device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-favorites-not-activated.png"))
                val clearDescription = context.getString(R.string.library_filter_favorites_clear)
                val showDescription = context.getString(R.string.library_filter_favorites_show)
                val clearNodes = device.findObjects(By.pkg(packageName).desc(clearDescription))
                val showNodes = device.findObjects(By.pkg(packageName).desc(showDescription))
                val clearSummary = clearNodes.joinToString { node ->
                    runCatching { "${node.text}:${node.isSelected}:${node.visibleBounds.toShortString()}" }.getOrDefault("stale")
                }
                val showSummary = showNodes.joinToString { node ->
                    runCatching { "${node.text}:${node.isSelected}:${node.visibleBounds.toShortString()}" }.getOrDefault("stale")
                }
                Log.i(
                    "ManualFavoritesDiag",
                    "clearNodes=$clearSummary showNodes=$showSummary",
                )
                val hierarchyFile = File(testEvidenceDirectory(), "manual-floating-favorites-not-activated.xml")
                hierarchyFile.parentFile?.mkdirs()
                runCatching { device.dumpWindowHierarchy(hierarchyFile) }
                    .onFailure { Log.w("ManualFavoritesDiag", "hierarchy capture failed: ${it.javaClass.simpleName}: ${it.message}") }
                val shellCapture = runCatching {
                    device.executeShellCommand("screencap -p /data/local/tmp/pro-presets-favorites-failure.png")
                }.getOrDefault("capture failed")
                Log.i("ManualFavoritesDiag", "shellScreenshot=$shellCapture")
            }
            assertTrue("Favorites must narrow the visible catalog; before=$favoriteCountBefore after=$favoriteCountAfter", favoriteCountAfter in 0 until favoriteCountBefore)
            // This is a separate TYPE_APPLICATION_OVERLAY window. On the POCO, Compose redraws the
            // filled heart and filters the list, but UiAutomator retains its original description.
            // Verify the user-visible behavior in both directions instead of treating that stale
            // accessibility snapshot as a failed favorite action.
            clickDescriptionAtCenter(device, packageName, context.getString(R.string.library_filter_favorites_show))
            val clearDeadline = SystemClock.elapsedRealtime() + 4_000
            var favoriteCountCleared = visibleOverlayProfileCount(device, packageName, favoritesPanel, context)
            while (favoriteCountCleared != favoriteCountBefore && SystemClock.elapsedRealtime() < clearDeadline) {
                SystemClock.sleep(100)
                favoriteCountCleared = visibleOverlayProfileCount(device, packageName, favoritesPanel, context)
            }
            Log.i(
                "ManualFavoritesDiag",
                "countBefore=$favoriteCountBefore countFavorites=$favoriteCountAfter countCleared=$favoriteCountCleared activeDescription=$favoritesActivated",
            )
            assertEquals("Clearing Favorites must restore the full visible catalog", favoriteCountBefore, favoriteCountCleared)
            clickDescription(device, packageName, context.getString(R.string.overlay_filters))
            listOf(R.string.camera_facing_all, R.string.camera_lens_all).forEach { label ->
                assertTrue("Floating filters are missing the main catalog action: ${context.getString(label)}", waitForText(device, packageName, context.getString(label), 3_000))
            }
        } finally {
            if (device.currentPackageName == "com.android.camera") device.pressBack()
            if (device.currentPackageName == packageName) {
                device.findObject(By.pkg(packageName).text("×"))?.clickClickableAncestor()
            }
            device.waitForIdle()
        }
    }
}

private fun nativeCameraActivityPresent(device: UiDevice): Boolean = runCatching {
    val activities = device.executeShellCommand("dumpsys activity activities")
    detectableCameraPackages().any(activities::contains)
}.getOrDefault(false)

private fun overlayPosition(context: android.content.Context): String {
    val preferences = context.getSharedPreferences("manual_floating_menu", android.content.Context.MODE_PRIVATE)
    return "x=${preferences.getInt("x", -1)},y=${preferences.getInt("y", -1)}"
}

private fun testEvidenceDirectory(): File {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    return (instrumentation.targetContext.getExternalFilesDir("qa-evidence") ?: instrumentation.context.cacheDir)
        .apply { mkdirs() }
}

private fun capturePanelScreenshot(device: UiDevice, fileName: String): Boolean {
    val file = File(testEvidenceDirectory(), fileName)
    val captured = runCatching { device.takeScreenshot(file) }.getOrDefault(false)
    Log.i("ManualOverlayEvidence", "screenshot=$captured path=${file.absolutePath} bytes=${file.takeIf { it.exists() }?.length() ?: 0}")
    return captured
}

private fun waitForOverlayBounds(device: UiDevice, packageName: String, timeoutMs: Long): Rect? {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        try {
            val bounds = device.findObjects(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView"))
                .mapNotNull { runCatching { it.visibleBounds }.getOrNull() }
                .filter { it.width() > 0 && it.height() > 0 }
                .minByOrNull { it.width().toLong() * it.height() }
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) return bounds
        } catch (_: StaleObjectException) {
            // The overlay recomposes while its content is measured; reacquire on the next pass.
        }
        SystemClock.sleep(100)
    } while (SystemClock.elapsedRealtime() < deadline)
    return null
}

private fun waitForOverlayHeightAtMost(device: UiDevice, packageName: String, maxHeight: Int, timeoutMs: Long): Rect? {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        val bounds = waitForOverlayBounds(device, packageName, 250)
        if (bounds != null && bounds.height() <= maxHeight) return bounds
    } while (SystemClock.elapsedRealtime() < deadline)
    return null
}

private fun waitForOverlayWidthAtMost(device: UiDevice, packageName: String, maxWidth: Int, timeoutMs: Long): Rect? {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    while (SystemClock.elapsedRealtime() < deadline) {
        val bounds = waitForOverlayBounds(device, packageName, 500)
        if (bounds != null && bounds.width() <= maxWidth) return bounds
        SystemClock.sleep(100)
    }
    return null
}

private fun waitForOverlayHeightGreaterThan(device: UiDevice, packageName: String, minHeight: Int, timeoutMs: Long): Rect? {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        val bounds = waitForOverlayBounds(device, packageName, 250)
        if (bounds != null && bounds.height() > minHeight) return bounds
    } while (SystemClock.elapsedRealtime() < deadline)
    return null
}

private fun clickTextAncestor(device: UiDevice, text: String) {
    val target = (if (text == "Abrir cámara") device.wait(Until.findObject(By.text("Abrir cámara para ajustes manuales")), 2_000) else null)
        ?: device.wait(Until.findObject(By.text(text)), 8_000)
        ?: throw AssertionError("Text was not visible: $text")
    assertTrue("No clickable target for: $text", target.clickClickableAncestor())
    device.waitForIdle()
}

private fun scrollMainToText(device: UiDevice, packageName: String, text: String, towardBottom: Boolean = true) {
    val overlayBounds = waitForOverlayBounds(device, packageName, 250)
    fun targetBounds(): Rect? {
        val candidates = buildList {
            if (text == "Abrir cámara") add(By.pkg(packageName).text("Abrir cámara para ajustes manuales"))
            else add(By.pkg(packageName).text(text))
            add(By.pkg(packageName).text("$text para ajustes manuales"))
            // Compose exposes some guidance only as a complete contentDescription,
            // not as a text node (for example the Kelvin recommendation row).
            add(By.pkg(packageName).descContains(text))
            add(By.pkg(packageName).descContains("$text:"))
            add(By.pkg(packageName).desc(text))
            if (text == "Buscar") add(By.pkg(packageName).clazz("android.widget.EditText"))
        }
        return candidates.firstNotNullOfOrNull { selector ->
            device.findObject(selector)?.let { node -> runCatching { node.visibleBounds }.getOrNull() }
                ?.takeIf { it.width() > 0 && it.height() > 0 }
        }
    }
    // A selected profile can expose many recommendation rows before its camera
    // action. Keep scrolling until the target appears instead of stopping after
    // six page gestures on long profile details.
    repeat(16) {
        if (targetBounds() != null) return
        val overlay = overlayBounds ?: waitForOverlayBounds(device, packageName, 250)
        val expectedWidth = overlay?.width() ?: device.displayWidth
        val scrollContainer = device.findObjects(By.pkg(packageName).scrollable(true))
            .mapNotNull { node -> runCatching { node to node.visibleBounds }.getOrNull() }
            .filter { (_, bounds) -> bounds.width() >= expectedWidth * 0.7f && bounds.height() > 250 }
            .maxByOrNull { (_, bounds) -> bounds.width().toLong() * bounds.height() }
            ?.first
        if (scrollContainer != null) {
            val moved = runCatching { scrollContainer.scroll(if (towardBottom) Direction.DOWN else Direction.UP, 0.75f) }
                .getOrDefault(false)
            Log.d("ManualScrollDiag", "text=$text moved=$moved bounds=${runCatching { scrollContainer.visibleBounds }.getOrNull()}")
            SystemClock.sleep(300)
            if (targetBounds() != null) return
            // UiAutomator can report a successful scroll when a nested horizontal
            // wheel consumed the gesture. Try the bounded swipe fallback as well.
        }
        val left = overlay?.left ?: 0
        val right = overlay?.right ?: device.displayWidth
        val top = overlay?.top ?: 0
        val bottom = overlay?.bottom ?: device.displayHeight
        // The center crosses the profile coverflow and horizontal wheels, whose
        // pointer handlers can consume the event before the vertical parent.
        // Start in the scroll container's left padding, inside its window but
        // outside the horizontally interactive children. Keep away from the
        // display edge so Android's back gesture cannot intercept the swipe.
        val scrollX = if (overlay != null) left + 18 else (device.displayWidth * 0.07f).toInt()
        val startY = if (towardBottom) top + (bottom - top) * 9 / 10 else top + (bottom - top) / 10
        val endY = if (towardBottom) top + (bottom - top) / 10 else top + (bottom - top) * 9 / 10
        // ADB input events reach the WindowManager overlay reliably on MIUI;
        // UiDevice.swipe can be consumed by nested Compose carousel semantics.
        device.executeShellCommand("input swipe $scrollX $startY $scrollX $endY 450")
        device.waitForIdle()
        SystemClock.sleep(if (overlay != null) 300 else 250)
        if (targetBounds() != null) return
    }
    val evidence = testEvidenceDirectory()
    device.takeScreenshot(File(evidence, "scroll-target-not-found.png"))
    device.dumpWindowHierarchy(File(evidence, "scroll-target-not-found.xml"))
    throw AssertionError("Could not scroll the profile detail to: $text")
}

private fun UiObject2.clickClickableAncestor(maxLevels: Int = 16): Boolean {
    var node: UiObject2? = this
    repeat(maxLevels) {
        try {
            val current = node ?: return false
            val bounds = current.visibleBounds
            if (current.isClickable && bounds.width() > 0 && bounds.height() > 0) {
                current.click()
                return true
            }
            node = current.parent
        } catch (_: StaleObjectException) {
            return false
        }
    }
    return false
}

private fun waitForText(device: UiDevice, packageName: String, text: String, timeoutMs: Long): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        if (device.findObject(By.pkg(packageName).text(text)) != null ||
            device.findObject(By.pkg(packageName).descContains(text)) != null
        ) return true
        SystemClock.sleep(100)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun clickDescription(device: UiDevice, packageName: String, description: String) {
    val descriptionSelector = By.pkg(packageName).desc(description)
    val textSelector = By.pkg(packageName).text(description)
    val caseInsensitiveText = By.pkg(packageName).text(Pattern.compile("^${Pattern.quote(description)}$", Pattern.CASE_INSENSITIVE))
    repeat(4) {
        val target = device.wait(Until.findObject(descriptionSelector), 700)
            ?: device.wait(Until.findObject(textSelector), 700)
            ?: device.wait(Until.findObject(caseInsensitiveText), 700)
            ?: throw AssertionError("Accessible navigation target was missing: $description")
        try {
            if (target.isClickable && runCatching { target.click(); true }.getOrDefault(false)) return
            if (target.clickClickableAncestor()) return
            val bounds = target.visibleBounds
            if (bounds.width() > 0 && bounds.height() > 0 && device.click(bounds.centerX(), bounds.centerY())) return
        } catch (_: StaleObjectException) {
            // WindowManager/Compose can replace overlay semantics during a scroll.
            // Query a fresh node on the next attempt instead of acting on a stale one.
        }
        device.waitForIdle()
    }
    throw AssertionError("Accessible navigation target became stale or untappable: $description")
}

/** Uses the current visible node bounds for Compose actions exposed non-clickable by an overlay. */
private fun clickFromHierarchyBounds(device: UiDevice, hierarchyFile: File, description: String): Boolean {
    val xml = hierarchyFile.readText()
    val afterDescription = xml.substringAfter("content-desc=\"$description\"", missingDelimiterValue = "")
    if (afterDescription.isEmpty()) return false
    val nodeTail = afterDescription.substringBefore("/>")
    val bounds = Regex("""bounds="\[(\d+),(\d+)]\[(\d+),(\d+)]""").find(nodeTail) ?: return false
    val left = bounds.groupValues[1].toInt()
    val top = bounds.groupValues[2].toInt()
    val right = bounds.groupValues[3].toInt()
    val bottom = bounds.groupValues[4].toInt()
    if (right <= left || bottom <= top) return false
    return device.click((left + right) / 2, (top + bottom) / 2)
}

private fun clickFromTextHierarchyBounds(device: UiDevice, hierarchyFile: File, text: String): Boolean {
    val xml = hierarchyFile.readText()
    val afterText = xml.substringAfter("text=\"$text\"", missingDelimiterValue = "")
    if (afterText.isEmpty()) return false
    val nodeTail = afterText.substringBefore("/>")
    val bounds = Regex("""bounds="\[(\d+),(\d+)]\[(\d+),(\d+)]""").find(nodeTail) ?: return false
    val left = bounds.groupValues[1].toInt()
    val top = bounds.groupValues[2].toInt()
    val right = bounds.groupValues[3].toInt()
    val bottom = bounds.groupValues[4].toInt()
    if (right <= left || bottom <= top) return false
    return device.click((left + right) / 2, (top + bottom) / 2)
}

private fun openProfileCatalog(device: UiDevice, packageName: String, context: android.content.Context) {
    // A prior camera/overlay case may leave the native camera in front even when
    // the test requested the QA Activity. Return through Back before querying its
    // navigation tree; overlay nodes are not Activity navigation controls.
    if (device.currentPackageName != packageName) {
        device.pressBack()
        if (!waitForPackage(device, packageName, 2_000)) {
            launchMainActivity(InstrumentationRegistry.getInstrumentation())
            device.wait(Until.hasObject(By.pkg(packageName)), 5_000)
        }
    }
    resetManualCatalogUiState(context)
    val searchText = context.getString(R.string.library_search_short)
    val searchInputSelector = By.pkg(packageName).clazz("android.widget.EditText")
    fun clearQueryAndConfirmCatalog(): Boolean {
        val input = device.wait(Until.findObject(searchInputSelector), 1_500) ?: return false
        runCatching { input.click() }
        input.setText("")
        device.pressBack()
        device.waitForIdle()
        return true
    }
    // A previous test may leave a query, which replaces the empty-field placeholder.
    if (clearQueryAndConfirmCatalog()) return
    if (waitForText(device, packageName, searchText, 500)) return
    // A visible category heading is enough to prove the library is open. The
    // search control can be outside the composed viewport on compact screens.
    if (waitForText(device, packageName, context.getString(R.string.catalog_category_title), 1_000)) return
    // Profile detail has precedence over the selected bottom tab. Leave the detail first;
    // tapping "Profiles" while a detail is open only changes the tab highlight.
    val backLabel = context.getString(R.string.action_back)
    val back = device.findObjects(By.pkg(packageName).textContains(backLabel))
        .firstOrNull { runCatching { it.visibleBounds.height() > 0 }.getOrDefault(false) }
    if (back != null) {
        val clicked = back.clickClickableAncestor()
        if (!clicked) {
            val bounds = back.visibleBounds
            if (bounds.width() > 0 && bounds.height() > 0) device.click(bounds.centerX(), bounds.centerY())
        }
        device.wait(Until.gone(By.pkg(packageName).textContains(backLabel)), 8_000)
        if (clearQueryAndConfirmCatalog()) return
    }
    clickDescription(device, packageName, context.getString(R.string.nav_profiles))
    if (clearQueryAndConfirmCatalog()) return
    if (waitForText(device, packageName, searchText, 10_000)) return
    // The compact layout may place the search field outside the currently
    // composed viewport. A visible category header proves the catalog is ready.
    if (waitForText(device, packageName, context.getString(R.string.catalog_category_title), 2_000)) return
    runCatching { device.executeShellCommand("screencap -p /data/local/tmp/pro-presets-catalog-preflight-failure.png") }
    runCatching { device.executeShellCommand("uiautomator dump /data/local/tmp/pro-presets-catalog-preflight-failure.xml") }
    throw AssertionError("Profile catalog did not render; foreground=${device.currentPackageName}")
}

private fun clickCameraOpenAction(device: UiDevice, packageName: String, context: android.content.Context) {
    val cameraOpenText = context.getString(R.string.camera_open)
    val visible = device.wait(Until.findObject(By.pkg(packageName).text(cameraOpenText)), 1_000)
        ?: device.wait(Until.findObject(By.pkg(packageName).descContains(cameraOpenText)), 500)
    if (visible == null || visible.visibleBounds.height() <= 0) {
        scrollMainToText(device, packageName, cameraOpenText)
    }
    clickTextAncestor(device, cameraOpenText)
}

/** Isolates transient navigation between AndroidTest cases without touching persisted user data. */
private fun resetManualCatalogUiState(context: android.content.Context) {
    val state = (context.applicationContext as ProPresetsApplication).catalogUiState
    state.modeName = CatalogMode.PHOTO.name
    state.query = ""
    state.categoryId = "all"
    state.subcategoryId = "all"
    state.scopeId = "all"
    state.favoritesOnly = false
    state.alphabetical = false
    state.filtersExpanded = false
    state.cameraFacingId = "ALL"
    state.lensId = "all"
    state.selectedProfileId = null
}

/** Reuse Android-restored profile detail when present; otherwise select Luna llena from the catalog. */
private fun prepareLunaDetailForFloatingTest(
    device: UiDevice,
    packageName: String,
    context: android.content.Context,
): Boolean {
    // Activity restoration can take longer than the first frame after relaunch on POCO.
    // Give the existing selected detail a bounded window before navigating elsewhere.
    val state = (context.applicationContext as ProPresetsApplication).catalogUiState
    val detailAlreadyOpen = state.selectedProfileId == "factory.full-moon" &&
        waitForText(device, packageName, "Luna llena", 2_000)
    if (detailAlreadyOpen) {
        scrollMainToText(device, packageName, context.getString(R.string.profile_open_camera_manual))
        return false
    }

    openProfileCatalog(device, packageName, context)
    val search = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.library_search_short))), 8_000)
        ?: throw AssertionError("Profile search was not accessible")
    assertTrue("Profile search was not clickable", search.clickClickableAncestor())
    val input = device.findObject(By.clazz("android.widget.EditText")) ?: throw AssertionError("Profile search input missing")
    input.setText("Luna llena")
    device.pressBack()
    val artwork = device.wait(
        Until.findObject(By.pkg(packageName).desc(context.getString(R.string.profile_artwork_description, "Luna llena"))),
        8_000,
    ) ?: throw AssertionError("Luna llena card was not visible")
    val artworkBounds = artwork.visibleBounds
    val artworkActivated = artwork.clickClickableAncestor() ||
        (artworkBounds.width() > 0 && artworkBounds.height() > 0 && tapUiPoint(device, artworkBounds.centerX(), artworkBounds.centerY()))
    assertTrue("Luna llena card could not be activated by its visible touch area", artworkActivated)
    val selectedDeadline = SystemClock.elapsedRealtime() + 5_000
    while (state.selectedProfileId != "factory.full-moon" && SystemClock.elapsedRealtime() < selectedDeadline) SystemClock.sleep(100)
    assertEquals("The tapped profile must be selected before opening the camera", "factory.full-moon", state.selectedProfileId)
    scrollMainToText(device, packageName, context.getString(R.string.profile_open_camera_manual))
    return true
}

private fun clickDescriptionAtCenter(device: UiDevice, packageName: String, description: String) {
    val target = device.wait(Until.findObject(By.pkg(packageName).desc(description)), 5_000)
        ?: throw AssertionError("Accessible target was missing: $description")
    val bounds = target.visibleBounds
    assertTrue("Accessible target had no visible center: $description bounds=$bounds", bounds.width() > 0 && bounds.height() > 0)
    assertTrue("Could not tap the center of $description", tapUiPoint(device, bounds.centerX(), bounds.centerY()))
    device.waitForIdle()
}

private fun selectFloatingWheelOption(device: UiDevice, packageName: String, label: String, wheelTitle: String, orderedLabels: List<String>, density: Float) {
    var lastPanel: Rect? = null
    var lastWheelCenterY = -1
    var lastSelectedLabel = ""
    repeat(orderedLabels.size + 1) {
        val panel = waitForOverlayBounds(device, packageName, 2_000)
            ?: throw AssertionError("Floating panel bounds were unavailable while selecting $label")
        val centerTolerance = (24 * density).toInt().coerceAtLeast(32)
        val centeredOption = orderedLabels.asSequence().flatMap { optionLabel ->
            device.findObjects(By.pkg(packageName).desc("$wheelTitle: $optionLabel")).asSequence()
                .mapNotNull { node -> runCatching { optionLabel to node.visibleBounds }.getOrNull() }
                .filter { (_, bounds) -> bounds.width() > 0 && bounds.height() > 0 }
        }.minByOrNull { (_, bounds) -> kotlin.math.abs(bounds.centerX() - panel.centerX()) }
            ?.takeIf { (_, bounds) -> kotlin.math.abs(bounds.centerX() - panel.centerX()) <= centerTolerance }
        val selectionNode = device.findObjects(By.pkg(packageName).descContains("$wheelTitle: "))
            .firstOrNull { node -> runCatching { node.visibleBounds.width() >= (device.displayWidth * 0.7f).toInt() }.getOrDefault(false) }
        val selectionDescription = runCatching { selectionNode?.contentDescription?.toString().orEmpty() }.getOrDefault("")
        // The full-width wheel semantics node reports the centered logical
        // option. Prefer it over nearby chip bounds, which may overlap in the
        // coverflow and are not a reliable source of selection state.
        val selectedLabel = selectionDescription.substringAfter("$wheelTitle: ", missingDelimiterValue = "")
            .ifBlank { centeredOption?.first.orEmpty() }
        lastSelectedLabel = selectedLabel
        val wheelCenterY = centeredOption?.second?.centerY()
            ?: runCatching { selectionNode?.visibleBounds?.centerY() }.getOrNull()
            ?: panel.top + (150 * density).toInt()
        lastPanel = panel
        lastWheelCenterY = wheelCenterY
        if (selectedLabel == label) return
        val targetOption = device.findObjects(By.pkg(packageName).desc("$wheelTitle: $label"))
            .mapNotNull { node -> runCatching { node to node.visibleBounds }.getOrNull() }
            .filter { (_, bounds) ->
                bounds.width() > 0 && bounds.height() > 0 && bounds.width() < (panel.width() * 0.65f).toInt()
            }
            .minByOrNull { (_, bounds) -> kotlin.math.abs(bounds.centerX() - panel.centerX()) }
        if (targetOption != null && runCatching { targetOption.first.click(); true }.getOrDefault(false) &&
            waitForSelectedWheelOption(device, packageName, wheelTitle, label, 1_500)
        ) return
        val currentIndex = orderedLabels.indexOf(selectedLabel)
        val targetIndex = orderedLabels.indexOf(label)
        if (currentIndex < 0 || targetIndex < 0) {
            throw AssertionError("Filter wheel selection could not be read: selected='$selectedLabel' target='$label' description='$selectionDescription'")
        }
        val forward = (targetIndex - currentIndex + orderedLabels.size) % orderedLabels.size
        val backward = (currentIndex - targetIndex + orderedLabels.size) % orderedLabels.size
        val direction = if (forward <= backward) 1 else -1
        val nextIndex = (currentIndex + direction + orderedLabels.size) % orderedLabels.size
        val nextLabel = orderedLabels[nextIndex]
        val adjacentOption = device.findObjects(By.pkg(packageName).desc("$wheelTitle: $nextLabel"))
            .mapNotNull { node -> runCatching { node to node.visibleBounds }.getOrNull() }
            .filter { (_, bounds) -> bounds.width() > 0 && bounds.height() > 0 && bounds.width() < (panel.width() * 0.65f).toInt() }
            .minByOrNull { (_, bounds) -> kotlin.math.abs(bounds.centerX() - panel.centerX()) }
        if (adjacentOption != null && runCatching { adjacentOption.first.click(); true }.getOrDefault(false) &&
            waitForSelectedWheelOption(device, packageName, wheelTitle, nextLabel, 1_500)
        ) return@repeat
        val swipeBounds = selectionNode?.visibleBounds?.takeIf { it.width() > 0 } ?: panel
        val swipeOffset = (swipeBounds.width() / 5).coerceAtLeast((64 * density).toInt())
        val startX = (swipeBounds.centerX() + direction * swipeOffset).coerceIn(swipeBounds.left + 8, swipeBounds.right - 8)
        val endX = (swipeBounds.centerX() - direction * swipeOffset).coerceIn(swipeBounds.left + 8, swipeBounds.right - 8)
        // Keep this a controlled one-step input. A 120-step gesture lasts several
        // seconds on the POCO and can fling across multiple circular options.
        if (!device.swipe(startX, wheelCenterY, endX, wheelCenterY, 22)) {
            throw AssertionError("Could not swipe the $wheelTitle wheel toward '${orderedLabels[nextIndex]}'")
        }
        val observedAfterSwipe = waitForWheelSelectionChange(device, packageName, wheelTitle, selectedLabel, orderedLabels, 2_500)
        if (observedAfterSwipe == null) {
            val summary = visibleWheelSummary(device, packageName, wheelTitle)
            val shellCapture = runCatching {
                device.executeShellCommand("screencap -p /data/local/tmp/pro-presets-wheel-failure.png")
            }.getOrDefault("capture failed")
            Log.e(
                "ManualWheelDiag",
                "swipe target=${orderedLabels[nextIndex]} requested=$label selected=$selectedLabel x=$startX->$endX y=$wheelCenterY bounds=$panel screenshot=$shellCapture wheel=$summary",
            )
            throw AssertionError("Swiping the $wheelTitle wheel did not change its centered option toward '$label'; current='$selectedLabel'; wheel=$summary")
        }
        if (!waitForSelectedWheelOption(device, packageName, wheelTitle, observedAfterSwipe, 2_500)) {
            val summary = visibleWheelSummary(device, packageName, wheelTitle)
            Log.e("ManualWheelDiag", "wheel did not settle after one-step input title=$wheelTitle expected=$observedAfterSwipe summary=$summary")
            throw AssertionError("The $wheelTitle wheel changed to '$observedAfterSwipe' but did not settle at center before the next step; wheel=$summary")
        }
    }
    if (!waitForSelectedWheelOption(device, packageName, wheelTitle, label, 1_500)) {
        val summary = visibleWheelSummary(device, packageName, wheelTitle)
        throw AssertionError("Filter wheel did not reach requested option '$label'; current='$lastSelectedLabel'; wheel=$summary")
    }
    val visibleNodes = device.findObjects(By.pkg(packageName)).take(90).mapNotNull { node ->
        runCatching {
            val text = node.text.orEmpty()
            val description = node.contentDescription.orEmpty()
            if (text.isBlank() && description.isBlank()) null
            else "text='$text' desc='$description' selected=${node.isSelected} clickable=${node.isClickable} bounds=${node.visibleBounds}"
        }.getOrNull()
    }.joinToString(" | ")
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val evidenceName = wheelTitle.replace(' ', '-')
    runCatching { device.takeScreenshot(File(testEvidenceDirectory(), "manual-floating-wheel-failure-$evidenceName.png")) }
    runCatching { device.dumpWindowHierarchy(File(testEvidenceDirectory(), "manual-floating-wheel-failure-$evidenceName.xml")) }
    val shellCapture = runCatching {
        device.executeShellCommand("screencap -p /data/local/tmp/pro-presets-wheel-failure.png")
    }.getOrDefault("capture failed")
    Log.e(
        "ManualWheelDiag",
        "target=$label selected=$lastSelectedLabel wheel=$wheelTitle y=$lastWheelCenterY bounds=$lastPanel screenshot=$shellCapture nodes=$visibleNodes",
    )
    throw AssertionError("Filter wheel option was not reachable: $wheelTitle: $label; selected=$lastSelectedLabel; bounds=$lastPanel; y=$lastWheelCenterY; nodes=$visibleNodes")
}

private fun tapUiPoint(device: UiDevice, x: Int, y: Int): Boolean {
    if (device.click(x, y)) return true
    return runCatching {
        device.executeShellCommand("input tap $x $y")
        true
    }.getOrDefault(false)
}

private fun waitForSelectedWheelOption(device: UiDevice, packageName: String, wheelTitle: String, label: String, timeoutMs: Long): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        val selected = device.findObjects(By.pkg(packageName).descContains("$wheelTitle: "))
            .any { node -> runCatching {
                val bounds = node.visibleBounds
                bounds.height() > 0 && bounds.width() >= (device.displayWidth * 0.7f).toInt() &&
                    node.contentDescription?.toString() == "$wheelTitle: $label"
            }.getOrDefault(false) }
        if (selected) return true
        SystemClock.sleep(100)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun waitForWheelSelectionChange(
    device: UiDevice,
    packageName: String,
    wheelTitle: String,
    previousLabel: String,
    orderedLabels: List<String>,
    timeoutMs: Long,
): String? {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    var candidate: String? = null
    var candidateSince = 0L
    do {
        val selectedDescription = device.findObjects(By.pkg(packageName).descContains("$wheelTitle: "))
            .firstOrNull { node ->
                runCatching { node.visibleBounds.width() >= (device.displayWidth * 0.7f).toInt() }
                    .getOrDefault(false)
            }
            ?.let { node -> runCatching { node.contentDescription?.toString().orEmpty() }.getOrDefault("") }
            .orEmpty()
        val selectedLabel = selectedDescription.substringAfter("$wheelTitle: ", missingDelimiterValue = "")
        if (selectedLabel != previousLabel && selectedLabel in orderedLabels) {
            if (candidate != selectedLabel) {
                candidate = selectedLabel
                candidateSince = SystemClock.elapsedRealtime()
            } else if (SystemClock.elapsedRealtime() - candidateSince >= 350) {
                return selectedLabel
            }
        } else {
            candidate = null
        }
        SystemClock.sleep(80)
    } while (SystemClock.elapsedRealtime() < deadline)
    return null
}

private fun visibleOverlayProfileCount(
    device: UiDevice,
    packageName: String,
    panel: Rect,
    context: android.content.Context,
): Int {
    val word = context.getString(R.string.overlay_profiles_count, 0).substringAfter(' ')
    return device.findObjects(By.pkg(packageName).textContains(word))
        .firstOrNull { node ->
            runCatching {
                val bounds = node.visibleBounds
                bounds.width() > 0 && panel.contains(bounds.centerX(), bounds.centerY())
            }.getOrDefault(false)
        }
        ?.text?.substringBefore(' ')?.toIntOrNull() ?: -1
}

private fun waitForSelectedProfileArtwork(
    device: UiDevice,
    context: android.content.Context,
    packageName: String,
    profileName: String,
    profileId: String,
    timeoutMs: Long,
): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    var lastSwipe = 0L
    do {
        val panel = waitForOverlayBounds(device, packageName, 500)
        val selectedId = (context.applicationContext as ProPresetsApplication).catalogUiState.selectedProfileId
        // ProfileArtwork is inside the clickable coverflow card. Compose
        // merges that image description into the card's accessibility node,
        // so searching for the child image description alone is unreliable.
        val selectedCardVisibleAndCentered = panel != null && device.findObjects(
            By.pkg(packageName).textContains(profileName),
        ).mapNotNull { node ->
            runCatching { node.visibleBounds }.getOrNull()
        }.filter { bounds ->
            bounds.width() > 0 && bounds.height() > 0 && panel.contains(bounds.centerX(), bounds.centerY())
        }.any { bounds ->
            kotlin.math.abs(bounds.centerX() - panel.centerX()) <= (panel.width() * 0.22f).toInt()
        }
        if (selectedId == profileId && selectedCardVisibleAndCentered) return true
        if (selectedId == profileId && panel != null && SystemClock.elapsedRealtime() - lastSwipe > 900) {
            // The selected card can be below the overlay viewport after the
            // catalog header is restored. Scroll only the vertical gutter.
            val x = panel.left + (panel.width() * 0.025f).toInt()
            device.executeShellCommand("input swipe $x ${panel.bottom - panel.height() / 8} $x ${panel.top + panel.height() / 4} 400")
            lastSwipe = SystemClock.elapsedRealtime()
        }
        SystemClock.sleep(100)
    } while (SystemClock.elapsedRealtime() < deadline)
    Log.w("ManualSelectedProfileDiag", "expected=$profileId actual=${(context.applicationContext as ProPresetsApplication).catalogUiState.selectedProfileId}")
    device.takeScreenshot(File(testEvidenceDirectory(), "selected-profile-not-centered.png"))
    device.dumpWindowHierarchy(File(testEvidenceDirectory(), "selected-profile-not-centered.xml"))
    return false
}

private fun visibleWheelSummary(device: UiDevice, packageName: String, title: String): String =
    device.findObjects(By.pkg(packageName).descContains("$title: "))
        .mapNotNull { node ->
            runCatching {
                val bounds = node.visibleBounds
                if (bounds.height() <= 0) null else "${node.contentDescription} selected=${node.isSelected} bounds=$bounds"
            }.getOrNull()
        }
        .joinToString(" | ")


private fun waitForCamera(device: UiDevice, timeoutMs: Long): Boolean {
    val cameraPackages = detectableCameraPackages()
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        if (device.currentPackageName in cameraPackages) return true
        SystemClock.sleep(150)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun waitForPackage(device: UiDevice, packageName: String, timeoutMs: Long): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        if (device.currentPackageName == packageName) return true
        SystemClock.sleep(150)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun waitForQaOverlayWindow(device: UiDevice, packageName: String, timeoutMs: Long): Boolean {
    val cameraPackages = detectableCameraPackages()
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        val windows = device.executeShellCommand("dumpsys window windows")
        if (windows.contains("$packageName/com.propresets.camera.MainActivity") &&
            device.currentPackageName in cameraPackages) return true
        SystemClock.sleep(250)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

@Suppress("DEPRECATION")
private fun detectableCameraPackages(): Set<String> {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    return NativeCameraLaunchPlan.routes().flatMap { route ->
        val intent = Intent(route.action).apply { route.category?.let(::addCategory) }
        context.packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
    }.toSet()
}

private fun waitForNoQaOverlayWindow(device: UiDevice, packageName: String, timeoutMs: Long): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    do {
        val windows = device.executeShellCommand("dumpsys window windows")
        val overlayCount = windows.lineSequence().count { line ->
            line.trimStart().startsWith("Window {") && line.contains("$packageName/com.propresets.camera.MainActivity")
        }
        if (overlayCount <= 1) return true // Only the ordinary Pro Presets activity may remain.
        SystemClock.sleep(250)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

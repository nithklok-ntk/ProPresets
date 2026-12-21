package com.propresets.camera

import android.os.SystemClock
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.propresets.camera.profiles.ui.CatalogMode
import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Physical regression for the single catalog hosted by Activity and WindowManager. */
@RunWith(AndroidJUnit4::class)
class UnifiedCatalogCameraFlowUiTest {
    @Test
    fun cameraOpensExpandedSharedCatalogAndReturnRestoresTheActivityMode() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        assertTrue("This regression must run only against the isolated manual QA package", packageName == "com.propresets.camera.qa")
        assumeTrue("The test never changes the user's overlay setting", Settings.canDrawOverlays(context))

        val state = (context.applicationContext as ProPresetsApplication).catalogUiState
        state.modeName = CatalogMode.PHOTO.name
        state.query = ""
        state.categoryId = "all"
        state.subcategoryId = "all"
        state.scopeId = "all"
        state.favoritesOnly = false
        state.alphabetical = false
        state.cameraFacingId = "ALL"
        state.lensId = "all"
        state.selectedProfileId = null

        launchMainActivity(instrumentation)
        val searchBefore = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 8_000)
        assertNotNull("Launching Pro Presets must show the main catalog, not a profile detail", searchBefore)
        runCatching { requireNotNull(searchBefore).click() }
        requireNotNull(searchBefore).setText("")
        device.pressBack()

        val cameraButton = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.camera_open))), 5_000)
        assertNotNull("Main catalog camera action was not visible", cameraButton)
        clickClickableAncestor(requireNotNull(cameraButton))
        val cameraDeadline = SystemClock.elapsedRealtime() + 8_000
        while (device.currentPackageName == packageName && SystemClock.elapsedRealtime() < cameraDeadline) SystemClock.sleep(100)
        assertNotEquals("Native camera did not become the foreground app", packageName, device.currentPackageName)

        val floatingButton = device.wait(
            Until.findObject(By.pkg(packageName).desc(context.getString(R.string.overlay_open_panel))),
            5_000,
        )
        assertNotNull("Opening the camera must leave the floating panel minimized to its icon", floatingButton)
        requireNotNull(floatingButton).click()

        scrollUntilVisible(device, packageName, context.getString(R.string.catalog_video))
        val videoMode = device.wait(Until.findObject(By.pkg(packageName).text("Vídeo")), 8_000)
        assertNotNull("The shared compact catalog was not composed over the camera", videoMode)
        clickClickableAncestor(requireNotNull(videoMode))
        val evidenceDir = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir(null)?.apply { mkdirs() }
        evidenceDir?.let {
            device.takeScreenshot(File(it, "adaptive-catalog-compact-video.png"))
            device.dumpWindowHierarchy(File(it, "adaptive-catalog-compact-video.xml"))
        }
        val countWord = context.getString(R.string.overlay_profiles_count, 0).substringAfter(' ')
        val videoCount = device.findObjects(By.pkg(packageName).textContains(countWord))
            .mapNotNull { node -> runCatching { node.text.substringBefore(' ').toIntOrNull() }.getOrNull() }
            .firstOrNull()
        assertEquals("The compact catalog should show 84 standard-video profiles", 84, videoCount)

        val panelContent = device.wait(Until.findObjects(By.pkg(packageName).scrollable(true)), 3_000)
            ?.maxByOrNull { it.visibleBounds.width().toLong() * it.visibleBounds.height().toLong() }
        assertNotNull("The compact catalog must expose its vertical scroll container", panelContent)
        assertTrue("The compact catalog scroll target should cover the main panel content", requireNotNull(panelContent).visibleBounds.height() > 900)
        val metrics = context.resources.displayMetrics
        val x = (metrics.widthPixels * 0.10f).toInt()
        val startY = (metrics.heightPixels * 0.82f).toInt()
        val endY = (metrics.heightPixels * 0.30f).toInt()
        // MIUI's overlay tree reports the parent as scrollable, but UiObject2.swipe is
        // routed to nested carousel semantics. A test-only bounded touch scrolls the catalog.
        device.executeShellCommand("input swipe $x $startY $x $endY 500")
        SystemClock.sleep(350)
        val visibleReturnButton = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.overlay_return_to_app))), 3_000)
        assertNotNull("Scrolling the selected profile inline should expose its Open app action", visibleReturnButton)
        context.getExternalFilesDir(null)?.let { evidenceDir ->
            evidenceDir.mkdirs()
            device.takeScreenshot(File(evidenceDir, "adaptive-catalog-inline-video.png"))
            device.dumpWindowHierarchy(File(evidenceDir, "adaptive-catalog-inline-video.xml"))
        }
        // Compose exposes the label as a non-clickable TextView inside the
        // actual Button semantics node; tap the current clickable ancestor.
        clickClickableAncestor(requireNotNull(visibleReturnButton))
        assertTrue(
            "Tapping Open app did not bring Pro Presets back from the native camera; foreground=${device.currentPackageName}",
            waitUntilPackage(device, packageName, 6_000),
        )
        assertNotNull("Returning from compact mode did not restore the main Activity", device.wait(Until.findObject(By.pkg(packageName).text("Perfiles")), 6_000))
        assertNotNull("The Activity did not preserve the mode selected in the compact catalog", device.findObject(By.pkg(packageName).text("Vídeo")))
        assertTrue("The overlay should be removed after returning to the Activity", device.wait(Until.gone(By.pkg(packageName).text(context.getString(R.string.overlay_return_to_app))), 3_000))
    }

    private fun clickClickableAncestor(node: UiObject2) {
        var current: UiObject2? = node
        repeat(7) {
            val candidate = current ?: return
            if (candidate.isClickable) {
                candidate.click()
                return
            }
            current = candidate.parent
        }
        throw AssertionError("No clickable ancestor for ${node.text}")
    }

    private fun waitUntilPackage(device: UiDevice, packageName: String, timeoutMs: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            if (device.currentPackageName == packageName) return true
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        return false
    }

    private fun scrollUntilVisible(device: UiDevice, packageName: String, text: String) {
        val panel = device.findObjects(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView"))
            .mapNotNull { node -> runCatching { node.visibleBounds }.getOrNull() }
            .filter { it.width() > 0 && it.height() > 0 }
            .minByOrNull { it.width().toLong() * it.height() }
        fun targetVisible(): Boolean = listOf(
            By.pkg(packageName).text(text),
            By.pkg(packageName).descContains(text),
        ).any { selector ->
            device.findObject(selector)?.let { node -> runCatching { node.visibleBounds.height() > 0 }.getOrDefault(false) } == true
        }
        repeat(12) {
            if (targetVisible()) return
            if (panel != null) {
                val scrollContainer = device.findObjects(By.pkg(packageName).scrollable(true))
                    .mapNotNull { node -> runCatching { node to node.visibleBounds }.getOrNull() }
                    .filter { (_, scrollBounds) -> scrollBounds.width() >= panel.width() * 0.7f && scrollBounds.height() > 250 }
                    .maxByOrNull { (_, scrollBounds) -> scrollBounds.width().toLong() * scrollBounds.height() }
                    ?.first
                if (scrollContainer != null) {
                    // Compact mode starts near the selected profile; move back toward
                    // the earlier mode/category controls without relying on shell taps.
                    runCatching { scrollContainer.scroll(Direction.DOWN, 0.70f) }
                    SystemClock.sleep(300)
                    if (targetVisible()) return
                }
            }
            val left = panel?.left ?: 0
            val right = panel?.right ?: device.displayWidth
            val top = panel?.top ?: 0
            val bottom = panel?.bottom ?: device.displayHeight
            // Keep the vertical gesture in the panel's inner left padding. The
            // center crosses horizontal mode/category/carousel handlers and can
            // be consumed before the vertical parent receives the event.
            val scrollX = if (panel != null) left + 18 else (device.displayWidth * 0.07f).toInt()
            val startY = top + (bottom - top) / 10
            val endY = top + (bottom - top) * 9 / 10
            device.executeShellCommand("input swipe $scrollX $startY $scrollX $endY 450")
            device.waitForIdle()
            SystemClock.sleep(300)
            if (targetVisible()) return
        }
        val evidenceDir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)?.apply { mkdirs() }
        evidenceDir?.let {
            device.takeScreenshot(File(it, "compact-scroll-target-not-found.png"))
            device.dumpWindowHierarchy(File(it, "compact-scroll-target-not-found.xml"))
        }
        val scrollTargets = device.findObjects(By.pkg(packageName).scrollable(true))
            .mapNotNull { node -> runCatching { "bounds=${node.visibleBounds} desc=${node.contentDescription}" }.getOrNull() }
        android.util.Log.e("CompactScrollDiag", "target=$text panel=$panel scrollTargets=$scrollTargets")
        throw AssertionError("Could not scroll the compact catalog to: $text")
    }
}

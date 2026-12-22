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

        val panelRoot = device.findObjects(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView"))
            .mapNotNull { node -> runCatching { node.visibleBounds }.getOrNull() }
            .filter { it.width() > 0 && it.height() > 0 }
            .minByOrNull { it.width().toLong() * it.height() }
        assertNotNull("The compact catalog overlay window was not exposed", panelRoot)
        // On both OEMs the Video chip is plainly rendered but absent from the
        // exported accessibility tree. Use the recorded window-relative target
        // instead of repeatedly scrolling past a visible control.
        val bounds = requireNotNull(panelRoot)
        // The compact profile screen may reopen at the selected card, leaving
        // the modality row just above the viewport. A downward finger gesture
        // in the panel's left gutter moves the catalog back to its header.
        val scrollX = bounds.left + (bounds.width() * 0.04f).toInt()
        repeat(2) {
            device.executeShellCommand(
                "input swipe $scrollX ${bounds.top + bounds.height() / 10} $scrollX ${bounds.top + bounds.height() * 8 / 10} 450",
            )
            device.waitForIdle()
            SystemClock.sleep(250)
        }
        val videoX = bounds.left + (bounds.width() * 0.39f).toInt()
        val videoY = bounds.top + (bounds.height() * 0.35f).toInt()
        device.waitForIdle()
        SystemClock.sleep(300)
        device.takeScreenshot(File(requireNotNull(context.getExternalFilesDir(null)), "compact-video-before-tap.png"))
        device.dumpWindowHierarchy(File(requireNotNull(context.getExternalFilesDir(null)), "compact-video-before-tap.xml"))
        device.click(videoX, videoY)
        val countWord = context.getString(R.string.overlay_profiles_count, 0).substringAfter(' ')
        val videoCount = waitForProfileCount(device, packageName, countWord, 84, 5_000)
        if (videoCount != 84) {
            device.takeScreenshot(File(requireNotNull(context.getExternalFilesDir(null)), "compact-video-after-tap.png"))
            device.dumpWindowHierarchy(File(requireNotNull(context.getExternalFilesDir(null)), "compact-video-after-tap.xml"))
        }
        assertEquals("Tapping the visible Video chip should select the mode and show 84 standard-video profiles", 84, videoCount)
        val evidenceDir = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir(null)?.apply { mkdirs() }
        evidenceDir?.let {
            device.takeScreenshot(File(it, "adaptive-catalog-compact-video.png"))
            device.dumpWindowHierarchy(File(it, "adaptive-catalog-compact-video.xml"))
        }
        context.getExternalFilesDir(null)?.let { evidenceDir ->
            evidenceDir.mkdirs()
            device.takeScreenshot(File(evidenceDir, "adaptive-catalog-inline-video.png"))
            device.dumpWindowHierarchy(File(evidenceDir, "adaptive-catalog-inline-video.xml"))
        }
        // This button is visible in both OEM captures but absent from the
        // exported overlay accessibility tree. Use its window-relative center.
        device.click(
            bounds.left + (bounds.width() * 0.84f).toInt(),
            bounds.top + (bounds.height() * 0.19f).toInt(),
        )
        assertTrue(
            "Tapping Open app did not bring Pro Presets back from the native camera; foreground=${device.currentPackageName}",
            waitUntilPackage(device, packageName, 6_000),
        )
        assertNotNull("Returning from compact mode did not restore the main Activity", device.wait(Until.findObject(By.pkg(packageName).text("Perfiles")), 6_000))
        assertNotNull("The Activity did not preserve the mode selected in the compact catalog", device.findObject(By.pkg(packageName).desc(context.getString(R.string.catalog_video))))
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

    private fun waitForProfileCount(device: UiDevice, packageName: String, countWord: String, expected: Int, timeoutMs: Long): Int? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            val count = device.findObjects(By.pkg(packageName).textContains(countWord))
                .mapNotNull { node -> runCatching { node.text.substringBefore(' ').toIntOrNull() }.getOrNull() }
                .firstOrNull()
            if (count == expected) return count
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        return device.findObjects(By.pkg(packageName).textContains(countWord))
            .mapNotNull { node -> runCatching { node.text.substringBefore(' ').toIntOrNull() }.getOrNull() }
            .firstOrNull()
    }

}

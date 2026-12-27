package com.propresets.camera

import android.os.SystemClock
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.propresets.camera.profiles.ui.AppThemeMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the actual hosts with transient state; never changes Android permissions. */
@RunWith(AndroidJUnit4::class)
class CatalogAppearancePhysicalTest {
    @Test fun modeSelectorUsesActiveAppearanceInBothHosts() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val state = (ctx.applicationContext as ProPresetsApplication).catalogUiState
        val device = UiDevice.getInstance(inst)
        val oldTheme = state.themeMode
        val oldMode = state.modeName
        val oldQuery = state.query
        val oldCategory = state.categoryId
        val oldSubcategory = state.subcategoryId
        val output = File(requireNotNull(ctx.getExternalFilesDir(null)), "mode-colors").apply { mkdirs() }
        val themes = AppThemeMode.entries.filter { it != AppThemeMode.SYSTEM && it != AppThemeMode.LIGHT }
        val modes = com.propresets.camera.profiles.ui.CatalogMode.entries
        fun capture(host: String) {
            if (host == "overlay") {
                // Samsung can omit non-focusable overlay nodes from UiAutomator. Obtain
                // the actual overlay window bounds and capture only its header/selector.
                var bounds: android.graphics.Rect? = null
                inst.runOnMainSync {
                    val view = android.view.inspector.WindowInspector.getGlobalWindowViews().firstOrNull {
                        (it.layoutParams as? android.view.WindowManager.LayoutParams)?.type ==
                            android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY && it.isShown
                    } ?: error("QA overlay window missing")
                    val location = IntArray(2)
                    view.getLocationOnScreen(location)
                    bounds = android.graphics.Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
                }
                val window = requireNotNull(bounds)
                val density = ctx.resources.displayMetrics.density
                val x = window.left + window.width() / 2
                val top = window.top + (65 * density).toInt()
                val bottom = (window.bottom - (12 * density).toInt()).coerceAtMost(device.displayHeight - 20)
                repeat(5) { device.swipe(x, top, x, bottom, 30); SystemClock.sleep(150) }
                for (theme in themes) for (mode in modes) {
                    inst.runOnMainSync { state.themeMode = theme; state.modeName = mode.name }
                    SystemClock.sleep(450)
                    val screenshot = requireNotNull(inst.uiAutomation.takeScreenshot())
                    try {
                        val crop = android.graphics.Bitmap.createBitmap(screenshot, window.left.coerceAtLeast(0),
                            window.top.coerceAtLeast(0), window.width().coerceAtMost(screenshot.width - window.left),
                            (220 * density).toInt().coerceAtMost(screenshot.height - window.top))
                        try {
                            File(output, "$host-${theme.name}-${mode.name}.png").outputStream().use {
                                crop.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                            }
                        } finally { crop.recycle() }
                    } finally { screenshot.recycle() }
                }
                return
            }
            for (theme in themes) for (mode in modes) {
                inst.runOnMainSync { state.themeMode = theme }
                if (host == "overlay") {
                    // The floating catalog initially scrolls to the selected card. Return to
                    // its header before locating the mode selector in the overlay window.
                    val header = device.wait(Until.findObject(By.text("↗")), 5_000)
                        ?: error("Floating header missing")
                    val bounds = header.visibleBounds
                    val x = (bounds.centerX() - bounds.width() * 2).coerceAtLeast(10)
                    repeat(5) {
                        if (device.hasObject(By.text(ctx.getString(mode.label)))) return@repeat
                        val y = bounds.bottom + 12
                        device.swipe(x, y, x, (y + 650).coerceAtMost(device.displayHeight - 20), 40)
                        SystemClock.sleep(250)
                    }
                }
                val target = device.wait(Until.findObject(By.text(ctx.getString(mode.label))), 8_000)
                    ?: error("Missing $host mode ${mode.name} for ${theme.name}; current package ${device.currentPackageName}")
                target.click()
                SystemClock.sleep(500)
                val labels = modes.map { ctx.getString(it.label) }
                val nodes = labels.map { label ->
                    requireNotNull(device.wait(Until.findObject(By.text(label)), 4_000)) { "Missing $host selector: $label" }
                }
                val rect = android.graphics.Rect(nodes.first().visibleBounds)
                nodes.drop(1).forEach { rect.union(it.visibleBounds) }
                val screenshot = requireNotNull(inst.uiAutomation.takeScreenshot())
                try {
                    val crop = android.graphics.Bitmap.createBitmap(screenshot, rect.left, rect.top, rect.width(), rect.height())
                    try {
                        File(output, "$host-${theme.name}-${mode.name}.png").outputStream().use {
                            crop.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                        }
                    } finally { crop.recycle() }
                } finally { screenshot.recycle() }
            }
        }
        try {
            inst.runOnMainSync { state.query = ""; state.categoryId = "all"; state.subcategoryId = "all" }
            val launch = inst.uiAutomation.executeShellCommand(
                "am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n ${ctx.packageName}/com.propresets.camera.MainActivity"
            )
            android.os.ParcelFileDescriptor.AutoCloseInputStream(launch).bufferedReader().use { it.readText() }
            val deadline = SystemClock.elapsedRealtime() + 20_000
            while (state.profiles.isEmpty() && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
            capture("activity")
            val camera = requireNotNull(device.wait(Until.findObject(By.pkg(ctx.packageName).text(ctx.getString(R.string.camera_open))), 5_000))
            assumeTrue("Overlay requires user permission", Settings.canDrawOverlays(ctx))
            camera.click()
            requireNotNull(device.wait(Until.findObject(By.pkg(ctx.packageName).desc(ctx.getString(R.string.overlay_open_panel))), 10_000)).click()
            capture("overlay")
        } finally {
            inst.runOnMainSync {
                state.themeMode = oldTheme; state.modeName = oldMode; state.query = oldQuery
                state.categoryId = oldCategory; state.subcategoryId = oldSubcategory
            }
            device.findObject(By.pkg(ctx.packageName).desc(ctx.getString(R.string.overlay_close_panel)))?.click()
        }
    }

    @Test fun nineAppearancesRenderInActivityAndFloatingWindow() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val state = (ctx.applicationContext as ProPresetsApplication).catalogUiState
        val device = UiDevice.getInstance(inst)
        val original = state.themeMode
        val prefs = ctx.getSharedPreferences("profile_quality_preferences", 0)
        val originalPreference = prefs.getString("app_theme", null)
        val output = File(requireNotNull(ctx.getExternalFilesDir(null)), "appearance-check").apply { mkdirs() }
        try {
            inst.runOnMainSync {
                state.query = ""
                state.categoryId = "all"
                state.subcategoryId = "all"
                state.scopeId = "all"
                state.favoritesOnly = false
            }
            launchMainActivity(inst)
            val loadedDeadline = SystemClock.elapsedRealtime() + 15_000
            while (state.profiles.size < 348 && SystemClock.elapsedRealtime() < loadedDeadline) SystemClock.sleep(100)
            assertTrue("Catalog was not loaded before appearance capture", state.profiles.size >= 348)
            val themes = AppThemeMode.entries.filter { it != AppThemeMode.SYSTEM && it != AppThemeMode.LIGHT }
            assertEquals(9, themes.size)
            for (theme in themes) {
                inst.runOnMainSync { state.themeMode = theme }
                SystemClock.sleep(700)
                assertEquals(ctx.packageName, device.currentPackageName)
                assertTrue("Activity screenshot $theme", device.takeScreenshot(File(output, "activity-$theme.png")))
            }
            assumeTrue("Overlay permission is required for floating screenshots", Settings.canDrawOverlays(ctx))
            val camera = device.wait(Until.findObject(By.pkg(ctx.packageName).text(ctx.getString(R.string.camera_open))), 5_000)
            assertNotNull("Catalog camera button missing", camera)
            requireNotNull(camera).click()
            val bubble = device.wait(Until.findObject(By.pkg(ctx.packageName).desc(ctx.getString(R.string.overlay_open_panel))), 10_000)
            assertNotNull("Floating button missing", bubble)
            requireNotNull(bubble).click()
            device.waitForIdle()
            for (theme in themes) {
                inst.runOnMainSync { state.themeMode = theme }
                SystemClock.sleep(700)
                assertTrue("Floating screenshot $theme", device.takeScreenshot(File(output, "overlay-$theme.png")))
            }
        } finally {
            inst.runOnMainSync { state.themeMode = original }
            prefs.edit().apply {
                if (originalPreference == null) remove("app_theme") else putString("app_theme", originalPreference)
            }.apply()
            device.findObject(By.pkg(ctx.packageName).desc(ctx.getString(R.string.overlay_close_panel)))?.click()
        }
    }
}

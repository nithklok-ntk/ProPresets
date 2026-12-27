package com.propresets.camera

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.propresets.camera.profiles.ui.AppThemeMode
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Focused QA campaign on the real Activity and overlay. No permission changes. */
@RunWith(AndroidJUnit4::class)
class PresentationCampaignTest {
    @Test fun presentationAndAppearance() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val state = (ctx.applicationContext as ProPresetsApplication).catalogUiState
        val device = UiDevice.getInstance(inst)
        val out = File(requireNotNull(ctx.getExternalFilesDir(null)), "presentation-campaign").apply { mkdirs() }
        val theme = state.themeMode
        val scale = state.textScale
        val mode = state.modeName
        val query = state.query
        val selected = state.selectedProfileId
        fun capture(name: String, bounds: Rect? = null) {
            val screen = requireNotNull(inst.uiAutomation.takeScreenshot())
            try {
                val rect = bounds ?: Rect(0, 0, screen.width, screen.height)
                val crop = Bitmap.createBitmap(screen, rect.left, rect.top, rect.width(), rect.height())
                try { File(out, "$name.png").outputStream().use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                finally { crop.recycle() }
            } finally { screen.recycle() }
        }
        fun overlayBounds(): Rect {
            var result: Rect? = null
            inst.runOnMainSync {
                val v = WindowInspector.getGlobalWindowViews().firstOrNull {
                    (it.layoutParams as? WindowManager.LayoutParams)?.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY && it.isShown
                } ?: error("QA overlay missing")
                val pos = IntArray(2); v.getLocationOnScreen(pos)
                result = Rect(pos[0].coerceAtLeast(0), pos[1].coerceAtLeast(0),
                    (pos[0] + v.width).coerceAtMost(device.displayWidth), (pos[1] + v.height).coerceAtMost(device.displayHeight))
            }
            return requireNotNull(result)
        }
        try {
            launchMainActivity(inst)
            val deadline = SystemClock.elapsedRealtime() + 30_000
            while (state.profiles.size < 348 && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
            assertTrue("Catalog not ready", state.profiles.size >= 348)
            val profile = state.profiles.first { it.id == "factory.full-moon" }
            inst.runOnMainSync { state.query = "Luna llena"; state.selectedProfileId = profile.id }
            SystemClock.sleep(1500)
            for (appearance in AppThemeMode.entries.filter { it != AppThemeMode.SYSTEM && it != AppThemeMode.LIGHT }) {
                inst.runOnMainSync { state.themeMode = appearance }
                SystemClock.sleep(300)
                capture("activity-${appearance.name}")
            }
            for (font in listOf(.85f, 1f, 1.75f)) {
                inst.runOnMainSync { state.textScale = font }
                SystemClock.sleep(350); capture("activity-font-$font")
            }
            val camera = device.wait(Until.findObject(By.text(ctx.getString(R.string.camera_open))), 8_000)
            assertNotNull("Camera action missing", camera)
            assumeTrue("Overlay permission required", Settings.canDrawOverlays(ctx))
            requireNotNull(camera).click()
            val bubble = device.wait(Until.findObject(By.desc(ctx.getString(R.string.overlay_open_panel))), 10_000)
            assertNotNull("Floating button missing", bubble)
            requireNotNull(bubble).click(); SystemClock.sleep(1000)
            val bounds = overlayBounds()
            for (appearance in AppThemeMode.entries.filter { it != AppThemeMode.SYSTEM && it != AppThemeMode.LIGHT }) {
                inst.runOnMainSync { state.themeMode = appearance }
                SystemClock.sleep(300); capture("overlay-${appearance.name}", bounds)
            }
            for (font in listOf(.85f, 1f, 1.75f)) {
                inst.runOnMainSync { state.textScale = font }
                SystemClock.sleep(350); capture("overlay-font-$font", overlayBounds())
            }
            assertEquals(profile.id, state.selectedProfileId)
            assertEquals(348, state.profiles.count { it.isFactory })
        } finally {
            inst.runOnMainSync { state.themeMode = theme; state.textScale = scale; state.modeName = mode; state.query = query; state.selectedProfileId = selected }
            device.findObject(By.desc(ctx.getString(R.string.overlay_close_panel)))?.click()
        }
    }
}

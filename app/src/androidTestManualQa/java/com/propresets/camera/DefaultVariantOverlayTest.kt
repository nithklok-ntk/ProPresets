package com.propresets.camera

import kotlinx.coroutines.flow.first

import android.os.SystemClock
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.propresets.camera.profiles.model.selectedVariant
import com.propresets.camera.profiles.model.recommendedVariant
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Focused real-window check; restore the prior choice without changing permissions. */
@RunWith(AndroidJUnit4::class)
class DefaultVariantOverlayTest {
    @Test fun selectorUsesFactoryThenSavedChoiceInFloatingWindow() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        assumeTrue("Overlay permission required", Settings.canDrawOverlays(ctx))
        val state = (ctx.applicationContext as ProPresetsApplication).catalogUiState
        // The catalog is now observed independently of the Activity lifecycle.
        val app = ctx.applicationContext as ProPresetsApplication
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(30_000) {
                app.catalogProfiles.first { profiles -> profiles.any { it.id == "factory.day-landscape" } }
            }
        }
        val device = UiDevice.getInstance(inst)
        val oldId = state.selectedProfileId
        val oldMode = state.modeName
        val oldQuery = state.query
        val prefs = ctx.getSharedPreferences("profile_variant_selections", 0)
        val profileId = "factory.day-landscape"
        val oldChoice = prefs.getString(profileId, null)
        val oldMemory = state.variantId(profileId)
        fun shell(command: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            inst.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
        try {
            shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10008000 -n ${ctx.packageName}/com.propresets.camera.MainActivity")
            val deadline = SystemClock.elapsedRealtime() + 30000
            while (state.profiles.none { it.id == profileId } && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
            val profile = state.profiles.first { it.id == profileId }
            val recommended = requireNotNull(profile.defaultVariantId)
            assertEquals(recommended, profile.selectedVariant(null)?.id)
            val alternative = profile.variants.first { it.id != recommended }
            inst.runOnMainSync {
                state.modeName = "PHOTO"; state.query = "Paisaje diurno"; state.selectedProfileId = profileId
                state.selectVariant(profileId, alternative.id)
            }
            val camera = device.wait(Until.findObject(By.pkg(ctx.packageName).text(ctx.getString(R.string.camera_open))), 8000)
            assertNotNull(camera); camera!!.click()
            val bubble = device.wait(Until.findObject(By.pkg(ctx.packageName).desc(ctx.getString(R.string.overlay_open_panel))), 10000)
            assertNotNull(bubble); bubble!!.click()
            SystemClock.sleep(1000)
            assertEquals(alternative.id, profile.selectedVariant(state.variantId(profileId))?.id)
            // The selected card's details can be below the visible overlay viewport.
            // Scroll inside the actual overlay window, which UiAutomator may omit.
            var overlayBounds: android.graphics.Rect? = null
            inst.runOnMainSync {
                val window = android.view.inspector.WindowInspector.getGlobalWindowViews().firstOrNull {
                    (it.layoutParams as? android.view.WindowManager.LayoutParams)?.type == android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY && it.isShown
                } ?: error("QA overlay not visible")
                val pos = IntArray(2); window.getLocationOnScreen(pos)
                overlayBounds = android.graphics.Rect(pos[0], pos[1], pos[0] + window.width, pos[1] + window.height)
            }
            val bounds = requireNotNull(overlayBounds)
            repeat(4) {
                if (!device.hasObject(By.pkg(ctx.packageName).text(alternative.name))) {
                    val x = bounds.left + bounds.width() * 3 / 4
                    device.swipe(x, bounds.bottom - 30, x, bounds.top + 90, 24)
                    SystemClock.sleep(350)
                }
            }
            // Non-focusable application overlays are not consistently exposed to UiAutomator.
            // Inspect the real Compose window's semantics and invoke its own click action.
            fun clickOverlayText(label: String): Boolean {
                var clicked = false
                inst.runOnMainSync {
                    val root = WindowInspector.getGlobalWindowViews().firstOrNull {
                        (it.layoutParams as? WindowManager.LayoutParams)?.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY && it.isShown
                    } ?: return@runOnMainSync
                    fun owner(view: View): SemanticsOwner? {
                        val own = runCatching { view.javaClass.getMethod("getSemanticsOwner").invoke(view) as? SemanticsOwner }.getOrNull()
                        if (own != null) return own
                        if (view is ViewGroup) for (i in 0 until view.childCount) owner(view.getChildAt(i))?.let { return it }
                        return null
                    }
                    fun find(node: SemanticsNode): SemanticsNode? {
                        if (node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true) return node
                        return node.children.firstNotNullOfOrNull(::find)
                    }
                    val node = owner(root)?.rootSemanticsNode?.let(::find) ?: return@runOnMainSync
                    var target: SemanticsNode? = node
                    while (target != null && target.config.getOrNull(SemanticsActions.OnClick) == null) target = target.parent
                    clicked = target?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true
                }
                return clicked
            }
            assertEquals("Saved option must be visible in overlay", true, clickOverlayText(alternative.name))
            SystemClock.sleep(500)
            assertEquals("Factory option must be available", true, clickOverlayText(profile.recommendedVariant()!!.name))
            assertEquals(recommended, state.variantId(profileId))
            assertEquals(recommended, prefs.getString(profileId, null))
        } finally {
            inst.runOnMainSync { state.restoreVariantInMemory(profileId, oldMemory); state.selectedProfileId = oldId; state.modeName = oldMode; state.query = oldQuery }
            prefs.edit().apply { if (oldChoice == null) remove(profileId) else putString(profileId, oldChoice) }.apply()
            device.findObject(By.pkg(ctx.packageName).desc(ctx.getString(R.string.overlay_close_panel)))?.click()
        }
    }
}

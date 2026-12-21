package com.propresets.camera

import android.os.SystemClock
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.propresets.camera.profiles.model.UserQualityPreference
import com.propresets.camera.profiles.ui.CatalogMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies the global quality preference survives task recreation in the isolated manual QA app. */
@RunWith(AndroidJUnit4::class)
class ProfileQualityPreferenceUiTest {
    @Test
    fun selectionPersistsAcrossTaskRecreationAndCanReturnToOriginal() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val appName = context.getString(R.string.app_name)
        val appPackage = context.packageName
        val settingsLabels = listOf(context.getString(R.string.nav_settings), "Ajustes", "Settings").distinct()
        val preferenceTitles = listOf(context.getString(R.string.quality_preference_title), "Preferencia global de calidad", "Global quality preference").distinct()
        val preferenceOptions = listOf(
            listOf(context.getString(R.string.quality_preference_automatic), "Automático", "Automatic").distinct() to UserQualityPreference.AUTOMATIC.name,
            listOf(context.getString(R.string.quality_preference_maximum), "Máxima calidad", "Maximum quality").distinct() to UserQualityPreference.MAXIMUM_QUALITY.name,
            listOf(context.getString(R.string.quality_preference_balanced), "Equilibrado", "Balanced").distinct() to UserQualityPreference.BALANCED.name,
            listOf(context.getString(R.string.quality_preference_lightweight), "Ligero", "Lightweight").distinct() to UserQualityPreference.LIGHTWEIGHT.name,
        )

        fun openApp() {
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
launchMainActivity(instrumentation)
            assertTrue("Pro Presets home did not open", device.wait(Until.hasObject(By.text(appName)), 10_000))
            val closeLabel = context.getString(R.string.overlay_close_panel)
            val openLabel = context.getString(R.string.overlay_open_panel)
            var close = device.findObject(By.pkg(appPackage).desc(closeLabel))
            if (close == null) {
                device.findObject(By.pkg(appPackage).desc(openLabel))?.click()
                close = device.wait(Until.findObject(By.pkg(appPackage).desc(closeLabel)), 2_000)
            }
            close?.click()
            device.waitForIdle()
        }

        fun openSettings() {
            val settings = settingsLabels.firstNotNullOfOrNull { label ->
                device.findObjects(By.pkg(appPackage).desc(label)).firstOrNull()
            }
                ?: throw AssertionError("Home settings button was not accessible")
            settings.click()
            assertTrue(
                "Settings destination did not open. Active UI: ${activeUiText(instrumentation)}",
                waitForAnyText(device, listOf(context.getString(R.string.overlay_launch)), 5_000),
            )
            val optionalPreferences = context.getString(R.string.preferences_show)
            var openedPreferences = false
            for (attempt in 0 until 10) {
                val button = device.findObject(By.pkg(appPackage).text(optionalPreferences))
                if (button != null && button.visibleBounds.height() > 0) {
                    button.click()
                    openedPreferences = true
                    break
                }
                device.swipe(
                    device.displayWidth / 2,
                    device.displayHeight * 3 / 4,
                    device.displayWidth / 2,
                    device.displayHeight / 3,
                    10,
                )
                SystemClock.sleep(150)
            }
            assertTrue("Optional settings section could not be expanded", openedPreferences)
            device.waitForIdle()
            scrollSettingsToQualityTitle(device, appPackage, preferenceTitles, instrumentation)
            if (!waitForAnyText(device, preferenceTitles, 5_000)) {
                device.takeScreenshot(File(context.cacheDir, "manual-quality-settings-missing.png"))
            }
            assertTrue(
                "Global quality preference controls were not shown. Active UI: ${activeUiText(instrumentation)}",
                waitForAnyText(device, preferenceTitles, 5_000),
            )
        }

        fun selectPreference(currentLabels: List<String>, nextLabels: List<String>) {
            val selector = findQualitySelector(device, appPackage, preferenceTitles, currentLabels)
                ?: throw AssertionError("Selected quality preference button was not visible below its heading")
            selector.click()
            assertTrue(
                "Preference option was not visible after opening the selector. Active UI: ${activeUiText(instrumentation)}",
                waitForAnyText(device, nextLabels, 5_000),
            )
            val option = nextLabels.firstNotNullOfOrNull { label -> device.findObject(By.text(label)) }
                ?: throw AssertionError("Preference option was not clickable")
            option.click()
        }

        openApp()
        openSettings()
        val originalPreference = preferenceOptions.firstOrNull { option ->
            findQualitySelector(device, appPackage, preferenceTitles, option.first) != null
        }
            ?: throw AssertionError("The selected global quality preference was not recognized")
        val changedPreference = preferenceOptions.first { it != originalPreference }
        selectPreference(originalPreference.first, changedPreference.first)
        assertTrue("The requested preference was not selected", waitForAnyText(device, changedPreference.first, 5_000))
        val preferenceStore = context.getSharedPreferences("profile_quality_preferences", 0)
        assertEquals(changedPreference.second, preferenceStore.getString("quality_preference", null))

        // CLEAR_TOP recreates MainActivity without killing AndroidJUnitRunner.
        openApp()
        openSettings()
        assertTrue(
            "Selected preference did not survive app task recreation",
            findQualitySelector(device, appPackage, preferenceTitles, changedPreference.first) != null,
        )

        selectPreference(changedPreference.first, originalPreference.first)
        assertTrue("The original preference could not be restored", waitForAnyText(device, originalPreference.first, 5_000))
    }
}

private fun waitForAnyText(device: UiDevice, labels: List<String>, timeoutMillis: Long): Boolean {
    val deadline = android.os.SystemClock.elapsedRealtime() + timeoutMillis
    do {
        if (labels.any { label -> device.hasObject(By.text(label)) }) return true
        android.os.SystemClock.sleep(100)
    } while (android.os.SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun scrollSettingsToQualityTitle(
    device: UiDevice,
    packageName: String,
    labels: List<String>,
    instrumentation: android.app.Instrumentation,
) {
    val aboutLabel = instrumentation.targetContext.getString(R.string.about_title)
    repeat(12) {
        if (labels.any { activeUiText(instrumentation).contains(it, ignoreCase = true) }) return
        labels.forEach { label ->
            val candidate = device.findObject(By.pkg(packageName).text(label))
            if (candidate != null) {
                val bounds = candidate.visibleBounds
                if (bounds.height() > 0 && bounds.centerY() < device.displayHeight * 0.68) return
            }
        }
        val aboutVisible = runCatching {
            device.findObject(By.pkg(packageName).text(aboutLabel))?.visibleBounds?.height()?.let { it > 0 } == true
        }.getOrDefault(false)
        val direction = if (aboutVisible) Direction.UP else Direction.DOWN
        // Compose exposes several scrollable semantics from descendants (for example
        // sliders). UiObject2.scroll can select one of those and report success without
        // moving the settings LazyColumn. Swipe through the narrow page gutter instead:
        // it belongs to the vertically scrolling screen and avoids sliders/buttons.
        // Avoid Android's left-edge Back gesture and the full-width preferences
        // toggle while remaining inside the card's empty left gutter.
        val x = device.displayWidth * 6 / 100
        val startY = if (aboutVisible) device.displayHeight * 35 / 100 else device.displayHeight * 78 / 100
        val endY = if (aboutVisible) device.displayHeight * 78 / 100 else device.displayHeight * 30 / 100
        device.swipe(x, startY, x, endY, 18)
        SystemClock.sleep(200)
    }
}

private fun findQualitySelector(
    device: UiDevice,
    packageName: String,
    titleLabels: List<String>,
    selectedLabels: List<String>,
): androidx.test.uiautomator.UiObject2? {
    repeat(10) {
        val titleBottom = titleLabels.firstNotNullOfOrNull { label ->
            device.findObject(By.pkg(packageName).text(label))
                ?.let { title -> runCatching { title.visibleBounds.bottom }.getOrNull() }
        } ?: 0
        val candidate = selectedLabels.asSequence().flatMap { label ->
            sequenceOf(
                device.findObject(By.pkg(packageName).desc(label)),
                device.findObject(By.pkg(packageName).text(label)),
            ).filterNotNull()
        }.mapNotNull { control ->
            runCatching { control.visibleBounds }.getOrNull()
                ?.takeIf { bounds -> bounds.height() > 0 && bounds.centerY() > titleBottom && bounds.centerY() < device.displayHeight - 180 }
                ?.let { bounds -> control to bounds }
        }.minByOrNull { (_, bounds) -> bounds.centerY() }
        if (candidate != null) return candidate.first

        val scrollable = device.findObject(By.scrollable(true))
        val scrolled = scrollable?.let {
            runCatching { it.scroll(androidx.test.uiautomator.Direction.DOWN, 0.60f) }.getOrDefault(false)
        } == true
        if (!scrolled) {
            device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4,
                device.displayWidth / 2, device.displayHeight / 3, 10)
        }
        SystemClock.sleep(200)
    }
    return null
}

private fun activeUiText(instrumentation: android.app.Instrumentation): String {
    val root = instrumentation.uiAutomation.rootInActiveWindow ?: return "<no active accessibility window>"
    return try {
        root.collectText().take(80).joinToString(" | ")
    } finally {
        root.recycle()
    }
}

private fun android.view.accessibility.AccessibilityNodeInfo.collectText(): List<String> {
    val values = buildList {
        text?.toString()?.takeIf(String::isNotBlank)?.let(::add)
        contentDescription?.toString()?.takeIf(String::isNotBlank)?.let(::add)
        for (index in 0 until childCount) {
            val child = getChild(index) ?: continue
            try {
                addAll(child.collectText())
            } finally {
                child.recycle()
            }
        }
    }
    return values
}

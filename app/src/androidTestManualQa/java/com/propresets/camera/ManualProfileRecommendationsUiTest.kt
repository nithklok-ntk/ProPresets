package com.propresets.camera

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.StaleObjectException
import com.propresets.camera.profiles.catalog.ManualCatalogV2Provider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies manual profile advice inline in the real catalog; it never operates a camera. */
@RunWith(AndroidJUnit4::class)
class ManualProfileRecommendationsUiTest {
    @Test
    fun substitutedCatalogArtworkIsVisibleForBothProfiles() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val context = instrumentation.targetContext
        val packageName = context.packageName
        launchMainActivity(instrumentation)

        val evidenceDirectory = (context.getExternalFilesDir("qa-evidence") ?: context.cacheDir).apply { mkdirs() }
        val targets = listOf(
            "Cúmulos estelares",
            "Demostración de producto frontal",
            "Libélula en vuelo",
            "Luciérnagas en bosque nocturno",
        )
        targets.forEachIndexed { index, profileName ->
            val desiredMode = if (profileName == "Demostración de producto frontal") {
                context.getString(R.string.catalog_video)
            } else {
                context.getString(R.string.catalog_photo)
            }
            val modeControl = device.wait(
                    androidx.test.uiautomator.Until.findObject(
                        androidx.test.uiautomator.By.pkg(packageName).text(desiredMode),
                    ),
                    8_000,
                ) ?: throw AssertionError("The $desiredMode mode control was not visible before searching for $profileName")
            assertTrue("The $desiredMode mode control was not clickable", modeControl.clickClickableAncestor())
            device.waitForIdle()
            val search = device.wait(
                androidx.test.uiautomator.Until.findObject(
                    androidx.test.uiautomator.By.pkg(packageName).clazz("android.widget.EditText"),
                ),
                10_000,
            ) ?: throw AssertionError("Profile search was not available for $profileName")
            search.click()
            search.setText(profileName)
            device.pressBack()
            device.waitForIdle()

            val artworkDescription = context.getString(R.string.profile_artwork_description, profileName)
            val artwork = device.wait(
                androidx.test.uiautomator.Until.findObject(
                    androidx.test.uiautomator.By.pkg(packageName).desc(artworkDescription),
                ),
                10_000,
            ) ?: run {
                device.takeScreenshot(File(evidenceDirectory, "substituted-catalog-artwork-missing-$index.png"))
                device.dumpWindowHierarchy(File(evidenceDirectory, "substituted-catalog-artwork-missing-$index.xml"))
                throw AssertionError("Catalog artwork was not exposed for $profileName; query=${device.findObject(androidx.test.uiautomator.By.pkg(packageName).clazz("android.widget.EditText"))?.text}")
            }
            assertTrue("Catalog artwork for $profileName was not visible", artwork.visibleBounds.width() > 0 && artwork.visibleBounds.height() > 0)
            val evidence = File(evidenceDirectory, "substituted-catalog-artwork-$index.png")
            assertTrue("Could not capture catalog artwork for $profileName", device.takeScreenshot(evidence))
            android.util.Log.i(
                "CatalogArtworkEvidence",
                "profile=$profileName bounds=${artwork.visibleBounds} screenshot=${evidence.absolutePath} bytes=${evidence.length()}",
            )
        }
    }

    @Test
    fun factoryPhotoDetailShowsCurrentV2Recommendations() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val context = instrumentation.targetContext

        launchMainActivity(instrumentation)
        val searchHint = context.getString(R.string.library_search_short)
        val searchField = device.wait(
            androidx.test.uiautomator.Until.findObject(
                androidx.test.uiautomator.By.pkg(context.packageName).clazz("android.widget.EditText"),
            ),
            15_000,
        ) ?: throw AssertionError("The profile catalog search field was not shown")
        // Previous cases can leave a query in the shared Activity; verify the real field,
        // then clear the query before asserting the full catalog is available.
        runCatching { searchField.click() }
        searchField.setText("")
        device.pressBack()
        assertTrue("The profile catalog did not finish rendering", waitForText(instrumentation, searchHint, 15_000))
        assertTrue(
            "The default photo catalog was empty before search. Visible UI: ${activeTextSnapshot(instrumentation)}",
            waitForNonZeroPhotoCount(instrumentation, context.resources.getString(R.string.catalog_category_count), 20_000),
        )
        device.takeScreenshot(File(context.cacheDir, "manual-profile-library-loaded.png"))
        val searchPlaceholder = device.wait(
            androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(searchHint)),
            5_000,
        ) ?: throw AssertionError("The profile search field was not shown")
        assertTrue("Profile search had no accessible hit target", searchPlaceholder.clickClickableAncestor())
        val searchInput = device.findObject(androidx.test.uiautomator.By.clazz("android.widget.EditText"))
            ?: throw AssertionError("The profile search input did not become editable")
        searchInput.setText("Luna llena")
        // Close the OEM keyboard before scrolling the real profile library list.
        device.executeShellCommand("input keyevent KEYCODE_BACK")
        SystemClock.sleep(500)
        device.takeScreenshot(File(context.cacheDir, "manual-profile-after-ime-dismiss.png"))
        device.waitForIdle()
        val stableSearchInput = device.findObject(androidx.test.uiautomator.By.clazz("android.widget.EditText"))
            ?: throw AssertionError("The search input disappeared after leaving text entry")
        assertTrue("The OEM keyboard changed the requested query", stableSearchInput.text == "Luna llena")
        device.waitForIdle()
        device.takeScreenshot(File(context.cacheDir, "manual-profile-after-search.png"))
        val artworkDescription = context.getString(R.string.profile_artwork_description, "Luna llena")
        val visibleArtwork = device.wait(
            androidx.test.uiautomator.Until.findObject(
                androidx.test.uiautomator.By.pkg(context.packageName).desc(artworkDescription),
            ),
            5_000,
        ) ?: throw AssertionError("The Luna llena profile artwork was not exposed after search")
        val artworkSelector = androidx.test.uiautomator.By.pkg(context.packageName).desc(artworkDescription)
        var artworkBounds: android.graphics.Rect? = null
        repeat(4) {
            artworkBounds = runCatching { device.findObject(artworkSelector)?.visibleBounds }.getOrNull()
            if (artworkBounds != null && artworkBounds!!.width() > 0 && artworkBounds!!.height() > 0) return@repeat
            device.waitForIdle()
            SystemClock.sleep(120)
        }
        val stableArtworkBounds = artworkBounds
            ?: throw AssertionError("The Luna llena artwork had no stable visible bounds after search")
        assertTrue("The Luna llena artwork had no visible hit area", stableArtworkBounds.width() > 0 && stableArtworkBounds.height() > 0)
        assertTrue(
            "Tapping the visible Luna llena artwork did not reach the selected profile",
            device.click(stableArtworkBounds.centerX(), stableArtworkBounds.centerY()),
        )
        assertTrue("The selected Luna llena profile was not exposed inline", waitForText(instrumentation, "Luna llena", 10_000))

        // Allow Compose and the catalog flow to finish populating the detail before scrolling.
        // This matters on Redmi at enlarged font scale: an eager series of gestures can pass
        // the primary rows and leave the test at the bottom of the page before they are checked.
        device.waitForIdle()
        SystemClock.sleep(900)
        // The section title can scroll out of view before its values are centered on a large-
        // text device. Its earlier visibility was already verified as part of profile identity.
        var detailText = activeTextSnapshot(instrumentation)
        var recommendationsVisible = "Luna llena" in detailText
        var isoVisible = false
        var kelvinVisible = false
        device.takeScreenshot(File(context.cacheDir, "manual-profile-detail-initial.png"))
        val initialReadDeadline = SystemClock.elapsedRealtime() + 1_500
        while (SystemClock.elapsedRealtime() < initialReadDeadline && (!isoVisible || !kelvinVisible)) {
            instrumentation.waitForIdleSync()
            detailText = activeTextSnapshot(instrumentation)
            isoVisible = isoVisible || ("ISO" in detailText && "100" in detailText)
            kelvinVisible = kelvinVisible || ("5500 K" in detailText)
            if (!isoVisible || !kelvinVisible) SystemClock.sleep(120)
        }
        val recommendedUseLabel = context.getString(R.string.profile_recommended_use)
        val moonIntent = runBlocking { ManualCatalogV2Provider.load(context).profiles.single { it.id == "factory.full-moon" }.intent }
        var recommendedUseVisible = recommendedUseLabel in detailText && moonIntent in detailText
        var scrollAttempts = 0
        while (scrollAttempts < 16 && (!recommendationsVisible || !isoVisible || !kelvinVisible)) {
            instrumentation.waitForIdleSync()
            detailText = activeTextSnapshot(instrumentation)
            recommendationsVisible = recommendationsVisible || "Luna llena" in detailText
            recommendedUseVisible = recommendedUseVisible || (recommendedUseLabel in detailText && moonIntent in detailText)
            isoVisible = "ISO" in detailText && "100" in detailText
            kelvinVisible = "5500 K" in detailText
            if (!recommendationsVisible || !isoVisible || !kelvinVisible) {
                // Small increments avoid jumping past a single recommendation row at Redmi's
                // 1.25 font scale. Use the left content gutter so the horizontal profile
                // coverflow cannot consume the vertical swipe as a card gesture.
                val verticalScrollX = (device.displayWidth * 0.055f).toInt()
                device.swipe(
                    verticalScrollX,
                    (device.displayHeight * 0.78f).toInt(),
                    verticalScrollX,
                    (device.displayHeight * 0.42f).toInt(),
                    10,
                )
                scrollAttempts++
                SystemClock.sleep(450)
            }
        }

        // The last swipe may bring the values into view just as the bounded loop ends.
        // Read the settled tree once more so the assertion reflects the captured screen.
        device.waitForIdle()
        instrumentation.waitForIdleSync()
        detailText = activeTextSnapshot(instrumentation)
        recommendationsVisible = recommendationsVisible || "Luna llena" in detailText
        recommendedUseVisible = recommendedUseVisible || (recommendedUseLabel in detailText && moonIntent in detailText)
        isoVisible = isoVisible || ("ISO" in detailText && "100" in detailText)
        kelvinVisible = kelvinVisible || ("5500 K" in detailText)
        // A restored catalog can retain a prior scroll offset. If the bounded downward search
        // starts below ISO, move the actual content back toward its beginning before deciding
        // the recommendation is missing; keep the same strict visible-value assertion.
        for (attempt in 0 until 12) {
            if (isoVisible && recommendedUseVisible) break
            val verticalScrollX = (device.displayWidth * 0.055f).toInt()
            device.swipe(
                verticalScrollX,
                (device.displayHeight * 0.32f).toInt(),
                verticalScrollX,
                (device.displayHeight * 0.74f).toInt(),
                12,
            )
            device.waitForIdle()
            SystemClock.sleep(250)
            detailText = activeTextSnapshot(instrumentation)
            recommendedUseVisible = recommendedUseVisible || (recommendedUseLabel in detailText && moonIntent in detailText)
            isoVisible = isoVisible || ("ISO" in detailText && "100" in detailText)
            kelvinVisible = kelvinVisible || ("5500 K" in detailText)
        }
        device.takeScreenshot(File(context.cacheDir, "manual-profile-detail-progress.png"))
        assertTrue("The visible detail heading was not exposed through the active accessibility tree", recommendationsVisible)
        assertTrue(
            "The selected profile's recommended-use label/value did not appear with its detail. Visible UI: ${activeTextSnapshot(instrumentation)}",
            recommendedUseVisible,
        )
        assertTrue(
            "The current profile-specific ISO recommendation was not exposed after $scrollAttempts detail scrolls. Visible UI: ${activeTextSnapshot(instrumentation)}",
            isoVisible,
        )
        assertTrue(
            "The profile-specific Kelvin recommendation was not exposed. Visible UI: ${activeTextSnapshot(instrumentation)}",
            kelvinVisible,
        )
        device.takeScreenshot(File(context.cacheDir, "manual-profile-detail-verified.png"))
    }
}

/** Compose can expose a readable label as a zero-bounds child of its actual clickable node. */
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

private fun activeTextSnapshot(instrumentation: android.app.Instrumentation): String {
    val root = instrumentation.uiAutomation.rootInActiveWindow ?: return "<no active window>"
    return try {
        root.collectVisibleText().take(100).joinToString(" | ")
    } finally {
        root.recycle()
    }
}

private fun AccessibilityNodeInfo.collectVisibleText(): List<String> = buildList {
    text?.toString()?.takeIf(String::isNotBlank)?.let(::add)
    contentDescription?.toString()?.takeIf(String::isNotBlank)?.let(::add)
    for (index in 0 until childCount) {
        val child = getChild(index) ?: continue
        try {
            addAll(child.collectVisibleText())
        } finally {
            child.recycle()
        }
    }
}

private fun waitForText(instrumentation: android.app.Instrumentation, expected: String, timeoutMillis: Long): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMillis
    do {
        if (hasVisibleText(instrumentation, expected)) return true
        SystemClock.sleep(100)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun waitForNonZeroPhotoCount(
    instrumentation: android.app.Instrumentation,
    localizedTemplate: String,
    timeoutMillis: Long,
): Boolean {
    val parts = localizedTemplate.split("%1\$d", limit = 2)
    if (parts.size != 2) return false
    val prefix = parts[0].trim()
    val suffix = parts[1].trim()
    val deadline = SystemClock.elapsedRealtime() + timeoutMillis
    do {
        val root = instrumentation.uiAutomation.rootInActiveWindow
        val loaded = if (root == null) false else try {
            root.collectVisibleText().any { text ->
                if (!text.startsWith(prefix) || !text.endsWith(suffix)) return@any false
                val countText = text.removePrefix(prefix).removeSuffix(suffix).trim()
                countText.toIntOrNull()?.let { it > 0 } == true
            }
        } finally {
            root?.recycle()
        }
        if (loaded) return true
        SystemClock.sleep(150)
    } while (SystemClock.elapsedRealtime() < deadline)
    return false
}

private fun hasVisibleText(instrumentation: android.app.Instrumentation, expected: String): Boolean {
    val root = instrumentation.uiAutomation.rootInActiveWindow ?: return false
    return try {
        root.containsText(expected)
    } finally {
        root.recycle()
    }
}

private fun AccessibilityNodeInfo.containsText(expected: String): Boolean {
    if (text?.toString()?.contains(expected, ignoreCase = true) == true ||
        contentDescription?.toString()?.contains(expected, ignoreCase = true) == true
    ) return true
    for (index in 0 until childCount) {
        val child = getChild(index) ?: continue
        val found = try {
            child.containsText(expected)
        } finally {
            child.recycle()
        }
        if (found) return true
    }
    return false
}

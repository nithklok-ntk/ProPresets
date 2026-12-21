package com.propresets.camera

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Smoke check for the app shell only; camera navigation remains owned by the production motor. */
@RunWith(AndroidJUnit4::class)
class ProPresetsHomeUiTest {
    @Test
    fun aboutScreenShowsLicenseAuthorAndAcknowledgments() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val context = instrumentation.targetContext
        val packageName = context.packageName
        launchMainActivity(instrumentation)

        val settingsText = context.getString(R.string.nav_settings)
        val settings = device.wait(Until.findObject(By.pkg(packageName).desc(settingsText)), 8_000)
            ?: device.wait(Until.findObject(By.pkg(packageName).text(settingsText)), 2_000)
        assertNotNull("Settings destination was not visible", settings)
        val settingsBounds = requireNotNull(settings).visibleBounds
        assertTrue("Settings destination had no visible tap area", settingsBounds.width() > 0 && settingsBounds.height() > 0)
        device.click(settingsBounds.centerX(), settingsBounds.centerY())
        device.waitForIdle()

        val aboutText = context.getString(R.string.about_title)
        var about = device.findObject(By.pkg(packageName).text(aboutText))
        for (attempt in 0 until 8) {
            val bounds = about?.let { runCatching { it.visibleBounds }.getOrNull() }
            if (bounds != null && bounds.height() > 0 && bounds.centerY() < device.displayHeight - 180) break
            // The settings list contains sliders and a horizontal filter row. Scroll from the
            // narrow left gutter so the gesture cannot change a preference slider by accident.
            val x = device.displayWidth * 2 / 100
            device.swipe(x, device.displayHeight * 4 / 5, x, device.displayHeight / 3, 16)
            device.waitForIdle()
            about = device.findObject(By.pkg(packageName).text(aboutText))
        }
        val aboutBounds = about?.visibleBounds
        if (aboutBounds == null) {
            device.takeScreenshot(File(context.cacheDir, "manual-about-entry-missing.png"))
            device.dumpWindowHierarchy(File(context.cacheDir, "manual-about-entry-missing.xml"))
        }
        assertNotNull("About entry was not present in Settings", aboutBounds)
        val visibleAboutBounds = requireNotNull(aboutBounds)
        assertTrue("About entry was outside the tappable screen area", visibleAboutBounds.height() > 0 && visibleAboutBounds.centerY() < device.displayHeight - 180)
        device.click(visibleAboutBounds.centerX(), visibleAboutBounds.centerY())

        listOf(
            R.string.about_author,
            R.string.about_public_identity,
            R.string.about_license,
            R.string.about_software_notices,
            R.string.about_privacy,
        ).forEach { id ->
            val expected = context.getString(id)
            val visibleNeedle = expected.lineSequence().first().trim()
            assertTrue(
                "About content was not reachable by scrolling: $visibleNeedle",
                scrollVerticallyUntilVisible(device, packageName, visibleNeedle),
            )
            assertTrue(
                "About screen did not show: $expected",
                device.wait(Until.hasObject(By.pkg(packageName).textContains(visibleNeedle)), 5_000),
            )
        }
        val portfolio = context.getString(R.string.about_daniel_portfolio)
        repeat(8) { step ->
            val portfolioBounds = runCatching { device.findObject(By.pkg(packageName).text(portfolio))?.visibleBounds }.getOrNull()
            if (portfolioBounds != null && portfolioBounds.height() > 0 && portfolioBounds.centerY() < device.displayHeight - 240) return@repeat
            val scrollable = device.findObjects(By.pkg(packageName).scrollable(true))
                .mapNotNull { node -> runCatching { node to node.visibleBounds }.getOrNull() }
                .filter { (_, bounds) -> bounds.width() > 0 && bounds.height() > 0 }
                .maxByOrNull { (_, bounds) -> bounds.width().toLong() * bounds.height() }
            if (scrollable != null) {
                scrollable.first.scroll(Direction.DOWN, 0.65f)
            } else {
                val x = (device.displayWidth * 0.9f).toInt()
                device.swipe(x, device.displayHeight * 4 / 5, x, device.displayHeight / 3, 16)
            }
            device.waitForIdle()
            device.executeShellCommand("screencap -p /sdcard/qa-about-scroll-$step.png")
        }
        val portfolioBounds = device.findObject(By.pkg(packageName).text(portfolio))?.visibleBounds
        assertTrue("Acknowledgments portfolio link was not reachable by scrolling; bounds=$portfolioBounds", portfolioBounds != null && portfolioBounds.height() > 0)
        assertTrue("About screen did not show the portfolio after scrolling", device.wait(Until.hasObject(By.pkg(packageName).text(portfolio)), 5_000))
    }

    @Test
    fun launchShowsPrototypeCatalogWithoutLegacyDuplicateTabs() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val context = instrumentation.targetContext
        val uiAutomation = instrumentation.uiAutomation
        val expectedAppName = context.getString(R.string.brand_name)

        launchMainActivity(instrumentation)

        val deadline = SystemClock.elapsedRealtime() + 10_000
        var titleVisible = false
        while (!titleVisible && SystemClock.elapsedRealtime() < deadline) {
            instrumentation.waitForIdleSync()
            val root = uiAutomation.rootInActiveWindow
            if (root != null) {
                titleVisible = root.containsVisibleText(expectedAppName)
                root.recycle()
            }
            if (!titleVisible) SystemClock.sleep(200)
        }
        assertTrue("Home did not show the app title: $expectedAppName", titleVisible)

        assertTrue(
            "The catalog destination should be visible on launch",
            device.wait(Until.hasObject(By.pkg(context.packageName).text(context.getString(R.string.nav_profiles))), 5_000),
        )
        assertTrue(
            "Category and subcategory filters should replace the old tag rows",
            device.wait(Until.hasObject(By.pkg(context.packageName).text(context.getString(R.string.catalog_category_title))), 5_000) &&
                device.hasObject(By.pkg(context.packageName).text(context.getString(R.string.catalog_subcategory_title))),
        )
        assertTrue(
            "The subcategory selector should show and highlight the all-subcategories option",
            device.hasObject(By.pkg(context.packageName).textContains("✦  " + context.getString(R.string.subcategory_any))),
        )
        assertTrue(
            "The old library heading should not be duplicated above the prototype catalog",
            !device.hasObject(By.pkg(context.packageName).text(context.getString(R.string.library_title))),
        )
        assertTrue(
            "Explore should no longer be a duplicate bottom destination",
            !device.hasObject(By.pkg(context.packageName).text(context.getString(R.string.nav_explore))),
        )
        assertTrue(
            "Favorites should be reached from the catalog filter, not a duplicate bottom destination",
            !device.hasObject(By.pkg(context.packageName).text(context.getString(R.string.nav_favorites))),
        )

        val fullToolsLabel = context.getString(R.string.nav_tools)
        assertTrue(
            "The Tools tab lost its full accessible label",
            device.wait(Until.hasObject(By.pkg(context.packageName).desc(fullToolsLabel)), 5_000),
        )
        assertTrue(
            "The full Tools tab label should remain visible at the current system font scale",
            device.wait(Until.hasObject(By.pkg(context.packageName).text(fullToolsLabel)), 5_000),
        )
        assertTrue(
            "The shortened legacy tab label should not replace Tools",
            !device.hasObject(By.pkg(context.packageName).text(context.getString(R.string.nav_tools_compact))),
        )

        val filtersButton = By.pkg(context.packageName).text(context.getString(R.string.library_filters))
        assertTrue("The optional filters should be collapsed initially", device.hasObject(filtersButton))
        device.findObject(filtersButton).click()
        instrumentation.waitForIdleSync()
        assertTrue(
            "The expanded scope filter should use a distinct whole-library label",
            device.wait(Until.hasObject(By.pkg(context.packageName).text(context.getString(R.string.library_scope_all))), 5_000),
        )
        assertTrue(
            "Favorites should not be duplicated in expanded scope filters; the heart button is the single shortcut",
            !device.hasObject(By.pkg(context.packageName).text(context.getString(R.string.library_favorites))),
        )
        assertTrue(
            "The scope filter should distinguish the whole catalog from the user's profiles",
            scrollHorizontalRowToText(
                device,
                context.packageName,
                context.getString(R.string.library_scope_all),
                context.getString(R.string.library_scope_custom),
            ),
        )
        val recommendedSortVisible = scrollVerticallyUntilVisible(
            device,
            context.packageName,
            context.getString(R.string.library_sort_recommended),
            towardTop = true,
        )
        val evidenceDirectory = File(context.getExternalFilesDir(null), "qa-evidence").apply { mkdirs() }
        runCatching { device.takeScreenshot(File(evidenceDirectory, "home-filters-order.png")) }
        runCatching { device.dumpWindowHierarchy(File(evidenceDirectory, "home-filters-order.xml")) }
        val recommendedBounds = device.findObjects(
            By.pkg(context.packageName).text(context.getString(R.string.library_sort_recommended)),
        ).mapNotNull { runCatching { it.visibleBounds.toShortString() }.getOrNull() }
        val alphabeticalBounds = device.findObjects(
            By.pkg(context.packageName).text(context.getString(R.string.library_sort_name)),
        ).mapNotNull { runCatching { it.visibleBounds.toShortString() }.getOrNull() }
        val oldRecentOptionVisible = device.findObjects(
            By.pkg(context.packageName).text("Vistos recientemente"),
        ).any { runCatching { it.visibleBounds.height() > 0 }.getOrDefault(false) } ||
            device.findObjects(By.pkg(context.packageName).text("Recently viewed"))
                .any { runCatching { it.visibleBounds.height() > 0 }.getOrDefault(false) }
        assertTrue(
            "Recommended and alphabetical order should remain visible without a viewed-recently option; " +
                "recommendedVisible=$recommendedSortVisible recommended=$recommendedBounds alphabetical=$alphabeticalBounds " +
                "oldRecentVisible=$oldRecentOptionVisible",
            recommendedSortVisible && recommendedBounds.any { it != "[0,0][0,0]" } &&
                alphabeticalBounds.any { it != "[0,0][0,0]" } && !oldRecentOptionVisible,
        )
    }
}

private fun scrollVerticallyUntilVisible(
    device: UiDevice,
    packageName: String,
    text: String,
    towardTop: Boolean = false,
): Boolean {
    val selector = By.pkg(packageName).textContains(text)
    repeat(8) {
        val bounds = runCatching { device.findObject(selector)?.visibleBounds }.getOrNull()
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) return true
        // Keep the gesture in the catalog's left content padding. The center
        // can cross nested horizontal rows and be consumed by their handlers.
        val x = (device.displayWidth * 0.07f).toInt()
        // Use short increments: a full-screen gesture can skip across the
        // expanded filters and land in the inline profile guidance below.
        val startY = if (towardTop) device.displayHeight * 54 / 100 else device.displayHeight * 72 / 100
        val endY = if (towardTop) device.displayHeight * 72 / 100 else device.displayHeight * 54 / 100
        device.swipe(x, startY, x, endY, 14)
        device.waitForIdle()
        SystemClock.sleep(250)
    }
    if (towardTop) {
        // The expanded filter block ends just below the visible viewport on
        // this device; once the Order heading is reached, a short reverse
        // scroll brings its two chips above the fixed bottom navigation.
        val x = (device.displayWidth * 0.14f).toInt()
        device.swipe(x, device.displayHeight * 74 / 100, x, device.displayHeight * 59 / 100, 14)
        device.waitForIdle()
        SystemClock.sleep(250)
    }
    val finalBounds = runCatching { device.findObject(selector)?.visibleBounds }.getOrNull()
    if (finalBounds != null && finalBounds.width() > 0 && finalBounds.height() > 0) return true
    return false
}

private fun scrollHorizontalRowToText(
    device: UiDevice,
    packageName: String,
    anchorText: String,
    targetText: String,
): Boolean {
    val target = By.pkg(packageName).textContains(targetText)
    val anchor = By.pkg(packageName).text(anchorText)
    val anchorObject = device.wait(Until.findObject(anchor), 3_000) ?: return false
    val rowY = runCatching { anchorObject.visibleBounds.centerY() }.getOrNull() ?: return false
    if (rowY !in 1 until device.displayHeight) return false
    repeat(8) {
        if (device.wait(Until.hasObject(target), 350)) return true
        // Gesture the identified horizontal row directly. Its Compose accessibility node can be
        // replaced during recomposition, while the physical row remains at the same y coordinate.
        device.swipe(device.displayWidth * 96 / 100, rowY, device.displayWidth * 18 / 100, rowY, 16)
        device.waitForIdle()
        SystemClock.sleep(250)
    }
    return device.wait(Until.hasObject(target), 750)
}

private fun AccessibilityNodeInfo.containsVisibleText(expected: String): Boolean {
    if (text?.toString() == expected || contentDescription?.toString() == expected) return true
    for (index in 0 until childCount) {
        val child = getChild(index) ?: continue
        val found = try {
            child.containsVisibleText(expected)
        } finally {
            child.recycle()
        }
        if (found) return true
    }
    return false
}

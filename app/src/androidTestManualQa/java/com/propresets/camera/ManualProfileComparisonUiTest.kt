package com.propresets.camera

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies the V21 comparison columns using the manual QA catalog only. */
@RunWith(AndroidJUnit4::class)
class ManualProfileComparisonUiTest {
    @Test
    fun eachProfileShowsItsCharacteristicsBelowItsOwnSelection() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        launchMainActivity(instrumentation)
        val profilesNavigation = context.getString(R.string.nav_profiles)
        var searchInput = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 2_000)
        if (searchInput == null) {
            val navigation = device.wait(Until.findObject(By.pkg(packageName).desc(profilesNavigation)), 8_000)
                ?: throw AssertionError("Profile catalog navigation was not available")
            val bounds = navigation.visibleBounds
            if (bounds.width() == 0 || bounds.height() == 0 || !device.click(bounds.centerX(), bounds.centerY())) {
                throw AssertionError("Profile catalog could not be opened")
            }
            searchInput = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 5_000)
            if (searchInput == null) {
                throw AssertionError("Profile catalog did not render after selecting its navigation item")
            }
        }
        searchInput?.let {
            runCatching { it.click() }
            it.setText("")
            device.pressBack()
        }
        device.waitForIdle()

        val artworkDescription = context.getString(R.string.profile_artwork_description, "%s")
        searchForComparisonProfile(device, packageName, "Luna llena")
        openComparisonFromCatalog(device, packageName, context.getString(R.string.profile_compare_short))
        selectComparisonCandidate(device, packageName, artworkDescription, "Luna llena")
        searchForComparisonProfile(device, packageName, "Luna creciente")
        selectComparisonCandidate(device, packageName, artworkDescription, "Luna creciente")
        clickText(device, packageName, context.getString(R.string.profile_compare_short))

        assertTrue(
            "The manual comparison screen did not open",
            device.wait(Until.hasObject(By.pkg(packageName).text(context.getString(R.string.profile_compare_title_manual))), 8_000),
        )
        assertTrue(
            "The comparison screen evidence could not be captured",
            device.takeScreenshot(File(context.cacheDir, "manual-profile-comparison.png")),
        )
        val profileNames = listOf("Luna llena", "Luna creciente")
        val profileCardBounds = profileNames.map { name ->
            val matches = device.findObjects(By.pkg(packageName).text(name)).map(UiObject2::getVisibleBounds)
                .filter { it.height() > 0 }
                .sortedBy { it.top }
            assertTrue("Expected a selector and a matching profile card for $name, found $matches", matches.size >= 2)
            matches.last()
        }
        val sectionTitle = context.getString(R.string.manual_guide_primary)
        val sectionBounds = device.findObjects(By.pkg(packageName).text(sectionTitle))
            .map(UiObject2::getVisibleBounds)
            .filter { it.height() > 0 }
        assertTrue("Each compared profile should have its own primary-characteristics section", sectionBounds.size >= 2)
        profileCardBounds.forEach { card ->
            val ownSection = sectionBounds.minByOrNull { kotlin.math.abs(it.centerX() - card.centerX()) }
                ?: throw AssertionError("Primary-characteristics section was missing")
            val profileColumn = if (card.centerX() < device.displayWidth / 2) 0 else 1
            val sectionColumn = if (ownSection.centerX() < device.displayWidth / 2) 0 else 1
            assertTrue(
                "A profile's characteristics must appear below that profile's card: card=$card section=$ownSection",
                ownSection.top > card.bottom && sectionColumn == profileColumn,
            )
        }
    }

    @Test
    fun comparisonPickerSearchesProfilesUnderInformationalCategoryLabels() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val packageName = context.packageName
        launchMainActivity(instrumentation)
        val searchLabel = context.getString(R.string.library_search_short)
        val artworkPattern = context.getString(R.string.profile_artwork_description, "%s")
        searchForComparisonProfile(device, packageName, "Luna llena")
        openComparisonFromCatalog(device, packageName, context.getString(R.string.profile_compare_short))
        selectComparisonCandidate(device, packageName, artworkPattern, "Luna llena")
        searchForComparisonProfile(device, packageName, "Luna creciente")
        selectComparisonCandidate(device, packageName, artworkPattern, "Luna creciente")
        clickText(device, packageName, context.getString(R.string.profile_compare_short))
        assertTrue(
            "The manual comparison screen did not open",
            device.wait(Until.hasObject(By.pkg(packageName).text(context.getString(R.string.profile_compare_title_manual))), 8_000),
        )

        val firstSelector = device.findObjects(By.pkg(packageName).text("Luna llena"))
            .filter { runCatching { it.visibleBounds.height() > 0 }.getOrDefault(false) }
            .minByOrNull { runCatching { it.visibleBounds.top }.getOrDefault(Int.MAX_VALUE) }
            ?: throw AssertionError("First comparison profile selector was not visible")
        val pickerOpenStarted = SystemClock.elapsedRealtime()
        if (!firstSelector.clickClickableAncestor()) throw AssertionError("First comparison selector could not be opened")
        val pickerSearch = device.wait(Until.findObject(By.pkg(packageName).text(searchLabel)), 4_000)
            ?: throw AssertionError("Comparison picker did not include its search field")
        Log.i("ProPresetsPerf", "comparison_picker_open_ms=${SystemClock.elapsedRealtime() - pickerOpenStarted}")
        val pickerSearchInput = device.findObject(By.clazz("android.widget.EditText"))
            ?: throw AssertionError("Comparison picker search input was not accessible")
        assertTrue("Comparison picker search field was not shown", pickerSearch.visibleBounds.height() > 0)
        val searchStarted = SystemClock.elapsedRealtime()
        pickerSearchInput.setText("Luna")
        val categoryHeader = device.wait(Until.findObject(By.pkg(packageName).text(context.getString(R.string.catalog_main_astronomy))), 3_000)
            ?: throw AssertionError("Comparison choices were not grouped under their category")
        val subcategoryHeader = device.wait(
            Until.findObject(By.pkg(packageName).text(context.getString(R.string.compare_subcategory_heading, "Luna"))),
            3_000,
        ) ?: throw AssertionError("Comparison choices were not grouped under their subcategory")
        val optionArtwork = device.wait(
            Until.findObject(By.pkg(packageName).desc(context.getString(R.string.profile_artwork_description, "Luna llena"))),
            3_000,
        ) ?: throw AssertionError("Comparison choices must show each profile's image beside its name")
        Log.i("ProPresetsPerf", "comparison_search_results_ms=${SystemClock.elapsedRealtime() - searchStarted}")
        assertTrue("Category heading must be informational, not selectable", !categoryHeader.isClickable)
        assertTrue("Subcategory heading must be informational, not selectable", !subcategoryHeader.isClickable)
        val artworkBounds = optionArtwork.visibleBounds
        val maximumThumbnailSize = (32 * context.resources.displayMetrics.density).toInt()
        assertTrue(
            "Comparison option thumbnail should stay compact and not increase row height: $artworkBounds",
            artworkBounds.width() in 1..maximumThumbnailSize && artworkBounds.height() in 1..maximumThumbnailSize,
        )
        assertTrue("Comparison search did not retain matching profiles", device.hasObject(By.pkg(packageName).text("Luna llena")))
    }
}

private fun searchForComparisonProfile(device: UiDevice, packageName: String, profileName: String) {
    val input = device.wait(Until.findObject(By.pkg(packageName).clazz("android.widget.EditText")), 8_000)
        ?: throw AssertionError("Profile search field was not accessible")
    runCatching { input.click() }
    input.setText(profileName)
    device.pressBack()
    device.waitForIdle()
}

private fun openComparisonFromCatalog(device: UiDevice, packageName: String, compareLabel: String) {
    val actions = device.wait(Until.findObject(By.pkg(packageName).text("⋮")), 5_000)
        ?: throw AssertionError("The catalog actions menu was not visible")
    if (!actions.clickClickableAncestor()) throw AssertionError("The catalog actions menu could not be opened")
    clickText(device, packageName, compareLabel)
}

private fun selectComparisonCandidate(device: UiDevice, packageName: String, artworkDescriptionPattern: String, profileName: String) {
    val artwork = device.wait(
        Until.findObject(By.pkg(packageName).desc(artworkDescriptionPattern.replace("%s", profileName))),
        8_000,
    ) ?: throw AssertionError("Profile artwork was not found for $profileName")
    if (!artwork.clickClickableAncestor()) throw AssertionError("Could not select $profileName for comparison")
    device.waitForIdle()
}

private fun clickTextContaining(device: UiDevice, packageName: String, text: String) {
    val selector = By.pkg(packageName).textContains(text)
    repeat(20) {
        val target = device.findObject(selector)
        if (target != null && target.visibleBounds.height() > 0) {
            if (!target.clickClickableAncestor()) throw AssertionError("Could not activate: $text")
            device.waitForIdle()
            return
        }
        device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5, device.displayWidth / 2, device.displayHeight / 3, 14)
        device.waitForIdle()
        SystemClock.sleep(120)
    }
    throw AssertionError("Could not scroll to text containing: $text")
}

private fun scrollUntilVisible(device: UiDevice, packageName: String, text: String) {
    val selector = By.pkg(packageName).text(text)
    repeat(20) {
        val candidate = device.findObject(selector)
        if (candidate != null && candidate.visibleBounds.height() > 0) return
        device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5, device.displayWidth / 2, device.displayHeight / 3, 14)
        device.waitForIdle()
        SystemClock.sleep(120)
    }
    throw AssertionError("Could not scroll to $text")
}

private fun clickText(device: UiDevice, packageName: String, text: String) {
    scrollUntilVisible(device, packageName, text)
    val target = device.findObject(By.pkg(packageName).text(text)) ?: throw AssertionError("Missing text: $text")
    if (!target.clickClickableAncestor()) throw AssertionError("Could not activate: $text")
    device.waitForIdle()
}

private fun UiObject2.clickClickableAncestor(): Boolean = runCatching {
    var node: UiObject2? = this
    while (node != null) {
        if (node.isClickable) {
            node.click()
            return@runCatching true
        }
        node = node.parent
    }
    false
}.getOrDefault(false)

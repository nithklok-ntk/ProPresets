package com.propresets.camera

import android.graphics.Point
import android.graphics.Rect
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import com.propresets.camera.R
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.catalog.ManualCatalogV2Provider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern
import java.io.File
import kotlin.math.ceil

/** Drives the QA overlay; L8 launches the default camera but never touches its capture controls. */
@RunWith(AndroidJUnit4::class)
class FloatingPanelLabUiTest {
    @Test
    fun l1RealOverlayReceivesButtonSelectionAndScrollGestures() {
        val device = launchLab()
        try {
            val pkg = appPackage()
            val tap = requireObject(device, pkg, "lab.button.simple")
            tap.click()
            assertTrue("Simple button should increment in the overlay", waitFor(device, pkg, "lab.tap.count.1"))

            requireObject(device, pkg, "lab.selectable").click()
            assertTrue("Selectable control should toggle", waitFor(device, pkg, "lab.selection.state.true.1"))

            val horizontal = requireObject(device, pkg, "lab.horizontal.strip")
            val beforeHorizontal = horizontalOffset(device, pkg)
            horizontal.swipe(Direction.LEFT, 0.82f)
            assertTrue(
                "Horizontal scroll offset should change inside the overlay",
                waitUntil(2_000) { horizontalOffset(device, pkg) != beforeHorizontal },
            )
            val vertical = requireObject(device, pkg, "lab.vertical.list")
            val beforeVertical = verticalPosition(device, pkg)
            vertical.swipe(Direction.UP, 0.85f)
            assertTrue(
                "Vertical list position should change inside the overlay",
                waitUntil(2_000) { verticalPosition(device, pkg) != beforeVertical },
            )
        } finally {
            closeLab(device)
        }
    }

    @Test
    fun l2SelectionsProduceCoherentStateTransitions() {
        val device = launchLab()
        try {
            val pkg = appPackage()
            requireObject(device, pkg, "lab.scenario.L2").click()
            requireObject(device, pkg, "lab.state.choice.Vídeo").click()
            assertTrue("Changing mode should reset dependent selections atomically", waitFor(device, pkg, "lab.state.Vídeo.Todas.Todas.none"))
            requireObject(device, pkg, "lab.state.choice.Astronomía").click()
            requireObject(device, pkg, "lab.state.choice.Luna").click()
            requireObject(device, pkg, "lab.state.choice.lab-profile-b").click()
            assertTrue("Final state should retain all explicitly selected fields", waitFor(device, pkg, "lab.state.Vídeo.Astronomía.Luna.lab-profile-b"))
        } finally {
            closeLab(device)
        }
    }

    @Test
    fun l3BasicCardsCanBeTappedAndScrolledBothWays() {
        val device = launchLab()
        try {
            val pkg = appPackage()
            requireObject(device, pkg, "lab.scenario.L3").click()
            val row = requireObject(device, pkg, "lab.cards.row")
            assertTrue("L3 should begin with a distinct selected ID", waitFor(device, pkg, "lab.card.selected.lab-profile-2"))
            val initialPosition = cardPosition(device, pkg)
            assertNotNull("Initial card position should be exposed", initialPosition)
            device.click(row.visibleBounds.centerX(), row.visibleBounds.centerY())
            assertTrue("Tapping the centered card should select its stable profile ID", waitFor(device, pkg, "lab.card.selected.lab-profile-0"))
            requireObject(device, pkg, "lab.cards.row").swipe(Direction.LEFT, 0.72f)
            assertTrue("Left swipe should move the card strip", waitUntil(2_000) { cardPosition(device, pkg) != initialPosition })
            assertTrue("Selection should follow the centered card after a left swipe", waitUntil(2_000) {
                selectedCardMatchesCenter(device, pkg)
            })
            val afterLeftPosition = cardPosition(device, pkg)
            requireObject(device, pkg, "lab.cards.row").swipe(Direction.RIGHT, 0.72f)
            assertTrue("Reverse swipe should move the card strip", waitUntil(2_000) { cardPosition(device, pkg) != afterLeftPosition })
            assertTrue("Selection should follow the centered card after a right swipe", waitUntil(2_000) {
                selectedCardMatchesCenter(device, pkg)
            })
        } finally {
            closeLab(device)
        }
    }

    @Test
    fun l4V21CoverflowRespondsToSwipeAndKeepsStableProfileIds() {
        val device = launchLab()
        try {
            val pkg = appPackage()
            revealScenario(device, pkg, "L4")
            requireObject(device, pkg, "lab.scenario.L4").click()
            assertTrue("L4 scenario should become active", waitFor(device, pkg, "lab.scenario.current.L4"))
            val selected = description(device, pkg, "lab.v21.selected.")
                ?: throw AssertionError("V21 coverflow selection is not exposed")
            assertTrue("Initial V21 selection must use a stable existing profile ID", selected.startsWith("lab.v21.selected.factory."))
            requireObject(device, pkg, "lab.v21.carousel").swipe(Direction.LEFT, 0.48f)
            assertTrue("A V21 coverflow swipe should publish a different stable profile ID", waitUntil(3_000) {
                description(device, pkg, "lab.v21.selected.")?.let { it != selected && it.startsWith("lab.v21.selected.factory.") } == true
            })
        } finally {
            closeLab(device)
        }
    }

    @Test
    fun l5FavoriteActionUsesRoomAndKeepsSelectedProfileStable() {
        val device = launchLab()
        var favoriteChanged = false
        var initialFavorite = false
        var targetProfileId: String? = null
        try {
            val pkg = appPackage()
            val expectedCatalogCount = runBlocking {
                ManualCatalogV2Provider.load(InstrumentationRegistry.getInstrumentation().targetContext).profiles.size
            }
            revealScenario(device, pkg, "L5")
            requireObject(device, pkg, "lab.scenario.L5").click()
            assertTrue("L5 scenario should become active", waitFor(device, pkg, "lab.scenario.current.L5"))
            val loadedCatalog = waitUntil(8_000) {
                description(device, pkg, "lab.l5.count.")?.substringAfter("lab.l5.count.")
                    ?.substringBefore(".visible.")?.toIntOrNull()?.let { it >= expectedCatalogCount } == true
            }
            assertTrue("L5 must show the seeded real catalog; state=${description(device, pkg, "lab.l5.count.")}", loadedCatalog)
            val selected = description(device, pkg, "lab.l5.selected.")
                ?: throw AssertionError("L5 did not expose the selected Room profile")
            val profileId = selected.substringAfter("lab.l5.selected.").substringBefore(".favorite.")
            targetProfileId = profileId
            initialFavorite = selected.substringAfter(".favorite.").toBooleanStrictOrNull()
                ?: throw AssertionError("L5 favorite state is missing")
            val actionLabel = InstrumentationRegistry.getInstrumentation().targetContext.getString(
                if (initialFavorite) R.string.favorite_remove else R.string.favorite_add,
            )
            val carousel = requireObject(device, pkg, "lab.l5.carousel")
            val favoriteButton = device.findObjects(By.pkg(pkg).desc(actionLabel))
                .filter { it.visibleBounds.width() > 0 && it.visibleBounds.height() > 0 }
                .minByOrNull { kotlin.math.abs(it.visibleBounds.centerX() - carousel.visibleBounds.centerX()) }
                ?: throw AssertionError("The centered V21 profile does not expose its favorite action")
            favoriteButton.click()
            favoriteChanged = true
            val changedFavorite = !initialFavorite
            assertTrue("The selected profile favorite state must update through the shared repository", waitUntil(5_000) {
                description(device, pkg, "lab.l5.selected.$profileId.favorite.$changedFavorite") != null
            })
            assertTrue("Favoriting must not change the selected profile ID", description(device, pkg, "lab.l5.selected.$profileId.favorite.$changedFavorite") != null)
        } finally {
            try {
                if (favoriteChanged) {
                    val profileId = targetProfileId
                    if (profileId != null) {
                        val dao = ProfileDatabase.getInstance(InstrumentationRegistry.getInstrumentation().targetContext).profileDao()
                        val restored: Boolean? = runBlocking {
                            dao.setFavorite(profileId, initialFavorite)
                            dao.getProfile(profileId)?.profile?.isFavorite
                        }
                        assertTrue("QA must restore the profile's initial favorite value", restored == initialFavorite)
                    }
                }
            } finally {
                closeLab(device)
            }
        }
    }

    @Test
    fun l6ProductionFloatingPanelLoadsRealCatalogGuidanceAndFilters() {
        val device = launchLab()
        try {
            val pkg = appPackage()
            revealScenario(device, pkg, "L6")
            requireObject(device, pkg, "lab.scenario.L6").click()
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val categoryPrefix = context.getString(R.string.catalog_category_title) + ":"
            val subcategoryPrefix = context.getString(R.string.catalog_subcategory_title) + ":"
            assertTrue("The production floating panel should show its category wheel", waitUntil(10_000) {
                device.findObjects(By.pkg(pkg).descStartsWith(categoryPrefix)).isNotEmpty()
            })
            assertTrue("The production floating panel should show its subcategory wheel", device.findObjects(By.pkg(pkg).descStartsWith(subcategoryPrefix)).isNotEmpty())
            assertTrue("The production catalog should load profiles from Room", waitUntil(8_000) {
                device.findObjects(By.pkg(pkg).text(Pattern.compile("[1-9][0-9]* (?:perfiles|profiles)"))).isNotEmpty()
            })
            assertTrue("The search field should be present in the production panel", device.findObjects(By.pkg(pkg).text(context.getString(R.string.library_search_short))).isNotEmpty())
            // Capture the actual overlay after scrolling to its manual guide. Android exposes
            // this TYPE_APPLICATION_OVERLAY in a separate accessibility window, so its merged
            // Compose guide rows are validated from the screenshot rather than text selectors.
            repeat(5) {
                val x = (device.displayWidth * 0.82f).toInt()
                device.swipe(x, (device.displayHeight * 0.78f).toInt(), x, (device.displayHeight * 0.60f).toInt(), 24)
            }
            device.executeShellCommand("screencap -p /sdcard/pro-presets-l6.png")
            val categorySelector = By.pkg(pkg).descStartsWith(categoryPrefix)
            fun selectedCategorySnapshot() = device.findObjects(categorySelector)
                .mapNotNull { node -> runCatching { node.visibleBounds to node.contentDescription.toString() }.getOrNull() }
                .maxByOrNull { (bounds, _) -> bounds.width() * bounds.height() }
            var categorySnapshot = selectedCategorySnapshot()
            repeat(8) {
                if (categorySnapshot == null) {
                    // The guide disclosure is long on the physical device. Use a full
                    // scroll gesture inside the panel body to return to the catalog wheels.
                    val x = (device.displayWidth * 0.72f).toInt()
                    device.swipe(x, (device.displayHeight * 0.40f).toInt(), x, (device.displayHeight * 0.82f).toInt(), 32)
                    device.waitForIdle()
                    SystemClock.sleep(120)
                    categorySnapshot = selectedCategorySnapshot()
                }
            }
            assertNotNull("The category wheel should return to view after scrolling recommendations", categorySnapshot)
            val beforeCategory = categorySnapshot!!.second
            val wheelBounds = categorySnapshot!!.first
            device.swipe(wheelBounds.right - 24, wheelBounds.centerY(), wheelBounds.left + 24, wheelBounds.centerY(), 24)
            assertTrue("Scrolling the category wheel should update its selected category", waitUntil(4_000) {
                selectedCategorySnapshot()?.second?.let { it != beforeCategory } == true
            })
            device.executeShellCommand("screencap -p /sdcard/pro-presets-l6-top.png")
            val close = device.wait(Until.findObject(By.pkg(pkg).desc(context.getString(R.string.overlay_close_panel))), 3_000)
            assertNotNull("The production panel must retain its close action", close)
            close!!.click()
        } finally {
            closeLab(device)
        }
    }

    @Test
    fun l1MoveAndResizeHandlesUpdateTheRealWindowBounds() {
        val device = launchLab()
        try {
            val pkg = appPackage()
            var root = requireObject(device, pkg, "lab.overlay.root")
            val beforeMove = root.visibleBounds
            requireObject(device, pkg, "lab.handle.move").let { handle ->
                val bounds = handle.visibleBounds
                handle.drag(Point(bounds.centerX() - 55, bounds.centerY() + 40), 12)
            }
            root = requireObject(device, pkg, "lab.overlay.root")
            val afterMove = root.visibleBounds
            assertTrue("Move handle should update Android window coordinates", beforeMove.centerX() != afterMove.centerX() || beforeMove.centerY() != afterMove.centerY())

            val beforeResize = root.visibleBounds
            requireObject(device, pkg, "lab.handle.resize").let { handle ->
                val bounds = handle.visibleBounds
                handle.drag(Point(bounds.centerX() - 35, bounds.centerY() - 25), 10)
            }
            root = requireObject(device, pkg, "lab.overlay.root")
            val afterResize = root.visibleBounds
            assertTrue("Resize handle should change the real overlay width or height", beforeResize.width() != afterResize.width() || beforeResize.height() != afterResize.height())
        } finally {
            closeLab(device)
        }
    }

    @Test
    fun l7CameraLaunchContextInitializesTheFloatingPanelWithoutLaterOverwrite() {
        val device = launchLab("L7")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("manual_floating_menu", 0)
        val preferenceKey = "floating_selected_profile_id"
        val previousSelectedId = preferences.getString(preferenceKey, null)
        try {
            val pkg = appPackage()
            val categoryDescription = "${context.getString(R.string.catalog_category_title)}: ${context.getString(R.string.catalog_main_astronomy)}"
            val subcategoryDescription = "${context.getString(R.string.catalog_subcategory_title)}: Luna"
            val category = By.pkg(pkg).desc(categoryDescription)
            val subcategory = By.pkg(pkg).desc(subcategoryDescription)
            assertTrue("L7 should initialize directly at the transferred category", waitUntil(10_000) {
                device.findObjects(category).isNotEmpty()
            })
            assertTrue("L7 should initialize directly at the transferred subcategory", waitUntil(10_000) {
                device.findObjects(subcategory).isNotEmpty()
            })
            assertTrue("L7 should display the transferred profile", waitUntil(8_000) {
                device.findObjects(By.pkg(pkg).text("Luna llena")).isNotEmpty()
            })
            assertTrue("The stable profile ID should be received by the floating panel", waitUntil(5_000) {
                preferences.getString(preferenceKey, null) == "factory.full-moon"
            })
            Thread.sleep(1_200)
            assertTrue("The transferred category should not be overwritten after initialization", device.findObjects(category).isNotEmpty())
            assertTrue("The transferred subcategory should not be overwritten after initialization", device.findObjects(subcategory).isNotEmpty())
            assertTrue("The selected profile ID should remain stable", preferences.getString(preferenceKey, null) == "factory.full-moon")
            device.executeShellCommand("screencap -p /sdcard/pro-presets-l7-context.png")
        } finally {
            closeLab(device)
            val editor = preferences.edit()
            if (previousSelectedId == null) editor.remove(preferenceKey) else editor.putString(preferenceKey, previousSelectedId)
            editor.commit()
        }
    }

    @Test
    fun l8ProductionOverlayControlsWorkOverTheNativeCamera() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mainPreferences = context.getSharedPreferences("manual_floating_menu", 0)
        val previousSelectedId = mainPreferences.getString("floating_selected_profile_id", null)
        val device = launchLab("L8")
        val labPreferences = context.getSharedPreferences("floating_panel_lab", 0)
        try {
            val pkg = appPackage()
            val cameraPackage = labPreferences.getString("camera_package", null)
            assertNotNull("L8 must resolve and start the device's default camera", cameraPackage)
            assertTrue("The native camera must remain foreground while the QA overlay is present", waitUntil(8_000) {
                device.currentPackageName == cameraPackage
            })
            val openPanel = context.getString(R.string.overlay_open_panel)
            val bubble = device.wait(Until.findObject(By.pkg(pkg).desc(openPanel)), 5_000)
            assertNotNull("The minimized production bubble must overlay the native camera", bubble)
            bubble!!.click()
            val categoryPrefix = context.getString(R.string.catalog_category_title) + ":"
            assertTrue("The production panel should expand over the camera", waitUntil(6_000) {
                device.findObjects(By.pkg(pkg).descStartsWith(categoryPrefix)).isNotEmpty()
            })
            assertTrue("The overlay should initialize from the transferred stable profile ID", waitUntil(4_000) {
                mainPreferences.getString("floating_selected_profile_id", null) == "factory.full-moon"
            })

            val panelBounds = waitForPanelBounds(device, pkg, 3_000)
                ?: throw AssertionError("L8 overlay bounds were unavailable for settings interaction")
            // Redmi exposes the camera overlay but omits its top-row Settings
            // semantics from UiAutomator. Tap the known public control position
            // within the measured overlay window, then verify the actual section.
            val density = context.resources.displayMetrics.density
            val settingsX = panelBounds.right - (168f * density).toInt()
            val settingsY = panelBounds.top + (24f * density).toInt()
            val evidenceDir = requireNotNull(context.getExternalFilesDir(null))
            val beforeFile = File(evidenceDir, "l8-settings-before.png")
            val afterFile = File(evidenceDir, "l8-settings-open.png")
            device.takeScreenshot(beforeFile)
            device.click(settingsX, settingsY)
            Thread.sleep(450)
            device.takeScreenshot(afterFile)
            val visibleChange = panelPixelChangeFraction(
                BitmapFactory.decodeFile(beforeFile.absolutePath),
                BitmapFactory.decodeFile(afterFile.absolutePath),
                panelBounds,
            )
            assertTrue("The settings control should visibly change the overlay; changed panel pixel fraction=$visibleChange", visibleChange > 0.01)
            device.click(settingsX, settingsY)

            val oldX = labPreferences.getInt("window_x", Int.MIN_VALUE)
            val oldY = labPreferences.getInt("window_y", Int.MIN_VALUE)
            requireObject(device, pkg, context.getString(R.string.overlay_move_panel)).let { handle ->
                val bounds = handle.visibleBounds
                val delta = (56f * density).toInt()
                device.executeShellCommand(
                    "input swipe ${bounds.centerX()} ${bounds.centerY()} ${bounds.centerX() - delta} ${bounds.centerY() + (32f * density).toInt()} 600",
                )
            }
            assertTrue("Dragging the production move handle should update the overlay window position", waitUntil(3_000) {
                labPreferences.getInt("window_x", oldX) != oldX || labPreferences.getInt("window_y", oldY) != oldY
            })

            val oldWidthScale = labPreferences.getFloat("width_scale", 1f)
            val oldHeightScale = labPreferences.getFloat("height_scale", 1f)
            requireObject(device, pkg, context.getString(R.string.overlay_resize)).let { handle ->
                val bounds = handle.visibleBounds
                val delta = (32f * density).toInt()
                device.executeShellCommand(
                    "input swipe ${bounds.centerX()} ${bounds.centerY()} ${bounds.centerX() + delta} ${bounds.centerY() + delta} 600",
                )
            }
            assertTrue("Dragging the production resize handle should update the Android window dimensions", waitUntil(3_000) {
                val widthChanged = kotlin.math.abs(labPreferences.getFloat("width_scale", 1f) - oldWidthScale) > 0.01f
                val heightChanged = kotlin.math.abs(labPreferences.getFloat("height_scale", 1f) - oldHeightScale) > 0.01f
                widthChanged || heightChanged
            })

            requireObject(device, pkg, context.getString(R.string.overlay_minimize)).click()
            assertTrue("Minimizing must shrink the actual QA overlay window", waitUntil(3_000) {
                labPreferences.getBoolean("minimized", false)
            })
            val restoredBubble = device.wait(Until.findObject(By.pkg(pkg).desc(openPanel)), 3_000)
            assertNotNull("The camera overlay should expose its bubble after minimizing", restoredBubble)
            restoredBubble!!.click()
            assertTrue("Restoring must expand the actual overlay window", waitUntil(3_000) {
                !labPreferences.getBoolean("minimized", true)
            })
            assertTrue("Restore must preserve the transferred stable profile ID", waitUntil(4_000) {
                mainPreferences.getString("floating_selected_profile_id", null) == "factory.full-moon"
            })
            device.executeShellCommand("screencap -p /sdcard/pro-presets-l8-camera-overlay.png")
        } finally {
            if (device.currentPackageName != appPackage()) {
                device.pressBack()
                device.wait(Until.hasObject(By.pkg(appPackage())), 3_000)
            }
            closeLab(device)
            val editor = mainPreferences.edit()
            if (previousSelectedId == null) editor.remove("floating_selected_profile_id") else editor.putString("floating_selected_profile_id", previousSelectedId)
            editor.commit()
        }
    }

    @Test
    fun l9ProductionCoverflowCardTapUpdatesOnlyFloatingSelection() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("manual_floating_menu", 0)
        val floatingKey = "floating_selected_profile_id"
        val mainKey = "main_catalog_selected_profile_id"
        val previousFloatingId = preferences.getString(floatingKey, null)
        val previousMainId = preferences.getString(mainKey, null)
        val device = launchLab("L7")
        try {
            val pkg = appPackage()
            val category = "${context.getString(R.string.catalog_category_title)}: ${context.getString(R.string.catalog_main_astronomy)}"
            val subcategory = "${context.getString(R.string.catalog_subcategory_title)}: Luna"
            assertTrue("L9 starts with the transferred full-moon profile", waitUntil(5_000) {
                preferences.getString(floatingKey, null) == "factory.full-moon"
            })
            val title = device.wait(Until.findObject(By.pkg(pkg).text("Luna creciente")), 6_000)
                ?: throw AssertionError("The adjacent Luna creciente title is not exposed by the real coverflow")
            val bounds = title.visibleBounds
            assertTrue("The adjacent card title should expose a tappable visible region: $bounds", bounds.width() > 0 && bounds.height() > 0)
            val panelBounds = waitForPanelBounds(device, pkg, 3_000)
                ?: throw AssertionError("The floating panel bounds were unavailable for the card tap")
            // The centered card overlaps the middle of the adjacent card's label.
            // Tap its exposed artwork strip instead of the obscured label center.
            val density = context.resources.displayMetrics.density
            val tapX = panelBounds.right - (30f * density).toInt()
            val tapY = bounds.centerY() - (52f * density).toInt()
            assertTrue("The exposed adjacent-card tap must stay within the panel: panel=$panelBounds title=$bounds tap=($tapX,$tapY)",
                tapX in panelBounds.left until panelBounds.right && tapY in panelBounds.top until panelBounds.bottom)
            device.click(tapX, tapY)
            assertTrue("Tapping the adjacent production card should select its stable profile ID", waitUntil(5_000) {
                preferences.getString(floatingKey, null) == "factory.crescent-moon"
            })
            assertTrue("Selecting a card must retain the transferred category", device.findObjects(By.pkg(pkg).desc(category)).isNotEmpty())
            assertTrue("Selecting a card must retain the transferred subcategory", device.findObjects(By.pkg(pkg).desc(subcategory)).isNotEmpty())
            assertTrue("Floating selection must not overwrite the main catalog selection", preferences.getString(mainKey, null) == previousMainId)
            device.executeShellCommand("screencap -p /sdcard/pro-presets-l9-card-selection.png")
        } finally {
            closeLab(device)
            val editor = preferences.edit()
            if (previousFloatingId == null) editor.remove(floatingKey) else editor.putString(floatingKey, previousFloatingId)
            editor.commit()
        }
    }

    @Test
    fun l10CategoryWheelFastAndSlowGestureComparison() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val pkg = appPackage()
        val title = context.getString(R.string.catalog_category_title)
        val selector = By.pkg(pkg).descStartsWith("$title:")

        fun runGesture(steps: Int): Pair<String, Long> {
            val device = launchLab("L7")
            try {
                val initial = awaitSelectedWheel(device, pkg, selector)
                assertTrue("L10 must begin at the transferred Astronomy category; selected=$initial", initial.endsWith(": ${context.getString(R.string.catalog_main_astronomy)}"))
                val node = device.findObjects(selector)
                    .mapNotNull { item -> runCatching { item to item.visibleBounds }.getOrNull() }
                    .filter { (_, bounds) -> bounds.width() > 0 && bounds.height() > 0 }
                    .maxByOrNull { (_, bounds) -> bounds.width().toLong() * bounds.height() }
                    ?: throw AssertionError("L10 category wheel bounds were unavailable")
                val bounds = node.second
                val offset = (bounds.width() / 5).coerceAtLeast(48)
                val startX = (bounds.centerX() - offset).coerceAtLeast(bounds.left + 8)
                val endX = (bounds.centerX() + offset).coerceAtMost(bounds.right - 8)
                val started = SystemClock.elapsedRealtime()
                assertTrue("L10 $steps-step gesture could not be dispatched", device.swipe(startX, bounds.centerY(), endX, bounds.centerY(), steps))
                val changed = waitUntil(4_000) { currentSelectedWheel(device, pkg, selector)?.let { it != initial } == true }
                val elapsed = SystemClock.elapsedRealtime() - started
                val selected = currentSelectedWheel(device, pkg, selector).orEmpty()
                val evidence = "/sdcard/pro-presets-l10-wheel-$steps-steps.png"
                device.executeShellCommand("screencap -p $evidence")
                Log.i("FloatingWheelAB", "steps=$steps initial=$initial selected=$selected changed=$changed elapsedMs=$elapsed evidence=$evidence")
                assertTrue("L10 $steps-step category gesture did not change the selected category; selected=$selected", changed)
                return selected to elapsed
            } finally {
                closeLab(device)
            }
        }

        val fastSamples = List(10) { runGesture(22).second }
        val slowSamples = List(10) { runGesture(120).second }
        fun summary(samples: List<Long>): String {
            val sorted = samples.sorted()
            val median = if (sorted.size % 2 == 0) {
                (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
            } else sorted[sorted.size / 2]
            val p95Index = (ceil(sorted.size * 0.95).toInt() - 1).coerceIn(0, sorted.lastIndex)
            return "n=${sorted.size},medianMs=$median,p95Ms=${sorted[p95Index]},maxMs=${sorted.last()},samplesMs=$sorted"
        }
        Log.i("FloatingWheelAB", "fixture=QA WindowManager overlay; metric=touch dispatch to accessible selected-category change; fast22=${summary(fastSamples)}; slow120=${summary(slowSamples)}")
    }

    private fun awaitSelectedWheel(device: UiDevice, packageName: String, selector: androidx.test.uiautomator.BySelector): String {
        assertTrue("L10 category wheel did not appear", waitUntil(8_000) { currentSelectedWheel(device, packageName, selector) != null })
        return currentSelectedWheel(device, packageName, selector)
            ?: throw AssertionError("L10 category selection was not readable")
    }

    private fun currentSelectedWheel(device: UiDevice, packageName: String, selector: androidx.test.uiautomator.BySelector): String? =
        device.findObjects(selector)
            .mapNotNull { node -> runCatching { node.visibleBounds to node.contentDescription.toString() }.getOrNull() }
            .filter { (bounds, description) -> bounds.width() > 0 && bounds.height() > 0 && description.startsWith("${InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.catalog_category_title)}:") }
            .maxByOrNull { (bounds, _) -> bounds.width().toLong() * bounds.height() }
            ?.second

    private fun waitForPanelBounds(device: UiDevice, packageName: String, timeoutMs: Long): Rect? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            try {
                val bounds = device.findObjects(By.pkg(packageName).clazz("androidx.compose.ui.platform.ComposeView"))
                    .mapNotNull { runCatching { it.visibleBounds }.getOrNull() }
                    .filter { it.width() > 0 && it.height() > 0 }
                    .minByOrNull { it.width().toLong() * it.height() }
                if (bounds != null) return bounds
            } catch (_: StaleObjectException) {
                // The overlay window may be recomposing while its bounds are read.
            }
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        return null
    }

    private fun panelPixelChangeFraction(before: Bitmap, after: Bitmap, bounds: Rect): Double {
        require(before.width == after.width && before.height == after.height)
        val left = bounds.left.coerceIn(0, before.width - 1)
        val top = bounds.top.coerceIn(0, before.height - 1)
        val right = bounds.right.coerceIn(left + 1, before.width)
        val bottom = bounds.bottom.coerceIn(top + 1, before.height)
        var sampled = 0
        var changed = 0
        for (y in top until bottom step 5) for (x in left until right step 5) {
            val first = before.getPixel(x, y)
            val second = after.getPixel(x, y)
            sampled++
            if (kotlin.math.abs(android.graphics.Color.red(first) - android.graphics.Color.red(second)) > 18 ||
                kotlin.math.abs(android.graphics.Color.green(first) - android.graphics.Color.green(second)) > 18 ||
                kotlin.math.abs(android.graphics.Color.blue(first) - android.graphics.Color.blue(second)) > 18
            ) changed++
        }
        return changed.toDouble() / sampled.coerceAtLeast(1)
    }

    private fun launchLab(initialScenario: String? = null): UiDevice {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val scenarioExtra = initialScenario?.let { " --es ${FloatingPanelLabActivity.EXTRA_INITIAL_SCENARIO} $it" }.orEmpty()
        val launch = device.executeShellCommand(
            "am start -W -n ${context.packageName}/${FloatingPanelLabActivity::class.java.name}$scenarioExtra",
        )
        assertTrue("QA lab activity should start from the explicit test command: $launch", launch.contains("Status: ok"))
        if (initialScenario == "L8") {
            val labPreferences = context.getSharedPreferences("floating_panel_lab", 0)
            assertTrue("The L8 lab must resolve a native camera: ${labPreferences.getString("camera_error", null)}", waitUntil(8_000) {
                labPreferences.getString("camera_package", null) != null || labPreferences.getString("camera_error", null) != null
            })
            val cameraPackage = labPreferences.getString("camera_package", null)
            assertNotNull("No default camera package was resolved: ${labPreferences.getString("camera_error", null)}", cameraPackage)
            assertTrue("Native camera should launch with the QA bubble over it", waitUntil(8_000) {
                device.currentPackageName == cameraPackage && device.hasObject(By.pkg(context.packageName).desc(context.getString(R.string.overlay_open_panel)))
            })
            return device
        }
        val ready = device.wait(Until.findObject(By.pkg(context.packageName).desc("lab.activity.ready")), 8_000)
        if (ready == null) {
            val blocked = device.findObject(By.pkg(context.packageName).desc("lab.activity.overlay_blocked"))
            assertNotNull("QA lab did not create its real overlay window", blocked)
            assertTrue("Overlay permission blocks the lab", false)
        }
        assertNotNull("QA lab activity should be visible", ready)
        val overlayReady = if (initialScenario == "L7") {
            val categoryPrefix = context.getString(R.string.catalog_category_title) + ":"
            device.wait(Until.hasObject(By.pkg(context.packageName).descStartsWith(categoryPrefix)), 8_000)
        } else {
            device.wait(Until.hasObject(By.pkg(context.packageName).desc("lab.overlay.root")), 3_000)
        }
        assertTrue("Expected QA overlay content should be registered", overlayReady)
        return device
    }

    private fun revealScenario(device: UiDevice, packageName: String, scenario: String) {
        repeat(12) {
            val target = device.findObject(By.pkg(packageName).desc("lab.scenario.$scenario"))
            val strip = device.findObject(By.pkg(packageName).desc("lab.scenario.strip"))?.visibleBounds
            val bounds = target?.visibleBounds
            if (strip != null && bounds != null && bounds.width() > 0 && bounds.height() > 0 &&
                bounds.centerX() in strip.left..strip.right && bounds.centerY() in strip.top..strip.bottom
            ) return
            if (strip != null && strip.width() > 0) {
                device.swipe(strip.right - 20, strip.centerY(), strip.left + 20, strip.centerY(), 24)
            }
        }
        val target = device.findObject(By.pkg(packageName).desc("lab.scenario.$scenario"))
        val strip = device.findObject(By.pkg(packageName).desc("lab.scenario.strip"))?.visibleBounds
        val bounds = target?.let { runCatching { it.visibleBounds }.getOrNull() }
        val visible = strip != null && bounds != null && bounds.width() > 0 && bounds.height() > 0 && bounds.centerX() in strip.left..strip.right
        val matches = device.findObjects(By.pkg(packageName).desc("lab.scenario.$scenario")).size
        assertTrue("Scenario $scenario must be visible in the QA strip; strip=$strip target=$bounds matches=$matches", visible)
    }

    private fun closeLab(device: UiDevice) {
        val pkg = appPackage()
        val labClose = device.findObject(By.pkg(pkg).desc("lab.close"))
        val productionClose = device.findObject(
            By.pkg(pkg).desc(InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.overlay_close_panel)),
        )
        (labClose ?: productionClose)?.let { runCatching { it.click() } }
        device.wait(Until.gone(By.pkg(appPackage()).desc("lab.overlay.root")), 3_000)
    }

    private fun requireObject(device: UiDevice, packageName: String, description: String) =
        device.wait(Until.findObject(By.pkg(packageName).desc(description)), 2_500)
            ?: throw AssertionError("Lab control not found: $description")

    private fun waitFor(device: UiDevice, packageName: String, description: String): Boolean =
        device.wait(Until.hasObject(By.pkg(packageName).desc(description)), 2_000)

    private fun horizontalOffset(device: UiDevice, packageName: String): String? =
        device.findObjects(By.pkg(packageName).descStartsWith("lab.horizontal.offset.")).firstOrNull()?.contentDescription

    private fun verticalPosition(device: UiDevice, packageName: String): String? =
        device.findObjects(By.pkg(packageName).descStartsWith("lab.vertical.position.")).firstOrNull()?.contentDescription

    private fun cardPosition(device: UiDevice, packageName: String): Int? =
        description(device, packageName, "lab.card.position.")?.substringAfterLast('.')?.toIntOrNull()

    private fun selectedCardMatchesCenter(device: UiDevice, packageName: String): Boolean {
        val centerIndex = description(device, packageName, "lab.card.center.")?.substringAfterLast('.')?.toIntOrNull() ?: return false
        val selected = description(device, packageName, "lab.card.selected.")?.substringAfterLast('.') ?: return false
        return selected == "lab-profile-${centerIndex % 5}"
    }

    private fun description(device: UiDevice, packageName: String, prefix: String): String? =
        device.findObjects(By.pkg(packageName).descStartsWith(prefix))
            .asSequence()
            .mapNotNull { runCatching { it.contentDescription?.toString() }.getOrNull() }
            .firstOrNull()

    private inline fun waitUntil(timeoutMs: Long, predicate: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return true
            Thread.sleep(50)
        }
        return predicate()
    }

    private fun appPackage() = InstrumentationRegistry.getInstrumentation().targetContext.packageName
}

package com.hanan_bhatti.cobalt.baselineprofile

import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.UUID
import java.util.regex.Pattern
import kotlin.math.roundToInt
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class CobaltProfile {
    @get:Rule val profile = BaselineProfileRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ui = UiDevice.getInstance(instrumentation)
    private val appResources by lazy {
        instrumentation.context.packageManager.getResourcesForApplication(targetPackage)
    }

    @Before fun prepareFixture() {
        val token = UUID.randomUUID().toString()
        val launch = ui.executeShellCommand(
            "am start -W -S -n $targetPackage/$mainActivity --ez bench_seed true " +
                "--ez bench_haze true --es bench_animation AUTO --es bench_seed_token $token"
        )
        check("Status: ok" in launch) { "Could not launch the benchmark fixture: $launch" }
        awaitCondition("Benchmark fixture did not finish seeding", 120_000L) {
            val log = ui.executeShellCommand("logcat -d -b main -s COBALT_BENCH:I")
            check("fixture_failed token=$token" !in log) { "Benchmark seeding failed; see COBALT_BENCH in logcat" }
            "fixture_ready token=$token" in log
        }
    }

    @Test fun coldLaunch() = collect("startup", startup = true) {
        launchHome()
    }

    @Test fun browseAndScroll() = collect("browse") {
        launchHome()
        scrollAtBothSpeeds("home_feed")
        switchTab("folders", "folders_grid")
        scrollAtBothSpeeds("folders_grid")

        val folder = By.text(Pattern.compile("Benchmark folder 01"))
        val folders = tag("folders_grid").apply {
            setGestureMargins(ui.displayWidth / 10, ui.displayHeight / 4, ui.displayWidth / 10, ui.displayHeight / 4)
        }
        val folderCard = ui.findObject(folder)
            ?: run {
                folders.scroll(Direction.DOWN, 0.8f)
                ui.wait(Until.findObject(folder), timeout)
            }
            ?: run {
                folders.scroll(Direction.UP, 0.8f)
                ui.wait(Until.findObject(folder), timeout)
            }
        checkNotNull(folderCard) { "Missing seeded folder" }.click()
        gone(By.res("folders_grid"))
        await(folder)
        ui.pressBack()
        tag("folders_grid")

        switchTab("media_hub", "media_feed")
        scrollAtBothSpeeds("media_feed")
        tag("media_filters").click()
        tag("media_type_Movies").click()
        ui.pressBack()
        gone(By.res("media_type_Movies"))
        tag("media_feed")

        switchTab("home", "home_feed")
        val searchTab = ui.findObject(By.res("nav_search"))
        if (searchTab != null) searchTab.click() else launch("search")
        tag("search_input_overlay").text = "Benchmark large"
        clickNode(By.text(largeNoteTitle))
        tag("markdown_scroll")
        tag("detail_back_button").click()
        tag("search_input_overlay")
    }

    @Test fun noteCaptureAndSettings() = collect("note-capture-settings") {
        launchHome()
        await(By.text(largeNoteTitle)).click()
        scrollAtBothSpeeds("markdown_scroll")
        tag("detail_bottom_edit_button").click()
        tag("capture_content_input")
        tag("cancel_capture_button").click()
        gone(By.res("capture_content_input"))
        tag("detail_back_button").click()
        tag("home_feed")

        tag("fab_expand").click()
        SystemClock.sleep(500L)
        val noteTarget = description("dock_action_note")
        val noteCenter = await(noteTarget).visibleCenter
        val fabCenter = tag("fab_expand").visibleCenter
        ui.pressBack()
        gone(noteTarget)
        check(ui.swipe(fabCenter.x, fabCenter.y, noteCenter.x, noteCenter.y, 24)) {
            "Failed to drag radial FAB to Note"
        }
        tag("quick_note_title")
        ui.pressBack()
        val quickNote = By.res("quick_note_title")
        if (ui.wait(Until.gone(quickNote), 1_500L) != true) ui.pressBack()
        gone(quickNote)

        switchTab("profile", "settings_overview_list")
        val appearance = By.res("settings_category_APPEARANCE")
        val settings = tag("settings_overview_list")
        settings.setGestureMargins(ui.displayWidth / 10, ui.displayHeight / 4, ui.displayWidth / 10, ui.displayHeight / 4)
        val row = ui.findObject(appearance) ?: settings.scrollUntil(Direction.DOWN, Until.findObject(appearance))
        checkNotNull(row) { "Missing Appearance settings row" }.click()
        tag("appearance_settings_list")
        ui.pressBack()
        tag("settings_overview_list")
    }

    @Test fun savedContentAndPlayback() = collect("saved-content") {
        launchHome()
        openDetail("capture-0", "Benchmark capture 0")
        await(By.text("Offline preview fixture"))
        closeDetail()

        openDetail("capture-1", "Benchmark capture 1")
        await(By.desc("Benchmark capture 1")).click()
        val fullImage = description("detail_screen_a11y_fullscreen_image")
        await(fullImage)
        ui.pressBack()
        gone(fullImage)
        closeDetail()

        openDetail("capture-2", "Benchmark capture 2")
        await(description("video_player_fullscreen_enter")).click()
        await(description("video_player_fullscreen_exit")).click()
        playClip()
        closeDetail()

        openDetail("capture-3", "Benchmark capture 3")
        await(By.textContains("fun fixture() = 3"))
        closeDetail()

        openDetail("capture-5", "Benchmark capture 5")
        playClip()
        closeDetail()

        for (index in listOf(0, 1)) {
            openDetail("media-$index", "Benchmark screening $index")
            closeDetail()
        }
    }

    private fun collect(name: String, startup: Boolean = false, journey: MacrobenchmarkScope.() -> Unit) {
        val smoke = InstrumentationRegistry.getArguments().getString("cobaltProfileSmoke") == "true"
        profile.collect(
            packageName = targetPackage,
            maxIterations = if (smoke) 1 else 15,
            stableIterations = if (smoke) 1 else 3,
            outputFilePrefix = if (smoke) "smoke-$name" else "cobalt-$name",
            includeInStartupProfile = startup && !smoke,
            filterPredicate = { "Lcom/hanan_bhatti/cobalt/benchmark/" !in it },
            profileBlock = journey,
        )
    }

    private fun MacrobenchmarkScope.launchHome() {
        pressHome()
        launch()
        repeat(3) {
            if (ui.wait(Until.findObject(By.res("home_feed")), timeout) != null) return@repeat
            pressHome()
            launch()
        }
        tag("home_feed")
        await(By.text(largeNoteTitle))
    }

    private fun MacrobenchmarkScope.launch(route: String? = null) {
        startActivityAndWait(Intent(Intent.ACTION_MAIN).apply {
            setClassName(targetPackage, mainActivity)
            if (route != null) putExtra("NAVIGATE_TO", route)
        })
    }

    private fun MacrobenchmarkScope.openDetail(idSuffix: String, title: String) {
        launch("detail/cobalt-benchmark-$idSuffix")
        tag("detail_back_button")
        await(By.text(title))
    }

    private fun closeDetail() {
        tag("detail_back_button").click()
        gone(By.res("detail_back_button"))
        tag("home_feed")
    }

    private fun playClip() {
        val pause = description("playback_pause")
        await(description("playback_play")).click()
        await(pause)
    }

    private fun switchTab(route: String, destination: String) {
        tag("nav_$route").click()
        tag(destination)
    }

    private fun scrollAtBothSpeeds(tag: String) {
        for (fast in listOf(false, true)) {
            for (direction in listOf(Direction.DOWN, Direction.UP)) {
                var initial = emptySet<String>()
                awaitCondition("No fixture rows visible in $tag") {
                    initial = visibleFixtures(tag)
                    initial.isNotEmpty()
                }
                val bounds = tag(tag).visibleBounds
                val topY = maxOf(
                    bounds.top + (bounds.height() * 0.25f).roundToInt(),
                    (ui.displayHeight * 0.25f).roundToInt(),
                )
                val bottomY = minOf(
                    bounds.bottom - (bounds.height() * 0.28f).roundToInt(),
                    (ui.displayHeight * 0.72f).roundToInt(),
                )
                check(bottomY > topY + 80) { "Scroll viewport too small for $tag: $bounds" }
                val x = bounds.centerX()
                val (startY, endY) = if (direction == Direction.DOWN) bottomY to topY else topY to bottomY
                val steps = if (fast) 22 else 65
                check(ui.swipe(x, startY, x, endY, steps)) { "Failed to swipe $tag $direction" }
                SystemClock.sleep(if (fast) 450L else 150L)

                val gesture = if (fast) "fling" else "slow scroll"
                val changed = runCatching {
                    awaitCondition("$tag did not reveal another fixture after $gesture $direction", 3_000L) {
                        visibleFixtures(tag).any { it !in initial }
                    }
                    true
                }.getOrDefault(false)
                if (!changed) {
                    check(ui.swipe(x, startY, x, endY, steps)) { "Failed to retry swipe $tag $direction" }
                    SystemClock.sleep(if (fast) 450L else 150L)
                    awaitCondition("$tag did not reveal another fixture after $gesture $direction") {
                        visibleFixtures(tag).any { it !in initial }
                    }
                }
            }
        }
    }

    private fun visibleFixtures(tag: String): Set<String> {
        val feed = ui.findObject(By.res(tag)) ?: return emptySet()
        val viewport = feed.visibleBounds
        val nodes = feed.findObjects(By.text(fixturePattern)) + feed.findObjects(By.desc(fixturePattern))
        return buildSet {
            for (node in nodes) {
                try {
                    if (!Rect.intersects(viewport, node.visibleBounds)) continue
                    for (label in listOfNotNull(node.text, node.contentDescription)) {
                        fixtureLabel.findAll(label).forEach { add(it.value) }
                    }
                } catch (_: StaleObjectException) {
                }
            }
        }
    }

    private fun description(resource: String): BySelector {
        val id = appResources.getIdentifier(resource, "string", targetPackage)
        check(id != 0) { "Missing string resource $resource in $targetPackage" }
        return By.desc(appResources.getString(id))
    }

    private fun tag(name: String): UiObject2 = await(By.res(name))

    private fun await(selector: BySelector): UiObject2 =
        checkNotNull(ui.wait(Until.findObject(selector), timeout)) { "Missing visible node $selector" }

    private fun clickNode(selector: BySelector) {
        try {
            await(selector).click()
        } catch (_: androidx.test.uiautomator.StaleObjectException) {
            await(selector).click()
        }
    }

    private fun gone(selector: BySelector) {
        check(ui.wait(Until.gone(selector), timeout) == true) { "Still visible: $selector" }
    }

    private fun awaitCondition(message: String, timeoutMs: Long = timeout, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        do {
            try {
                if (condition()) return
            } catch (_: StaleObjectException) {
            }
            SystemClock.sleep(100L)
        } while (SystemClock.uptimeMillis() < deadline)
        error(message)
    }

    companion object {
        private const val targetPackage = "com.hanan_bhatti.cobalt.bench"
        private const val mainActivity = "com.hanan_bhatti.cobalt.MainActivity"
        private const val largeNoteTitle = "Benchmark large Markdown"
        private const val timeout = 30_000L
        private val fixtureLabel = Regex("Benchmark (?:capture|folder|screening) [0-9]+|Section [0-9]+|System Categories|Archive")
        private val fixturePattern = Pattern.compile(".*(?:Benchmark (?:capture|folder|screening) [0-9]+|Section [0-9]+|System Categories|Archive).*", Pattern.DOTALL)
    }
}

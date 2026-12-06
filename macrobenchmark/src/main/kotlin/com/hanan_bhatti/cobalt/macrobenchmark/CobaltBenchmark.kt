package com.hanan_bhatti.cobalt.macrobenchmark

import android.content.Intent
import android.graphics.Point
import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class CobaltBenchmark(private val profile: Profile) {
    enum class Profile { NONE, BASELINE }

    @get:Rule val benchmark = MacrobenchmarkRule()

    private val compilation
        get() = when (profile) {
            Profile.NONE -> CompilationMode.None()
            Profile.BASELINE -> CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require)
        }

    @Test fun coldStart() = startup(StartupMode.COLD)
    @Test fun warmStart() = startup(StartupMode.WARM)

    @Test fun homeFling() = homeFling(haze = true)
    @Test fun homeFlingHazeOff() = homeFling(haze = false)

    @Test fun foldersScroll() = frames(route = "folders", ready = "folders_grid") {
        scrollBothWays("folders_grid")
    }

    @Test fun mediaScrollWithFilters() = frames(route = "media_hub", ready = "media_feed") {
        device.tag("media_filters").click()
        device.tag("media_type_Movies").click()
        device.pressBack()
        check(device.wait(Until.gone(By.res("media_type_Movies")), timeout))
        scrollBothWays("media_feed")
    }

    @Test fun markdownScroll() = frames(route = "detail/$largeNoteId", ready = "markdown_scroll") {
        scrollBothWays("markdown_scroll")
    }

    @Test fun largeNoteEditor() = frames(route = "detail/$largeNoteId", ready = "markdown_scroll") {
        device.tag("detail_bottom_edit_button").click()
        device.tag("capture_content_input")
        settle()
        device.tag("cancel_capture_button").click()
        device.tag("markdown_scroll")
        settle()
    }

    @Test fun fabHoldAndSwipe() = fabHoldAndSwipe(haze = true)
    @Test fun fabHoldAndSwipeHazeOff() = fabHoldAndSwipe(haze = false)

    @Test fun navigationAndDetail() = frames {
        device.tag("nav_folders").click()
        device.tag("folders_grid")
        settle()
        device.tag("nav_media_hub").click()
        device.tag("media_feed")
        settle()
        device.tag("nav_home").click()
        device.tag("home_feed")
        settle()
        checkNotNull(device.wait(Until.findObject(By.text(largeNoteTitle)), timeout)).click()
        device.tag("markdown_scroll")
        settle()
        device.tag("detail_back_button").click()
        device.tag("home_feed")
        settle()
    }

    @Test fun settingsNavigation() = frames(route = "settings", ready = "settings_overview_list") {
        val list = device.tag("settings_overview_list")
        val appearance = By.res("settings_category_APPEARANCE")
        list.setGestureMargin(device.displayWidth / 10)
        val row = device.findObject(appearance) ?: list.scrollUntil(Direction.DOWN, Until.findObject(appearance))
        checkNotNull(row) { "Missing Appearance settings row" }.click()
        check(device.wait(Until.gone(By.res("settings_overview_list")), timeout))
        settle()
        device.pressBack()
        device.tag("settings_overview_list")
        settle()
    }

    private fun startup(mode: StartupMode) = benchmark.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
        compilationMode = compilation,
        startupMode = mode,
        iterations = iterations,
        setupBlock = { pressHome() },
    ) {
        launch()
        device.tag("home_feed")
        settle()
    }

    private fun homeFling(haze: Boolean) = frames(haze = haze) {
        val feed = device.tag("home_feed")
        feed.setGestureMargins(device.displayWidth / 8, device.displayHeight / 4, device.displayWidth / 8, device.displayHeight / 4)
        feed.fling(Direction.DOWN)
        settle()
        device.tag("home_feed").apply {
            setGestureMargins(device.displayWidth / 8, device.displayHeight / 4, device.displayWidth / 8, device.displayHeight / 4)
        }.fling(Direction.UP)
        settle()
    }

    private fun fabHoldAndSwipe(haze: Boolean) = frames(haze = haze) {
        val center = device.tag("fab_expand").visibleCenter
        val travel = device.displayWidth / 12
        // The first stationary segment lasts beyond the long-press timeout.
        val points = arrayOf(center, center, Point(center.x - travel, center.y - travel), center)
        check(device.swipe(points, 125)) { "Failed to inject the radial FAB gesture" }
        settle()
    }

    private fun frames(
        route: String? = null,
        ready: String = "home_feed",
        haze: Boolean = true,
        action: MacrobenchmarkScope.() -> Unit,
    ) = benchmark.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilation,
        iterations = iterations,
        setupBlock = {
            pressHome()
            launch(route, haze, resetTask = true)
            device.tag(ready)
            settle()
        },
        measureBlock = action,
    )

    private fun MacrobenchmarkScope.launch(route: String? = null, haze: Boolean = true, resetTask: Boolean = false) {
        startActivityAndWait(Intent(Intent.ACTION_MAIN).apply {
            setClassName(targetPackage, "com.hanan_bhatti.cobalt.MainActivity")
            if (resetTask) addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra("bench_haze", haze)
            putExtra("bench_animation", "AUTO")
            if (route != null) putExtra("NAVIGATE_TO", route)
        })
    }

    private fun MacrobenchmarkScope.scrollBothWays(tag: String) {
        device.tag(tag).apply {
            setGestureMargins(device.displayWidth / 10, device.displayHeight / 4, device.displayWidth / 10, device.displayHeight / 4)
        }.scroll(Direction.DOWN, 0.85f)
        settle()
        device.tag(tag).apply {
            setGestureMargins(device.displayWidth / 10, device.displayHeight / 4, device.displayWidth / 10, device.displayHeight / 4)
        }.scroll(Direction.UP, 0.85f)
        settle()
    }

    private fun UiDevice.tag(tag: String): UiObject2 =
        checkNotNull(wait(Until.findObject(By.res(tag)), timeout)) { "Missing UI node $tag" }

    private fun settle() = SystemClock.sleep(450)

    companion object {
        private const val targetPackage = "com.hanan_bhatti.cobalt.bench"
        private const val largeNoteId = "cobalt-benchmark-large-note"
        private const val largeNoteTitle = "Benchmark large Markdown"
        private const val iterations = 8
        private const val timeout = 20_000L

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun profiles(): List<Profile> = Profile.entries
    }
}

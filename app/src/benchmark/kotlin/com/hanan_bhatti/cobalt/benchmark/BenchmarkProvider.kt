package com.hanan_bhatti.cobalt.benchmark

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.metrics.performance.FrameData
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import com.hanan_bhatti.cobalt.CobaltSideDockService
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class BenchmarkProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return false
        check(app.packageName == "com.hanan_bhatti.cobalt.bench")
        app.registerActivityLifecycleCallbacks(BenchmarkLifecycle())
        CobaltSideDockService.onDockWindowShown = { window ->
            val decor = window.decorView
            PerformanceMetricsState.getHolderForHierarchy(decor).state?.putState("screen", "side_dock")
            val tracker = JankStats.createAndTrack(window) { frame -> logJank(frame, "side_dock") }
            decor.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(view: View) = Unit
                override fun onViewDetachedFromWindow(view: View) {
                    tracker.isTrackingEnabled = false
                    view.removeOnAttachStateChangeListener(this)
                }
            })
        }
        return true
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0
}

private class BenchmarkLifecycle : Application.ActivityLifecycleCallbacks {
    private val monitors = mutableMapOf<MainActivity, BenchmarkWindow>()
    private var seeding = false

    override fun onActivityPreCreated(activity: Activity, state: Bundle?) {
        if (activity is MainActivity) applyOverrides(activity, activity.intent)
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) {
        if (activity !is MainActivity) return
        if (Build.VERSION.SDK_INT < 29) applyOverrides(activity, activity.intent)
        monitors[activity] = BenchmarkWindow(activity)
        activity.addOnNewIntentListener { intent ->
            applyOverrides(activity, intent)
            seedIfRequested(activity, intent)
        }
        seedIfRequested(activity, activity.intent)
    }

    private fun applyOverrides(activity: MainActivity, intent: Intent?) {
        if (intent == null) return
        if (intent.hasExtra("bench_haze")) {
            SettingsRepository(activity.applicationContext).setForceDisableBlur(
                !intent.getBooleanExtra("bench_haze", true)
            )
        }
        intent.getStringExtra("bench_animation")?.let { name ->
            val mode = checkNotNull(PerformanceModePreference.entries.firstOrNull { it.name == name }) {
                "Unknown benchmark animation profile: $name"
            }
            SettingsRepository(activity.applicationContext).setPerformanceMode(mode)
        }
    }

    private fun seedIfRequested(activity: MainActivity, intent: Intent?) {
        if (intent?.getBooleanExtra("bench_seed", false) != true || seeding) return
        val request = intent.getStringExtra("bench_seed_token")
            ?.takeIf { it.length == 36 && it.all { char -> char in '0'..'9' || char in 'a'..'f' || char == '-' } }
            ?.let { " token=$it" }.orEmpty()
        seeding = true
        activity.lifecycleScope.launch {
            try {
                BenchmarkFixtures.seed(activity.applicationContext)
                Log.i("COBALT_BENCH", "fixture_ready$request")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("COBALT_BENCH", "fixture_failed$request", failure)
            } finally {
                seeding = false
            }
        }
    }

    override fun onActivityResumed(activity: Activity) {
        if (Build.VERSION.SDK_INT < 29) monitors[activity]?.resume()
    }

    override fun onActivityPostResumed(activity: Activity) {
        monitors[activity]?.resume()
    }

    override fun onActivityPaused(activity: Activity) {
        monitors[activity]?.pause()
    }

    override fun onActivityDestroyed(activity: Activity) {
        monitors.remove(activity)
    }

    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
}

private class BenchmarkWindow(private val activity: MainActivity) : DisplayManager.DisplayListener {
    private val decor = activity.window.decorView
    private val displayManager = activity.getSystemService(DisplayManager::class.java)
    private val preferences = activity.getSharedPreferences("benchmark_display", Activity.MODE_PRIVATE)
    private var highRefreshRate by mutableStateOf(preferences.getBoolean("high_refresh_rate", true))
    private val metrics = PerformanceMetricsState.getHolderForHierarchy(decor)
    private val jankStats = JankStats.createAndTrack(activity.window) { frame ->
        logJank(frame, "startup")
    }

    init {
        activity.onScreenChanged = { route -> metrics.state?.putState("screen", route) }
        activity.experimentalPerformanceSettings = {
            Text("Experimental")
            ListItem(
                headlineContent = { Text("High refresh rate") },
                trailingContent = {
                    Switch(
                        checked = highRefreshRate,
                        onCheckedChange = { enabled ->
                            highRefreshRate = enabled
                            preferences.edit().putBoolean("high_refresh_rate", enabled).apply()
                            requestRefreshRate()
                        },
                    )
                },
            )
        }
    }

    fun resume() {
        jankStats.isTrackingEnabled = true
        displayManager.registerDisplayListener(this, Handler(Looper.getMainLooper()))
        requestRefreshRate()
        logRefreshRate()
    }

    fun pause() {
        jankStats.isTrackingEnabled = false
        displayManager.unregisterDisplayListener(this)
    }

    private fun requestRefreshRate() {
        if (Build.VERSION.SDK_INT < 30) return
        val display = activity.display ?: return
        val current = display.mode
        val highest = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return

        activity.window.attributes = activity.window.attributes.apply {
            preferredDisplayModeId = if (highRefreshRate) highest.modeId else 0
            preferredRefreshRate = 0f
        }
        if (Build.VERSION.SDK_INT >= 35) {
            decor.setRequestedFrameRate(if (highRefreshRate) highest.refreshRate else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT)
        }
    }

    private fun logRefreshRate() {
        val display = decor.display ?: return
        Log.i("COBALT_BENCH", "refreshHz=${display.refreshRate} modeHz=${display.mode.refreshRate}")
    }

    override fun onDisplayChanged(displayId: Int) {
        if (decor.display?.displayId == displayId) logRefreshRate()
    }

    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) = Unit
}

private fun logJank(frame: FrameData, fallbackScreen: String) {
    if (!frame.isJank) return
    val screen = frame.states.firstOrNull { it.key == "screen" }?.value ?: fallbackScreen
    Log.d("COBALT_JANK", "screen=$screen durationNs=${frame.frameDurationUiNanos} jank=${frame.isJank}")
}

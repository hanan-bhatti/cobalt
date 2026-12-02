/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.core.performance

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.WindowManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.function.Consumer

/**
 * Collects static hardware capabilities and live battery, power-saver, thermal,
 * cross-window blur, and system animation scale telemetry.
 */
class DeviceTelemetryCollector(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    val hardware: HardwareCapabilities = classifyHardware(appContext)

    private val _telemetry = MutableStateFlow(readInitialTelemetry())
    val telemetry: StateFlow<LiveDeviceTelemetry> = _telemetry.asStateFlow()

    private var lastHeadroomPollMs = 0L
    private var started = false
    private var thermalListener: Any? = null
    private var crossWindowBlurListener: Consumer<Boolean>? = null

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    _telemetry.update { it.copy(isPowerSaveMode = powerManager?.isPowerSaveMode == true) }
                }
                Intent.ACTION_BATTERY_CHANGED -> updateFromBatteryIntent(intent)
                Intent.ACTION_BATTERY_LOW -> {
                    _telemetry.update { it.copy(batteryPercent = it.batteryPercent.coerceAtMost(15)) }
                }
            }
        }
    }

    private val animatorScaleObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            val scale = readAnimatorScale()
            _telemetry.update { it.copy(systemAnimatorScale = scale) }
        }
    }

    @Synchronized
    fun start() {
        if (started) return
        started = true

        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                powerReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }

        runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                animatorScaleObserver
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            val listener = PowerManager.OnThermalStatusChangedListener { status ->
                _telemetry.update { it.copy(thermalStatus = status) }
            }
            thermalListener = listener
            runCatching { powerManager?.addThermalStatusListener(appContext.mainExecutor, listener) }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager != null) {
            val listener = Consumer<Boolean> { enabled ->
                _telemetry.update { it.copy(crossWindowBlurEnabled = enabled) }
            }
            crossWindowBlurListener = listener
            runCatching { windowManager?.addCrossWindowBlurEnabledListener(appContext.mainExecutor, listener) }
        }
    }

    fun updateFrameMetrics(jankRatePercent: Float, sampledFrames: Int, jankyFrames: Int, severeCount: Int) {
        pollHeadroomIfDue()
        _telemetry.update {
            it.copy(
                jankRatePercent = jankRatePercent,
                recentSampledFrames = sampledFrames,
                recentJankyFrames = jankyFrames,
                severeJankCount = severeCount
            )
        }
    }

    fun refreshNow() {
        val batteryIntent = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.getOrNull()
        if (batteryIntent != null) {
            updateFromBatteryIntent(batteryIntent)
        }
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: -1 }.getOrDefault(-1)
        } else {
            -1
        }
        val crossBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { windowManager?.isCrossWindowBlurEnabled ?: false }.getOrDefault(false)
        } else {
            false
        }
        pollHeadroomIfDue(force = true)
        _telemetry.update {
            it.copy(
                isPowerSaveMode = powerManager?.isPowerSaveMode == true,
                thermalStatus = thermal,
                crossWindowBlurEnabled = crossBlur,
                systemAnimatorScale = readAnimatorScale()
            )
        }
    }

    private fun pollHeadroomIfDue(force: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || powerManager == null) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastHeadroomPollMs < 12_000L) return
        lastHeadroomPollMs = now
        val headroom = runCatching { powerManager?.getThermalHeadroom(10) }.getOrNull()
        if (headroom != null && !headroom.isNaN() && headroom >= 0f) {
            _telemetry.update { it.copy(thermalHeadroom = headroom) }
        }
    }

    private fun updateFromBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300)
        val tempC = (tempTenths / 10f).coerceIn(-10f, 95f)
        _telemetry.update {
            it.copy(
                batteryPercent = pct,
                isCharging = plugged != 0,
                batteryTempCelsius = tempC
            )
        }
    }

    private fun readInitialTelemetry(): LiveDeviceTelemetry {
        val batteryIntent = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: -1 }.getOrDefault(-1)
        } else {
            -1
        }
        val crossBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { windowManager?.isCrossWindowBlurEnabled ?: false }.getOrDefault(false)
        } else {
            false
        }
        return LiveDeviceTelemetry(
            isPowerSaveMode = powerManager?.isPowerSaveMode == true,
            batteryPercent = pct,
            isCharging = plugged != 0,
            batteryTempCelsius = (tempTenths / 10f).coerceIn(-10f, 95f),
            thermalStatus = thermal,
            thermalHeadroom = null,
            crossWindowBlurEnabled = crossBlur,
            systemAnimatorScale = readAnimatorScale()
        )
    }

    private fun readAnimatorScale(): Float = runCatching {
        Settings.Global.getFloat(appContext.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)

    companion object {
        fun classifyHardware(context: Context): HardwareCapabilities {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            val totalMemBytes = if (activityManager != null) {
                activityManager.getMemoryInfo(memInfo)
                memInfo.totalMem
            } else {
                0L
            }
            val totalRamMb = totalMemBytes / (1024L * 1024L)
            val isLowRam = activityManager?.isLowRamDevice ?: true
            val memoryClass = activityManager?.memoryClass ?: 128
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val mpc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.VERSION.MEDIA_PERFORMANCE_CLASS
            } else {
                0
            }
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val refreshRate = runCatching {
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate
            }.getOrNull()?.coerceIn(48f, 240f) ?: 60f

            val tier = when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S || isLowRam || totalMemBytes < 3_000_000_000L || cores < 4 ->
                    HardwareTier.LOW
                mpc >= Build.VERSION_CODES.S || totalMemBytes >= 7_000_000_000L ->
                    HardwareTier.HIGH
                else ->
                    HardwareTier.MID
            }
            return HardwareCapabilities(
                hardwareTier = tier,
                sdkInt = Build.VERSION.SDK_INT,
                totalRamMb = totalRamMb,
                memoryClassMb = memoryClass,
                cpuCores = cores,
                isLowRamDevice = isLowRam,
                mediaPerformanceClass = mpc,
                displayRefreshRateHz = refreshRate
            )
        }
    }
}

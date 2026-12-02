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

import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi
import java.lang.ref.WeakReference

/**
 * Lightweight zero-dependency frame drop monitor built on Android's native
 * [Window.OnFrameMetricsAvailableListener] (API 24+).
 *
 * Uses a 60-frame sliding ring buffer on a dedicated background handler thread and
 * skips initial window warmup frames so cold-start layout passes don't falsely throttle UI.
 */
class FrameJankMonitor(
    private val onSnapshot: (jankRatePercent: Float, sampledFrames: Int, jankyFrames: Int, severeCount: Int) -> Unit
) {
    companion object {
        private const val WINDOW_SIZE = 60
        private const val WARMUP_MS = 1_500L
        private const val EMIT_INTERVAL_MS = 500L
    }

    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null
    private var attachedWindowRef: WeakReference<Window>? = null
    private var attachedAtMs: Long = 0L
    private var lastEmitMs: Long = 0L

    private val jankRing = BooleanArray(WINDOW_SIZE)
    private val severeRing = BooleanArray(WINDOW_SIZE)
    private var ringIndex = 0
    private var sampleCount = 0
    private var jankCount = 0
    private var severeCount = 0

    @RequiresApi(Build.VERSION_CODES.N)
    private val listener = Window.OnFrameMetricsAvailableListener { window, frameMetrics, _ ->
        val now = SystemClock.elapsedRealtime()
        if (now - attachedAtMs < WARMUP_MS) return@OnFrameMetricsAvailableListener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            frameMetrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L
        ) {
            return@OnFrameMetricsAvailableListener
        }

        val totalNs = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
        if (totalNs <= 0L) return@OnFrameMetricsAvailableListener

        val refreshHz = resolveRefreshRate(window)
        val vsyncBudgetNs = (1_000_000_000.0 / refreshHz).toLong()
        val systemDeadlineNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            frameMetrics.getMetric(FrameMetrics.DEADLINE).takeIf { it > 0L } ?: vsyncBudgetNs
        } else {
            vsyncBudgetNs
        }
        // Floor at 60fps (16.67ms) + 4ms tolerance so dynamic 90/120Hz display mode switches
        // or minor ColorOS/OEM sync jitter don't falsely classify normal 60fps frames as jank.
        val effectiveBudgetNs = maxOf(systemDeadlineNs, 16_666_667L)
        val isJanky = totalNs > effectiveBudgetNs + 4_000_000L
        val isSevere = totalNs > effectiveBudgetNs * 2L

        if (sampleCount == WINDOW_SIZE) {
            if (jankRing[ringIndex]) jankCount--
            if (severeRing[ringIndex]) severeCount--
        } else {
            sampleCount++
        }

        jankRing[ringIndex] = isJanky
        severeRing[ringIndex] = isSevere
        if (isJanky) jankCount++
        if (isSevere) severeCount++
        ringIndex = (ringIndex + 1) % WINDOW_SIZE

        if (now - lastEmitMs >= EMIT_INTERVAL_MS || (sampleCount >= 20 && isSevere)) {
            lastEmitMs = now
            val rate = if (sampleCount > 0) (jankCount.toFloat() / sampleCount.toFloat()) * 100f else 0f
            onSnapshot(rate, sampleCount, jankCount, severeCount)
        }
    }

    @Synchronized
    fun attach(window: Window) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        if (attachedWindowRef?.get() === window) return
        detachCurrent()
        ensureThread()
        resetWindow()
        attachedAtMs = SystemClock.elapsedRealtime()
        attachedWindowRef = WeakReference(window)
        runCatching {
            window.addOnFrameMetricsAvailableListener(listener, handler!!)
        }
    }

    @Synchronized
    fun detach(window: Window) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        if (attachedWindowRef?.get() === window) {
            detachCurrent()
        }
    }

    @Synchronized
    private fun detachCurrent() {
        val current = attachedWindowRef?.get()
        attachedWindowRef = null
        if (current != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { current.removeOnFrameMetricsAvailableListener(listener) }
        }
    }

    private fun ensureThread() {
        if (handlerThread?.isAlive == true && handler != null) return
        val thread = HandlerThread("CobaltFrameMetrics").apply { start() }
        handlerThread = thread
        handler = Handler(thread.looper)
    }

    private fun resetWindow() {
        jankRing.fill(false)
        severeRing.fill(false)
        ringIndex = 0
        sampleCount = 0
        jankCount = 0
        severeCount = 0
    }

    private fun resolveRefreshRate(window: Window): Float {
        val raw = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.decorView.display?.refreshRate ?: window.context.display.refreshRate
            } else {
                @Suppress("DEPRECATION")
                window.windowManager.defaultDisplay?.refreshRate
            }
        }.getOrNull() ?: 60f
        return raw.coerceIn(48f, 240f)
    }
}

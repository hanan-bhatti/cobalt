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
import android.content.Context
import android.os.Build

/**
 * ponytail: simple utility to determine device performance class.
 * Checks API version, low RAM flag, and total RAM to decide if blur is supported.
 */
object DevicePerformance {
    fun isDeviceCapableOfBlur(context: Context): Boolean {
        return com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(context).hardware.supportsGpuBlur
    }

    fun shouldUseBlur(context: Context): Boolean {
        val prefs = context.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE)
        if (prefs.getBoolean("force_disable_blur", false)) {
            return false
        }
        return com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(context).profile.value.blurAllowed
    }

    fun getDeviceType(context: Context): String {
        val metrics = context.resources.displayMetrics
        val widthDp = metrics.widthPixels / metrics.density
        val heightDp = metrics.heightPixels / metrics.density
        val smallestWidthDp = minOf(widthDp, heightDp)
        return if (smallestWidthDp >= 600) "TABLET" else "MOBILE"
    }
}

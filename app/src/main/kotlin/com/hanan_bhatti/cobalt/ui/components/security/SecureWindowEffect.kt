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

package com.hanan_bhatti.cobalt.ui.components.security

import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.hanan_bhatti.cobalt.security.BiometricHelper.findFragmentActivity
import java.util.WeakHashMap

private val secureWindowRefCounts = WeakHashMap<Window, Pair<Int, Boolean>>()

/**
 * Reference-counted FLAG_SECURE guard for sensitive screens (lock overlay, PIN setup,
 * locked/hidden item details, and revealed hidden items). Restores the window's prior
 * FLAG_SECURE state once all active guards leave composition so the user's global
 * screen-security preference is preserved.
 */
@Composable
fun SecureWindowEffect(enabled: Boolean = true) {
    if (!enabled) return
    val view = LocalView.current
    val context = LocalContext.current
    val window = (view.parent as? DialogWindowProvider)?.window
        ?: context.findFragmentActivity()?.window
        ?: return

    DisposableEffect(window) {
        val prior = secureWindowRefCounts[window]
        val wasSecure = prior?.second
            ?: (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        secureWindowRefCounts[window] = ((prior?.first ?: 0) + 1) to wasSecure
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            val current = secureWindowRefCounts[window] ?: return@onDispose
            if (current.first <= 1) {
                secureWindowRefCounts.remove(window)
                if (!current.second) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            } else {
                secureWindowRefCounts[window] = (current.first - 1) to current.second
            }
        }
    }
}

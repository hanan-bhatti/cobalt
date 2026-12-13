package com.hanan_bhatti.cobalt.util

import com.hanan_bhatti.cobalt.BuildConfig

/** Development capabilities are unavailable in distributed release builds. */
object AppFeatureFlags {
    val webCompanion: Boolean = BuildConfig.DEBUG && BuildConfig.WEB_COMPANION_ENABLED
    const val exploreTips: Boolean = false
    const val whatsNew: Boolean = false
}

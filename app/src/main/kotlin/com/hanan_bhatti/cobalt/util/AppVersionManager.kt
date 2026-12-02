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

package com.hanan_bhatti.cobalt.util

import android.content.Context
import com.hanan_bhatti.cobalt.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hanan_bhatti.cobalt.ui.components.common.labelResource

/**
 * Result model for real-time online update checks against GitHub releases.
 */
sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val latestVersionName: String,
        val releaseName: String = "",
        val releaseDate: String = "",
        val releaseUrl: String = "",
        val releaseNotes: String = "",
        val apkDownloadUrl: String? = null,
        val apkSizeBytes: Long? = null,
        val apkAssets: List<ReleaseApk> = emptyList()
    ) : UpdateCheckResult()

    data class UpToDate(val latestVersionName: String = "") : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Supported release tags/channels with curated, high-contrast M3 colors.
 */
enum class AppVersionTag(
    val label: String,
    @param:androidx.annotation.StringRes val labelResource: Int
) {
    ALPHA("ALPHA", R.string.release_channel_alpha),
    BETA("BETA", R.string.release_channel_beta),
    NIGHTLY("NIGHTLY", R.string.release_channel_nightly),
    RC("RC", R.string.release_channel_rc),
    STABLE("STABLE", R.string.release_channel_stable),
    DEV("DEV", R.string.release_channel_dev);

    @Composable
    fun containerColor(): Color {
        val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
        return if (isDark) {
            when (this) {
                ALPHA -> Color(0xFF421226)
                BETA -> Color(0xFF3E2209)
                NIGHTLY -> Color(0xFF281B45)
                RC -> Color(0xFF0E3338)
                STABLE -> Color(0xFF12361A)
                DEV -> Color(0xFF3B2D0C)
            }
        } else {
            when (this) {
                ALPHA -> Color(0xFFFCE4EC)
                BETA -> Color(0xFFFFF3E0)
                NIGHTLY -> Color(0xFFEDE7F6)
                RC -> Color(0xFFE0F7FA)
                STABLE -> Color(0xFFE8F5E9)
                DEV -> Color(0xFFFFF8E1)
            }
        }
    }

    @Composable
    fun contentColor(): Color {
        val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
        return if (isDark) {
            when (this) {
                ALPHA -> Color(0xFFF48FB1)
                BETA -> Color(0xFFFFB74D)
                NIGHTLY -> Color(0xFFB39DDB)
                RC -> Color(0xFF80DEEA)
                STABLE -> Color(0xFF81C784)
                DEV -> Color(0xFFFFD54F)
            }
        } else {
            when (this) {
                ALPHA -> Color(0xFFC2185B)
                BETA -> Color(0xFFE65100)
                NIGHTLY -> Color(0xFF512DA8)
                RC -> Color(0xFF00796B)
                STABLE -> Color(0xFF2E7D32)
                DEV -> Color(0xFFF57F17)
            }
        }
    }
}

/**
 * Data model for an app release note entry.
 */
data class ReleaseNote(
    val versionName: String,
    val versionCode: Int = 0,
    val releaseDate: String = "",
    val tag: AppVersionTag = AppVersionTag.STABLE,
    val isCurrent: Boolean = false,
    val isLatest: Boolean = false,
    val highlights: List<String> = emptyList(),
    val highlightResources: List<Int> = emptyList(),
    val features: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val bugFixes: List<String> = emptyList(),
    val markdownContent: String = "",
    val downloadUrl: String? = null,
    val downloadSizeBytes: Long? = null,
    val apkAssets: List<ReleaseApk> = emptyList()
)

/**
 * Central manager for App Version information and update checks.
 * Integrates directly with dynamic GitHub releases and CHANGELOG.md.
 */
object AppVersionManager {

    fun parseVersionTag(versionName: String = com.hanan_bhatti.cobalt.BuildConfig.VERSION_NAME): AppVersionTag {
        val lower = versionName.lowercase()
        return when {
            lower.contains("alpha") -> AppVersionTag.ALPHA
            lower.contains("beta") -> AppVersionTag.BETA
            lower.contains("nightly") -> AppVersionTag.NIGHTLY
            lower.contains("rc") -> AppVersionTag.RC
            lower.contains("dev") -> AppVersionTag.DEV
            else -> AppVersionTag.STABLE
        }
    }

    val currentTag: AppVersionTag
        get() = parseVersionTag(com.hanan_bhatti.cobalt.BuildConfig.VERSION_NAME)

    val currentVersionName: String
        get() = com.hanan_bhatti.cobalt.BuildConfig.VERSION_NAME

    val currentVersionCode: Int
        get() = com.hanan_bhatti.cobalt.BuildConfig.VERSION_CODE

    val releaseHistory: List<ReleaseNote> = listOf(
        ReleaseNote(
            versionName = currentVersionName,
            versionCode = currentVersionCode,
            releaseDate = "2026-11-11",
            tag = currentTag,
            isCurrent = true,
            isLatest = true,
            highlightResources = listOf(
                R.string.release_bundled_highlight_1,
                R.string.release_bundled_highlight_2,
                R.string.release_bundled_highlight_3,
                R.string.release_bundled_highlight_4
            )
        )
    )

    fun getLatestRelease(): ReleaseNote = releaseHistory.first()

    fun isUpdateAvailable(): Boolean = false

    /**
     * Performs a real HTTP network query against GitHub Releases API to check for updates.
     */
    suspend fun checkOnlineUpdates(context: Context): UpdateCheckResult {
        val feed = GitHubReleaseRepository.load(context, allowNetwork = true, forceRefresh = true)
        if (feed.error != null) return UpdateCheckResult.Error(feed.error.localizedMessage(context))
        val latest = feed.releases.firstOrNull()
            ?: return UpdateCheckResult.Error(context.getString(R.string.release_no_stable_releases))
        if (compareStableVersions(latest.version, currentVersionName) <= 0) return UpdateCheckResult.UpToDate(currentVersionName)
        val single = latest.apks.singleOrNull()
        return UpdateCheckResult.UpdateAvailable(
            latestVersionName = latest.version, releaseName = latest.name,
            releaseDate = latest.publishedAt.substringBefore('T'), releaseUrl = latest.htmlUrl,
            releaseNotes = latest.notes, apkDownloadUrl = single?.url, apkSizeBytes = single?.sizeBytes,
            apkAssets = latest.apks
        )
    }

    /**
     * Compares remote and local version strings to check if remote is newer.
     */
    fun isVersionNewer(remoteVersion: String, localVersion: String): Boolean {
        val cleanRemote = remoteVersion.removePrefix("v").trim()
        val cleanLocal = localVersion.removePrefix("v").trim()
        if (cleanRemote == cleanLocal) return false

        val remoteParts = cleanRemote.split("-", ".").mapNotNull { it.filter { char -> char.isDigit() }.toIntOrNull() }
        val localParts = cleanLocal.split("-", ".").mapNotNull { it.filter { char -> char.isDigit() }.toIntOrNull() }

        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}

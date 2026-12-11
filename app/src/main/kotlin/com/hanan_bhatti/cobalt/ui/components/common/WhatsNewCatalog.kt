/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * Central release-scoped catalog for "What's New" explore-after-update callouts.
 * Update only this file for each new release.
 */

package com.hanan_bhatti.cobalt.ui.components.common

data class WhatsNewEntry(
    val key: String,
    val eyebrow: String,
    val title: String,
    val body: String,
    val demo: WhatsNewDemo,
    val requiresBlurSupport: Boolean = false
)

object WhatsNewCatalog {
    const val SCREEN_HOME = "home"
    const val SCREEN_SEARCH = "search"
    const val SCREEN_FOLDERS = "folders"
    const val SCREEN_SIDEDOCK = "sidedock"
    const val SCREEN_BLUR = "blur"

    private val entries: Map<String, WhatsNewEntry> = mapOf(
        SCREEN_HOME to WhatsNewEntry(
            key = "whats_new_home",
            eyebrow = "WHAT'S NEW · HOME",
            title = "Fresh Editorial Look",
            body = "A calmer Cobalt palette, cleaner editorial cards with day headers, and a search bar you can hide until you pull down.",
            demo = WhatsNewDemo.EDITORIAL_CARDS
        ),
        SCREEN_SEARCH to WhatsNewEntry(
            key = "whats_new_search",
            eyebrow = "WHAT'S NEW · SEARCH",
            title = "Search Inside Everything",
            body = "Redesigned search bar with instant clear, filter pills, and full note-body search.",
            demo = WhatsNewDemo.SEARCH_FILTERS
        ),
        SCREEN_FOLDERS to WhatsNewEntry(
            key = "whats_new_folders",
            eyebrow = "WHAT'S NEW · FOLDERS",
            title = "Layered Folder Cards",
            body = "Stacked folder previews, pinned favorites, and a cleaner Archive view.",
            demo = WhatsNewDemo.LAYERED_FOLDERS
        ),
        SCREEN_SIDEDOCK to WhatsNewEntry(
            key = "whats_new_sidedock",
            eyebrow = "WHAT'S NEW · SIDEDOCK",
            title = "Redesigned SideDock",
            body = "Swipe from the edge to take batch screenshots, record your screen or audio, and jot quick notes.",
            demo = WhatsNewDemo.SIDEDOCK_CAPTURE
        ),
        SCREEN_BLUR to WhatsNewEntry(
            key = "whats_new_blur",
            eyebrow = "WHAT'S NEW · SURFACES",
            title = "Adaptive Surfaces",
            body = "Choose frosted blur or solid surfaces depending on your preferences and device.",
            demo = WhatsNewDemo.BLUR_ADAPTIVE,
            requiresBlurSupport = true
        )
    )

    val allKeys: Set<String>
        get() = entries.values.map { it.key }.toSet()

    fun entryFor(screenId: String, supportsBlur: Boolean = true): WhatsNewEntry? {
        val entry = entries[screenId] ?: return null
        if (entry.requiresBlurSupport && !supportsBlur) return null
        return entry
    }
}

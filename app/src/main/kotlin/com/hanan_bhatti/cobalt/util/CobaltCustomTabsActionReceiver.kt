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

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Handles custom actions triggered from Chrome Custom Tabs toolbar buttons and menu items.
 */
class CobaltCustomTabsActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_COPY_LINK = "com.hanan_bhatti.cobalt.action.CUSTOM_TABS_COPY_LINK"
        const val ACTION_SHARE_LINK = "com.hanan_bhatti.cobalt.action.CUSTOM_TABS_SHARE_LINK"
        const val ACTION_STAR_ITEM = "com.hanan_bhatti.cobalt.action.CUSTOM_TABS_STAR_ITEM"

        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_URL = "extra_url"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val url = intent.dataString ?: intent.getStringExtra(EXTRA_URL)

        when (action) {
            ACTION_COPY_LINK -> {
                if (!url.isNullOrBlank()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = ClipData.newPlainText(context.getString(com.hanan_bhatti.cobalt.R.string.clipboard_link), url)
                    clipboard?.setPrimaryClip(clip)
                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_cobalt_custom_tabs_action_receiver_link_copied_to_clipboard, Toast.LENGTH_SHORT).show()
                }
            }

            ACTION_SHARE_LINK -> {
                if (!url.isNullOrBlank()) {
                    try {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val chooser = Intent.createChooser(shareIntent, context.getString(com.hanan_bhatti.cobalt.R.string.share_link)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    } catch (e: Exception) {
                        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_cobalt_custom_tabs_action_receiver_cannot_share_link, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            ACTION_STAR_ITEM -> {
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID)
                if (!itemId.isNullOrBlank()) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val db = AppDatabase.getDatabase(context)
                            val entity = db.savedItemDao().getItemById(itemId)
                            if (entity != null) {
                                val folders = try {
                                    entity.foldersJson.removeSurrounding("[", "]")
                                        .split(",")
                                        .map { it.trim().removeSurrounding("\"") }
                                        .filter { it.isNotEmpty() }
                                        .toMutableList()
                                } catch (e: Exception) {
                                    mutableListOf()
                                }

                                val wasFavorited = folders.any { it.equals("Favorites", ignoreCase = true) }
                                val updatedFolders = if (wasFavorited) {
                                    folders.filterNot { it.equals("Favorites", ignoreCase = true) }
                                } else {
                                    folders + "Favorites"
                                }

                                val newFoldersJson = "[" + updatedFolders.joinToString(",") { "\"$it\"" } + "]"
                                db.savedItemDao().insertItem(
                                    entity.copy(
                                        foldersJson = newFoldersJson,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )

                                withContext(Dispatchers.Main) {
                                    val localizedContext = AppLanguageManager.wrapContext(context)
                                    Toast.makeText(
                                        localizedContext,
                                        if (wasFavorited) com.hanan_bhatti.cobalt.R.string.toast_cobalt_custom_tabs_removed_from_favorites
                                        else com.hanan_bhatti.cobalt.R.string.toast_cobalt_custom_tabs_added_to_favorites,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        } catch (e: Exception) {
                            com.hanan_bhatti.cobalt.util.SafeLogger.e("CobaltCustomTabs", "Failed to update favorite item: ${e.message}", e)
                        }
                    }
                } else if (!url.isNullOrBlank()) {
                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_cobalt_custom_tabs_action_receiver_link_bookmarked, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

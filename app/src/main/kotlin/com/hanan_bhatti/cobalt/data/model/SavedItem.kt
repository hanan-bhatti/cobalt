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

package com.hanan_bhatti.cobalt.data.model

import java.util.UUID
import com.squareup.moshi.JsonClass
import org.json.JSONArray
import org.json.JSONObject

@JsonClass(generateAdapter = true)
data class ImageAttachment(
    val path: String,
    val description: String = ""
) {
    companion object {
        fun listToJson(list: List<ImageAttachment>): String {
            if (list.isEmpty()) return "[]"
            val array = JSONArray()
            for (entry in list) {
                if (entry.path.isBlank()) continue
                array.put(
                    JSONObject()
                        .put("path", entry.path)
                        .put("description", entry.description)
                )
            }
            return array.toString()
        }

        fun listFromJson(json: String?): List<ImageAttachment> {
            if (json.isNullOrBlank() || json == "[]") return emptyList()
            return try {
                val array = JSONArray(json)
                buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val path = obj.optString("path", "").trim()
                        if (path.isNotEmpty()) {
                            add(
                                ImageAttachment(
                                    path = path,
                                    description = obj.optString("description", "")
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

enum class SavedItemType(val displayName: String) {
    LINK("Links"),
    IMAGE("Images"),
    VIDEO("Videos"),
    CODE("Code"),
    TEXT("Text"),
    AUDIO("Audio"),
    MEDIA("Movies & Anime")
}

@JsonClass(generateAdapter = true)
data class SavedItem(
    val id: String = UUID.randomUUID().toString(),
    val type: SavedItemType,
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val folders: List<String> = emptyList(),
    val extractedText: String? = null,
    val thumbnailPath: String? = null,
    val orderIndex: Double = timestamp.toDouble(),
    // Legacy v8 metadata only; no account, backup or cloud-sync behavior.
    // Retained until an explicit migration so existing records remain compatible.
    val isSynced: Boolean = false,
    val linkTitle: String? = null,
    val linkDescription: String? = null,
    val linkImage: String? = null,
    val isBackedUp: Boolean = false,
    val sizeBytes: Long = 0,
    val isPendingBackup: Boolean = false,
    val isUnavailable: Boolean = false,
    val mediaType: String? = null,
    val watchStatus: String? = null,
    val genres: List<String> = emptyList(),
    val watchProviders: List<String> = emptyList(),
    val richWatchProviders: List<MediaWatchProvider> = emptyList(),
    val trailerUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseYear: String? = null,
    val rating: Double? = null,
    val runtime: Int? = null,
    val tagline: String? = null,
    val budget: Long? = null,
    val revenue: Long? = null,
    val status: String? = null,
    val productionCompanies: List<String> = emptyList(),
    val isArchived: Boolean = false,
    val updatedAt: Long = timestamp,
    val isDeleted: Boolean = false,
    val traktId: Long? = null,
    val tmdbId: Int? = null,
    val imdbId: String? = null,
    val inWatchlist: Boolean = false,
    val userRating: Int? = null,
    val lastWatchedAt: Long? = null,
    val showProgress: TvShowProgress? = null,
    val mediaFacts: MediaFacts? = null,
    val watchStatusOverride: String? = null,
    val bodyLocation: String = "INLINE",
    val contentHash: String? = null,
    val byteLength: Long = 0,
    val formatVersion: Int = 0,
    val preview: String = "",
    val bodyMissing: Boolean = false,
    val bodyLoaded: Boolean = true,
    val imageAttachments: List<ImageAttachment> = emptyList(),
    val isPinned: Boolean = false,
    val pinnedAt: Long? = null,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val isEncrypted: Boolean = false,
    val encryptedPayload: String? = null
)

fun SavedItem.resolvedImageAttachments(): List<ImageAttachment> {
    if (imageAttachments.isNotEmpty()) {
        return imageAttachments.filter { it.path.isNotBlank() }.distinctBy { it.path }
    }
    if (type == SavedItemType.IMAGE) {
        val fallback = content.takeIf { it.isNotBlank() }
            ?: thumbnailPath?.takeIf { it.isNotBlank() }
        if (fallback != null) {
            return listOf(ImageAttachment(path = fallback, description = ""))
        }
    }
    return emptyList()
}

fun SavedItem.allImagePaths(): List<String> {
    if (type != SavedItemType.IMAGE) return emptyList()
    return buildList {
        imageAttachments.forEach { if (it.path.isNotBlank()) add(it.path) }
        if (content.isNotBlank()) add(content)
        thumbnailPath?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.distinct()
}

fun SavedItem.getBestImagePath(): String? {
    val thumb = this.thumbnailPath
    if (!thumb.isNullOrBlank()) {
        if (thumb.startsWith("http://") || thumb.startsWith("https://") || thumb.startsWith("content://")) {
            return thumb
        }
        val file = java.io.File(thumb)
        if (file.exists()) {
            return thumb
        }
    }
    
    // For images, the content or first imageAttachment might be the path
    if (this.type == SavedItemType.IMAGE) {
        val candidates = buildList {
            if (this@getBestImagePath.content.isNotBlank()) add(this@getBestImagePath.content)
            this@getBestImagePath.imageAttachments.forEach { if (it.path.isNotBlank()) add(it.path) }
        }
        for (candidate in candidates) {
            if (candidate.startsWith("http://") || candidate.startsWith("https://") || candidate.startsWith("content://")) {
                return candidate
            }
            if (java.io.File(candidate).exists()) {
                return candidate
            }
        }
    }
    
    // For links, use linkImage
    if (this.type == SavedItemType.LINK && !this.linkImage.isNullOrBlank()) {
        return this.linkImage
    }

    // For media items, fallback to backdropUrl if poster/thumbnail is not yet cached
    if (this.type == SavedItemType.MEDIA && !this.backdropUrl.isNullOrBlank()) {
        return this.backdropUrl
    }
    
    return null
}

private fun safeFileLength(path: String?): Long {
    if (path.isNullOrBlank() || !path.startsWith("/")) return 0L
    return try {
        val file = java.io.File(path)
        if (file.exists() && file.isFile) file.length() else 0L
    } catch (_: Exception) {
        0L
    }
}

fun SavedItem.calculateSizeBytes(): Long {
    return when (type) {
        SavedItemType.VIDEO -> {
            val videoLen = safeFileLength(content)
            if (videoLen > 0L) return videoLen
            val thumbLen = safeFileLength(thumbnailPath)
            if (thumbLen > 0L && !thumbnailPath.orEmpty().substringAfterLast('/').startsWith("thumb_")) {
                return thumbLen
            }
            if (sizeBytes > 0L) sizeBytes else 0L
        }
        SavedItemType.AUDIO -> {
            val audioLen = safeFileLength(thumbnailPath)
            if (audioLen > 0L) return audioLen
            val contentLen = safeFileLength(content)
            if (contentLen > 0L) return contentLen
            if (sizeBytes > 0L) sizeBytes else 0L
        }
        SavedItemType.IMAGE -> {
            val totalLocal = allImagePaths().sumOf { safeFileLength(it) }
            if (totalLocal > 0L) return totalLocal
            if (sizeBytes > 0L) sizeBytes else 0L
        }
        SavedItemType.TEXT, SavedItemType.CODE -> {
            if (byteLength > 0L) byteLength
            else if (sizeBytes > 0L) sizeBytes
            else content.toByteArray(Charsets.UTF_8).size.toLong()
        }
        SavedItemType.LINK -> {
            if (sizeBytes > 0L) sizeBytes
            else content.toByteArray(Charsets.UTF_8).size.toLong()
        }
        SavedItemType.MEDIA -> {
            if (sizeBytes > 0L) sizeBytes
            else {
                val contentBytes = content.toByteArray(Charsets.UTF_8).size.toLong()
                val textBytes = extractedText?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: 0L
                contentBytes + textBytes
            }
        }
    }
}

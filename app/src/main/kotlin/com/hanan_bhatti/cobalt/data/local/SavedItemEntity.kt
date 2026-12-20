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

package com.hanan_bhatti.cobalt.data.local

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hanan_bhatti.cobalt.data.model.calculateSizeBytes

@Entity(
    tableName = "saved_items",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["type"]),
        Index(value = ["isArchived"]),
        Index(value = ["updatedAt"]),
        Index(value = ["traktId"]),
        Index(value = ["tmdbId"]),
        Index(value = ["imdbId"]),
        Index(value = ["isDeleted"]),
        Index(value = ["isDeleted", "timestamp"]),
        Index(value = ["isDeleted", "orderIndex", "timestamp"]),
        Index(value = ["isDeleted", "type"]),
        Index(value = ["isDeleted", "isArchived"])
    ]
)
data class SavedItemEntity(
    @PrimaryKey val id: String,
    val type: String,          // "Link", "Image", "Video", "Code", "Text", "MEDIA"
    val title: String,
    val content: String,        // text, URL, or local URI
    val timestamp: Long,
    val foldersJson: String,    // custom folders serialized as JSON array of strings
    val extractedText: String?, // OCR result
    val thumbnailPath: String?, // local file path or cache URI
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
    val genresJson: String = "[]",
    val watchProvidersJson: String = "[]",
    val trailerUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseYear: String? = null,
    val rating: Double? = null,
    val runtime: Int? = null,
    val tagline: String? = null,
    val budget: Long? = null,
    val revenue: Long? = null,
    val status: String? = null,
    val productionCompaniesJson: String = "[]",
    val isArchived: Boolean = false,
    val updatedAt: Long = timestamp,
    val isDeleted: Boolean = false,
    val traktId: Long? = null,
    val tmdbId: Int? = null,
    val imdbId: String? = null,
    @ColumnInfo(defaultValue = "0") val inWatchlist: Boolean = false,
    val userRating: Int? = null,
    val lastWatchedAt: Long? = null,
    val showProgressJson: String? = null,
    val mediaFactsJson: String? = null,
    val watchStatusOverride: String? = null,
    @ColumnInfo(defaultValue = "'INLINE'") val bodyLocation: String = "INLINE",
    @ColumnInfo(defaultValue = "NULL") val contentHash: String? = null,
    @ColumnInfo(defaultValue = "0") val byteLength: Long = 0,
    @ColumnInfo(defaultValue = "0") val formatVersion: Int = 0,
    @ColumnInfo(defaultValue = "''") val preview: String = "",
    @ColumnInfo(defaultValue = "0") val bodyMissing: Boolean = false,
    @ColumnInfo(defaultValue = "'[]'") val imageAttachmentsJson: String = "[]",
    @ColumnInfo(defaultValue = "0") val isPinned: Boolean = false,
    @ColumnInfo(defaultValue = "NULL") val pinnedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val isLocked: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isEncrypted: Boolean = false,
    @ColumnInfo(defaultValue = "NULL") val encryptedPayload: String? = null
) {
    fun toDomainModel(bodyLoaded: Boolean = false): com.hanan_bhatti.cobalt.data.model.SavedItem {
        val foldersList = if (foldersJson.length <= 2 || foldersJson == "[]") {
            emptyList()
        } else {
            try {
                // Browser folders can contain commas, quotes, backslashes and non-Latin text.
                val json = org.json.JSONArray(foldersJson)
                val out = ArrayList<String>(json.length())
                for (i in 0 until json.length()) {
                    val value = json.getString(i)
                    if (value.isNotEmpty()) out.add(value)
                }
                out
            } catch (_: Exception) {
                // Retain compatibility with older records written without JSON escaping.
                foldersJson.removeSurrounding("[", "]").split(",")
                    .map { it.trim().removeSurrounding("\"") }.filter { it.isNotEmpty() }
            }
        }
        val genresList = if (genresJson.length <= 2 || genresJson == "[]") {
            emptyList()
        } else {
            try {
                genresJson.removeSurrounding("[", "]")
                    .split(",")
                    .map { it.trim().removeSurrounding("\"") }
                    .filter { it.isNotEmpty() }
            } catch (_: Exception) {
                emptyList()
            }
        }
        val richProviders: List<com.hanan_bhatti.cobalt.data.model.MediaWatchProvider>
        val watchProvidersList: List<String>
        if (watchProvidersJson.length <= 2 || watchProvidersJson == "[]") {
            richProviders = emptyList()
            watchProvidersList = emptyList()
        } else {
            richProviders = com.hanan_bhatti.cobalt.data.model.MediaWatchProvider.listFromJson(watchProvidersJson)
            watchProvidersList = if (richProviders.isNotEmpty()) {
                richProviders.map { it.name }
            } else {
                try {
                    watchProvidersJson.removeSurrounding("[", "]")
                        .split(",")
                        .map { it.trim().removeSurrounding("\"") }
                        .filter { it.isNotEmpty() }
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }
        val itemType = when (type) {
            "TEXT" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT
            "LINK" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.LINK
            "CODE" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE
            "MEDIA" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.MEDIA
            "IMAGE" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE
            "VIDEO" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO
            "AUDIO" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO
            else -> try {
                com.hanan_bhatti.cobalt.data.model.SavedItemType.valueOf(type.uppercase(java.util.Locale.ROOT))
            } catch (_: Exception) {
                com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT
            }
        }
        val isMedia = itemType == com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE ||
                itemType == com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO ||
                itemType == com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO
        val prodCompanies = if (productionCompaniesJson.length <= 2 || productionCompaniesJson == "[]") {
            emptyList()
        } else {
            try {
                productionCompaniesJson.removeSurrounding("[", "]")
                    .split(",")
                    .map { it.trim().removeSurrounding("\"") }
                    .filter { it.isNotEmpty() }
            } catch (_: Exception) { emptyList() }
        }
        val attachments = if (imageAttachmentsJson.length <= 2 || imageAttachmentsJson == "[]") {
            emptyList()
        } else {
            com.hanan_bhatti.cobalt.data.model.ImageAttachment.listFromJson(imageAttachmentsJson)
        }
        val baseItem = com.hanan_bhatti.cobalt.data.model.SavedItem(
            id = id,
            type = itemType,
            title = title,
            content = content,
            timestamp = timestamp,
            folders = foldersList,
            extractedText = extractedText,
            thumbnailPath = thumbnailPath,
            orderIndex = orderIndex,
            isSynced = isSynced,
            linkTitle = linkTitle,
            linkDescription = linkDescription,
            linkImage = linkImage,
            isBackedUp = isBackedUp,
            sizeBytes = sizeBytes,
            isPendingBackup = isPendingBackup,
            isUnavailable = if (isMedia) isUnavailable else false,
            mediaType = mediaType,
            watchStatus = watchStatus,
            genres = genresList,
            watchProviders = watchProvidersList,
            richWatchProviders = richProviders,
            trailerUrl = trailerUrl,
            backdropUrl = backdropUrl,
            releaseYear = releaseYear,
            rating = rating,
            runtime = runtime,
            tagline = tagline,
            budget = budget,
            revenue = revenue,
            status = status,
            productionCompanies = prodCompanies,
            isArchived = isArchived,
            updatedAt = updatedAt,
            isDeleted = isDeleted,
            traktId = traktId,
            tmdbId = tmdbId,
            imdbId = imdbId,
            inWatchlist = inWatchlist,
            userRating = userRating,
            lastWatchedAt = lastWatchedAt,
            showProgress = if (showProgressJson.isNullOrBlank()) null else com.hanan_bhatti.cobalt.data.model.TvShowProgress.fromJson(showProgressJson),
            mediaFacts = if (mediaFactsJson.isNullOrBlank()) null else com.hanan_bhatti.cobalt.data.model.MediaFacts.fromJson(mediaFactsJson),
            watchStatusOverride = watchStatusOverride,
            bodyLocation = bodyLocation, contentHash = contentHash, byteLength = byteLength,
            formatVersion = formatVersion, preview = preview, bodyMissing = bodyMissing,
            bodyLoaded = bodyLoaded || (itemType != com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT && itemType != com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE),
            imageAttachments = attachments,
            isPinned = isPinned,
            pinnedAt = pinnedAt,
            isLocked = isLocked,
            isHidden = isHidden,
            isEncrypted = isEncrypted,
            encryptedPayload = encryptedPayload
        )
        return if (baseItem.sizeBytes > 0L) {
            baseItem
        } else {
            val reliableSize = baseItem.calculateSizeBytes()
            if (reliableSize > 0L) baseItem.copy(sizeBytes = reliableSize) else baseItem
        }
    }

    companion object {
        fun fromDomainModel(item: com.hanan_bhatti.cobalt.data.model.SavedItem): SavedItemEntity {
            val itemSize = if (item.sizeBytes > 0L) item.sizeBytes else item.calculateSizeBytes()
            return SavedItemEntity(
                id = item.id,
                type = item.type.name,
                title = item.title,
                content = if (item.bodyLocation == "FILE" && item.type in listOf(com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT, com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE)) "" else item.content,
                timestamp = item.timestamp,
                foldersJson = org.json.JSONArray(item.folders).toString(),
                extractedText = item.extractedText,
                thumbnailPath = item.thumbnailPath,
                orderIndex = item.orderIndex,
                isSynced = item.isSynced,
                linkTitle = item.linkTitle,
                linkDescription = item.linkDescription,
                linkImage = item.linkImage,
                isBackedUp = item.isBackedUp,
                sizeBytes = itemSize,
                isPendingBackup = item.isPendingBackup,
                isUnavailable = item.isUnavailable,
                mediaType = item.mediaType,
                watchStatus = item.watchStatus,
                genresJson = "[${item.genres.joinToString(",") { "\"$it\"" }}]",
                watchProvidersJson = if (item.richWatchProviders.isNotEmpty()) {
                    com.hanan_bhatti.cobalt.data.model.MediaWatchProvider.listToJson(item.richWatchProviders)
                } else {
                    "[${item.watchProviders.joinToString(",") { "\"$it\"" }}]"
                },
                trailerUrl = item.trailerUrl,
                backdropUrl = item.backdropUrl,
                releaseYear = item.releaseYear,
                rating = item.rating,
                runtime = item.runtime,
                tagline = item.tagline,
                budget = item.budget,
                revenue = item.revenue,
                status = item.status,
                productionCompaniesJson = "[${item.productionCompanies.joinToString(",") { "\"$it\"" }}]",
                isArchived = item.isArchived,
                updatedAt = item.updatedAt,
                isDeleted = item.isDeleted,
                traktId = item.traktId,
                tmdbId = item.tmdbId,
                imdbId = item.imdbId,
                inWatchlist = item.inWatchlist,
                userRating = item.userRating,
                lastWatchedAt = item.lastWatchedAt,
                showProgressJson = item.showProgress?.toJson(),
                mediaFactsJson = item.mediaFacts?.toJson(),
                watchStatusOverride = item.watchStatusOverride,
                bodyLocation = item.bodyLocation, contentHash = item.contentHash,
                byteLength = item.byteLength, formatVersion = item.formatVersion,
                preview = item.preview, bodyMissing = item.bodyMissing,
                imageAttachmentsJson = com.hanan_bhatti.cobalt.data.model.ImageAttachment.listToJson(item.imageAttachments),
                isPinned = item.isPinned,
                pinnedAt = item.pinnedAt,
                isLocked = item.isLocked,
                isHidden = item.isHidden,
                isEncrypted = item.isEncrypted,
                encryptedPayload = item.encryptedPayload
            )
        }
    }
}

fun com.hanan_bhatti.cobalt.data.model.SavedItem.toEntity(): SavedItemEntity = SavedItemEntity.fromDomainModel(this)

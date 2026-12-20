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

package com.hanan_bhatti.cobalt.security

import android.content.Context
import android.util.Base64
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.json.JSONObject
import java.io.File

internal object ItemEncryptionManager {
    private const val MAX_DEFAULT_MEDIA_BYTES = 100L * 1024L * 1024L

    private fun itemAad(itemId: String): ByteArray =
        "cobalt/item/v1/$itemId".toByteArray(Charsets.UTF_8)

    private fun fileAad(itemId: String, tag: String): ByteArray =
        "cobalt/file/v1/$itemId/$tag".toByteArray(Charsets.UTF_8)

    private fun lockedBodyFile(context: Context, itemId: String): File {
        val dir = File(context.applicationContext.filesDir, "locked_bodies").apply { mkdirs() }
        return File(dir, "$itemId.cenc")
    }

    fun encryptItem(
        context: Context,
        item: SavedItem,
        dek: ByteArray,
        encryptLargeVideos: Boolean = false,
        loadedBodyText: String? = null,
    ): SavedItem {
        if (item.isEncrypted && !item.encryptedPayload.isNullOrBlank()) {
            return item
        }

        val json = JSONObject().apply {
            put("title", item.title)
            put("content", item.content)
            put("preview", item.preview)
            if (item.extractedText != null) put("extractedText", item.extractedText)
            if (item.linkTitle != null) put("linkTitle", item.linkTitle)
            if (item.linkDescription != null) put("linkDescription", item.linkDescription)
            if (item.linkImage != null) put("linkImage", item.linkImage)
            if (item.mediaType != null) put("mediaType", item.mediaType)
            if (item.watchStatus != null) put("watchStatus", item.watchStatus)
            if (item.watchStatusOverride != null) put("watchStatusOverride", item.watchStatusOverride)
            if (item.genres.isNotEmpty()) put("genres", org.json.JSONArray(item.genres))
            if (item.watchProviders.isNotEmpty()) put("watchProviders", org.json.JSONArray(item.watchProviders))
            if (item.trailerUrl != null) put("trailerUrl", item.trailerUrl)
            if (item.backdropUrl != null) put("backdropUrl", item.backdropUrl)
            if (item.releaseYear != null) put("releaseYear", item.releaseYear)
            if (item.rating != null) put("rating", item.rating)
            if (item.runtime != null) put("runtime", item.runtime)
            if (item.tagline != null) put("tagline", item.tagline)
            if (item.budget != null) put("budget", item.budget)
            if (item.revenue != null) put("revenue", item.revenue)
            if (item.status != null) put("status", item.status)
            if (item.productionCompanies.isNotEmpty()) put("productionCompanies", org.json.JSONArray(item.productionCompanies))
            if (item.traktId != null) put("traktId", item.traktId)
            if (item.tmdbId != null) put("tmdbId", item.tmdbId)
            if (item.imdbId != null) put("imdbId", item.imdbId)
            if (item.inWatchlist) put("inWatchlist", true)
            if (item.userRating != null) put("userRating", item.userRating)
            if (item.lastWatchedAt != null) put("lastWatchedAt", item.lastWatchedAt)
        }
        val plainBytes = json.toString().toByteArray(Charsets.UTF_8)
        val sealed = VaultCrypto.sealBytes(plainBytes, dek, itemAad(item.id))
        VaultCrypto.zeroize(plainBytes)
        val encodedPayload = Base64.encodeToString(sealed, Base64.NO_WRAP)
        VaultCrypto.zeroize(sealed)

        // If this is a FILE-backed text/code note, seal its full body into locked_bodies/<id>.cenc.
        if (item.bodyLocation == "FILE" && loadedBodyText != null) {
            val bodyBytes = loadedBodyText.toByteArray(Charsets.UTF_8)
            val sealedBody = VaultCrypto.sealBytes(bodyBytes, dek, fileAad(item.id, "body"))
            VaultCrypto.zeroize(bodyBytes)
            lockedBodyFile(context, item.id).writeBytes(sealedBody)
            VaultCrypto.zeroize(sealedBody)
        }

        // Encrypt local thumbnail and media files in place when within size policy.
        encryptLocalFilesIfEligible(context, item, dek, encryptLargeVideos)

        return item.copy(
            title = "",
            content = if (item.type in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)) item.content else "",
            preview = "",
            extractedText = null,
            linkTitle = null,
            linkDescription = null,
            linkImage = null,
            mediaType = null,
            watchStatus = null,
            watchStatusOverride = null,
            genres = emptyList(),
            watchProviders = emptyList(),
            richWatchProviders = emptyList(),
            trailerUrl = null,
            backdropUrl = null,
            releaseYear = null,
            rating = null,
            runtime = null,
            tagline = null,
            budget = null,
            revenue = null,
            status = null,
            productionCompanies = emptyList(),
            traktId = null,
            tmdbId = null,
            imdbId = null,
            inWatchlist = false,
            userRating = null,
            lastWatchedAt = null,
            isEncrypted = true,
            encryptedPayload = encodedPayload,
        )
    }

    private fun decryptedCacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, "unlocked_media")

    /**
     * Deletes any temporary decrypted media files written for in-session playback/display.
     */
    fun clearDecryptedMediaCache(context: Context) {
        runCatching {
            val dir = decryptedCacheDir(context)
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    private fun resolvePlayablePath(
        context: Context,
        itemId: String,
        rawPath: String?,
        tag: String,
        dek: ByteArray,
    ): String? {
        if (rawPath.isNullOrBlank()) return rawPath
        val source = File(rawPath)
        if (!source.isFile) return rawPath
        if (!VaultCrypto.isFileEncrypted(source)) return rawPath
        val ext = source.extension.takeIf { it.isNotBlank() }?.let { ".$it" } ?: ""
        val dir = decryptedCacheDir(context).apply { mkdirs() }
        val safeId = itemId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val target = File(dir, "${safeId}_${tag}$ext")
        if (target.isFile && target.length() > 0L && target.lastModified() >= source.lastModified()) {
            return target.absolutePath
        }
        val plain = VaultCrypto.decryptFileToBytes(source, dek, fileAad(itemId, tag)) ?: return rawPath
        val tmp = File(dir, "${target.name}.tmp")
        return try {
            tmp.outputStream().use { out ->
                out.write(plain)
                out.fd.sync()
            }
            if (tmp.renameTo(target)) target.absolutePath else rawPath
        } catch (_: Exception) {
            rawPath
        } finally {
            VaultCrypto.zeroize(plain)
            if (tmp.exists()) tmp.delete()
        }
    }

    fun decryptItemInMemory(
        context: Context,
        item: SavedItem,
        dek: ByteArray,
    ): SavedItem {
        if (!item.isEncrypted || item.encryptedPayload.isNullOrBlank()) return item
        val sealed = runCatching { Base64.decode(item.encryptedPayload, Base64.NO_WRAP) }.getOrNull() ?: return item
        val plainBytes = VaultCrypto.openBytes(sealed, dek, itemAad(item.id)) ?: return item
        return try {
            val json = JSONObject(String(plainBytes, Charsets.UTF_8))
            val sealedBodyFile = lockedBodyFile(context, item.id)
            val bodyText = if (item.bodyLocation == "FILE" && sealedBodyFile.isFile) {
                val bodyPlain = VaultCrypto.openBytes(sealedBodyFile.readBytes(), dek, fileAad(item.id, "body"))
                bodyPlain?.let {
                    val str = String(it, Charsets.UTF_8)
                    VaultCrypto.zeroize(it)
                    str
                }
            } else {
                null
            }
            val rawContent = bodyText ?: json.optString("content", item.content)
            val isMediaType = item.type in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)
            val playableContent = if (isMediaType) {
                resolvePlayablePath(context, item.id, rawContent, "media", dek) ?: rawContent
            } else {
                rawContent
            }
            val playableThumb = resolvePlayablePath(context, item.id, item.thumbnailPath, "thumb", dek)
            val playableAttachments = if (item.imageAttachments.isEmpty()) {
                item.imageAttachments
            } else {
                item.imageAttachments.mapIndexed { idx, att ->
                    val resolved = resolvePlayablePath(context, item.id, att.path, "att_$idx", dek)
                    if (resolved != null && resolved != att.path) att.copy(path = resolved) else att
                }
            }
            item.copy(
                title = json.optString("title", item.title),
                content = playableContent,
                preview = json.optString("preview", item.preview),
                extractedText = if (json.has("extractedText") && !json.isNull("extractedText")) json.optString("extractedText") else item.extractedText,
                linkTitle = if (json.has("linkTitle") && !json.isNull("linkTitle")) json.optString("linkTitle") else item.linkTitle,
                linkDescription = if (json.has("linkDescription") && !json.isNull("linkDescription")) json.optString("linkDescription") else item.linkDescription,
                linkImage = if (json.has("linkImage") && !json.isNull("linkImage")) json.optString("linkImage") else item.linkImage,
                mediaType = if (json.has("mediaType") && !json.isNull("mediaType")) json.optString("mediaType") else item.mediaType,
                watchStatus = if (json.has("watchStatus") && !json.isNull("watchStatus")) json.optString("watchStatus") else item.watchStatus,
                watchStatusOverride = if (json.has("watchStatusOverride") && !json.isNull("watchStatusOverride")) json.optString("watchStatusOverride") else item.watchStatusOverride,
                genres = if (json.has("genres") && !json.isNull("genres")) json.optJSONArray("genres")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } } ?: item.genres else item.genres,
                watchProviders = if (json.has("watchProviders") && !json.isNull("watchProviders")) json.optJSONArray("watchProviders")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } } ?: item.watchProviders else item.watchProviders,
                trailerUrl = if (json.has("trailerUrl") && !json.isNull("trailerUrl")) json.optString("trailerUrl") else item.trailerUrl,
                backdropUrl = if (json.has("backdropUrl") && !json.isNull("backdropUrl")) json.optString("backdropUrl") else item.backdropUrl,
                releaseYear = if (json.has("releaseYear") && !json.isNull("releaseYear")) json.optString("releaseYear") else item.releaseYear,
                rating = if (json.has("rating") && !json.isNull("rating")) json.optDouble("rating").takeIf { !it.isNaN() } else item.rating,
                runtime = if (json.has("runtime") && !json.isNull("runtime")) json.optInt("runtime") else item.runtime,
                tagline = if (json.has("tagline") && !json.isNull("tagline")) json.optString("tagline") else item.tagline,
                budget = if (json.has("budget") && !json.isNull("budget")) json.optLong("budget") else item.budget,
                revenue = if (json.has("revenue") && !json.isNull("revenue")) json.optLong("revenue") else item.revenue,
                status = if (json.has("status") && !json.isNull("status")) json.optString("status") else item.status,
                productionCompanies = if (json.has("productionCompanies") && !json.isNull("productionCompanies")) json.optJSONArray("productionCompanies")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } } ?: item.productionCompanies else item.productionCompanies,
                traktId = if (json.has("traktId") && !json.isNull("traktId")) json.optLong("traktId") else item.traktId,
                tmdbId = if (json.has("tmdbId") && !json.isNull("tmdbId")) json.optInt("tmdbId") else item.tmdbId,
                imdbId = if (json.has("imdbId") && !json.isNull("imdbId")) json.optString("imdbId") else item.imdbId,
                inWatchlist = if (json.has("inWatchlist")) json.optBoolean("inWatchlist", item.inWatchlist) else item.inWatchlist,
                userRating = if (json.has("userRating") && !json.isNull("userRating")) json.optInt("userRating") else item.userRating,
                lastWatchedAt = if (json.has("lastWatchedAt") && !json.isNull("lastWatchedAt")) json.optLong("lastWatchedAt") else item.lastWatchedAt,
                thumbnailPath = playableThumb,
                imageAttachments = playableAttachments,
                bodyLoaded = if (bodyText != null) true else item.bodyLoaded,
            )
        } catch (_: Exception) {
            item
        } finally {
            VaultCrypto.zeroize(plainBytes)
            VaultCrypto.zeroize(sealed)
        }
    }

    /**
     * Permanently decrypts an encrypted item and its local files.
     * Returns null if decryption fails so callers never overwrite ciphertext with empty plaintext.
     */
    fun decryptItemPermanentlyOrNull(
        context: Context,
        item: SavedItem,
        dek: ByteArray,
    ): SavedItem? {
        if (!item.isEncrypted) {
            decryptLocalFiles(context, item, dek)
            val sealedBodyFile = lockedBodyFile(context, item.id)
            if (sealedBodyFile.exists()) sealedBodyFile.delete()
            return item.copy(
                isEncrypted = false,
                encryptedPayload = null,
            )
        }
        if (item.encryptedPayload.isNullOrBlank()) return null
        val sealed = runCatching { Base64.decode(item.encryptedPayload, Base64.NO_WRAP) }.getOrNull() ?: return null
        val plainBytes = VaultCrypto.openBytes(sealed, dek, itemAad(item.id)) ?: run {
            VaultCrypto.zeroize(sealed)
            return null
        }
        val decrypted = try {
            val json = JSONObject(String(plainBytes, Charsets.UTF_8))
            val sealedBodyFile = lockedBodyFile(context, item.id)
            val bodyText = if (item.bodyLocation == "FILE" && sealedBodyFile.isFile) {
                val bodyPlain = VaultCrypto.openBytes(sealedBodyFile.readBytes(), dek, fileAad(item.id, "body"))
                bodyPlain?.let {
                    val str = String(it, Charsets.UTF_8)
                    VaultCrypto.zeroize(it)
                    str
                }
            } else {
                null
            }
            item.copy(
                title = json.optString("title", item.title),
                content = bodyText ?: json.optString("content", item.content),
                preview = json.optString("preview", item.preview),
                extractedText = if (json.has("extractedText") && !json.isNull("extractedText")) json.optString("extractedText") else item.extractedText,
                linkTitle = if (json.has("linkTitle") && !json.isNull("linkTitle")) json.optString("linkTitle") else item.linkTitle,
                linkDescription = if (json.has("linkDescription") && !json.isNull("linkDescription")) json.optString("linkDescription") else item.linkDescription,
                linkImage = if (json.has("linkImage") && !json.isNull("linkImage")) json.optString("linkImage") else item.linkImage,
                mediaType = if (json.has("mediaType") && !json.isNull("mediaType")) json.optString("mediaType") else item.mediaType,
                watchStatus = if (json.has("watchStatus") && !json.isNull("watchStatus")) json.optString("watchStatus") else item.watchStatus,
                watchStatusOverride = if (json.has("watchStatusOverride") && !json.isNull("watchStatusOverride")) json.optString("watchStatusOverride") else item.watchStatusOverride,
                genres = if (json.has("genres") && !json.isNull("genres")) json.optJSONArray("genres")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } } ?: item.genres else item.genres,
                watchProviders = if (json.has("watchProviders") && !json.isNull("watchProviders")) json.optJSONArray("watchProviders")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } } ?: item.watchProviders else item.watchProviders,
                trailerUrl = if (json.has("trailerUrl") && !json.isNull("trailerUrl")) json.optString("trailerUrl") else item.trailerUrl,
                backdropUrl = if (json.has("backdropUrl") && !json.isNull("backdropUrl")) json.optString("backdropUrl") else item.backdropUrl,
                releaseYear = if (json.has("releaseYear") && !json.isNull("releaseYear")) json.optString("releaseYear") else item.releaseYear,
                rating = if (json.has("rating") && !json.isNull("rating")) json.optDouble("rating").takeIf { !it.isNaN() } else item.rating,
                runtime = if (json.has("runtime") && !json.isNull("runtime")) json.optInt("runtime") else item.runtime,
                tagline = if (json.has("tagline") && !json.isNull("tagline")) json.optString("tagline") else item.tagline,
                budget = if (json.has("budget") && !json.isNull("budget")) json.optLong("budget") else item.budget,
                revenue = if (json.has("revenue") && !json.isNull("revenue")) json.optLong("revenue") else item.revenue,
                status = if (json.has("status") && !json.isNull("status")) json.optString("status") else item.status,
                productionCompanies = if (json.has("productionCompanies") && !json.isNull("productionCompanies")) json.optJSONArray("productionCompanies")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } } ?: item.productionCompanies else item.productionCompanies,
                traktId = if (json.has("traktId") && !json.isNull("traktId")) json.optLong("traktId") else item.traktId,
                tmdbId = if (json.has("tmdbId") && !json.isNull("tmdbId")) json.optInt("tmdbId") else item.tmdbId,
                imdbId = if (json.has("imdbId") && !json.isNull("imdbId")) json.optString("imdbId") else item.imdbId,
                inWatchlist = if (json.has("inWatchlist")) json.optBoolean("inWatchlist", item.inWatchlist) else item.inWatchlist,
                userRating = if (json.has("userRating") && !json.isNull("userRating")) json.optInt("userRating") else item.userRating,
                lastWatchedAt = if (json.has("lastWatchedAt") && !json.isNull("lastWatchedAt")) json.optLong("lastWatchedAt") else item.lastWatchedAt,
                bodyLoaded = if (bodyText != null) true else item.bodyLoaded,
            )
        } catch (_: Exception) {
            return null
        } finally {
            VaultCrypto.zeroize(plainBytes)
            VaultCrypto.zeroize(sealed)
        }
        decryptLocalFiles(context, decrypted, dek)
        val sealedBodyFile = lockedBodyFile(context, item.id)
        if (sealedBodyFile.exists()) sealedBodyFile.delete()
        return decrypted.copy(
            isEncrypted = false,
            encryptedPayload = null,
        )
    }

    fun decryptItemPermanently(
        context: Context,
        item: SavedItem,
        dek: ByteArray,
    ): SavedItem = decryptItemPermanentlyOrNull(context, item, dek) ?: item

    private fun encryptLocalFilesIfEligible(
        context: Context,
        item: SavedItem,
        dek: ByteArray,
        encryptLargeVideos: Boolean,
    ) {
        val filesDir = context.applicationContext.filesDir
        fun tryEncryptPath(path: String?, tag: String) {
            if (path.isNullOrBlank()) return
            val file = File(path)
            if (!file.isFile || !file.canonicalPath.startsWith(filesDir.canonicalPath)) return
            val limitOk = encryptLargeVideos || item.type != SavedItemType.VIDEO || file.length() <= MAX_DEFAULT_MEDIA_BYTES
            if (limitOk) {
                VaultCrypto.encryptFileInPlace(file, dek, fileAad(item.id, tag))
            }
        }
        tryEncryptPath(item.thumbnailPath, "thumb")
        if (item.type in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)) {
            tryEncryptPath(item.content, "media")
        }
        item.imageAttachments.forEachIndexed { idx, att ->
            tryEncryptPath(att.path, "att_$idx")
        }
    }

    private fun decryptLocalFiles(
        context: Context,
        item: SavedItem,
        dek: ByteArray,
    ) {
        val filesDir = context.applicationContext.filesDir
        fun tryDecryptPath(path: String?, tag: String) {
            if (path.isNullOrBlank()) return
            val file = File(path)
            if (!file.isFile || !file.canonicalPath.startsWith(filesDir.canonicalPath)) return
            VaultCrypto.decryptFileInPlace(file, dek, fileAad(item.id, tag))
        }
        tryDecryptPath(item.thumbnailPath, "thumb")
        if (item.type in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)) {
            tryDecryptPath(item.content, "media")
        }
        item.imageAttachments.forEachIndexed { idx, att ->
            tryDecryptPath(att.path, "att_$idx")
        }
    }
}

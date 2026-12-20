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

package com.hanan_bhatti.cobalt.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.hanan_bhatti.cobalt.util.SafeLogger as Log
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.calculateSizeBytes
import com.hanan_bhatti.cobalt.data.remote.Content
import com.hanan_bhatti.cobalt.data.remote.GenerateContentRequest
import com.hanan_bhatti.cobalt.data.remote.InlineData
import com.hanan_bhatti.cobalt.data.remote.Part
import com.hanan_bhatti.cobalt.data.remote.RetrofitClient
import com.hanan_bhatti.cobalt.data.remote.GenerationConfig
import com.hanan_bhatti.cobalt.data.remote.ResponseSchema
import com.hanan_bhatti.cobalt.data.remote.MediaApiClient
import com.hanan_bhatti.cobalt.data.remote.MediaSearchResultItem
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.loadTitleFallbacks
import androidx.room.withTransaction
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import okhttp3.OkHttpClient
import okhttp3.Request

class CobaltRepository(
    private val context: Context,
    private val dbOverride: AppDatabase? = null
) {

    private val db: AppDatabase
        get() = dbOverride ?: AppDatabase.getDatabase(context)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    private val savedItemDao get() = db.savedItemDao()
    private val customFolderDao get() = db.customFolderDao()

    suspend fun extractTextFromAudio(base64Audio: String, apiKey: String, model: String): String? = withContext(Dispatchers.IO) {
        val connection = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection(audio = true)
        com.hanan_bhatti.cobalt.data.remote.ai.AiGateway(context).transcribe(connection, base64Audio)
    }

    suspend fun formatSpeechText(speechText: String, apiKey: String, model: String): String? = withContext(Dispatchers.IO) {
        val connection = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection()
        com.hanan_bhatti.cobalt.data.remote.ai.AiGateway(context).format(connection, speechText)
    }

    // ----------------------------------------------------
    // LOCAL ROOM DATABASE FLOWS
    // ----------------------------------------------------

    private fun filterVisibleForDockAndWidgets(items: List<SavedItem>): List<SavedItem> =
        Companion.filterVisibleForExternalSurfaces(context, items)

    internal fun filterVisibleForWeb(items: List<SavedItem>): List<SavedItem> =
        Companion.filterVisibleForExternalSurfaces(context, items)

    fun getAllItemsFlow(): Flow<List<SavedItem>> {
        return savedItemDao.getAllItemsFlow()
            .map { list -> list.map { it.toDomain() } }
            .onEach { items ->
                cachedItems = items
            }
            .flowOn(Dispatchers.IO)
    }

    fun getRecentDockItemsFlow(): Flow<List<SavedItem>> = savedItemDao.getRecentDockItemsFlow()
        .map { items -> filterVisibleForDockAndWidgets(items.map { it.toDomainModel() }) }
        .onEach { cachedRecentDockItems = it }
        .flowOn(Dispatchers.IO)

    suspend fun getHomeFeedPage(limit: Int, offset: Int): List<SavedItem> = withContext(Dispatchers.IO) {
        try {
            savedItemDao.getHomeFeedPage(limit, offset).map { it.toDomain() }
        } catch (e: Exception) {
            Log.e("CobaltRepository", "getHomeFeedPage failed", e)
            emptyList()
        }
    }

    suspend fun getAllItems(): List<SavedItem> = withContext(Dispatchers.IO) {
        try {
            savedItemDao.getAllItems().map { it.toDomain() }
        } catch (e: Exception) {
            Log.e("CobaltRepository", "getAllItems failed", e)
            emptyList()
        }
    }

    // Strict widget query: failure must preserve its last preview instead of masquerading as an empty folder.
    suspend fun getWidgetItems(): List<SavedItem> = withContext(Dispatchers.IO) {
        filterVisibleForDockAndWidgets(savedItemDao.getFolioItems().map { it.toItem() })
    }

    fun getWidgetItemsFlow(): Flow<List<SavedItem>> = savedItemDao.observeFolioItems()
        .map { items -> filterVisibleForDockAndWidgets(items.map { it.toItem() }) }.flowOn(Dispatchers.IO)

    fun getAllFoldersFlow(): Flow<List<String>> {
        return customFolderDao.getAllFolderNamesFlow()
            .flowOn(Dispatchers.IO)
    }

    fun getAllFolderEntitiesFlow(): Flow<List<CustomFolderEntity>> {
        return customFolderDao.getAllFoldersFlow()
            .onEach { cachedFolderEntities = it }
            .flowOn(Dispatchers.IO)
    }

    // ----------------------------------------------------
    // DOMAIN <-> ENTITY MAPPING HELPERS
    // ----------------------------------------------------

    private fun SavedItemEntity.toDomain(): SavedItem = toDomainModel()

    private fun SavedItem.toEntity(): SavedItemEntity = SavedItemEntity.fromDomainModel(this)

    private val notePersistence by lazy { com.hanan_bhatti.cobalt.notes.NotePersistence(context, db) }

    data class NoteBodySearchResult(
        val items: List<SavedItem>,
        val fileMatchedIds: Set<String>,
        val snippetsById: Map<String, String>,
        val scoresById: Map<String, Double>
    )

    suspend fun searchNotesWithSnippets(
        parsed: com.hanan_bhatti.cobalt.util.ParsedSearchQuery,
        allItems: List<SavedItem>
    ): NoteBodySearchResult = withContext(Dispatchers.IO) {
        if (!parsed.hasTextCriteria) {
            return@withContext NoteBodySearchResult(emptyList(), emptySet(), emptyMap(), emptyMap())
        }
        val notesOnly = allItems.filter { com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(it) }
        val hits = com.hanan_bhatti.cobalt.notes.NoteSearchIndex.search(
            database = db,
            store = notePersistence.store,
            parsed = parsed,
            allNotes = notesOnly
        )
        if (hits.isEmpty()) {
            return@withContext NoteBodySearchResult(emptyList(), emptySet(), emptyMap(), emptyMap())
        }
        val itemsById = notesOnly.associateBy { it.id }
        val matchedItems = hits.mapNotNull { itemsById[it.noteId] }
        val fileIds = hits.map { it.noteId }.toHashSet()
        val snippets = hits.filter { it.snippet.isNotBlank() }.associate { it.noteId to it.snippet }
        val scores = hits.associate { it.noteId to it.score }
        NoteBodySearchResult(matchedItems, fileIds, snippets, scores)
    }

    suspend fun searchNoteFiles(query: String): List<SavedItem> = withContext(Dispatchers.IO) {
        val parsed = com.hanan_bhatti.cobalt.util.SearchQueryParser.parse(query)
        val match = parsed.toFtsMatchQuery() ?: return@withContext emptyList()
        savedItemDao.searchNoteFiles(match).map { it.toDomainModel() }
    }

    suspend fun getItemForOpen(id: String): SavedItem? = notePersistence.load(id)

    /** The desktop editor is bounded independently of the phone's large-note editor. */
    suspend fun getItemForWeb(id: String, maxBytes: Int): SavedItem? = withContext(Dispatchers.IO) {
        val item = notePersistence.load(id, includeSmallBody = false) ?: return@withContext null
        if (!com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item)) return@withContext item
        check(!item.bodyMissing) { "Note body is unavailable. Recover it on your phone." }
        require(item.byteLength <= maxBytes) { "This note is too large for the web editor. Open it on your phone." }
        val text = notePersistence.store.open(id, requireNotNull(item.contentHash)).use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(bytes.size().toLong() + count <= maxBytes) { "Note exceeds the web editor limit." }
                bytes.write(buffer, 0, count)
            }
            bytes.toString("UTF-8")
        }
        item.copy(content = text, bodyLoaded = true)
    }

    suspend fun saveNoteFromWeb(item: SavedItem, beforeCommit: () -> Unit): SavedItem = withContext(Dispatchers.IO) {
        require(com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item))
        notePersistence.save(sanitizeItemTitle(item), beforeCommit = beforeCommit).also {
            com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
        }
    }

    fun readFileBytes(filePath: String): ByteArray? {
        return try {
            val file = File(filePath)
            if (file.exists()) {
                file.readBytes()
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("CobaltRepo", "Failed to read file bytes: ${e.message}")
            null
        }
    }

    private val prefs = context.getSharedPreferences("cobalt_prefs", Context.MODE_PRIVATE)

    companion object {
        @Volatile
        var cachedItems: List<SavedItem>? = null
        @Volatile
        var cachedRecentDockItems: List<SavedItem>? = null
        @Volatile
        var cachedFolderEntities: List<CustomFolderEntity>? = null
        const val DEFAULT_TMDB_API_KEY = ""

        internal fun isVisibleOnExternalSurface(
            item: SavedItem,
            lockedFolders: Set<String>,
            lockedCategories: Set<String>,
        ): Boolean =
            !item.isLocked &&
                !item.isHidden &&
                !item.isEncrypted &&
                item.type.name !in lockedCategories &&
                item.folders.none { it in lockedFolders }

        internal fun filterVisibleForExternalSurfaces(
            context: Context,
            items: List<SavedItem>,
        ): List<SavedItem> {
            val prefs = context.applicationContext.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE)
            val lockedCategories = prefs.getStringSet(SettingsRepository.KEY_LOCKED_CATEGORIES, emptySet()).orEmpty()
            val lockedFolders = prefs.getStringSet(SettingsRepository.KEY_LOCKED_FOLDERS, emptySet()).orEmpty()
            return items.filter { item -> isVisibleOnExternalSurface(item, lockedFolders, lockedCategories) }
        }

        fun filterAndSortHomeItems(
            items: List<SavedItem>,
            folder: String,
            sortOrder: String
        ): List<SavedItem> {
            val filtered = if (folder != "All") {
                val systemCategory = SavedItemType.entries.find { it.displayName == folder }
                when {
                    systemCategory != null -> items.filter { it.type == systemCategory && !it.isArchived }
                    folder == "Archive" -> items.filter { it.isArchived }
                    else -> items.filter { it.folders.contains(folder) && !it.isArchived }
                }
            } else {
                items.filter { !it.isArchived }
            }

            return when (sortOrder) {
                "Oldest" -> filtered.sortedBy { it.timestamp }
                "Title A-Z" -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.ifBlank { it.content } })
                "Size" -> filtered.sortedWith(compareByDescending<SavedItem> { it.calculateSizeBytes() }.thenByDescending { it.timestamp })
                else -> filtered.sortedByDescending { it.timestamp }
            }
        }
    }

    fun getTmdbApiKey(): String {
        return com.hanan_bhatti.cobalt.util.SecretPreferences(prefs, "cobalt_prefs").get("tmdb_api_key")?.takeIf { it.isNotBlank() } ?: DEFAULT_TMDB_API_KEY
    }

    fun setTmdbApiKey(key: String) {
        com.hanan_bhatti.cobalt.util.SecretPreferences(prefs, "cobalt_prefs").putAll(mapOf("tmdb_api_key" to key))
    }

    suspend fun searchMedia(query: String, onSourceFailure: (String) -> Unit = {}): List<MediaSearchResultItem> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()

        val results = java.util.Collections.synchronizedList(mutableListOf<MediaSearchResultItem>())
        val apiKey = getTmdbApiKey()

        savedItemDao.searchCachedMedia(query).forEach { entity ->
            val cached = entity.toDomainModel()
            results.add(MediaSearchResultItem(id = cached.id, title = cached.title, mediaType = cached.mediaType ?: "movie",
                posterUrl = cached.thumbnailPath, backdropUrl = cached.backdropUrl, releaseYear = cached.releaseYear,
                overview = cached.extractedText, genres = cached.genres, rating = cached.rating,
                trailerUrl = cached.trailerUrl, traktId = cached.traktId, tmdbId = cached.tmdbId, imdbId = cached.imdbId, mediaFacts = cached.mediaFacts))
        }
        val unavailable = java.util.Collections.synchronizedSet(mutableSetOf<String>())
        val providers = com.hanan_bhatti.cobalt.media.MediaProviderSettings(context)
        val traktJob = async {
            if (providers.enabled("trakt") && com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager.getInstance(context).hasValidToken()) {
                try {
                    val found = withTimeoutOrNull(6_000L) { com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine.getApiService().searchMedia(query.trim()) }
                        ?: run { unavailable.add("Trakt"); emptyList() }
                    for (result in found) {
                        val movie = result.movie; val show = result.show
                        val ids = movie?.ids ?: show?.ids ?: continue
                        val kind = if (movie != null) "movie" else "tv"
                        val images = movie?.images ?: show?.images
                        fun image(type: String): String? = images?.get(type)?.firstOrNull()?.let {
                            if (it.startsWith("https://")) it else "https://$it"
                        }
                        results += MediaSearchResultItem(id = "trakt_${kind}_${ids.trakt}", title = movie?.title ?: show?.title.orEmpty(),
                            mediaType = kind, posterUrl = image("poster"), backdropUrl = image("fanart"),
                            releaseYear = (movie?.year ?: show?.year)?.toString(), overview = movie?.overview ?: show?.overview,
                            genres = show?.genres.orEmpty(), rating = movie?.rating ?: show?.rating,
                            runtime = movie?.runtime ?: show?.runtime, trailerUrl = movie?.trailer ?: show?.trailer, traktId = ids.trakt, tmdbId = ids.tmdb, imdbId = ids.imdb)
                    }
                } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (_: Exception) { unavailable.add("Trakt"); Log.w("CobaltRepo", "Trakt search unavailable") }
            }
        }
        val tmdbJob = async {
            if (providers.enabled("tmdb") && apiKey.isNotBlank()) {
                try {
                    val tmdbResponse = withTimeoutOrNull(6000L) {
                        MediaApiClient.tmdbApiService.searchMulti(query = query, apiKey = apiKey)
                    }
                    if (tmdbResponse == null) unavailable.add("TMDB")
                    tmdbResponse?.results?.forEach { item ->
                        val type = item.mediaType
                        if (type == "movie" || type == "tv") {
                            val title = if (type == "movie") (item.title ?: item.name ?: "") else (item.name ?: item.title ?: "")
                            val releaseYear = if (type == "movie") {
                                item.releaseDate?.take(4)
                            } else {
                                item.firstAirDate?.take(4)
                            }
                            val posterUrl = item.posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
                            val backdropUrl = item.backdropPath?.let { "https://image.tmdb.org/t/p/w780$it" }

                            results.add(
                                MediaSearchResultItem(
                                    id = "tmdb_${type}_${item.id}",
                                    tmdbId = item.id,
                                    title = title,
                                    mediaType = type,
                                    posterUrl = posterUrl,
                                    backdropUrl = backdropUrl,
                                    releaseYear = releaseYear,
                                    overview = item.overview,
                                    genres = emptyList(),
                                    watchProviders = emptyList(),
                                    trailerUrl = null,
                                    rating = item.voteAverage
                                )
                            )
                        }
                    }
                } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (e: Exception) {
                    unavailable.add("TMDB")
                    Log.w("CobaltRepo", "TMDB search unavailable")
                }
            }
        }

        val jikanJob = async {
            if (providers.enabled("jikan")) try {
                val jikanResponse = withTimeoutOrNull(3500L) {
                    MediaApiClient.jikanService(providers.jikanUrl).searchAnime(query = query, limit = 10)
                }
                if (jikanResponse == null) unavailable.add("Jikan")
                jikanResponse?.data?.forEach { item ->
                    val title = item.titleEnglish?.takeIf { it.isNotBlank() } ?: item.title ?: ""
                    val posterUrl = item.images?.jpg?.largeImageUrl ?: item.images?.jpg?.imageUrl
                    val backdropUrl = item.images?.jpg?.largeImageUrl ?: item.images?.jpg?.imageUrl
                    val releaseYear = item.year?.toString()
                        ?: item.aired?.prop?.from?.year?.toString()
                        ?: item.aired?.string?.take(4)
                    val trailerUrl = item.trailer?.url ?: item.trailer?.embedUrl
                        ?: item.trailer?.youtubeId?.let { "https://www.youtube.com/watch?v=$it" }
                    val genres = item.genres?.mapNotNull { it.name } ?: emptyList()

                    results.add(
                        MediaSearchResultItem(
                            id = "jikan_anime_${item.malId}",
                            mediaFacts = com.hanan_bhatti.cobalt.data.model.MediaFacts("Jikan", item.url, episodeCount = item.episodes, publicationStatus = item.status),
                            title = title,
                            mediaType = "anime",
                            posterUrl = posterUrl,
                            backdropUrl = backdropUrl,
                            releaseYear = releaseYear,
                            overview = item.synopsis,
                            genres = genres,
                            watchProviders = emptyList(),
                            trailerUrl = trailerUrl,
                            rating = item.score
                        )
                    )
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (e: Exception) {
                unavailable.add("Jikan")
                Log.w("CobaltRepo", "Jikan search unavailable")
            }
        }

        val mangaJob = async {
            if (providers.enabled("jikan") && providers.mangaEnabled) try {
                val data = withTimeoutOrNull(5000L) { MediaApiClient.jikanService(providers.jikanUrl).searchManga(query, 10) }
                if (data == null) unavailable.add("Jikan")
                data?.data.orEmpty().forEach { manga -> results.add(MediaSearchResultItem(
                    id = "jikan_manga_${manga.malId}", title = manga.titleEnglish?.takeIf { it.isNotBlank() } ?: manga.title?.takeIf { it.isNotBlank() } ?: "Manga",
                    mediaType = "manga", posterUrl = manga.images?.jpg?.largeImageUrl ?: manga.images?.jpg?.imageUrl,
                    overview = manga.synopsis, rating = manga.score, genres = manga.genres.orEmpty().mapNotNull { it.name },
                    mediaFacts = com.hanan_bhatti.cobalt.data.model.MediaFacts("Jikan", manga.url, chapterCount = manga.chapters,
                        volumeCount = manga.volumes, publicationStatus = manga.status))) }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { unavailable.add("Jikan"); Log.w("CobaltRepo", "Manga search unavailable") }
        }
        traktJob.await()
        tmdbJob.await()
        jikanJob.await()
        mangaJob.await()
        if (unavailable.isNotEmpty()) onSourceFailure(context.getString(com.hanan_bhatti.cobalt.R.string.media_search_source_unavailable, unavailable.sorted().joinToString(", ")))
        com.hanan_bhatti.cobalt.media.MediaIdentity.merge(results.toList(), providers.priority).map { row ->
            val existing = row.traktId?.let { savedItemDao.getItemByTraktId(it, row.mediaType) }
                ?: row.tmdbId?.let { savedItemDao.getItemByTmdbId(it, row.mediaType) }
            if (existing == null) row else row.copy(id = existing.id)
        }
    }

    suspend fun enrichMediaItemDetails(item: SavedItem, saveToDb: Boolean = true): SavedItem = withContext(Dispatchers.IO) {
        if (item.type != SavedItemType.MEDIA) return@withContext item
        if (item.mediaType in listOf("movie", "tv")) return@withContext com.hanan_bhatti.cobalt.media.MediaDetailHydrator.load(context, item, saveToDb, db)
        // Jikan anime and manga keep their catalogue identity and never enter account sync.
        if (item.mediaType != "anime" || !item.id.startsWith("jikan_anime_")) return@withContext item
        val id = item.id.substringAfterLast('_').toIntOrNull() ?: return@withContext item
        val streaming = try {
            withTimeoutOrNull(8_000L) { MediaApiClient.jikanService(com.hanan_bhatti.cobalt.media.MediaProviderSettings(context).jikanUrl).getAnimeStreaming(id) }
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { null }
        val providers = streaming?.data?.mapNotNull { it.name }?.filter { it.isNotBlank() }?.distinct().orEmpty()
        if (providers.isEmpty()) return@withContext item
        val enriched = item.copy(watchProviders = providers)
        if (saveToDb) db.withTransaction {
            val current = savedItemDao.getItemById(item.id)
            if (current != null && !current.isDeleted && !com.hanan_bhatti.cobalt.notes.NoteDeletionFence(context).deleted(item.id)) {
                val metadata = SavedItemEntity.fromDomainModel(enriched)
                savedItemDao.insertItem(current.copy(watchProvidersJson = metadata.watchProvidersJson))
            }
        }
        enriched
    }

    suspend fun updateItems(items: List<SavedItem>) = withContext(kotlinx.coroutines.Dispatchers.IO) {
        items.forEach {
            notePersistence.save(it)
        }
    }

    suspend fun updateItemTitleAndDescription(id: String, title: String, linkDescription: String?): Int = withContext(Dispatchers.IO) {
        val count = savedItemDao.updateTitleAndDescription(id, title, linkDescription, System.currentTimeMillis())
        try {
            savedItemDao.updateNoteSearchTitle(id, title)
            com.hanan_bhatti.cobalt.notes.NoteSearchIndex.updateTitle(db.openHelper.writableDatabase, id, title)
        } catch (_: Exception) {}
        count
    }

    suspend fun setItemPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        savedItemDao.setPinned(id, pinned, if (pinned) now else null, now)
    }

    suspend fun setItemHidden(id: String, hidden: Boolean) = withContext(Dispatchers.IO) {
        savedItemDao.setHidden(id, hidden, System.currentTimeMillis())
    }

    suspend fun setItemLocked(
        item: SavedItem,
        locked: Boolean,
        dek: ByteArray?,
        encryptLargeVideos: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        // Always load the full untruncated row from Room rather than trusting a UI projection
        // (which may have truncated TEXT/CODE content to 200 chars or redacted a locked item).
        val fresh = savedItemDao.getItemById(item.id)?.toDomain() ?: item
        if (locked && dek != null) {
            if (fresh.isEncrypted && !fresh.encryptedPayload.isNullOrBlank()) {
                savedItemDao.setLocked(fresh.id, true, now)
                return@withContext true
            }
            val loaded = if (fresh.bodyLocation == "FILE") getItemForOpen(fresh.id) ?: fresh else fresh
            val encrypted = com.hanan_bhatti.cobalt.security.ItemEncryptionManager.encryptItem(
                context = context,
                item = loaded.copy(isLocked = true, updatedAt = now),
                dek = dek,
                encryptLargeVideos = encryptLargeVideos,
                loadedBodyText = if (loaded.bodyLocation == "FILE") loaded.content else null,
            )
            savedItemDao.insertItem(SavedItemEntity.fromDomainModel(encrypted))
            true
        } else if (!locked && dek != null && fresh.isEncrypted) {
            val plain = com.hanan_bhatti.cobalt.security.ItemEncryptionManager.decryptItemPermanentlyOrNull(
                context = context,
                item = fresh.copy(isLocked = false, updatedAt = now),
                dek = dek,
            ) ?: return@withContext false
            savedItemDao.insertItem(SavedItemEntity.fromDomainModel(plain))
            true
        } else {
            savedItemDao.setLocked(fresh.id, locked, now)
            true
        }
    }

    suspend fun setFolderItemsHidden(folder: String, hidden: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val matches = savedItemDao.getAllItems()
            .filter { entity -> entity.toDomain().folders.any { it.equals(folder, ignoreCase = true) } }
        matches.forEach { entity ->
            savedItemDao.setHidden(entity.id, hidden, now)
        }
    }

    suspend fun setCategoryItemsHidden(category: SavedItemType, hidden: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val matches = savedItemDao.getAllItems()
            .filter { entity -> entity.toDomain().type == category }
        matches.forEach { entity ->
            savedItemDao.setHidden(entity.id, hidden, now)
        }
    }

    suspend fun reencryptProtectedItems(
        dek: ByteArray,
        lockedFolders: Set<String>,
        lockedCategories: Set<SavedItemType>,
        encryptLargeVideos: Boolean,
    ) = withContext(Dispatchers.IO) {
        val entities = savedItemDao.getAllItems()
        val toInsert = mutableListOf<SavedItemEntity>()
        for (entity in entities) {
            val item = entity.toDomain()
            val shouldBeEncrypted = item.isLocked ||
                item.type in lockedCategories ||
                item.folders.any { it in lockedFolders }
            if (shouldBeEncrypted && !item.isEncrypted) {
                val loaded = if (item.bodyLocation == "FILE") getItemForOpen(item.id) ?: item else item
                val encrypted = com.hanan_bhatti.cobalt.security.ItemEncryptionManager.encryptItem(
                    context = context,
                    item = loaded,
                    dek = dek,
                    encryptLargeVideos = encryptLargeVideos,
                    loadedBodyText = if (loaded.bodyLocation == "FILE") loaded.content else null,
                )
                toInsert.add(SavedItemEntity.fromDomainModel(encrypted))
            }
        }
        if (toInsert.isNotEmpty()) savedItemDao.insertItems(toInsert)
    }

    /**
     * Permanently decrypts any encrypted items that are no longer protected by
     * an individual lock, a locked folder, or a locked category.
     */
    suspend fun decryptUnprotectedItems(
        dek: ByteArray,
        lockedFolders: Set<String>,
        lockedCategories: Set<SavedItemType>,
    ) = withContext(Dispatchers.IO) {
        val entities = savedItemDao.getAllItems()
        val toInsert = mutableListOf<SavedItemEntity>()
        for (entity in entities) {
            val item = entity.toDomain()
            if (!item.isEncrypted) continue
            val stillProtected = item.isLocked ||
                item.type in lockedCategories ||
                item.folders.any { it in lockedFolders }
            if (!stillProtected) {
                val plain = com.hanan_bhatti.cobalt.security.ItemEncryptionManager.decryptItemPermanentlyOrNull(
                    context = context,
                    item = item,
                    dek = dek,
                ) ?: continue
                toInsert.add(SavedItemEntity.fromDomainModel(plain))
            }
        }
        if (toInsert.isNotEmpty()) savedItemDao.insertItems(toInsert)
    }

    /**
     * Permanently decrypts all encrypted/locked items prior to removing the primary PIN.
     * Returns the number of encrypted items that failed to decrypt (0 means safe to delete the key).
     */
    suspend fun decryptAllForPinRemoval(dek: ByteArray): Int = withContext(Dispatchers.IO) {
        var failedCount = 0
        val entities = savedItemDao.getAllItems()
        val toInsert = mutableListOf<SavedItemEntity>()
        val now = System.currentTimeMillis()
        for (entity in entities) {
            val item = entity.toDomain()
            if (item.isEncrypted) {
                val plain = com.hanan_bhatti.cobalt.security.ItemEncryptionManager.decryptItemPermanentlyOrNull(
                    context = context,
                    item = item.copy(isLocked = false),
                    dek = dek,
                )
                if (plain == null) {
                    failedCount++
                    continue
                }
                toInsert.add(SavedItemEntity.fromDomainModel(plain))
            } else if (item.isLocked) {
                savedItemDao.setLocked(item.id, false, now)
            }
        }
        if (toInsert.isNotEmpty()) savedItemDao.insertItems(toInsert)
        failedCount
    }
    private fun sanitizeItemTitle(item: SavedItem): SavedItem {
        val sanitized = ItemTitleResolver.resolveItemTitle(
            userTitle = item.title,
            displayName = null,
            type = item.type,
            timestamp = item.timestamp,
            fallbacks = context.loadTitleFallbacks()
        )
        return if (sanitized != item.title) item.copy(title = sanitized) else item
    }

    suspend fun saveItemLocallyOnly(item: SavedItem) = withContext(Dispatchers.IO) {
        val guarded = sanitizeItemTitle(item)
        fun prepare(): SavedItem {
            val itemToSave = persistLocalMedia(guarded)
            val itemSize = itemToSave.calculateSizeBytes()
            val updatedItem = itemToSave.copy(sizeBytes = itemSize, timestamp = System.currentTimeMillis())
            return updatedItem
        }
        if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(guarded)) notePersistence.save(prepare()) else {
            com.hanan_bhatti.cobalt.notes.NoteWriteLock.mutex.withLock {
                com.hanan_bhatti.cobalt.notes.NoteDeletionFence(context).requireAlive(guarded.id)
                check(savedItemDao.isItemDeleted(guarded.id) != true) { "This item is in Trash." }
                notePersistence.saveNonNoteLocked(prepare())
            }
        }
    }

    private fun persistLocalMedia(item: SavedItem): SavedItem {
        if (item.type != SavedItemType.VIDEO && item.type != SavedItemType.IMAGE && item.type != SavedItemType.AUDIO) {
            return item
        }
        var updated = item
        val destDir = getPermanentMediaDir(item.type)
        val ext = when (item.type) {
            SavedItemType.VIDEO -> "mp4"
            SavedItemType.AUDIO -> "mp4"
            else -> "jpg"
        }

        val primaryPath = if (item.type == SavedItemType.AUDIO) item.thumbnailPath else item.content
        val draftDirPrefix = File(context.filesDir, "capture_drafts").absolutePath
        fun isTemporaryPath(path: String) = path.startsWith(context.cacheDir.absolutePath) ||
            path.contains("/cache/") || path.startsWith(draftDirPrefix)
        if (!primaryPath.isNullOrBlank() && (primaryPath.startsWith("content://") || primaryPath.startsWith("file://"))) {
            val uri = android.net.Uri.parse(primaryPath)
            val permFile = File(destDir, "${item.id}-${java.util.UUID.randomUUID()}.$ext")
            val copiedBytes = com.hanan_bhatti.cobalt.media.MediaTransferUtils.copyUriToFileWithProgress(
                context = context,
                uri = uri,
                destFile = permFile,
                isVideo = item.type == SavedItemType.VIDEO,
                onProgress = { _, _, _ -> }
            )
            updated = if (item.type == SavedItemType.AUDIO) {
                updated.copy(thumbnailPath = permFile.absolutePath)
            } else {
                updated.copy(
                    content = permFile.absolutePath,
                    thumbnailPath = if (updated.thumbnailPath == primaryPath) permFile.absolutePath else updated.thumbnailPath,
                    sizeBytes = copiedBytes
                )
            }
        } else if (!primaryPath.isNullOrBlank() && primaryPath.startsWith("/") && isTemporaryPath(primaryPath)) {
            val sourceFile = File(primaryPath)
            if (sourceFile.exists() && sourceFile.length() > 0) {
                val permFile = File(destDir, "${item.id}-${java.util.UUID.randomUUID()}.$ext")
                if (permFile.exists()) permFile.delete()
                if (sourceFile.renameTo(permFile)) {
                    updated = if (item.type == SavedItemType.AUDIO) {
                        updated.copy(thumbnailPath = permFile.absolutePath)
                    } else {
                        updated.copy(
                            content = permFile.absolutePath,
                            thumbnailPath = if (updated.thumbnailPath == primaryPath) permFile.absolutePath else updated.thumbnailPath,
                            sizeBytes = permFile.length()
                        )
                    }
                } else {
                    com.hanan_bhatti.cobalt.media.MediaTransferUtils.checkFreeSpace(destDir, sourceFile.length())
                    val tempFile = File(destDir, permFile.name + ".tmp")
                    try {
                        sourceFile.inputStream().use { input ->
                            java.io.FileOutputStream(tempFile).use { output ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    output.write(buf, 0, n)
                                }
                                output.flush()
                                try { output.fd.sync() } catch (_: Exception) {}
                            }
                        }
                        if (tempFile.exists() && tempFile.length() == sourceFile.length()) {
                            if (permFile.exists()) permFile.delete()
                            if (tempFile.renameTo(permFile)) {
                                try { sourceFile.delete() } catch (_: Exception) {}
                                updated = if (item.type == SavedItemType.AUDIO) {
                                    updated.copy(thumbnailPath = permFile.absolutePath)
                                } else {
                                    updated.copy(
                                        content = permFile.absolutePath,
                                        thumbnailPath = if (updated.thumbnailPath == primaryPath) permFile.absolutePath else updated.thumbnailPath,
                                        sizeBytes = permFile.length()
                                    )
                                }
                            }
                        } else {
                            try { tempFile.delete() } catch (_: Exception) {}
                        }
                    } catch (e: Exception) {
                        try { tempFile.delete() } catch (_: Exception) {}
                        throw com.hanan_bhatti.cobalt.media.MediaTransferException(
                            com.hanan_bhatti.cobalt.media.MediaTransferUtils.toUserError(e, isVideo = item.type == SavedItemType.VIDEO),
                            e
                        )
                    }
                }
                check(if (item.type == SavedItemType.AUDIO) updated.thumbnailPath != primaryPath else updated.content != primaryPath) {
                    "The attachment could not be saved. Free storage, then retry."
                }
            } else {
                throw com.hanan_bhatti.cobalt.media.MediaTransferException(
                    com.hanan_bhatti.cobalt.media.MediaTransferError(
                        kind = com.hanan_bhatti.cobalt.media.MediaTransferErrorKind.SOURCE_UNAVAILABLE,
                        title = "Attachment unavailable",
                        message = "The temporary attachment is no longer available. Pick or share it again.",
                        retryable = false,
                        canPickReplacement = true
                    )
                )
            }
        }

        // Also persist thumbnail if it's in cacheDir or capture_drafts
        val thumbPath = updated.thumbnailPath
        if (!thumbPath.isNullOrBlank() && thumbPath.startsWith("/") &&
            isTemporaryPath(thumbPath) &&
            thumbPath != updated.content) {
            val sourceThumb = File(thumbPath)
            if (sourceThumb.exists() && sourceThumb.length() > 0) {
                val permThumb = File(getPermanentMediaDir(SavedItemType.IMAGE), "thumb_${item.id}-${java.util.UUID.randomUUID()}.jpg")
                val tempThumb = File(getPermanentMediaDir(SavedItemType.IMAGE), permThumb.name+".tmp")
                try {
                    sourceThumb.inputStream().use { input ->
                        java.io.FileOutputStream(tempThumb).use { output ->
                            input.copyTo(output)
                            output.flush()
                            try { output.fd.sync() } catch (_: Exception) {}
                        }
                    }
                    if (tempThumb.exists() && tempThumb.length() > 0) {
                        if (permThumb.exists()) permThumb.delete()
                        if (tempThumb.renameTo(permThumb)) {
                            updated = updated.copy(thumbnailPath = permThumb.absolutePath)
                        }
                    } else {
                        try { tempThumb.delete() } catch (_: Exception) {}
                    }
                } catch (e: Exception) {
                    try { tempThumb.delete() } catch (_: Exception) {}
                    updated = updated.copy(thumbnailPath = null)
                }
            } else {
                updated = updated.copy(thumbnailPath = null)
            }
        }
        if (item.type == SavedItemType.IMAGE && updated.imageAttachments.isNotEmpty()) {
            val copiedMap = HashMap<String, String>()
            if (!primaryPath.isNullOrBlank() && primaryPath != updated.content) {
                copiedMap[primaryPath] = updated.content
            }
            val nextAttachments = updated.imageAttachments.map { entry ->
                val p = entry.path
                if (p.startsWith("/") && isTemporaryPath(p)) {
                    val alreadyCopied = copiedMap[p]
                    if (alreadyCopied != null) {
                        entry.copy(path = alreadyCopied)
                    } else {
                        val src = File(p)
                        if (src.exists() && src.length() > 0) {
                            val permFile = File(destDir, "${item.id}-${java.util.UUID.randomUUID()}.$ext")
                            val tempFile = File(destDir, permFile.name + ".tmp")
                            try {
                                src.inputStream().use { input ->
                                    java.io.FileOutputStream(tempFile).use { output ->
                                        input.copyTo(output)
                                        output.flush()
                                        try { output.fd.sync() } catch (_: Exception) {}
                                    }
                                }
                                check(tempFile.exists() && tempFile.length() == src.length())
                                if (permFile.exists()) permFile.delete()
                                check(tempFile.renameTo(permFile))
                                copiedMap[p] = permFile.absolutePath
                                entry.copy(path = permFile.absolutePath)
                            } catch (e: Exception) {
                                try { tempFile.delete() } catch (_: Exception) {}
                                throw IllegalStateException("The attachment could not be saved. Check access and free storage, then retry.", e)
                            }
                        } else {
                            throw IllegalStateException("The shared attachment is no longer available. Share it to Cobalt again.")
                        }
                    }
                } else {
                    entry
                }
            }
            val cover = nextAttachments.firstOrNull()?.path
            updated = updated.copy(
                imageAttachments = nextAttachments,
                content = cover ?: updated.content,
                thumbnailPath = cover ?: updated.thumbnailPath
            )
        }
        return updated
    }

    suspend fun saveItem(item: SavedItem, mediaBytes: ByteArray? = null, descriptionIsAi: Boolean = false, onProgress: (Float) -> Unit = {}): SavedItem = withContext(Dispatchers.IO) {
        val sanitized = sanitizeItemTitle(item)
        val guarded = if (sanitized.type == SavedItemType.LINK && sanitized.content.isNotBlank()) {
            sanitized.copy(content = com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.normalizeUrl(sanitized.content.trim()))
        } else sanitized
        suspend fun persist(): SavedItem {
            val itemToSave = persistLocalMedia(guarded)
            val itemSize = when {
                itemToSave.type == SavedItemType.IMAGE && itemToSave.imageAttachments.isNotEmpty() ->
                    itemToSave.calculateSizeBytes()
                mediaBytes != null -> mediaBytes.size.toLong()
                else -> itemToSave.calculateSizeBytes()
            }
            val finalItem = itemToSave.copy(sizeBytes = itemSize, timestamp = if (itemToSave.timestamp == 0L) System.currentTimeMillis() else itemToSave.timestamp, updatedAt = System.currentTimeMillis())
            if (finalItem.type != SavedItemType.LINK) return if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(finalItem))
                notePersistence.save(finalItem, expectedUpdatedAt = itemToSave.updatedAt) else notePersistence.saveNonNoteLocked(finalItem)
            return db.withTransaction {
                val old = if (finalItem.type == SavedItemType.LINK) savedItemDao.getItemById(finalItem.id) else null
                val saved = if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(finalItem)) notePersistence.save(finalItem) else notePersistence.saveNonNoteLocked(finalItem)
                if (saved.type == SavedItemType.LINK) {
                    val previous = db.linkPreviewDao().get(saved.id)?.takeIf { it.url == saved.content }
                    val changed = previous == null || old?.linkDescription != saved.linkDescription
                    val state = previous ?: com.hanan_bhatti.cobalt.data.local.LinkPreviewEntity(saved.id, saved.content)
                    db.linkPreviewDao().put(state.copy(
                        replaceFallback = if (changed) descriptionIsAi else state.replaceFallback,
                        generation = if (changed) java.util.UUID.randomUUID().toString() else state.generation
                    ))
                }
                saved
            }
        }
        val saved = if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(guarded)) persist() else {
            com.hanan_bhatti.cobalt.notes.NoteWriteLock.mutex.withLock {
                com.hanan_bhatti.cobalt.notes.NoteDeletionFence(context).requireAlive(guarded.id)
                check(savedItemDao.isItemDeleted(guarded.id) != true) { "This item is in Trash." }
                persist()
            }
        }
        if (saved.type == SavedItemType.LINK) runCatching { com.hanan_bhatti.cobalt.links.LinkPreviewWorker.schedule(context) }
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
        saved
    }

    suspend fun processNextLinkPreview(): Boolean {
        val request = withContext(Dispatchers.IO) { db.linkPreviewDao().next() } ?: return false
        return processLinkPreview(request)
    }

    /** A stale fetch cannot overwrite a newer edit, resurrect Trash or change an imported title. */
    suspend fun processLinkPreview(request: com.hanan_bhatti.cobalt.data.local.LinkPreviewEntity, updateWidgets: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        val before = savedItemDao.getItemById(request.itemId) ?: return@withContext false
        if (before.isDeleted || before.content != request.url) return@withContext false
        val metadata = fetchLinkMetadata(request.url)
        db.withTransaction {
            val current = db.linkPreviewDao().get(request.itemId)
            if (current?.generation == request.generation && current.pending) {
                val description = com.hanan_bhatti.cobalt.links.LinkDescriptionPolicy.automatic(
                    before.linkDescription, metadata.description, current.replaceFallback)
                savedItemDao.applyLinkPreview(request.itemId, request.url, before.title, before.linkDescription,
                    metadata.title, description, metadata.imageUrl, preserveTitle = current.preserveTitle)
                val missingDescription = description.isNullOrBlank()
                val missingImage = metadata.imageUrl.isNullOrBlank() && before.linkImage.isNullOrBlank() && before.thumbnailPath.isNullOrBlank()
                val missingTitle = metadata.title.isNullOrBlank() && before.linkTitle.isNullOrBlank()
                db.linkPreviewDao().put(current.copy(replaceFallback = current.replaceFallback && metadata.description.isNullOrBlank(),
                    attempts = current.attempts + 1, pending = (missingDescription || missingImage || missingTitle) && current.attempts < 2))
            }
        }
        if (updateWidgets) com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
        true
    }

    suspend fun deleteItem(item: SavedItem): Boolean = com.hanan_bhatti.cobalt.notes.TrashManager(context, db).delete(item.id)

    suspend fun restoreDeletedItem(id: String) = com.hanan_bhatti.cobalt.notes.TrashManager(context, db).restore(id)

    suspend fun findExistingMediaItem(
        tmdbId: Int?,
        traktId: Long?,
        imdbId: String?,
        id: String,
        mediaKind: String? = null
    ): SavedItem? = withContext(Dispatchers.IO) {
        savedItemDao.findMediaItemByExternalIds(tmdbId, traktId, imdbId, id, mediaKind)?.toDomainModel()
    }

    suspend fun findExistingLink(url: String): SavedItem? = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return@withContext null
        val normalized = com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.normalizeUrl(trimmed)
        val schemeless = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
            else -> trimmed
        }.trimEnd('/')
        val alt = if (normalized.startsWith("https://", ignoreCase = true)) {
            "http://$schemeless"
        } else {
            "https://$schemeless"
        }
        savedItemDao.findLinkByUrl(
            url = normalized,
            altUrl = alt,
            rawUrl = trimmed,
            schemelessUrl = schemeless
        )?.toDomainModel()
    }

    /** Explicit user add: checks all three IDs (tmdbId, traktId, imdbId) to prevent duplicates and recover from Trash. */
    suspend fun saveEditedMediaItem(item: SavedItem): SavedItem = withContext(Dispatchers.IO) {
        val supported = item.mediaType in listOf("movie", "tv") && ((item.traktId ?: 0) > 0 || (item.tmdbId ?: 0) > 0 || !item.imdbId.isNullOrBlank())
        if (!supported) return@withContext saveItem(item)
        com.hanan_bhatti.cobalt.data.remote.trakt.TraktOutbox.saveEditedMedia(context, sanitizeItemTitle(item), db).also { com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context) }
    }

    suspend fun saveNewMediaItem(item: SavedItem): SavedItem = withContext(Dispatchers.IO) {
        require(item.type == SavedItemType.MEDIA)
        val fence = com.hanan_bhatti.cobalt.notes.NoteDeletionFence(context)
        val existing = savedItemDao.findMediaItemByExternalIds(item.tmdbId, item.traktId, item.imdbId, item.id, item.mediaType)
        if (existing != null) {
            if (!existing.isDeleted && !fence.deleted(existing.id)) {
                return@withContext existing.toDomainModel()
            }
            if (existing.isDeleted && !fence.deleted(existing.id)) {
                try {
                    restoreDeletedItem(existing.id)
                    val restored = savedItemDao.getItemById(existing.id)?.toDomainModel()
                    if (restored != null) {
                        val updated = restored.copy(
                            watchStatus = item.watchStatus ?: restored.watchStatus,
                            folders = if (item.folders.isNotEmpty()) (restored.folders + item.folders).distinct() else restored.folders,
                            updatedAt = System.currentTimeMillis()
                        )
                        saveItem(updated)
                        return@withContext updated
                    }
                } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (_: IllegalStateException) { /* Purged or expired undo, fall through to fresh capture */ }
            }
        }
        val prefix = item.id.substringBeforeLast('_', item.id) + "_"
        val providerId = item.id.substringAfterLast('_')
        val matched = item.traktId?.let { savedItemDao.getItemByTraktId(it, item.mediaType) }
            ?: item.tmdbId?.let { savedItemDao.getItemByTmdbId(it, item.mediaType) }
        if (matched != null && !fence.deleted(matched.id)) return@withContext matched.toDomainModel()
        val active = savedItemDao.activeMediaIds().firstOrNull { !fence.deleted(it) && (it == item.id || (it.startsWith(prefix) && it.endsWith("_$providerId"))) }
        val identity = active ?: if (fence.deleted(item.id) || existing?.isDeleted == true) prefix + java.util.UUID.randomUUID() + "_" + providerId else item.id
        val selected = sanitizeItemTitle(item.copy(id = identity))
        val supported = selected.mediaType in listOf("movie", "tv") &&
            ((selected.traktId ?: 0) > 0 || (selected.tmdbId ?: 0) > 0 || !selected.imdbId.isNullOrBlank())
        if (supported) {
            val saved = com.hanan_bhatti.cobalt.data.remote.trakt.TraktOutbox.saveCapturedMedia(context, selected, db)
            com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
            saved
        } else saveItem(selected).also {
            db.mediaTombstoneDao().clearMatching(selected.mediaType.orEmpty(), selected.traktId?.toString().orEmpty(),
                selected.tmdbId?.toString().orEmpty(), selected.imdbId.orEmpty())
        }
    }

    suspend fun addCustomFolder(
        folderName: String,
        colorHex: String? = null,
        iconName: String? = null,
        isPinned: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val newFolder = CustomFolderEntity(
            name = folderName,
            colorHex = colorHex,
            iconName = iconName,
            isPinned = isPinned
        )
        customFolderDao.insertFolder(newFolder)
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
    }

    suspend fun deleteCustomFolder(folderName: String) = withContext(Dispatchers.IO) {
        customFolderDao.deleteFolder(CustomFolderEntity(folderName))
        SettingsRepository(context).setFolderLocked(folderName, false)
        com.hanan_bhatti.cobalt.widget.FolioConfigStore(context).removeFolder(folderName)
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
    }

    suspend fun updateCustomFolder(folder: CustomFolderEntity) = withContext(Dispatchers.IO) {
        customFolderDao.insertFolder(folder)
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
    }

    suspend fun renameCustomFolder(oldName: String, newName: String) = withContext(Dispatchers.IO) {
        val folders = customFolderDao.getAllFolders()
        val oldFolder = folders.find { it.name == oldName } ?: CustomFolderEntity(oldName)

        // 1. Save new folder with same settings
        val newFolder = CustomFolderEntity(
            name = newName,
            colorHex = oldFolder.colorHex,
            iconName = oldFolder.iconName,
            isPinned = oldFolder.isPinned
        )
        customFolderDao.insertFolder(newFolder)

        // 2. Fetch all saved items and update their foldersJson if they contain oldName
        val allItemsList = savedItemDao.getAllItems()
        val itemsToUpdate = mutableListOf<com.hanan_bhatti.cobalt.data.local.SavedItemEntity>()
        allItemsList.forEach { entity ->
            val domain = entity.toDomain()
            if (domain.folders.contains(oldName)) {
                val updatedFolders = domain.folders.map { if (it == oldName) newName else it }
                itemsToUpdate.add(domain.copy(folders = updatedFolders).toEntity())
            }
        }
        if (itemsToUpdate.isNotEmpty()) {
            itemsToUpdate.forEach { notePersistence.save(it.toDomainModel()) }
        }

        // 3. Preserve folder lock state across rename so encrypted items never become unprotected.
        val settingsRepo = SettingsRepository(context)
        if (oldName in settingsRepo.lockedFolders.value) {
            settingsRepo.setFolderLocked(oldName, false)
            settingsRepo.setFolderLocked(newName, true)
        }

        // 4. Delete old folder
        customFolderDao.deleteFolder(oldFolder)
        com.hanan_bhatti.cobalt.widget.FolioConfigStore(context).renameFolder(oldName, newName)
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
    }

    // ----------------------------------------------------
    // GEMINI VISION OCR (TEXT EXTRACTION)
    // ----------------------------------------------------

    suspend fun extractTextFromRegion(
        bitmap: Bitmap, x: Int, y: Int, width: Int, height: Int,
        apiKey: String, model: String, sensitivity: String = "Medium", customPrompt: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val connection = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection()
        val safeX = x.coerceIn(0, bitmap.width - 1)
        val safeY = y.coerceIn(0, bitmap.height - 1)
        val cropped = if (width > 0 && height > 0) Bitmap.createBitmap(bitmap, safeX, safeY,
            width.coerceAtMost(bitmap.width - safeX), height.coerceAtMost(bitmap.height - safeY)) else bitmap
        try {
            val output = ByteArrayOutputStream()
            cropped.compress(Bitmap.CompressFormat.JPEG, 80, output)
            val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            com.hanan_bhatti.cobalt.data.remote.ai.AiGateway(context).extract(connection, encoded, sensitivity)
        } finally {
            if (cropped !== bitmap) cropped.recycle()
        }
    }

    // Helper to save a shared image/video to a local file cache
    suspend fun saveToLocalCache(fileName: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val cacheFile = File(context.cacheDir, fileName)
        FileOutputStream(cacheFile).use { fos ->
            fos.write(bytes)
            fos.flush()
            try { fos.fd.sync() } catch (_: Exception) {}
        }
        return@withContext cacheFile.absolutePath
    }

    fun getPermanentMediaDir(type: SavedItemType): File {
        val subfolder = when (type) {
            SavedItemType.IMAGE -> "images"
            SavedItemType.VIDEO -> "videos"
            SavedItemType.AUDIO -> "audio"
            else -> "misc"
        }
        val dir = File(context.filesDir, "media/$subfolder")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    suspend fun fetchLinkMetadata(urlString: String): LinkMetadata = withContext(Dispatchers.IO) {
        try {
            com.hanan_bhatti.cobalt.links.LinkMetadataExtractor.fetch(urlString)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w("CobaltRepo", "Link metadata unavailable")
            LinkMetadata(null, null, null)
        }
    }

    fun observeDeletedItemIds(): Flow<Set<String>> =
        savedItemDao.observeDeletedIds()
            .map { it.toSet() }
            .flowOn(Dispatchers.IO)

    /**
     * Finds all active items (both inline and file-backed notes) that reference [targetId] via
     * `cobalt://item/<id>` mentions. Runs streaming search over large files off the main thread.
     */
    suspend fun findBacklinks(targetId: String): List<SavedItem> = withContext(Dispatchers.IO) {
        if (targetId.isBlank()) return@withContext emptyList()
        val needle = "${com.hanan_bhatti.cobalt.notes.CobaltMentionParser.URI_PREFIX}$targetId"
        val results = LinkedHashMap<String, SavedItem>()
        savedItemDao.findInlineBacklinkItems(needle).forEach { entity ->
            if (entity.id != targetId) results[entity.id] = entity.toDomain()
        }
        val fileNoteIds = savedItemDao.activeFileNoteIds()
        for (noteId in fileNoteIds) {
            kotlin.coroutines.coroutineContext.ensureActive()
            if (noteId == targetId || noteId in results) continue
            val entity = savedItemDao.getItemById(noteId) ?: continue
            val hash = entity.contentHash ?: continue
            if (entity.bodyMissing || entity.isDeleted) continue
            val matched = runCatching {
                notePersistence.store.open(noteId, hash).use { input ->
                    streamContainsAsciiNeedle(input, needle)
                }
            }.getOrDefault(false)
            if (matched) {
                results[noteId] = entity.toDomain()
            }
        }
        results.values.sortedByDescending { it.updatedAt }
    }

    private suspend fun streamContainsAsciiNeedle(input: java.io.InputStream, needle: String): Boolean {
        val needleBytes = needle.toByteArray(Charsets.UTF_8)
        if (needleBytes.isEmpty()) return false
        val buffer = ByteArray(16 * 1024)
        var carry = ByteArray(0)
        while (true) {
            kotlin.coroutines.coroutineContext.ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            val window = if (carry.isEmpty()) buffer.copyOf(read) else carry + buffer.copyOf(read)
            if (indexOfBytes(window, needleBytes) >= 0) return true
            val keep = (needleBytes.size - 1).coerceAtMost(window.size)
            carry = if (keep > 0) window.copyOfRange(window.size - keep, window.size) else ByteArray(0)
        }
        return false
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.size > haystack.size) return -1
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    fun isVideoStoredInCobalt(item: SavedItem): Boolean {
        if (item.type != SavedItemType.VIDEO) return true
        val path = item.content
        if (path.isBlank() || !path.startsWith("/")) return false
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return false
        val cobaltRoot = context.filesDir.absolutePath
        return file.absolutePath.startsWith(cobaltRoot)
    }

    suspend fun rescueExternalVideo(
        item: SavedItem,
        onProgress: (com.hanan_bhatti.cobalt.media.MediaTransferProgress) -> Unit
    ): Result<SavedItem> = withContext(Dispatchers.IO) {
        if (item.type != SavedItemType.VIDEO) return@withContext Result.success(item)
        if (isVideoStoredInCobalt(item)) return@withContext Result.success(item)
        val source = item.content
        try {
            val destDir = getPermanentMediaDir(SavedItemType.VIDEO)
            val destFile = File(destDir, "${item.id}-${java.util.UUID.randomUUID()}.mp4")
            val bytesCopied: Long
            if (source.startsWith("content://") || source.startsWith("file://")) {
                val uri = android.net.Uri.parse(source)
                bytesCopied = com.hanan_bhatti.cobalt.media.MediaTransferUtils.copyUriToFileWithProgress(
                    context = context,
                    uri = uri,
                    destFile = destFile,
                    isVideo = true
                ) { copied, total, speed ->
                    onProgress(
                        com.hanan_bhatti.cobalt.media.MediaTransferProgress(
                            active = true,
                            bytesTransferred = copied,
                            totalBytes = total,
                            speedBytesPerSec = speed,
                            label = "Moving video to Cobalt…"
                        )
                    )
                }
            } else if (source.startsWith("/")) {
                val srcFile = File(source)
                if (!srcFile.exists() || srcFile.length() <= 0L) {
                    throw java.io.FileNotFoundException("Original video not found")
                }
                val uri = android.net.Uri.fromFile(srcFile)
                bytesCopied = com.hanan_bhatti.cobalt.media.MediaTransferUtils.copyUriToFileWithProgress(
                    context = context,
                    uri = uri,
                    destFile = destFile,
                    isVideo = true
                ) { copied, total, speed ->
                    onProgress(
                        com.hanan_bhatti.cobalt.media.MediaTransferProgress(
                            active = true,
                            bytesTransferred = copied,
                            totalBytes = total,
                            speedBytesPerSec = speed,
                            label = "Moving video to Cobalt…"
                        )
                    )
                }
            } else {
                return@withContext Result.failure(
                    com.hanan_bhatti.cobalt.media.MediaTransferException(
                        com.hanan_bhatti.cobalt.media.MediaTransferError(
                            kind = com.hanan_bhatti.cobalt.media.MediaTransferErrorKind.SOURCE_UNAVAILABLE,
                            title = "Video unavailable",
                            message = "This video reference can't be moved into Cobalt directly.",
                            retryable = false,
                            canPickReplacement = true
                        )
                    )
                )
            }
            val updated = item.copy(
                content = destFile.absolutePath,
                sizeBytes = bytesCopied,
                updatedAt = System.currentTimeMillis()
            )
            saveItemLocallyOnly(updated)
            Result.success(updated)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(
                com.hanan_bhatti.cobalt.media.MediaTransferException(
                    com.hanan_bhatti.cobalt.media.MediaTransferUtils.toUserError(t, isVideo = true),
                    t
                )
            )
        }
    }

    suspend fun ensureMediaCached(item: SavedItem): SavedItem? = withContext(Dispatchers.IO) {
        val isMedia = item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO || item.type == SavedItemType.AUDIO
        val remoteUrl = if (item.type == SavedItemType.AUDIO) item.thumbnailPath else item.content
        if (!isMedia || remoteUrl.isNullOrBlank() || (!remoteUrl.startsWith("http://") && !remoteUrl.startsWith("https://"))) {
            return@withContext null
        }

        try {
            val fence = com.hanan_bhatti.cobalt.notes.NoteDeletionFence(context)
            if (fence.deleted(item.id) || savedItemDao.isItemDeleted(item.id) == true) return@withContext null
            val destDir = getPermanentMediaDir(item.type)
            val extension = when (item.type) {
                SavedItemType.VIDEO -> "mp4"
                SavedItemType.AUDIO -> "mp4"
                else -> "jpg"
            }
            val fileName = "${item.id}-${java.util.UUID.randomUUID()}.$extension"
            val destFile = java.io.File(destDir, fileName)

            if (!destFile.exists() || destFile.length() == 0L) {
                if (destFile.exists()) destFile.delete()
                val tempFile = java.io.File(destDir, "$fileName.tmp")
                val request = okhttp3.Request.Builder().url(remoteUrl).build()
                val client = okhttp3.OkHttpClient()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body
                    body.byteStream().use { input ->
                        java.io.FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                            output.flush()
                            try { output.fd.sync() } catch (_: Exception) {}
                        }
                    }
                }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    com.hanan_bhatti.cobalt.notes.NoteBodyLeases.guarded {
                        fence.requireAlive(item.id)
                        check(tempFile.renameTo(destFile)) { "Could not publish cached media" }
                    }
                } else {
                    try { tempFile.delete() } catch (_: Exception) {}
                    return@withContext null
                }
            }

            val updatedItem = if (item.type == SavedItemType.AUDIO) {
                item.copy(thumbnailPath = destFile.absolutePath)
            } else {
                item.copy(content = destFile.absolutePath, thumbnailPath = destFile.absolutePath)
            }

            saveItemLocallyOnly(updatedItem)
            return@withContext updatedItem
        } catch (e: Exception) {
            Log.e("CobaltRepo", "Failed to cache media: ${e.message}")
            return@withContext null
        }
    }

}

data class LinkMetadata(
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null
)

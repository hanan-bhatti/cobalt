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

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [SavedItemEntity::class, CustomFolderEntity::class, NoteSearchEntity::class, TrashEntryEntity::class, LinkPreviewEntity::class, TraktOutboxEntity::class, TraktEpisodeEntity::class, TraktPlaybackEntity::class, MediaTombstoneEntity::class, NoteChunkEntity::class, NoteNodeEntity::class, NoteRootEntity::class, NoteHistoryStateEntity::class], version = 22, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun traktPlaybackDao(): TraktPlaybackDao
    abstract fun mediaTombstoneDao(): MediaTombstoneDao
    abstract fun traktEpisodeDao(): TraktEpisodeDao
    abstract fun traktOutboxDao(): TraktOutboxDao
    abstract fun linkPreviewDao(): LinkPreviewDao
    abstract fun trashDao(): TrashDao
    abstract fun savedItemDao(): SavedItemDao
    abstract fun customFolderDao(): CustomFolderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        @Volatile
        private var DECOY_INSTANCE: AppDatabase? = null

        @Volatile
        private var decoyModeActive: Boolean = false

        fun switchVaultMode(decoy: Boolean) {
            decoyModeActive = decoy
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_timestamp` ON `saved_items` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_type` ON `saved_items` (`type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_isArchived` ON `saved_items` (`isArchived`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_updatedAt` ON `saved_items` (`updatedAt`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `saved_items` ADD COLUMN `traktId` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `saved_items` ADD COLUMN `tmdbId` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `saved_items` ADD COLUMN `imdbId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `saved_items` ADD COLUMN `userRating` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `saved_items` ADD COLUMN `lastWatchedAt` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `saved_items` ADD COLUMN `showProgressJson` TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_traktId` ON `saved_items` (`traktId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_tmdbId` ON `saved_items` (`tmdbId`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_items ADD COLUMN bodyLocation TEXT NOT NULL DEFAULT 'INLINE'")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN contentHash TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN byteLength INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN formatVersion INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN preview TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN bodyMissing INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `note_search` USING FTS4(`noteId` TEXT NOT NULL, `title` TEXT NOT NULL, `bodyPrefix` TEXT NOT NULL, tokenize=unicode61)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS trash_entries (itemId TEXT NOT NULL PRIMARY KEY, deletedAt INTEGER NOT NULL, expiresAt INTEGER NOT NULL, undoOnly INTEGER NOT NULL, purgeStarted INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_trash_entries_expiresAt ON trash_entries(expiresAt)")
                // Give any previously soft-deleted rows a fresh recovery window, never expire them on upgrade.
                val now = System.currentTimeMillis()
                db.execSQL("INSERT OR IGNORE INTO trash_entries SELECT id, ?, ?, 0, 0 FROM saved_items WHERE isDeleted = 1", arrayOf(now, now + com.hanan_bhatti.cobalt.notes.TrashPolicy.RETENTION_MS))
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS link_preview_queue (itemId TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, replaceFallback INTEGER NOT NULL, pending INTEGER NOT NULL, attempts INTEGER NOT NULL, generation TEXT NOT NULL)")
                // No descriptions are copied or split. Existing bookmarks do not trigger network requests.
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_items ADD COLUMN inWatchlist INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS trakt_episode_cache (itemId TEXT NOT NULL, season INTEGER NOT NULL, number INTEGER NOT NULL, title TEXT, overview TEXT, airDate TEXT, runtime INTEGER, rating REAL, PRIMARY KEY(itemId, season, number))")
                db.execSQL("CREATE TABLE IF NOT EXISTS trakt_outbox (`key` TEXT NOT NULL PRIMARY KEY, session TEXT NOT NULL, itemId TEXT NOT NULL, action TEXT NOT NULL, payload TEXT NOT NULL, generation TEXT NOT NULL, created INTEGER NOT NULL)")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureMediaMetadata(db)
            }
        }

        // Early device-validation APKs already used v13 with thumbnails only.
        // Advance the version and inspect columns so both v13 shapes upgrade safely.
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureMediaMetadata(db)
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS note_chunks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, digest BLOB NOT NULL, data BLOB NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_note_chunks_digest ON note_chunks(digest)")
                db.execSQL("CREATE TABLE IF NOT EXISTS note_nodes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `left` INTEGER NOT NULL, `right` INTEGER NOT NULL, chunk INTEGER NOT NULL, `offset` INTEGER NOT NULL, length INTEGER NOT NULL, bytes INTEGER NOT NULL, height INTEGER NOT NULL, digest BLOB NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_note_nodes_digest ON note_nodes(digest)")
                db.execSQL("CREATE TABLE IF NOT EXISTS note_roots (owner TEXT NOT NULL, hash TEXT NOT NULL, root INTEGER NOT NULL, bytes INTEGER NOT NULL, preview TEXT NOT NULL, created INTEGER NOT NULL, staged INTEGER NOT NULL, PRIMARY KEY(owner,hash))")
                db.execSQL("CREATE TABLE IF NOT EXISTS note_history_state (noteId TEXT NOT NULL PRIMARY KEY, state TEXT NOT NULL)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS trakt_playback_cache (session TEXT NOT NULL, `key` TEXT NOT NULL, kind TEXT NOT NULL, traktId INTEGER, tmdbId INTEGER, imdbId TEXT, season INTEGER, episode INTEGER, progress REAL NOT NULL, pausedAt TEXT, PRIMARY KEY(session, `key`))")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE link_preview_queue ADD COLUMN preserveTitle INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_items ADD COLUMN imageAttachmentsJson TEXT NOT NULL DEFAULT '[]'")
                val hasVersions = db.query(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='backup_item_versions'"
                ).use { it.moveToFirst() }
                if (hasVersions) {
                    val hasCol = db.query("PRAGMA table_info(backup_item_versions)").use { cursor ->
                        val nameIdx = cursor.getColumnIndexOrThrow("name")
                        var found = false
                        while (cursor.moveToNext()) {
                            if (cursor.getString(nameIdx) == "imageAttachmentsJson") found = true
                        }
                        found
                    }
                    if (!hasCol) {
                        db.execSQL("ALTER TABLE backup_item_versions ADD COLUMN imageAttachmentsJson TEXT NOT NULL DEFAULT '[]'")
                    }
                }
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_items ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN pinnedAt INTEGER DEFAULT NULL")
                val hasVersions = db.query(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='backup_item_versions'"
                ).use { it.moveToFirst() }
                if (hasVersions) {
                    for ((col, def) in listOf("isPinned" to "INTEGER NOT NULL DEFAULT 0", "pinnedAt" to "INTEGER DEFAULT NULL")) {
                        val hasCol = db.query("PRAGMA table_info(backup_item_versions)").use { cursor ->
                            val nameIdx = cursor.getColumnIndexOrThrow("name")
                            var found = false
                            while (cursor.moveToNext()) {
                                if (cursor.getString(nameIdx) == col) found = true
                            }
                            found
                        }
                        if (!hasCol) {
                            db.execSQL("ALTER TABLE backup_item_versions ADD COLUMN $col $def")
                        }
                    }
                }
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_items ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN isEncrypted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_items ADD COLUMN encryptedPayload TEXT DEFAULT NULL")
                val hasVersions = db.query(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='backup_item_versions'"
                ).use { it.moveToFirst() }
                if (hasVersions) {
                    val cols = listOf(
                        "isLocked" to "INTEGER NOT NULL DEFAULT 0",
                        "isHidden" to "INTEGER NOT NULL DEFAULT 0",
                        "isEncrypted" to "INTEGER NOT NULL DEFAULT 0",
                        "encryptedPayload" to "TEXT DEFAULT NULL"
                    )
                    for ((col, def) in cols) {
                        val hasCol = db.query("PRAGMA table_info(backup_item_versions)").use { cursor ->
                            val nameIdx = cursor.getColumnIndexOrThrow("name")
                            var found = false
                            while (cursor.moveToNext()) {
                                if (cursor.getString(nameIdx) == col) found = true
                            }
                            found
                        }
                        if (!hasCol) {
                            db.execSQL("ALTER TABLE backup_item_versions ADD COLUMN $col $def")
                        }
                    }
                }
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_imdbId` ON `saved_items` (`imdbId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_isDeleted` ON `saved_items` (`isDeleted`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_isDeleted_orderIndex_timestamp` ON `saved_items` (`isDeleted`, `orderIndex`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_isDeleted_type` ON `saved_items` (`isDeleted`, `type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_isDeleted_isArchived` ON `saved_items` (`isDeleted`, `isArchived`)")
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_items_isDeleted_timestamp` ON `saved_items` (`isDeleted`, `timestamp`)")
            }
        }

        private fun ensureMediaMetadata(db: SupportSQLiteDatabase) {
            fun addIfMissing(table: String, column: String) {
                val exists = db.query("PRAGMA table_info(`$table`)").use { cursor ->
                    val name = cursor.getColumnIndexOrThrow("name")
                    var found = false
                    while (cursor.moveToNext()) if (cursor.getString(name) == column) found = true
                    found
                }
                if (!exists) db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` ${if (column == "playbackProgress") "REAL" else "TEXT"}")
            }
            addIfMissing("trakt_episode_cache", "thumbnailUrl")
            addIfMissing("trakt_episode_cache", "playbackProgress")
            addIfMissing("saved_items", "mediaFactsJson")
            addIfMissing("saved_items", "watchStatusOverride")
            db.execSQL("CREATE TABLE IF NOT EXISTS media_tombstones (`key` TEXT NOT NULL PRIMARY KEY, groupId TEXT NOT NULL, kind TEXT NOT NULL, provider TEXT NOT NULL, providerId TEXT NOT NULL, deletedAt INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_media_tombstones_groupId ON media_tombstones(groupId)")
            // Existing Trash records must also stay removed after this upgrade.
            val kind = "CASE WHEN lower(mediaType) IN ('tv','tv show','tv_show','show','series') THEN 'tv' ELSE 'movie' END"
            for ((provider, column) in listOf("trakt" to "traktId", "tmdb" to "tmdbId", "imdb" to "imdbId")) {
                val valid = if (provider == "imdb") "$column IS NOT NULL AND $column != ''" else "$column > 0"
                db.execSQL("INSERT OR IGNORE INTO media_tombstones SELECT ($kind) || ':$provider:' || $column, id, ($kind), '$provider', CAST($column AS TEXT), updatedAt FROM saved_items WHERE isDeleted = 1 AND upper(type) = 'MEDIA' AND lower(mediaType) IN ('movie','tv','tv show','tv_show','show','series') AND $valid")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            if (decoyModeActive) {
                return DECOY_INSTANCE ?: synchronized(this) {
                    DECOY_INSTANCE ?: Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "cobalt_decoy_db"
                    )
                    .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22)
                    .setJournalMode(JournalMode.TRUNCATE)
                    .build()
                    .also { DECOY_INSTANCE = it }
                }
            }
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cobalt_db"
                )
                .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22)
                // API 24+ includes vendor SQLite engines predating the WAL-reset fix.
                // Use one framework-managed rollback writer until a patched bundled
                // engine can replace every openHelper caller together.
                .setJournalMode(JournalMode.TRUNCATE)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        com.hanan_bhatti.cobalt.backup.BackupJournal.install(db)
                        db.execSQL("PRAGMA synchronous=EXTRA")
                    }
                })
                .build().also { INSTANCE = it }
            }
        }
    }
}

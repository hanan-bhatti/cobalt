package com.hanan_bhatti.cobalt.backup

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** Explicit stages run across real force-stop and reinstall boundaries; no user's installation is cleared. */
@RunWith(AndroidJUnit4::class)
class BackupLifecycleDeviceTest {
    companion object {
        const val FIXTURE_PASSWORD = "a test backup beside a quiet orchard"
    }
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val arguments get() = InstrumentationRegistry.getArguments()
    private fun folder() = arguments.getString("backupFolder") ?: "Cobalt-Backup-Validation-20261119"
    private fun tree() = DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents", "primary:Download/${folder()}").toString()
    private fun backend(context: Context) = DocumentBackupStorage(context, tree())
    private fun payloadText(repo: BackupRepository, record: BackupRecord) =
        ByteArrayOutputStream().also { repo.restore(record.body!!, it) }.toString("UTF-8")
    private fun marker(context: Context, mode: String) {
        FileOutputStream(File(context.filesDir, "backup-validation-ready-$mode")).use { it.write(mode.toByteArray()); it.fd.sync() }
    }
    private suspend fun awaitBackup(service: BackupService, timeout: Long): BackupProgress {
        val started = android.os.SystemClock.elapsedRealtime()
        var previous = -1
        return withTimeout(timeout) {
            service.progress.onEach { state ->
                if (state.processed != previous || !state.running) {
                    previous = state.processed
                    android.util.Log.i("BackupValidation", "${state.operation}: ${state.processed}/${state.total}, running=${state.running}, elapsed=${android.os.SystemClock.elapsedRealtime() - started}ms")
                }
            }.first { !it.running }
        }
    }
    private fun wav(frequency: Double): ByteArray {
        val samples = 800
        val data = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        data.put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(samples * 2)
        repeat(samples) { data.putShort((kotlin.math.sin(it * frequency * 2 * Math.PI / 8000) * 1000).toInt().toShort()) }
        return data.array()
    }

    @Test fun stagedLifecycleScenario() = runBlocking {
        val mode = arguments.getString("backupScenario") ?: return@runBlocking
        val context = ApplicationProvider.getApplicationContext<Context>()
        check(BuildConfig.DEBUG && context.packageName.endsWith(".backupvalidation")) {
            "Lifecycle tests require the isolated backup-validation installation."
        }
        val elevatedDocuments = mode !in setOf("verify_persisted_grant", "verify_revoked_grant")
        if (elevatedDocuments) instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.MANAGE_DOCUMENTS)
        try { withContext(Dispatchers.IO) {
            when (mode) {
                "create_500" -> create500(context)
                "restore_500" -> restore500(context)
                "kill_service" -> killService(context)
                "retry_service" -> retryService(context, checkInterrupted = true)
                "kill_manifest" -> killManifest(context)
                "retry_manifest" -> retryService(context, checkInterrupted = true, damagedPoint = true)
                "verify_persisted_grant" -> verifyPersistedGrant(context)
                "verify_revoked_grant" -> verifyRevokedGrant(context)
                else -> error("Unknown lifecycle scenario")
            }
        } } finally { if (elevatedDocuments) instrumentation.uiAutomation.dropShellPermissionIdentity() }
    }

    private suspend fun create500(context: Context) {
        val parentTree = DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents", "primary:Download")
        val parent = DocumentFile.fromTreeUri(context, parentTree)!!
        require(parent.findFile(folder()) == null) { "Choose a new validation folder." }
        check(parent.createDirectory(folder()) != null)
        val name = "backup-500-source"
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val originals = File(context.filesDir, "backup-500-originals").also { check(it.mkdirs()) }
        val repositoryId = UUID.randomUUID().toString()
        val device = UUID.randomUUID().toString()
        val key = BackupCrypto.key()
        val store = backend(context)
        try {
            assertTrue(database.savedItemDao().getAllItems().isEmpty())
            database.customFolderDao().insertBookmarkFolder(CustomFolderEntity("Research", "#6853CF", isPinned = true))
            database.customFolderDao().insertBookmarkFolder(CustomFolderEntity("Work", "#2B7C73"))
            database.customFolderDao().insertBookmarkFolder(CustomFolderEntity("Empty folder", "#AD4F72"))
            val persistence = NotePersistence(context, database)
            for (index in 0 until 500) {
                val type = when {
                    index < 480 -> SavedItemType.TEXT; index < 490 -> SavedItemType.CODE
                    index < 493 -> SavedItemType.IMAGE; index < 495 -> SavedItemType.VIDEO
                    index < 497 -> SavedItemType.AUDIO; index < 499 -> SavedItemType.LINK; else -> SavedItemType.MEDIA
                }
                val folders = buildList { if (index % 5 == 0) add("Research"); if (index % 7 == 0) add("Work") }
                var item = SavedItem(id = UUID.randomUUID().toString(), type = type, title = "Backup fixture $index",
                    content = "", folders = folders, isArchived = index % 10 == 0, timestamp = 1_800_000_000_000L + index)
                when (type) {
                    SavedItemType.TEXT, SavedItemType.CODE -> {
                        val text = if (type == SavedItemType.CODE) "fun fixture$index() = \"اردو 🙂\"\n".repeat(40)
                            else "# Saved fixture $index\nExact writing 🙂 اردو فارسی 日本語\n".repeat(40)
                        item = persistence.save(item.copy(content = text))
                    }
                    SavedItemType.IMAGE -> {
                        val file = File(originals, "image-$index.jpg")
                        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.rgb(index * 31 % 255, index * 73 % 255, index * 109 % 255))
                        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }; bitmap.recycle()
                        database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item.copy(content = file.path, thumbnailPath = file.path, extractedText = "Saved image text $index")))
                    }
                    SavedItemType.VIDEO -> {
                        val file = File(originals, "video-$index.mp4")
                        instrumentation.context.assets.open("backup/tiny-video.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
                        database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item.copy(content = file.path)))
                    }
                    SavedItemType.AUDIO -> {
                        val file = File(originals, "recording-$index.wav").also { it.writeBytes(wav((index - 495) * 110.0 + 220.0)) }
                        database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item.copy(content = "Saved transcript $index", thumbnailPath = file.path)))
                    }
                    SavedItemType.LINK -> database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item.copy(content = "https://example.invalid/backup/$index", linkDescription = "Saved link details $index")))
                    SavedItemType.MEDIA -> database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item.copy(content = "", mediaType = "movie", watchStatus = "Plan to Watch", genres = listOf("Drama"))))
                }
            }
            context.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE).edit().putString("theme_mode", "Dark").commit()
            store.write("repository.json", BackupCrypto.header(repositoryId, key, FIXTURE_PASSWORD, BackupCrypto.recoveryKey()))
            val repo = BackupRepository(store, repositoryId, key)
            val selection = BackupSelection(history = false, settings = setOf("Appearance"))
            val result = BackupEngine(context, database, repo, device, 1, selection).run(true)
            assertTrue(result.complete); assertEquals(500, result.savedItems); assertEquals(500, result.checkpoint.selectedItems)
            assertEquals(500, result.checkpoint.records.map { it.item.id }.distinct().size)
            assertEquals(50, result.checkpoint.records.count { it.item.isArchived })
            assertEquals(3, result.checkpoint.folders.size)
            repo.prune(device, result.checkpoint.boundary)
            assertEquals(500, repo.checkpoints(verifyPayloads = true).single().second.records.size)
            println("BACKUP_VALIDATION created 500 nodes; 490 notes/code, 7 original media files, 2 links, 1 Screening item; all verified.")
        } finally { database.close(); key.fill(0) }
    }

    private suspend fun restore500(context: Context) {
        val database = AppDatabase.getDatabase(context)
        assertTrue("The replacement installation must start empty.", database.savedItemDao().getAllItems().isEmpty())
        val storage = backend(context)
        val header = storage.read("repository.json", 65536)
        val key = BackupCrypto.unlock(header, FIXTURE_PASSWORD, false)
        try {
            val repo = BackupRepository(storage, BackupCrypto.headerId(header), key)
            val point = repo.checkpoints(verifyPayloads = true).single().second
            val totals = ArrayList<Int>()
            assertEquals(500 to 0, BackupRestore(context, database).restore(repo, point, point.selection, true) { _, total -> totals.add(total) })
            assertTrue(totals.all { it == 500 })
            val restored = database.savedItemDao().getAllItems()
            assertEquals(500, restored.size); assertEquals(500, restored.map { it.id }.distinct().size)
            assertEquals(point.records.map { it.item.id }.toSet(), restored.map { it.id }.toSet())
            assertEquals(3, database.customFolderDao().getAllFolders().size)
            assertEquals("Dark", context.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE).getString("theme_mode", null))
            val noteStore = PrivateMarkdownStore(context, database = database)
            point.records.forEach { record ->
                val item = database.savedItemDao().getItemById(record.item.id)!!
                assertEquals(record.item.title, item.title); assertEquals(record.item.isArchived, item.isArchived)
                assertEquals(record.item.folders, item.toDomainModel().folders)
                record.body?.let { body ->
                    assertEquals(body.sha256, item.contentHash)
                    assertEquals(payloadText(repo, record), noteStore.open(item.id, item.contentHash!!).bufferedReader().use { it.readText() })
                    assertEquals(1, database.savedItemDao().noteSearchCount(item.id))
                }
                record.assets.forEach { (field, payload) ->
                    val path = if (field == "content") item.content else item.thumbnailPath!!
                    assertTrue(File(path).isFile)
                    assertEquals(payload.sha256, File(path).inputStream().use { PrivateMarkdownStore.digest(it) })
                    assertEquals(record.assetExtensions[field], File(path).extension)
                }
                if (record.item.type == SavedItemType.VIDEO) assertTrue(File(item.thumbnailPath!!).isFile)
                if (record.item.type == SavedItemType.AUDIO) assertEquals(record.item.content, item.content)
            }
            assertEquals(0 to 500, BackupRestore(context, database).restore(repo, point, point.selection, true))
            assertEquals(500, database.savedItemDao().getAllItems().size)
            println("BACKUP_VALIDATION fresh reinstall restored all 500 nodes, IDs, text hashes, original media hashes, folders, search and selected preferences; repeat restore added zero.")
        } finally { key.fill(0) }
    }

    private suspend fun killService(context: Context) {
        noteDatabaseReadiness(context).first { it }
        val database = AppDatabase.getDatabase(context)
        assertEquals(500, database.savedItemDao().getAllItems().size)
        val header = backend(context).read("repository.json", 65536)
        val key = BackupCrypto.unlock(header, FIXTURE_PASSWORD, false)
        val service = BackupService.get(context)
        try { service.settings.configure(BackupCrypto.headerId(header), key, header) } finally { key.fill(0) }
        val selection = BackupSelection(history = false, settings = setOf("Appearance"))
        service.settings.save(service.settings.state.value.copy(automatic = false,
            destinations = listOf(BackupDestination("device", tree(), selection = selection, label = "Validation backup"))))
        service.backupNow()
        val state = withTimeout(120_000) { service.progress.first { it.processed >= 25 || !it.running && it.error } }
        check(state.running && state.processed < state.total) { state.message.ifBlank { "The process-kill window was missed." } }
        marker(context, "kill_service")
        println("BACKUP_VALIDATION waiting for Android force-stop at ${state.processed}/${state.total} items.")
        delay(25_000)
        error("The harness did not force-stop the backup process.")
    }

    private suspend fun retryService(context: Context, checkInterrupted: Boolean, damagedPoint: Boolean = false) {
        noteDatabaseReadiness(context).first { it }
        val saved = BackupSettingsStore(context).savedProgress()
        val service = BackupService.get(context)
        if (checkInterrupted) assertTrue(service.settings.interrupted())
        if (checkInterrupted && !damagedPoint) {
            assertNotNull("The stopped transfer must retain its progress.", saved)
            assertTrue(saved!!.transferRun && !saved.completed && saved.processed > 0)
            assertTrue("Reopening the app must retain the displayed progress.",
                backupFraction(service.progress.value) >= backupFraction(saved))
            println("BACKUP_VALIDATION preserved ${saved.processed}/${saved.total} items and ${backupFraction(saved)} displayed progress after force-stop.")
        }
        val destination = service.settings.state.value.destinations.single()
        val key = service.settings.key()!!
        try {
            val reader = BackupRepository(backend(context), service.settings.state.value.repositoryId, key)
            val existing = reader.checkpoints(verifyPayloads = true)
            assertTrue(existing.isNotEmpty()); existing.forEach { assertEquals(500, it.second.records.size) }
            if (damagedPoint) assertTrue(reader.warnings.isNotEmpty())
            val objects = reader.storage.list("objects").size
            service.backupNow()
            val done = awaitBackup(service, 300_000)
            assertFalse(done.message, done.error)
            assertFalse(service.settings.interrupted())
            assertEquals(500, service.settings.state.value.destinations.single().savedItems)
            assertEquals(500, service.settings.state.value.destinations.single().selectedItems)
            assertEquals(0, service.pending.value)
            val finished = BackupRepository(backend(context), service.settings.state.value.repositoryId, key)
                .checkpoints(service.settings.state.value.deviceId, verifyPayloads = true)
            assertTrue(finished.any { it.second.complete && it.second.records.size == 500 })
            assertEquals(objects, reader.storage.list("objects").size)
            assertEquals(500, AppDatabase.getDatabase(context).savedItemDao().getAllItems().size)
            println("BACKUP_VALIDATION interrupted ${if (damagedPoint) "manifest write" else "service backup"} retried: 500 verified nodes, no duplicate objects or live items, pending zero.")
        } finally { key.fill(0) }
    }

    private suspend fun killManifest(context: Context) {
        noteDatabaseReadiness(context).first { it }
        val service = BackupService.get(context)
        val config = service.settings.state.value
        val key = service.settings.key()!!
        val actual = backend(context)
        val fault = object : BackupStorage by actual {
            override fun write(path: String, data: ByteArray) {
                if ("/checkpoints/" in path) {
                    actual.write(path, data.copyOf(data.size / 2))
                    marker(context, "kill_manifest")
                    println("BACKUP_VALIDATION waiting for Android force-stop after a half-written manifest.")
                    Thread.sleep(25_000)
                    error("The harness did not stop the manifest publication.")
                }
                actual.write(path, data)
            }
        }
        service.settings.markInterrupted()
        try {
            val repo = BackupRepository(fault, config.repositoryId, key)
            BackupEngine(context, AppDatabase.getDatabase(context), repo, config.deviceId, config.policyVersion,
                config.destinations.single().selection, allowNoop = false).run(true)
        } finally { key.fill(0) }
    }

    private suspend fun verifyPersistedGrant(context: Context) {
        val uri = android.net.Uri.parse(tree())
        val permission = context.contentResolver.persistedUriPermissions.singleOrNull { it.uri == uri }
        assertNotNull("Select the validation folder in Android's real folder picker first.", permission)
        assertTrue(permission!!.isReadPermission && permission.isWritePermission)
        noteDatabaseReadiness(context).first { it }
        val service = BackupService.get(context)
        assertEquals(tree(), service.settings.state.value.destinations.single().location)
        val key = service.settings.key()!!
        try {
            val repo = BackupRepository(backend(context), service.settings.state.value.repositoryId, key)
            assertTrue(repo.checkpoints(verifyPayloads = true).any { it.second.complete && it.second.records.size == 500 })
            service.backupNow()
            val done = awaitBackup(service, 300_000)
            assertFalse(done.message, done.error)
            assertEquals(500, service.settings.state.value.destinations.single().savedItems)
            assertEquals(0, service.pending.value)
            println("BACKUP_VALIDATION actual persisted read/write folder grant survived process restart; 500-item production backup passed without shell document permissions.")
        } finally { key.fill(0) }
    }

    private suspend fun verifyRevokedGrant(context: Context) {
        noteDatabaseReadiness(context).first { it }
        val uri = android.net.Uri.parse(tree())
        assertTrue(context.contentResolver.persistedUriPermissions.any { it.uri == uri })
        val service = BackupService.get(context)
        assertFalse(service.settings.state.value.automatic)
        val before = service.settings.state.value.destinations.single()
        assertTrue("A complete backup must exist before revoking access.", before.lastBackup > 0)
        context.contentResolver.releasePersistableUriPermission(uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertFalse(context.contentResolver.persistedUriPermissions.any { it.uri == uri })
        val database = AppDatabase.getDatabase(context)
        val note = database.savedItemDao().getAllItems().first { it.type == SavedItemType.TEXT.name }.toDomainModel()
        NotePersistence(context, database).save(note.copy(content = "Saved while backup folder access was lost 🙂 اردو", bodyLoaded = true),
            expectedUpdatedAt = note.updatedAt)
        service.backupNow()
        val done = awaitBackup(service, 120_000)
        assertTrue(done.message, done.error)
        assertEquals("Folder access was lost. Choose the save location again, then retry.", done.message)
        val after = service.settings.state.value.destinations.single()
        assertEquals(before.lastBackup, after.lastBackup)
        assertEquals(before.acknowledged, after.acknowledged)
        assertEquals(before.recoveredSequence, after.recoveredSequence)
        assertTrue("The saved edit must stay queued for retry.", service.pending.value > 0)
        assertEquals(500, database.savedItemDao().getAllItems().size)
        println("BACKUP_VALIDATION revoked real folder permission: actionable error, previous complete backup unchanged, saved edit still pending, all 500 live nodes kept.")
    }
}

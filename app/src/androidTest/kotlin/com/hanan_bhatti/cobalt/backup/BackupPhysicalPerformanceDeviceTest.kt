package com.hanan_bhatti.cobalt.backup

import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.NotePersistence
import com.hanan_bhatti.cobalt.notes.PrivateMarkdownStore
import com.hanan_bhatti.cobalt.notes.noteDatabaseReadiness
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Explicit, app-scoped measurements; never target the user's regular installation. */
@RunWith(AndroidJUnit4::class)
class BackupPhysicalPerformanceDeviceTest {
    private val arguments get() = InstrumentationRegistry.getArguments()
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var report: JSONObject
    private val password = "a test backup beside a quiet orchard"

    private suspend fun <T> measured(name: String, block: suspend () -> T): T {
        val active = AtomicBoolean(true)
        val peakPss = AtomicLong(Debug.getPss())
        val sampler = Thread {
            while (active.get()) {
                peakPss.accumulateAndGet(Debug.getPss(), ::maxOf)
                Thread.sleep(500)
            }
        }.apply { isDaemon = true; start() }
        val started = SystemClock.elapsedRealtimeNanos()
        val cpu = Process.getElapsedCpuTime()
        try {
            return block()
        } finally {
            val elapsedMs = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000
            val cpuMs = Process.getElapsedCpuTime() - cpu
            active.set(false); sampler.join(1000)
            val metric = JSONObject().put("name", name)
                .put("elapsedMs", elapsedMs)
                .put("cpuMs", cpuMs)
                .put("peakPssKb", peakPss.get())
                .put("javaHeapBytes", Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory())
            report.getJSONArray("measurements").put(metric)
            android.util.Log.i("CobaltPerformanceValidation", metric.toString())
        }
    }

    private suspend fun waitUntil(timeout: Long = 180_000, condition: () -> Boolean) = withTimeout(timeout) {
        while (!condition()) delay(200)
    }

    private suspend fun idle(service: BackupService) = waitUntil { !service.progress.value.running }

    private suspend fun fingerprint(): JSONObject = withContext(Dispatchers.IO) {
        val rows = database.savedItemDao().getAllItems()
        val store = PrivateMarkdownStore(context, database = database)
        val signatures = JSONArray()
        var bodies = 0
        var media = 0
        for (row in rows.sortedBy { it.id }) {
            val item = row.toDomainModel()
            val signature = JSONObject().put("id", item.id).put("type", item.type.name)
                .put("title", item.title).put("folders", JSONArray(item.folders))
            if (NotePersistence.isNote(item)) {
                val hash = requireNotNull(row.contentHash)
                assertEquals(hash, store.open(item.id, hash).use { PrivateMarkdownStore.digest(it) })
                assertEquals(1, database.savedItemDao().noteSearchCount(item.id))
                signature.put("bodySha256", hash); bodies++
            }
            val original = when (item.type) {
                SavedItemType.IMAGE, SavedItemType.VIDEO -> item.content.takeIf(BackupExporter::localPath)
                SavedItemType.AUDIO -> item.thumbnailPath?.takeIf(BackupExporter::localPath) ?: item.content.takeIf(BackupExporter::localPath)
                else -> null
            }
            if (original != null) {
                val file = File(original)
                assertTrue(file.isFile)
                signature.put("originalSha256", file.inputStream().use { PrivateMarkdownStore.digest(it) }); media++
            }
            signatures.put(signature)
        }
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
        JSONObject().put("items", rows.size).put("bodiesVerified", bodies)
            .put("originalMediaVerified", media).put("signatures", signatures)
    }

    private suspend fun seed() {
        assertTrue("Only a fresh disposable installation may be seeded.", database.savedItemDao().getAllItems().isEmpty())
        val service = BackupService.get(context)
        service.update(service.settings.state.value.copy(automatic = false, wifiOnly = false))
        val storage = FileBackupStorage(File(context.filesDir, "physical-golden"))
        val header = storage.read("repository.json", 65536)
        val key = measured("password_unlock") { BackupCrypto.unlock(header, password, false) }
        try {
            val repo = BackupRepository(storage, BackupCrypto.headerId(header), key)
            val point = measured("golden_integrity_check") { repo.checkpoints(verifyPayloads = true).single().second }
            assertEquals(500, point.records.size)
            assertEquals(500 to 0, measured("fresh_local_restore_500") {
                BackupRestore(context, database).restore(repo, point, point.selection, true)
            })
            val result = measured("restored_content_verification") { fingerprint() }
            assertEquals(500, result.getInt("items")); assertEquals(490, result.getInt("bodiesVerified"))
            assertEquals(7, result.getInt("originalMediaVerified"))
            File(context.filesDir, "physical-seed-fingerprint.json").writeText(result.toString())
            report.put("items", 500)
        } finally { key.fill(0) }
    }

    private suspend fun local() {
        assertEquals(500, database.savedItemDao().getAllItems().size)
        val directory = File(context.filesDir, "physical-local-${UUID.randomUUID()}").also { check(it.mkdirs()) }
        val key = BackupCrypto.key()
        val repo = BackupRepository(FileBackupStorage(directory), UUID.randomUUID().toString(), key)
        try {
            val selection = BackupSelection(history = false, settings = emptySet())
            val device = UUID.randomUUID().toString()
            val first = measured("local_engine_full_backup_500") {
                BackupEngine(context, database, repo, device, 1, selection).run(true)
            }
            assertTrue(first.complete); assertEquals(500, first.savedItems)
            val objects = repo.storage.list("objects").size
            val second = measured("local_engine_unchanged_backup_500") {
                BackupEngine(context, database, repo, device, 1, selection).run(true)
            }
            assertTrue(second.complete); assertEquals(500, second.savedItems)
            assertEquals(objects, repo.storage.list("objects").size)
            measured("local_full_integrity_check") { second.checkpoint.records.forEach(repo::verify) }
            report.put("items", 500).put("objects", objects).put("encryptedBytes", repo.size())
        } finally { key.fill(0) }
    }

    private suspend fun configure(service: BackupService) {
        service.update(service.settings.state.value.copy(automatic = false, wifiOnly = false))
        if (service.settings.key() == null) {
            service.create(password)
            waitUntil { service.recoveryKey.value != null && !service.progress.value.running }
            service.confirmRecovery(requireNotNull(service.recoveryKey.value).takeLast(8))
            waitUntil { service.settings.state.value.repositoryId.isNotEmpty() && !service.progress.value.running }
        }
    }

    private suspend fun cloud() {
        assertEquals(500, database.savedItemDao().getAllItems().size)
        val input = JSONObject(File(context.filesDir, "physical-input.json").readText())
        val service = BackupService.get(context)
        configure(service)
        val url = input.getString("url").trimEnd('/') + "/phone-" + service.settings.state.value.repositoryId
        measured("cloud_connect") {
            service.cloudFolder(url, input.getString("user"), input.getString("password"))
            waitUntil { service.settings.state.value.destinations.any { it.location == url } && !service.progress.value.running }
        }
        suspend fun full(name: String) {
            idle(service)
            val before = service.settings.state.value.destinations.single { it.location == url }.lastAttempt
            measured(name) {
                service.backupNow()
                waitUntil(1_800_000) { !service.progress.value.running &&
                    service.settings.state.value.destinations.single { it.location == url }.lastAttempt > before }
            }
            val destination = service.settings.state.value.destinations.single { it.location == url }
            assertEquals(destination.error, "", destination.error)
            assertEquals(500, destination.savedItems); assertEquals(500, destination.selectedItems)
        }
        full("cloud_service_full_backup_500")
        val lastFull = service.settings.state.value.destinations.single { it.location == url }.lastBackup
        service.update(service.settings.state.value.copy(automatic = true, wifiOnly = false))
        val notes = database.savedItemDao().getAllItems().filter { NotePersistence.isNote(it.toDomainModel()) }.take(3)
        notes.forEachIndexed { index, row ->
            measured("recent_change_copy_${index + 1}") {
                NotePersistence(context, database).save(row.toDomainModel().copy(
                    content = "Physical performance revision $index 🙂 اردو\n".repeat(80), bodyLoaded = true),
                    expectedUpdatedAt = row.updatedAt)
                val boundary = BackupJournal(database).boundary()
                waitUntil(180_000) { !service.progress.value.running &&
                    service.settings.state.value.destinations.single { it.location == url }.recoveredSequence >= boundary }
            }
            assertEquals(lastFull, service.settings.state.value.destinations.single { it.location == url }.lastBackup)
        }
        service.update(service.settings.state.value.copy(automatic = false))
        full("cloud_service_warm_backup_500")
        val result = measured("source_content_verification") { fingerprint() }
        File(context.filesDir, "physical-source-fingerprint.json").writeText(result.toString())
        report.put("items", 500).put("url", url).put("pending", service.pending.value)
    }

    private suspend fun freshCloudRestore() {
        assertTrue("Fresh restore requires an empty disposable installation.", database.savedItemDao().getAllItems().isEmpty())
        val input = JSONObject(File(context.filesDir, "physical-input.json").readText())
        val storage = WebDavBackupStorage(input.getString("restoreUrl"), input.getString("user"), input.getString("password"))
        val header = measured("cloud_header_read") { storage.read("repository.json", 65536) }
        val key = measured("cloud_password_unlock") { BackupCrypto.unlock(header, password, false) }
        try {
            val repo = BackupRepository(storage, BackupCrypto.headerId(header), key)
            val point = measured("cloud_restore_point_discovery") { repo.checkpoints().first { it.second.complete }.second }
            assertEquals(500, point.records.size)
            assertEquals(500 to 0, measured("fresh_cloud_restore_500") {
                BackupRestore(context, database).restore(repo, point, point.selection, true)
            })
            assertEquals(0 to 500, measured("repeat_cloud_restore_500") {
                BackupRestore(context, database).restore(repo, point, point.selection, true)
            })
            val result = measured("fresh_cloud_content_verification") { fingerprint() }
            File(context.filesDir, "physical-restored-fingerprint.json").writeText(result.toString())
            report.put("items", result.getInt("items")).put("repeatRestoreAdded", 0)
        } finally { key.fill(0) }
    }

    /** Continue a completed full-copy measurement without recopying its cold baseline. */
    private suspend fun recentAndWarm() {
        assertEquals(500, database.savedItemDao().getAllItems().size)
        val input = JSONObject(File(context.filesDir, "physical-input.json").readText())
        val service = BackupService.get(context).also { it.start() }
        val url = input.getString("url").trimEnd('/') + "/phone-" + service.settings.state.value.repositoryId
        assertTrue(service.settings.state.value.destinations.any { it.location == url && it.lastBackup > 0 })
        val lastFull = service.settings.state.value.destinations.single { it.location == url }.lastBackup
        service.update(service.settings.state.value.copy(automatic = true, wifiOnly = false))
        val token = UUID.randomUUID().toString()
        val notes = database.savedItemDao().getAllItems().filter { NotePersistence.isNote(it.toDomainModel()) }.take(3)
        notes.forEachIndexed { index, row ->
            measured("recent_change_copy_${index + 1}") {
                NotePersistence(context, database).save(row.toDomainModel().copy(
                    content = "Physical performance revision $token/$index 🙂 اردو\n".repeat(80), bodyLoaded = true),
                    expectedUpdatedAt = row.updatedAt)
                val boundary = BackupJournal(database).boundary()
                var lastTrace = 0L
                waitUntil(600_000) {
                    val destination = service.settings.state.value.destinations.single { it.location == url }
                    if (SystemClock.elapsedRealtime() - lastTrace >= 5_000) {
                        lastTrace = SystemClock.elapsedRealtime()
                        val state = JSONObject().put("target", boundary).put("recovered", destination.recoveredSequence)
                            .put("running", service.progress.value.running).put("operation", service.progress.value.operation)
                            .put("message", service.progress.value.message).put("error", destination.error)
                            .put("inventoryReady", service.inventory.value.ready).put("pending", service.pending.value)
                            .put("migrationPaused", com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(context))
                            .put("startupPaused", com.hanan_bhatti.cobalt.notes.StartupCrashGuard.shouldPause(context))
                        report.put("latestRecentState", state)
                        android.util.Log.i("CobaltPerformanceValidation", state.toString())
                    }
                    !service.progress.value.running && destination.recoveredSequence >= boundary
                }
            }
            assertEquals(lastFull, service.settings.state.value.destinations.single { it.location == url }.lastBackup)
        }
        service.update(service.settings.state.value.copy(automatic = false))
        val before = service.settings.state.value.destinations.single { it.location == url }.lastAttempt
        measured("cloud_service_warm_backup_500") {
            service.backupNow()
            waitUntil(1_800_000) { !service.progress.value.running &&
                service.settings.state.value.destinations.single { it.location == url }.lastAttempt > before }
        }
        val destination = service.settings.state.value.destinations.single { it.location == url }
        assertEquals("", destination.error); assertEquals(500, destination.savedItems)
        File(context.filesDir, "physical-source-fingerprint.json").writeText(fingerprint().toString())
        report.put("items", 500).put("url", url).put("pending", service.pending.value)
    }

    private suspend fun scrollSeed() {
        val service = BackupService.get(context)
        service.update(service.settings.state.value.copy(automatic = false))
        idle(service)
        val storage = FileBackupStorage(File(context.filesDir, "physical-long-scroll"))
        val header = storage.read("repository.json", 65536)
        val key = BackupCrypto.unlock(header, password, false)
        try {
            val repo = BackupRepository(storage, BackupCrypto.headerId(header), key)
            val point = repo.checkpoints(verifyPayloads = true).single().second
            assertEquals(4, point.records.size)
            measured("restore_long_scroll_fixture") {
                BackupRestore(context, database).restore(repo, point, point.selection, false)
            }
            val result = fingerprint()
            assertEquals(504, result.getInt("items"))
            for (record in point.records) {
                val row = database.savedItemDao().getAllItems().single { it.id == record.item.id }
                assertEquals(record.body!!.sha256, row.contentHash)
            }
            File(context.filesDir, "physical-scroll-before-fingerprint.json").writeText(result.toString())
            report.put("items", 504).put("longNotes", 4)
        } finally { key.fill(0) }
    }

    @Test fun explicitPhysicalPerformanceScenario() = runBlocking {
        val stage = arguments.getString("physicalScenario") ?: return@runBlocking
        context = ApplicationProvider.getApplicationContext()
        check(BuildConfig.DEBUG && context.packageName.endsWith(".backupvalidation")) {
            "Physical tests require a separate, disposable backup-validation package."
        }
        check(StatFs(context.filesDir.path).availableBytes > 512L * 1024 * 1024) { "Insufficient safe test headroom." }
        check(context.getSystemService(PowerManager::class.java).currentThermalStatus < PowerManager.THERMAL_STATUS_SEVERE) {
            "Wait for the phone to cool before measuring performance."
        }
        report = JSONObject().put("stage", stage).put("package", context.packageName)
            .put("debuggable", true).put("model", Build.MODEL).put("sdk", Build.VERSION.SDK_INT)
            .put("freeBytesBefore", StatFs(context.filesDir.path).availableBytes).put("measurements", JSONArray())
        noteDatabaseReadiness(context).first { it }
        database = AppDatabase.getDatabase(context)
        try {
            when (stage) {
                "seed" -> seed()
                "local" -> local()
                "cloud" -> cloud()
                "recent" -> recentAndWarm()
                "restore" -> freshCloudRestore()
                "scroll_seed" -> scrollSeed()
                else -> error("Unknown physical scenario")
            }
            report.put("passed", true)
        } finally {
            File(context.filesDir, "physical-$stage.json").writeText(report.toString(2))
        }
    }
}

package com.hanan_bhatti.cobalt.backup

import android.content.Context
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.SecretPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class BackupSettingsStore(private val context: Context) {
    private val restoreDirectory = java.io.File(context.filesDir, "backup-restore-requests")
    private val prefs=context.getSharedPreferences("cobalt_backup",Context.MODE_PRIVATE)
    private val secrets=SecretPreferences(prefs,"cobalt_backup")
    private val adapter=BackupRepository.moshi.adapter(BackupConfig::class.java)
    private val progressAdapter = BackupRepository.moshi.adapter(BackupPersistedProgress::class.java)
    private val mutable=MutableStateFlow(prefs.getString("config",null)?.let { runCatching { adapter.fromJson(it) }.getOrNull() } ?: BackupConfig())
    val state=mutable.asStateFlow()
    @Synchronized fun save(config:BackupConfig) { check(prefs.edit().putString("config",adapter.toJson(config)).commit());mutable.value=config }
    fun key():ByteArray? = secrets.get("repository_key")?.let(BackupCrypto::decode)
    fun header():ByteArray? = prefs.getString("repository_header",null)?.toByteArray(Charsets.UTF_8)
    fun configure(id:String,key:ByteArray,header:ByteArray) {
        secrets.putAll(mapOf("repository_key" to BackupCrypto.encode(key)))
        check(prefs.edit().putString("repository_header",header.toString(Charsets.UTF_8)).commit())
        save(state.value.copy(repositoryId=id))
    }
    private fun credential(destination:BackupDestination)="cloud_"+BackupCrypto.sha("${destination.location}:${destination.username}".toByteArray())
    fun cloudPassword(destination:BackupDestination)=secrets.get(credential(destination)).orEmpty()
    fun cloudPassword(destination:BackupDestination,password:String){secrets.putAll(mapOf(credential(destination) to password))}
    fun forgetCloud(destination:BackupDestination){secrets.putAll(mapOf(credential(destination) to null))}
    fun markInterrupted(session: String? = null){ check(prefs.edit().putBoolean("running",true)
        .apply { if (session == null) remove("active_transfer_session") else putString("active_transfer_session", session) }.commit()) }
    fun markFinished(){ check(prefs.edit().putBoolean("running",false).remove("active_transfer_session").commit()) }
    fun interrupted()=prefs.getBoolean("running",false)
    @Synchronized fun rememberProgress(progress: BackupProgress) {
        if (!progress.transferRun) return
        val active = prefs.getString("active_transfer_session", null)
        if (active != null && active != progress.sessionId || progress.running && !interrupted()) return
        check(prefs.edit().putString("transfer_progress", progressJson(progress)).commit())
    }
    private fun progressJson(progress: BackupProgress): String {
        val value = progress.copy(available = emptyList(), restoreSource = null, issues = emptyList(),
            uploadBytesPerSecond = 0, transferUpdatedAt = 0, phaseStartedAt = 0)
        return progressAdapter.toJson(BackupPersistedProgress(state.value.repositoryId, state.value.policyVersion, value))
    }
    @Synchronized fun beginTransfer(progress: BackupProgress) {
        check(prefs.edit().putBoolean("running", true).putString("active_transfer_session", progress.sessionId)
            .putString("transfer_progress", progressJson(progress)).commit())
    }
    @Synchronized fun finishTransfer(progress: BackupProgress, interrupted: Boolean) {
        check(prefs.edit().putBoolean("running", interrupted)
            .apply { if (interrupted) putString("active_transfer_session", progress.sessionId) else remove("active_transfer_session") }
            .putString("transfer_progress", progressJson(progress)).commit())
    }
    fun savedProgress(): BackupProgress? = prefs.getString("transfer_progress", null)?.let { json ->
        runCatching { progressAdapter.fromJson(json) }.getOrNull()?.takeIf {
            it.progress.restoreRun || it.repositoryId == state.value.repositoryId && it.policyVersion == state.value.policyVersion
        }?.progress
    }
    fun interruptedTransfer(): Boolean = interrupted() && savedProgress()?.let { it.transferRun && !it.completed &&
        prefs.getString("active_transfer_session", null) == it.sessionId } == true
    fun restoredProgress(): BackupProgress? = savedProgress()?.let {
        it.copy(running = false, paused = it.paused || it.running && !it.completed,
            uploadBytesPerSecond = 0, transferUpdatedAt = 0, phaseStartedAt = 0,
            message = if (it.running && !it.completed) {
                context.getString(if (it.restoreRun) R.string.backup_progress_restore_interrupted else R.string.backup_progress_backup_interrupted)
            } else it.message)
    }
    fun dismissLiveUpdate(session: String) { check(prefs.edit().putString("dismissed_live_update", session).commit()) }
    fun liveUpdateDismissed(session: String) = prefs.getString("dismissed_live_update", null) == session

    /** The selected restore point is encrypted; its key and cloud credential use Android Keystore. */
    fun rememberRestore(request: BackupRestoreRequest, key: ByteArray, password: String) {
        val id = java.util.UUID.randomUUID().toString()
        check(restoreDirectory.isDirectory || restoreDirectory.mkdirs()) { context.getString(R.string.backup_restore_recovery_prepare_failed) }
        val data = BackupRepository.moshi.adapter(BackupRestoreRequest::class.java).toJson(request).toByteArray()
        require(data.size <= BackupRepository.MAX_MANIFEST)
        val file = android.util.AtomicFile(java.io.File(restoreDirectory, "$id.bin"))
        val output = file.startWrite()
        try { output.write(BackupCrypto.seal(key, "Cobalt-restore:$id", data)); file.finishWrite(output) }
        catch (failure: Throwable) { file.failWrite(output); throw failure }
        // A single encrypted preference commit switches the request and its credentials together.
        secrets.putAll(mapOf("restore_session" to id, "restore_key" to BackupCrypto.encode(key), "restore_password" to password))
        // Only the currently committed private request can be resumed. Never touch backup folders.
        restoreDirectory.listFiles().orEmpty().filter { it.name != "$id.bin" && it.name.matches(Regex("[a-f0-9-]{36}\\.bin(\\.bak|\\.new)?")) }
            .forEach { it.delete() }
    }
    fun savedRestore(): Pair<BackupRestoreRequest, ByteArray> {
        val id = secrets.get("restore_session") ?: error(context.getString(R.string.backup_restore_resume_open_folder))
        require(id.matches(Regex("[a-f0-9-]{36}")))
        val key = secrets.get("restore_key")?.let(BackupCrypto::decode) ?: error(context.getString(R.string.backup_restore_resume_unlock))
        try {
            val encrypted = android.util.AtomicFile(java.io.File(restoreDirectory, "$id.bin")).openRead().use { it.readLimited(BackupRepository.MAX_MANIFEST + 64) }
            val request = requireNotNull(BackupRepository.moshi.adapter(BackupRestoreRequest::class.java).fromJson(
                BackupCrypto.open(key, "Cobalt-restore:$id", encrypted).toString(Charsets.UTF_8)))
            return request to key
        } catch (failure: Throwable) { key.fill(0); throw failure }
    }
    fun restorePassword() = secrets.get("restore_password").orEmpty()
    fun hasRestoreRequest() = secrets.get("restore_session") != null
    fun clearRestore() {
        val id = secrets.get("restore_session")
        secrets.putAll(mapOf("restore_session" to null, "restore_key" to null, "restore_password" to null))
        if (id != null && id.matches(Regex("[a-f0-9-]{36}"))) android.util.AtomicFile(java.io.File(restoreDirectory, "$id.bin")).delete()
    }
}

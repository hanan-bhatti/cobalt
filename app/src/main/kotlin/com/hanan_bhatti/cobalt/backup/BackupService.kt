package com.hanan_bhatti.cobalt.backup

import android.content.Context
import com.hanan_bhatti.cobalt.R
import android.content.Intent
import android.net.Uri
import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** One process-wide coordinator. WorkManager and foreground catch-up share this gate. */
class BackupService private constructor(private val context:Context) {
    companion object {
        @Volatile private var instance:BackupService?=null
        fun get(context:Context):BackupService = instance ?: synchronized(this) { instance ?: BackupService(context.applicationContext).also { instance=it } }
    }
    val settings=BackupSettingsStore(context)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val mutex=Mutex()
    private val mutable=MutableStateFlow(settings.restoredProgress() ?: BackupProgress(
        message=if(settings.interrupted()) context.getString(R.string.backup_progress_interrupted_previous) else ""))
    val progress=mutable.asStateFlow()
    private val recoveryMutable=MutableStateFlow<String?>(null)
    val recoveryKey=recoveryMutable.asStateFlow()
    private val candidatesMutable=MutableStateFlow<List<BackupDestination>>(emptyList())
    val restoreCandidates=candidatesMutable.asStateFlow()
    fun chooseRestoreSource(source:BackupDestination){candidatesMutable.value=emptyList();lockedMutable.value=source}
    fun dismissRestoreSources(){candidatesMutable.value=emptyList();restorePassword=""}
    private val lockedMutable=MutableStateFlow<BackupDestination?>(null)
    val lockedSource=lockedMutable.asStateFlow()
    private var pendingSetup:Triple<String,ByteArray,ByteArray>?=null
    private var restoreKey:ByteArray?=null
    private var restorePassword=""
    private fun restoreStorage(source:BackupDestination):BackupStorage=if(source.kind=="device")storage(source)else WebDavBackupStorage(source.location,source.username,restorePassword,
        checkCancelled = { if (stopRequested.get()) throw CancellationException("Opening backup cancelled") }, observeCall = ::observeCloudCall)
    private var restoreRepositoryId=""
    private val stopRequested=java.util.concurrent.atomic.AtomicBoolean(false)
    private var action:Job?=null
    private var activeRunJob: Job? = null
    @Volatile private var manualPending = false
    private var runStartedAt = 0L
    private var carriedElapsed = 0L
    @Volatile private var systemInterrupted = false
    private val activeCloudCalls = java.util.concurrent.ConcurrentHashMap.newKeySet<okhttp3.Call>()
    private fun observeCloudCall(call: okhttp3.Call, active: Boolean) {
        if (active) {
            activeCloudCalls.add(call)
            if (stopRequested.get()) call.cancel()
        } else activeCloudCalls.remove(call)
    }
    private var catchup:Job?=null
    private val pendingRefreshRequests = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private val catchupVersion = java.util.concurrent.atomic.AtomicLong()
    private val copiedCatchupVersion = java.util.concurrent.atomic.AtomicLong()
    private var started=false
    private val database by lazy { AppDatabase.getDatabase(context) }
    private val journal by lazy { BackupJournal(database) }
    private val listeners=ArrayList<Pair<android.content.SharedPreferences,android.content.SharedPreferences.OnSharedPreferenceChangeListener>>()
    val pending=MutableStateFlow(0)
    private val inventoryMutable = MutableStateFlow(BackupInventory())
    val inventory = inventoryMutable.asStateFlow()
    private var databaseReady = false
    private val draftChanges = MutableStateFlow(0L)
    init {
        scope.launch {
            for (request in pendingRefreshRequests) {
                delay(200)
                runCatching { updatePending() }
            }
        }
        // Never debounce a constantly active transfer: persist at most one second of progress loss.
        scope.launch {
            var last: BackupProgress? = null
            while (isActive) {
                val state = mutable.value
                if (state.transferRun && (state.running || state != last)) {
                    if (state.running && runStartedAt > 0) mutable.update { it.copy(
                        elapsedMillis = carriedElapsed + (android.os.SystemClock.elapsedRealtime() - runStartedAt).coerceAtLeast(0)) }
                    val current = mutable.value
                    runCatching { settings.rememberProgress(current) }
                    if (!manualPending || !current.running) runCatching { BackupNotifications.update(context, current) }
                    last = current
                }
                delay(1000)
            }
        }
    }
    fun start() {
        if(started)return; started=true
        scope.launch {
            noteDatabaseReadiness(context).first {it}
            run {
                database.openHelper.writableDatabase
                databaseReady = true
                scope.launch { database.savedItemDao().observeBackupInventory().combine(draftChanges) { rows, _ ->
                    val drafts = BackupDrafts(context, database).inventoryItems()
                    BackupInventory(rows.map { it.item() } + drafts, ready = true, draftIds = drafts.map { it.id }.toSet())
                }.collect { inventoryMutable.value = it } }
                val backupObserver = object : InvalidationTracker.Observer("saved_items", "custom_folders", "note_history_state") {
                    override fun onInvalidated(tables: Set<String>) { requestCatchup() }
                }
                for (attempt in 0 until 10) {
                    try {
                        database.invalidationTracker.addObserver(backupObserver)
                        break
                    } catch (e: android.database.sqlite.SQLiteDatabaseLockedException) {
                        runCatching { database.invalidationTracker.removeObserver(backupObserver) }
                        if (attempt == 9) throw e
                        delay(200L * (attempt + 1))
                    }
                }
                (BackupPreferences.files+listOf("capture_file_sessions","quick_note_reference","note_section_drafts")).forEach { file ->
                    val prefs=context.getSharedPreferences(file,Context.MODE_PRIVATE)
                    val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,_ ->
                        if (file in listOf("capture_file_sessions", "quick_note_reference", "note_section_drafts")) draftChanges.update { it + 1 }
                        requestCatchup()
                    }
                    prefs.registerOnSharedPreferenceChangeListener(listener);listeners.add(prefs to listener)
                }
                if (settings.interruptedTransfer()) BackupWork.resume(context)
                else if (settings.hasRestoreRequest() && settings.savedProgress()?.paused != true) {
                    runCatching { settings.savedRestore() }.getOrNull()?.let { (request, key) ->
                        key.fill(0)
                        if (request.checkpoint == null) BackupWork.review(context)
                    }
                }
                requestCatchup();BackupWork.schedule(context,settings.state.value)
            }
        }
    }
    fun create(password:String) {
        if(progress.value.running)return
        launchAction("Protecting your backup") {
            val common=context.assets.open("backup/common-passwords.txt").bufferedReader().useLines { lines ->lines.map { it.lowercase(java.util.Locale.ROOT).filterNot(Char::isWhitespace) }.toSet() }
            BackupCrypto.passwordError(password,common)?.let { throw BackupStateException(it) }
            val id=UUID.randomUUID().toString();val key=BackupCrypto.key();val recovery=BackupCrypto.recoveryKey()
            val header=BackupCrypto.header(id,key,password,recovery)
            pendingSetup=Triple(id,key,header);recoveryMutable.value=recovery
            mutable.update { it.copy(message=context.getString(R.string.backup_progress_save_recovery_key)) }
        }
    }
    fun confirmRecovery(lastEight:String) {
        val key=recoveryMutable.value ?: return
        if(lastEight != key.takeLast(8)){mutable.update { it.copy(message=context.getString(R.string.backup_progress_confirm_recovery_key),error=true,warning=false) };return}
        val setup=pendingSetup ?: return
        launchAction("Saving backup protection") {
            settings.configure(setup.first,setup.second,setup.third)
            setup.second.fill(0);pendingSetup=null;recoveryMutable.value=null
            mutable.update { it.copy(message=context.getString(R.string.backup_progress_choose_folder_after_protection),error=false) }
        }
    }
    fun dismissRecovery(){pendingSetup?.second?.fill(0);pendingSetup=null;recoveryMutable.value=null}
    fun unlockAutomatic(secret:String,recovery:Boolean) {
        launchAction("Unlocking automatic backup") {
            val header=settings.header() ?: throw BackupStateException(R.string.backup_setup_protection_unavailable_restore)
            val key=BackupCrypto.unlock(header,secret,recovery)
            try {settings.configure(BackupCrypto.headerId(header),key,header)}finally{key.fill(0)}
            mutable.update {it.copy(message=context.getString(R.string.backup_progress_automatic_unlocked))};requestCatchup()
        }
    }
    fun removeDestination(index:Int) {
        val config=settings.state.value
        config.destinations.getOrNull(index)?.takeIf {it.kind!="device"}?.let(settings::forgetCloud)
        update(config.copy(destinations=config.destinations.filterIndexed {i,_->i!=index},policyVersion=config.policyVersion+1))
    }
    fun update(config:BackupConfig) {
        val choicesChanged=config.policyVersion!=settings.state.value.policyVersion
        settings.save(config.copy(minimumBattery=config.minimumBattery.coerceIn(15,90),intervalHours=config.intervalHours.coerceIn(1,168),
            destinations=if(choicesChanged)config.destinations.map {it.copy(acknowledged=0,recoveredSequence=0,recoveredItems=emptyMap())}else config.destinations))
        BackupWork.schedule(context,settings.state.value);requestCatchup()
    }
    fun selection(index:Int,selection:BackupSelection){val config=settings.state.value;update(config.copy(policyVersion=config.policyVersion+1,destinations=config.destinations.mapIndexed { i,d ->if(i==index)d.copy(selection=selection,recoveredSequence=0)else d }))}
    fun deviceFolder(uri:Uri) {
        launchAction("Connecting backup folder") {
            context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            connect(BackupDestination("device",uri.toString()))
        }
    }
    fun cloudFolder(url:String,user:String,password:String) {
        launchAction("Connecting cloud folder") {
            if (user.isBlank() || user.length > 200 || password.isBlank() || password.length > 4096) {
                throw BackupFormatException(R.string.backup_setup_cloud_credentials)
            }
            val destination=BackupDestination("webdav",url.trim().trimEnd('/'),user)
            settings.cloudPassword(destination,password)
            connect(destination)
        }
    }
    private suspend fun connect(destination:BackupDestination) {
        val config=settings.state.value
        if (config.repositoryId.isEmpty()) throw BackupFormatException(R.string.backup_setup_protection_required)
        val key=settings.key() ?: throw BackupStateException(R.string.backup_setup_key_unavailable)
        try {
            val storage=storage(destination)
            if(storage.exists("repository.json")) {
                val header=storage.read("repository.json",65536)
                if (BackupCrypto.headerId(header) != config.repositoryId) throw BackupFormatException(R.string.backup_setup_folder_other_backup)
                BackupCrypto.verifyHeader(header,key)
            } else {
                // Never claim an arbitrary existing folder for the repository.
                if (storage.list("").isNotEmpty()) throw BackupFormatException(R.string.backup_setup_folder_invalid)
                val header=settings.header() ?: throw BackupStateException(R.string.backup_setup_protection_unavailable_unlock)
                storage.write("repository.json",header);BackupCrypto.verifyHeader(storage.read("repository.json",65536),key)
            }
            NoteWriteLock.mutex.withLock { journal.enable() }
            val label = if (destination.kind == "device")
                androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(destination.location))?.name.orEmpty()
                else destination.location.toHttpUrl().host
            val destinations=config.destinations.filterNot { it.kind==destination.kind }+destination.copy(label = label)
            settings.save(config.copy(destinations=destinations,policyVersion=config.policyVersion+1))
            BackupWork.schedule(context,settings.state.value)
            mutable.update { it.copy(message=context.getString(R.string.backup_progress_folder_connected)) }
            requestCatchup()
        } finally {key.fill(0)}
    }
    private fun storage(destination: BackupDestination,
        transfer: (Long, Long, String) -> Unit = { _, _, _ -> }, checkCancelled: () -> Unit = {}
    ): BackupStorage = if (destination.kind == "device") DocumentBackupStorage(context, destination.location)
        else WebDavBackupStorage(destination.location, destination.username, settings.cloudPassword(destination),
            transfer = transfer, checkCancelled = checkCancelled, observeCall = ::observeCloudCall)
    fun connectNextcloud(server:String,restore:Boolean=false) {
        launchAction("Connecting Nextcloud") {
            val root = server.trim().trimEnd('/').toHttpUrlOrNull()
                ?: throw BackupFormatException(R.string.backup_setup_nextcloud_address)
            if (!root.isHttps || root.username.isNotEmpty() || root.password.isNotEmpty() || root.query != null) {
                throw BackupFormatException(R.string.backup_setup_nextcloud_address)
            }
            val client=WebDavBackupStorage.client()
            val response=client.newCall(Request.Builder().url(root.newBuilder().addPathSegments("index.php/login/v2").build()).post(ByteArray(0).toRequestBody()).build()).execute().use {
                if (!it.isSuccessful) throw BackupFormatException(R.string.backup_setup_nextcloud_start_failed)
                JSONObject(it.body.byteStream().use { stream -> stream.readLimited(65536) }.toString(Charsets.UTF_8))
            }
            val login=response.getString("login").toHttpUrl();val endpoint=response.getJSONObject("poll").getString("endpoint").toHttpUrl();val token=response.getJSONObject("poll").getString("token")
            require(listOf(login,endpoint).all { it.isHttps && it.host==root.host && it.port==root.port } && token.length<=4096)
            withContext(Dispatchers.Main){context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(login.toString())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
            mutable.update { it.copy(message=context.getString(R.string.backup_progress_finish_nextcloud_sign_in)) }
            val deadline=System.currentTimeMillis()+10*60*1000
            var credentials:JSONObject?=null
            while(System.currentTimeMillis()<deadline && credentials==null) {
                currentCoroutineContext().ensureActive();delay(1500)
                client.newCall(Request.Builder().url(endpoint).post(okhttp3.FormBody.Builder().add("token",token).build()).build()).execute().use {
                    if(it.code==200)credentials=JSONObject(it.body.byteStream().use { stream ->stream.readLimited(65536) }.toString(Charsets.UTF_8))
                    else if (it.code != 404) throw BackupFormatException(R.string.backup_setup_nextcloud_expired)
                }
            }
            val result=credentials ?: throw BackupStateException(R.string.backup_setup_nextcloud_expired)
            val returned=result.getString("server").trimEnd('/').toHttpUrl()
            require(returned.isHttps && returned.host==root.host && returned.port==root.port)
            val user=result.getString("loginName");val password=result.getString("appPassword")
            val folder=returned.newBuilder().addPathSegments("remote.php/dav/files").addPathSegment(user).addPathSegment("CobaltBackups").build().toString()
            if(restore) {
                val rootStorage=WebDavBackupStorage(folder,user,password)
                val candidates=rootStorage.list("").filter { it.directory && it.name.matches(Regex("[a-f0-9-]{36}")) }
                if (candidates.isEmpty()) throw BackupFormatException(R.string.backup_setup_nextcloud_no_folders)
                val sources=candidates.map {BackupDestination("webdav","$folder/${it.name}",user)}
                restorePassword=password
                if(sources.size==1)lockedMutable.value=sources.single()else candidatesMutable.value=sources
            } else {val destination=BackupDestination("webdav","$folder/${settings.state.value.repositoryId}",user);settings.cloudPassword(destination,password);connect(destination)}
        }
    }
    /** Reserve before launching: every entry point shares visible ownership and never queues behind a hidden run. */
    private fun initialTransfer(operation: String, userInitiated: Boolean, full: Boolean, check: Boolean = false,
        restore: Boolean = false, review: Boolean = false): BackupProgress {
        val previous = progress.value.takeIf { it.transferRun && it.paused && it.full == full && it.checkRun == check &&
            it.restoreRun == restore && it.restoreReview == review &&
            (userInitiated || settings.interruptedTransfer()) && settings.savedProgress()?.sessionId == it.sessionId }
        val available = progress.value.available
        val source = progress.value.restoreSource
        return (previous ?: BackupProgress(sessionId = UUID.randomUUID().toString())).copy(
            running = true, paused = false, completed = false, upToDate = false, error = false, warning = false, message = "", operation = operation,
            transferRun = true, userInitiated = previous?.userInitiated == true || userInitiated,
            full = full, checkRun = check, restoreRun = restore, restoreReview = review,
            phase = if (previous == null) if (restore) "Preparing restore" else "Preparing backup" else "Resuming saved progress",
            uploadBytesPerSecond = 0, transferUpdatedAt = 0, phaseStartedAt = 0,
            available = available, restoreSource = source,
            totalDestinations = if (restore) 1 else settings.state.value.destinations.count { it.enabled }.coerceAtLeast(1),
            resumeFloor = previous?.let(::backupFraction) ?: 0f)
    }
    @Synchronized private fun reserveRun(owner: Any, operation: String, job: Job,
        transfer: Boolean = false, userInitiated: Boolean = false, full: Boolean = true, check: Boolean = false,
        restore: Boolean = false, review: Boolean = false, notificationId: Int = BackupNotifications.TRANSFER_ID): Boolean {
        if (!mutex.tryLock(owner)) return false
        stopRequested.set(false)
        systemInterrupted = false
        activeRunJob = job
        if (transfer) {
            // A pending user request has already reserved its visible state before Android starts it.
            mutable.value = if (manualPending) progress.value else initialTransfer(operation, userInitiated, full, check, restore, review)
            mutable.update { it.copy(notificationId = notificationId) }
            manualPending = false
            carriedElapsed = progress.value.elapsedMillis
            runStartedAt = android.os.SystemClock.elapsedRealtime()
            try { settings.beginTransfer(progress.value) }
            catch (failure: Exception) {
                mutable.update { it.copy(running = false, paused = true, error = true, warning = false, message = message(failure)) }
                activeRunJob = null; runStartedAt = 0
                mutex.unlock(owner)
                return false
            }
        } else mutable.value = BackupProgress(running = true, operation = operation, phase = "Preparing backup",
            available = progress.value.available, restoreSource = progress.value.restoreSource)
        return true
    }
    @Synchronized private fun finishRun(owner: Any) {
        if (!mutex.holdsLock(owner)) return
        try {
            mutable.update { it.copy(running = false, uploadBytesPerSecond = 0, transferUpdatedAt = 0,
                elapsedMillis = if (it.transferRun && runStartedAt > 0) carriedElapsed +
                    (android.os.SystemClock.elapsedRealtime() - runStartedAt).coerceAtLeast(0) else it.elapsedMillis) }
            runStartedAt = 0
            if (progress.value.transferRun) runCatching { settings.finishTransfer(progress.value, systemInterrupted) }.onFailure {
                mutable.update { state -> state.copy(error = true, warning = false,
                    message = context.getString(R.string.backup_progress_could_not_save, state.message).trim()) }
            }
            else runCatching { settings.markFinished() }
            activeRunJob = null
            manualPending = false
        } finally { mutex.unlock(owner) }
        if (systemInterrupted && !stopRequested.get()) BackupWork.resume(context)
        if (progress.value.restoreRun && progress.value.completed && !progress.value.restoreReview) scope.launch { requestCatchup() }
    }
    @Synchronized private fun launchAction(operation: String, onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        if (manualPending) return
        val owner = Any()
        val requested = catchupVersion.get()
        var succeeded = false
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try { settings.markInterrupted(); block(); succeeded = true }
            catch (cancel: CancellationException) {
                mutable.update { it.copy(message = context.getString(R.string.backup_operation_cancelled)) }
                throw cancel
            } catch (failure: Exception) { mutable.update { it.copy(error = true, warning = false, message =
                if (operation == "Unlocking backup" && failure is java.security.GeneralSecurityException)
                    context.getString(R.string.backup_unlock_failed) else message(failure)) } }
        }
        if (!reserveRun(owner, operation, job)) { job.cancel(); return }
        // Completion also runs if Stop cancels the job before its first instruction.
        job.invokeOnCompletion {
            finishRun(owner)
            scope.launch {
                if (succeeded) onSuccess()
                runCatching { updatePending() }
                if (!stopRequested.get() && catchupVersion.get() > maxOf(requested, copiedCatchupVersion.get())) requestCatchup()
            }
        }
        action = job
        job.start()
    }
    private fun message(failure:Exception):String = if (progress.value.restoreRun) restoreFailureMessage(context, failure) else backupFailureMessage(context, failure)
    @Synchronized fun cancel() {
        if (!progress.value.running) return
        stopRequested.set(true)
        manualPending = false
        mutable.update { it.copy(resumeFloor = maxOf(it.resumeFloor, backupFraction(it)), message = if (it.restoreRun) context.getString(R.string.backup_progress_pausing_restore) else
            context.getString(R.string.backup_progress_stopping_backup), phase = if (it.restoreRun) "Pausing restore" else "Stopping backup") }
        activeRunJob?.cancel()
        activeCloudCalls.forEach { it.cancel() }
        catchup?.cancel()
        if (activeRunJob == null && progress.value.transferRun) {
            mutable.update { it.copy(running = false, paused = true, message = if (it.restoreRun)
                context.getString(R.string.backup_progress_restore_paused) else context.getString(R.string.backup_progress_backup_paused)) }
            scope.launch { runCatching { settings.finishTransfer(progress.value, interrupted = false) } }
            context.getSystemService(android.app.job.JobScheduler::class.java).cancel(BackupExecution.JOB_ID)
        }
    }
    @Synchronized fun systemPause() {
        if (!progress.value.transferRun || !progress.value.running || stopRequested.get()) return
        systemInterrupted = true
        mutable.update { it.copy(paused = true, resumeFloor = maxOf(it.resumeFloor, backupFraction(it)), message = if (it.restoreRun) context.getString(R.string.backup_progress_restore_interrupted) else
            context.getString(R.string.backup_progress_backup_interrupted)) }
        activeCloudCalls.forEach { it.cancel() }
        activeRunJob?.cancel()
    }
    fun wasStoppedByUser() = stopRequested.get()
    fun shouldRetryTransfer() = systemInterrupted && !stopRequested.get()
    @Synchronized fun acceptsManualExecution() = manualPending || !mutex.isLocked && !progress.value.running
    fun backupNow() = requestTransfer(check = false)
    fun check() = requestTransfer(check = true)
    @Synchronized private fun persistPendingTransfer(session: String, request: BackupRestoreRequest? = null,
        key: ByteArray? = null, password: String = ""): Boolean {
        if (!manualPending || progress.value.sessionId != session || !progress.value.running) return false
        if (request != null && key != null) settings.rememberRestore(request, key, password)
        settings.beginTransfer(progress.value)
        return true
    }
    @Synchronized private fun pendingTransferFailed(session: String, failure: Exception) {
        if (progress.value.sessionId != session || !manualPending) return
        manualPending = false
        mutable.update { it.copy(running = false, paused = true, error = true, warning = false, message = message(failure)) }
        runCatching { settings.finishTransfer(progress.value, interrupted = false) }
    }
    @Synchronized private fun requestTransfer(check: Boolean) {
        if (mutex.isLocked || manualPending) return
        stopRequested.set(false)
        manualPending = true
        mutable.value = initialTransfer(if (check) "Checking backup" else "Backing up", userInitiated = true, full = !check, check = check)
        val session = progress.value.sessionId
        scope.launch {
            try {
                if (persistPendingTransfer(session)) withContext(Dispatchers.Main) {
                    if (manualPending && progress.value.sessionId == session) BackupExecution.start(context)
                }
            } catch (failure: Exception) {
                pendingTransferFailed(session, failure)
            }
        }
    }
    /** Called by Android's managed manual execution and by crash-recovery work. */
    suspend fun transfer(userInitiated: Boolean, full: Boolean = true, check: Boolean = progress.value.checkRun,
        restore: Boolean = progress.value.restoreRun, review: Boolean = progress.value.restoreReview,
        onReserved: suspend () -> Unit = {}, notificationId: Int = BackupNotifications.TRANSFER_ID): Boolean {
        val owner = Any()
        val job = currentCoroutineContext()[Job] ?: return false
        if (!reserveRun(owner, if (restore) if (review) "Opening backup" else "Restoring backup" else if (check) "Checking backup" else "Backing up", job, transfer = true,
                userInitiated = userInitiated, full = !check && !restore && full, check = check, restore = restore, review = review,
                notificationId = notificationId)) return false
        try {
            BackupNotifications.begin(context)
            onReserved()
            noteDatabaseReadiness(context).first { it }
            databaseReady = true
            return if (restore) performRestore() else if (check) perform(false, true) else performCatchingUp(full)
        } catch (cancel: CancellationException) {
            if (!stopRequested.get()) systemInterrupted = true
            mutable.update { it.copy(paused = true, message = if (stopRequested.get())
                if (it.restoreRun) context.getString(R.string.backup_progress_restore_paused) else context.getString(R.string.backup_progress_backup_paused)
                else if (it.restoreRun) context.getString(R.string.backup_progress_restore_interrupted) else context.getString(R.string.backup_progress_backup_interrupted)) }
            throw cancel
        } catch (failure: Exception) {
            if (backupCanRetry(failure)) systemInterrupted = true
            mutable.update { it.copy(paused = true, error = true, warning = false, message = message(failure)) }
            return false
        } finally { finishRun(owner) }
    }
    @Synchronized fun requestCatchup() {
        catchupVersion.incrementAndGet()
        if(NoteMigrationManager.shouldPauseBackground(context) || StartupCrashGuard.shouldPause(context))return
        if (databaseReady) pendingRefreshRequests.trySend(Unit)
        if (progress.value.restoreRun && !progress.value.completed) return
        if(!settings.state.value.automatic || settings.state.value.destinations.none { it.enabled })return
        if(progress.value.running) {BackupWork.catchup(context,settings.state.value);return}
        catchup?.cancel()
        catchup = scope.launch {
            delay(1800)
            updatePending()
            if (pending.value > 0 && eligible(settings.state.value, false)) {
                BackupWork.catchup(context, settings.state.value)
            }
        }
        if (pending.value > 0) BackupWork.catchup(context, settings.state.value)
    }
    private suspend fun updatePending(){
        if (!databaseReady) return
        val destinations = settings.state.value.destinations.filter { it.enabled }
        val revision = catchupVersion.get()
        val count = if (destinations.isEmpty()) 0 else journal.pending(destinations)
        currentCoroutineContext().ensureActive()
        if (revision == catchupVersion.get()) pending.value = count
    }
    fun waitingReason():String {
        val config=settings.state.value
        if(!config.automatic)return context.getString(R.string.backup_progress_automatic_paused)
        if(!eligible(config,true))return if(config.chargingOnly)context.getString(R.string.backup_progress_waiting_to_charge) else context.getString(R.string.backup_progress_waiting_for_battery, config.minimumBattery)
        return context.getString(R.string.backup_progress_background_scheduled)
    }
    private fun eligible(config:BackupConfig,full:Boolean):Boolean {
        val battery=context.registerReceiver(null,android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val charging=battery.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,0)!=0
        val level=battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,0);val scale=battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE,100).coerceAtLeast(1)
        return if(full && config.chargingOnly)charging else charging || level*100/scale>=if(full)config.minimumBattery else 15
    }
    suspend fun background(full: Boolean, onReserved: suspend () -> Unit = {}): Boolean {
        if (progress.value.restoreRun && !progress.value.completed) return true
        if (!settings.state.value.automatic || !eligible(settings.state.value, full)) return false
        if (!full) {
            updatePending()
            if (pending.value <= 0) return true
        }
        val owner = Any()
        val job = currentCoroutineContext()[Job] ?: return false
        if (manualPending || !reserveRun(owner, if (full) "Backing up" else "Copying recent changes", job,
                transfer = true, full = full, notificationId = BackupNotifications.WORK_ID)) return false
        val requested = catchupVersion.get()
        try {
            currentCoroutineContext().ensureActive()
            BackupNotifications.begin(context)
            onReserved()
            return performCatchingUp(full, scheduled = true, silent = false)
        } catch (cancel: CancellationException) {
            if (stopRequested.get()) {
                mutable.update { it.copy(paused = true, message = context.getString(R.string.backup_progress_backup_paused)) }
                return true
            }
            systemInterrupted = true
            mutable.update { it.copy(paused = true, message = context.getString(R.string.backup_progress_backup_interrupted)) }
            throw cancel
        } catch (failure: Exception) {
            mutable.update { it.copy(paused = true, error = true, warning = false, message = message(failure)) }
            return false
        } finally {
            finishRun(owner)
            if (!stopRequested.get() && catchupVersion.get() > maxOf(requested, copiedCatchupVersion.get())) {
                scope.launch { requestCatchup() }
            }
        }
    }
    private suspend fun performCatchingUp(full: Boolean, scheduled: Boolean = false, silent: Boolean = false): Boolean = backupCatchupBatches(
        full = full,
        requestedVersion = catchupVersion::get,
        pending = { pending.value > 0 },
        mayContinue = { !stopRequested.get() && (settings.state.value.automatic || progress.value.userInitiated) && eligible(settings.state.value, false) },
        onCopiedVersion = copiedCatchupVersion::set,
        copy = { complete ->
            if (!silent) {
                                mutable.update { it.copy(operation = if (complete || it.full) "Backing up" else "Copying recent changes") }
            }
            perform(complete, false, scheduled, silent = silent)
        }
    )
    private fun cloudAllowed(config:BackupConfig):Boolean {
        val manager=context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val capabilities=manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) && (!config.wifiOnly || capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }
    private suspend fun perform(full: Boolean, check: Boolean, scheduled: Boolean = false, silent: Boolean = false): Boolean {
        if (NoteMigrationManager.shouldPauseBackground(context) || StartupCrashGuard.shouldPause(context)) {
            throw BackupFormatException(R.string.backup_setup_recovery_in_progress)
        }
        val config = settings.state.value
        val active = config.destinations.filter { it.enabled }
        if (active.isEmpty()) throw BackupFormatException(R.string.backup_setup_location_required)
        mutable.update { it.copy(completed = false, paused = false, message = "", error = false, warning = false) }
        val key = settings.key() ?: throw BackupStateException(R.string.backup_setup_unlock_required)
        val cancellation = currentCoroutineContext()
        val checkCancelled = { cancellation.ensureActive(); if (stopRequested.get()) throw CancellationException("Transfer stopped") }
        var completed = 0
        var allComplete = true
        var allUnchanged = !check
        val runIssues = ArrayList<BackupIssue>()
        try {
            settings.beginTransfer(progress.value)
            for (destination in active) {
                checkCancelled()
                if (scheduled && full && System.currentTimeMillis() - destination.lastBackup < config.intervalHours * 60 * 60 * 1000L) {
                    completed++
                    continue
                }
                if (destination.kind != "device" && !check && !cloudAllowed(config)) {
                    allComplete = false
                    allUnchanged = false
                    systemInterrupted = true
                    mutable.update { it.copy(message = if (config.wifiOnly) context.getString(R.string.backup_progress_waiting_wifi_saved) else context.getString(R.string.backup_progress_waiting_connection_saved),
                        phase = if (config.wifiOnly) "Waiting for Wi-Fi" else "Waiting for a connection", cloudTransfer = true,
                        destination = "Cloud storage", processed = 0, total = 0, processedBytes = 0, totalBytes = 0,
                        completedDestinations = completed, resumeFloor = maxOf(backupFraction(it), completed.toFloat() / active.size)) }
                    continue
                }
                val destinationKey = BackupCrypto.sha("${destination.kind}:${destination.location}:${destination.username}".toByteArray())
                if (!silent) mutable.update { it.copy(
                    destination = if (destination.kind == "device") "Device folder" else "Cloud storage",
                    destinationKey = destinationKey, completedDestinations = completed, totalDestinations = active.size,
                    cloudTransfer = destination.kind != "device", phase = "Opening save location",
                    processed = if (it.destinationKey == destinationKey) it.processed else 0,
                    total = if (it.destinationKey == destinationKey) it.total else 0,
                    processedBytes = if (it.destinationKey == destinationKey) it.processedBytes else 0,
                    totalBytes = if (it.destinationKey == destinationKey) it.totalBytes else 0,
                    sourceBoundary = if (it.destinationKey == destinationKey) it.sourceBoundary else 0,
                    saved = if (it.destinationKey == destinationKey) it.saved else 0, attention = 0,
                    resumeFloor = maxOf(it.resumeFloor, backupFraction(it)),
                    phaseProcessed = 0, phaseTotal = 0, uploadSent = 0, uploadTotal = 0,
                    uploadedBytes = 0, uploadBytesPerSecond = 0, transferUpdatedAt = 0, networkActivity = ""
                ) }
                fun phase(label: String, done: Int = 0, total: Int = 0) {
                    if (!silent) mutable.update { it.copy(resumeFloor = maxOf(it.resumeFloor, backupFraction(it)), phase = label, phaseProcessed = done, phaseTotal = total,
                        phaseStartedAt = if (it.phase == label) it.phaseStartedAt else android.os.SystemClock.elapsedRealtime(),
                        phaseStartProcessed = if (it.phase == label) it.phaseStartProcessed else it.processed,
                        phaseStartBytes = if (it.phase == label) it.phaseStartBytes else it.processedBytes) }
                }
                val meter = BackupTransferMeter { sent, total, rate, at, activity, uploaded, direction ->
                    if (!silent) mutable.update { it.copy(uploadSent = sent, uploadTotal = total,
                        uploadedBytes = uploaded, uploadBytesPerSecond = rate, transferUpdatedAt = at, networkActivity = activity, transferDirection = direction) }
                }
                var chunkReceipts: BackupChunkReceipts? = null
                try {
                    val trustPrevious = !check && !destination.integrityAttention
                    val chunks = if (!trustPrevious) null else BackupChunkReceipts(database, config.repositoryId, destinationKey, key)
                        .also { chunkReceipts = it }
                    val repo = BackupRepository(storage(destination, meter::update, checkCancelled), config.repositoryId, key,
                        checkCancelled, cacheVerifiedPayloads = trustPrevious, loadVerifiedBlobs = { chunks?.load().orEmpty() },
                        verifiedChunk = { chunks?.remember(it) }) { bytes ->
                        if (!silent) {
                            mutable.update { it.copy(copiedBytes = it.copiedBytes + bytes) }
                        }
                    }
                    val header = repo.storage.read("repository.json", 65536)
                    require(BackupCrypto.headerId(header) == config.repositoryId)
                    BackupCrypto.verifyHeader(header, key)
                    repo.batching = !check
                    if (check) {
                        val snapshots = repo.checkpoints().map { it.second } + repo.recoveryCheckpoints(verifyPayloads = false)
                        if (snapshots.isEmpty()) throw BackupFormatException(R.string.backup_setup_backup_required)
                        val adapter = BackupRepository.moshi.adapter(BackupRecord::class.java)
                        val records = snapshots.flatMap { it.records }.distinctBy { adapter.toJson(it.copy(sequence = 0)) }
                        mutable.update { it.copy(operation = "Checking backup", checkRun = true, processed = 0, totalBytes = 0) }
                        repo.verifyAll(records) { done, total ->
                            mutable.update { state -> state.copy(processed = done, total = total) }
                            phase("Verifying saved files", done, total)
                        }
                        repo.warnings.firstOrNull()?.let { throw BackupFormatException(it) }
                        phase("Calculating saved size")
                        destinationStatus(destination) { it.copy(lastCheck = System.currentTimeMillis(), bytes = repo.size(), error = "", integrityAttention = false) }
                        completed++
                        mutable.update { it.copy(completedDestinations = completed, phase = "Save location complete") }
                        continue
                    }
                    val engine = BackupEngine(context, database, repo, config.deviceId, config.policyVersion,
                        destination.selection, allowNoop = !destination.integrityAttention, progress = { update ->
                            if (!silent) {
                                mutable.update { state ->
                                    val sameSource = state.sourceBoundary == 0L || state.sourceBoundary == update.sourceBoundary
                                    state.copy(processed = if (sameSource) maxOf(state.processed, update.processed).coerceAtMost(update.total) else update.processed,
                                        total = update.total, saved = if (sameSource) maxOf(state.saved, update.saved) else update.saved,
                                        attention = update.attention, sourceBoundary = update.sourceBoundary,
                                        processedBytes = if (sameSource) maxOf(state.processedBytes, update.processedBytes).coerceAtMost(update.totalBytes) else update.processedBytes,
                                        totalBytes = update.totalBytes,
                                        resumeFloor = maxOf(state.resumeFloor, backupFraction(state)))
                                }
                            }
                        }, beforePublish = {
                            if (settings.state.value.policyVersion != config.policyVersion) {
                                throw BackupFormatException(R.string.backup_setup_choices_changed)
                            }
                        }, phase = { label, done, total -> phase(label, done, total) })
                    val result = engine.run(full, destination.recoveredSequence)
                    chunks?.flush()
                    if (!result.unchanged) allUnchanged = false
                    runIssues.addAll(result.checkpoint.issues)
                    val summary = if (result.complete) "" else
                        "${result.savedItems} ${if (result.savedItems == 1) "item" else "items"} saved; ${result.attentionItems} ${if (result.attentionItems == 1) "needs" else "need"} attention. Open the report, then retry."
                    if (!result.unchanged) phase("Calculating saved size")
                    destinationStatus(destination) { it.copy(
                        lastBackup = if (full && result.complete && !result.unchanged) result.checkpoint.created else it.lastBackup,
                        lastAttempt = System.currentTimeMillis(),
                        lastRecovery = if (result.unchanged) it.lastRecovery else result.checkpoint.created,
                        recoveredSequence = result.recoveryBoundary,
                        acknowledged = if (full && result.complete) result.recoveryBoundary else it.acknowledged,
                        savedItems = if (full) result.savedItems else it.savedItems,
                        selectedItems = if (full) result.checkpoint.selectedItems else it.selectedItems,
                        attentionItems = result.attentionItems,
                        issues = result.checkpoint.issues,
                        recoveredItems = if (full && result.complete) emptyMap() else
                            (it.recoveredItems + result.checkpoint.records.filter { row -> row.issues.isEmpty() && !row.tombstone }
                                .associate { row -> row.item.id to row.sequence })
                                .filterValues { sequence -> sequence > result.recoveryBoundary },
                        bytes = if (result.unchanged) it.bytes else repo.size(), error = summary,
                        integrityAttention = it.integrityAttention && !result.complete
                    ) }
                    // Destructive retention and full repository scans do not belong in a transfer.
                    // Existing restore points remain available; a backup never deletes them here.
                    if (!result.complete) allComplete = false
                    completed++
                    mutable.update { it.copy(completedDestinations = completed, phase = "Save location complete") }
                    settings.rememberProgress(progress.value)
                } catch (cancel: CancellationException) { throw cancel }
                catch (failure: Exception) {
                    checkCancelled()
                    if (backupCanRetry(failure)) systemInterrupted = true
                    allComplete = false
                    allUnchanged = false
                    val detail = message(failure)
                    // A full phone may also reject the status preference write. Keep trying other locations;
                    // an unpersisted acknowledgement leaves those changes queued for a safe retry.
                    runCatching { destinationStatus(destination) { it.copy(error = detail,
                        integrityAttention = it.integrityAttention || check && isBackupCorruption(failure)) } }
                    mutable.update { it.copy(error = true, warning = false, message = detail) }
                } finally {
                    // Cache persistence must not mask the original cancellation/storage failure.
                    // Any missing receipts are authenticated again on resume without rewriting objects.
                    runCatching { chunkReceipts?.flush() }
                }
            }
            val acknowledgement = settings.state.value.destinations.filter { it.enabled }.minOfOrNull { it.acknowledged } ?: 0
            if (full && allComplete && completed == active.size) journal.compact(acknowledgement)
            updatePending()
            val uniqueIssues = runIssues.distinctBy { "${it.itemId}:${it.part}:${it.code}" }
            mutable.update { it.copy(issues = uniqueIssues, attention = uniqueIssues.map { issue -> issue.itemId }.distinct().size) }
            if (uniqueIssues.isNotEmpty()) {
                val skipped = uniqueIssues.map { it.itemId }.distinct().size
                mutable.update { it.copy(error = true, warning = true,
                    message = context.resources.getQuantityString(R.plurals.backup_progress_skipped, skipped, skipped)) }
            } else if (allComplete && completed == active.size) {
                mutable.update { it.copy(error = false, warning = false,
                    upToDate = !check && allUnchanged && it.copiedBytes == 0L,
                    message = when {
                        check -> context.getString(R.string.backup_progress_check_complete)
                        allUnchanged && it.copiedBytes == 0L -> context.getString(R.string.backup_progress_up_to_date)
                        pending.value > 0 -> context.resources.getQuantityString(R.plurals.backup_progress_pending, pending.value, pending.value)
                        it.full && it.copiedBytes == 0L -> context.getString(R.string.backup_progress_updated_no_copy)
                        it.full -> context.getString(R.string.backup_progress_backup_complete)
                        else -> context.getString(R.string.backup_progress_changes_saved)
                    }) }
            }
            mutable.update { it.copy(completed = allComplete && completed == active.size && uniqueIssues.isEmpty(),
                paused = !allComplete || completed != active.size || uniqueIssues.isNotEmpty()) }
            if (progress.value.completed) systemInterrupted = false
            settings.rememberProgress(progress.value)
            return allComplete && completed == active.size
        } finally { key.fill(0) }
    }
    private fun destinationStatus(destination:BackupDestination,change:(BackupDestination)->BackupDestination) {
        val current=settings.state.value;settings.save(current.copy(destinations=current.destinations.map { if(it.kind==destination.kind && it.location==destination.location)change(it)else it }))
    }
    fun requestRestore(uri:Uri) {
        launchAction("Opening backup folder") {
            context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val source=BackupDestination("device",uri.toString());BackupCrypto.headerId(storage(source).read("repository.json",65536));lockedMutable.value=source
        }
    }
    fun requestCloudRestore(url:String,user:String,password:String){
        val source=BackupDestination("webdav",url.trim().trimEnd('/'),user)
        restorePassword=password;lockedMutable.value=source
    }
    fun dismissUnlock(){lockedMutable.value=null;restorePassword=""}
    fun unlock(secret:String,recovery:Boolean) {
        val source=lockedMutable.value ?: return
        launchAction("Unlocking backup", onSuccess = { startRestoreTransfer(review = true, fresh = true) }) {
            val backend=restoreStorage(source);val header=backend.read("repository.json",65536);val key=BackupCrypto.unlock(header,secret,recovery);val id=BackupCrypto.headerId(header)
            try {
                // Only header authentication/PBKDF runs in the password sheet. Payload reads belong to restore.
                settings.rememberRestore(BackupRestoreRequest(id, source), key, restorePassword)
                lockedMutable.value=null
                mutable.update { it.copy(restoreSource = source, message = context.getString(R.string.backup_progress_unlocked_opening)) }
                restoreKey?.fill(0);restoreKey=key.copyOf();restoreRepositoryId=id
            } finally { key.fill(0) }
        }
    }
    fun dismissRestore(){restoreKey?.fill(0);restoreKey=null;restorePassword="";mutable.update {it.copy(available=emptyList(),restoreSource=null)};scope.launch {runCatching { settings.clearRestore() }} }
    suspend fun previewRestore(checkpoint: BackupCheckpoint, recent: Boolean): BackupRestorePreview = withContext(Dispatchers.IO) {
        if (!recent) return@withContext BackupRestorePreview(checkpoint)
        val source = progress.value.restoreSource ?: throw BackupStateException(R.string.backup_setup_restore_folder_required)
        val key = restoreKey?.copyOf() ?: throw BackupStateException(R.string.backup_setup_restore_unlock_required)
        try {
            val repo = BackupRepository(restoreStorage(source), restoreRepositoryId, key)
            val overlay = repo.recovery(checkpoint, verifyPayloads = false)
            val records = (checkpoint.records + overlay).groupBy { it.item.id }.values
                .map { it.maxWith(compareBy<BackupRecord> { row -> row.sequence }.thenBy { row -> row.item.updatedAt }) }
                .filterNot { it.tombstone }
            val latest = repo.recoveryCheckpoints(verifyPayloads = false).firstOrNull { it.deviceId == checkpoint.deviceId && it.policyVersion == checkpoint.policyVersion }
            BackupRestorePreview(checkpoint.copy(records = records, selectedItems = records.size,
                folders = latest?.folders ?: checkpoint.folders, preferences = latest?.preferences ?: checkpoint.preferences,
                issues = (checkpoint.issues + latest?.issues.orEmpty()).distinctBy { it.itemId + it.part }), repo.warnings.distinct().map { context.getString(it) })
        } finally { key.fill(0) }
    }
    @Synchronized fun restore(checkpoint:BackupCheckpoint,selection:BackupSelection,recent:Boolean,restorePreferences:Boolean) {
        if (progress.value.running || manualPending || mutex.isLocked) return
        val source=progress.value.restoreSource ?: return
        val key=restoreKey?.copyOf() ?: return
        stopRequested.set(false)
        mutable.value = BackupProgress(restoreSource = source, restoreRun = true, restoreReview = false,
            operation = "Restoring backup", cloudTransfer = source.kind != "device")
        manualPending = true
        mutable.value = initialTransfer("Restoring backup", true, full = false, restore = true)
            .copy(available = emptyList(), restoreSource = source, cloudTransfer = source.kind != "device")
        val session = progress.value.sessionId
        val request = BackupRestoreRequest(restoreRepositoryId, source, checkpoint, selection, restorePreferences, recent)
        val password = restorePassword
        scope.launch {
            try {
                if (persistPendingTransfer(session, request, key, password)) withContext(Dispatchers.Main) {
                    if (manualPending && progress.value.sessionId == session) BackupExecution.start(context)
                }
            } catch (failure: Exception) {
                pendingTransferFailed(session, failure)
            } finally { key.fill(0) }
        }
    }
    fun resumeRestore() = startRestoreTransfer(progress.value.restoreReview)
    @Synchronized private fun startRestoreTransfer(review: Boolean, fresh: Boolean = false) {
        if (mutex.isLocked || manualPending) return
        if (fresh) mutable.value = BackupProgress(restoreSource = progress.value.restoreSource)
        stopRequested.set(false)
        manualPending = true
        mutable.value = initialTransfer(if (review) "Opening backup" else "Restoring backup", true, full = false, restore = true, review = review)
            .copy(cloudTransfer = progress.value.restoreSource?.let { it.kind != "device" } ?: progress.value.cloudTransfer)
        val session = progress.value.sessionId
        scope.launch {
            try {
                if (persistPendingTransfer(session)) withContext(Dispatchers.Main) {
                    if (manualPending && progress.value.sessionId == session) BackupExecution.start(context)
                }
            } catch (failure: Exception) {
                pendingTransferFailed(session, failure)
            }
        }
    }
    private suspend fun performRestore(): Boolean {
        val (request, key) = settings.savedRestore()
        val cancellation = currentCoroutineContext()
        val checkCancelled = { cancellation.ensureActive(); if (stopRequested.get()) throw CancellationException("Restore paused") }
        val source = request.source
        val meter = BackupTransferMeter { sent, total, rate, at, activity, uploaded, direction ->
            mutable.update { it.copy(uploadSent = sent, uploadTotal = total, uploadedBytes = uploaded,
                uploadBytesPerSecond = rate, transferUpdatedAt = at, networkActivity = activity, transferDirection = direction) }
        }
        try {
            mutable.update { it.copy(destination = if (source.kind == "device") "Device folder" else "Cloud storage",
                cloudTransfer = source.kind != "device", totalDestinations = 1, completedDestinations = 0) }
            val backend = if (source.kind == "device") DocumentBackupStorage(context, source.location) else
                WebDavBackupStorage(source.location, source.username, settings.restorePassword(), transfer = meter::update,
                    checkCancelled = checkCancelled, observeCall = ::observeCloudCall)
            val repo = BackupRepository(backend, request.repositoryId, key, checkCancelled)
            val header = backend.read("repository.json", 65536)
            require(BackupCrypto.headerId(header) == request.repositoryId); BackupCrypto.verifyHeader(header, key)
            if (request.checkpoint == null) {
                mutable.update { it.copy(operation = "Opening backup", restoreReview = true, phase = "Reading restore points") }
                val points = repo.checkpoints(verifyPayloads = false).map { it.second } + repo.recoveryCheckpoints(verifyPayloads = false)
                if (points.isEmpty()) throw BackupFormatException(R.string.backup_setup_restore_no_points)
                restoreKey?.fill(0); restoreKey = key.copyOf(); restoreRepositoryId = request.repositoryId
                restorePassword = settings.restorePassword()
                mutable.update { it.copy(available = points.sortedByDescending { point -> point.created }, restoreSource = source,
                    completed = true, paused = false, error = false, warning = repo.warnings.isNotEmpty(), phase = "Restore points ready",
                    message = if (repo.warnings.isEmpty()) context.getString(R.string.backup_progress_unlocked_choose_point) else repo.warnings.distinct().joinToString("\n") { context.getString(it) }) }
            } else {
                val checkpoint = request.checkpoint
                val overlay = if (request.recent && checkpoint.complete) repo.recovery(checkpoint, verifyPayloads = false) else emptyList()
                val latest = if (request.recent) repo.recoveryCheckpoints(verifyPayloads = false).firstOrNull {
                    it.deviceId == checkpoint.deviceId && it.policyVersion == checkpoint.policyVersion } else null
                val records = (checkpoint.records + overlay).groupBy { it.item.id }.values.map {
                    it.maxWith(compareBy<BackupRecord> { row -> row.sequence }.thenBy { row -> row.item.updatedAt }) }
                    .filter { !it.tombstone && request.selection.includes(it.item) && (!it.draft || request.selection.drafts) }
                val point = checkpoint.copy(records = records, folders = latest?.folders ?: checkpoint.folders,
                    preferences = latest?.preferences ?: checkpoint.preferences, learning = latest?.learning ?: checkpoint.learning,
                    selectedItems = records.size)
                if (request.recent) settings.rememberRestore(request.copy(checkpoint = point, recent = false), key, settings.restorePassword())
                var checkedBytes = 0L
                val totalBytes = records.flatMap { row -> listOfNotNull(row.body) +
                    (if (request.selection.attachments) row.assets.values else emptyList()) +
                    (if (request.selection.history) row.history.map { it.body } else emptyList()) }.fold(0L) { total, payload -> Math.addExact(total, payload.bytes) }
                mutable.update { it.copy(operation = "Restoring backup", restoreReview = false, totalBytes = totalBytes, total = records.size) }
                repo.restoredContent = { bytes -> checkedBytes = Math.addExact(checkedBytes, bytes)
                    mutable.update { it.copy(processedBytes = maxOf(it.processedBytes, checkedBytes).coerceAtMost(totalBytes)) } }
                val result = BackupRestore(context, database).restore(repo, point, request.selection, request.preferences,
                    phase = { label -> mutable.update { it.copy(phase = label, processed = 0, phaseProcessed = 0,
                        resumeFloor = maxOf(it.resumeFloor, backupFraction(it)), phaseStartedAt = android.os.SystemClock.elapsedRealtime(),
                        phaseStartBytes = it.processedBytes, phaseStartProcessed = 0) } },
                    progress = { done, total ->
                        mutable.update { it.copy(processed = done, total = total, phaseProcessed = done, phaseTotal = total) }
                    })
                mutable.update { it.copy(restored = result.first, skipped = result.second, completed = true, paused = false,
                    available = emptyList(), restoreSource = null, phase = "Finishing restore", error = false, warning = false,
                    message = context.resources.getQuantityString(R.plurals.backup_progress_restored, result.first, result.first, result.second)) }
                runCatching { com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context) }
                restoreKey?.fill(0); restoreKey = null; restorePassword = ""
                runCatching { settings.clearRestore() }
            }
            settings.rememberProgress(progress.value)
            return true
        } finally { key.fill(0) }
    }
}

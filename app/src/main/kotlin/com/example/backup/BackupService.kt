package com.example.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.SavedItemEntity
import com.example.data.model.SavedItemType
import com.example.notes.*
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

/** One process-wide coordinator. WorkManager and foreground catch-up share this gate. */
class BackupService private constructor(private val context:Context) {
    companion object {
        @Volatile private var instance:BackupService?=null
        fun get(context:Context):BackupService = instance ?: synchronized(this) { instance ?: BackupService(context.applicationContext).also { instance=it } }
    }
    val settings=BackupSettingsStore(context)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val mutex=Mutex()
    private val mutable=MutableStateFlow(BackupProgress(message=if(settings.interrupted()) "Last backup was interrupted. Tap below to resume." else ""))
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
    private fun restoreStorage(source:BackupDestination):BackupStorage=if(source.kind=="device")storage(source)else WebDavBackupStorage(source.location,source.username,restorePassword)
    private var restoreRepositoryId=""
    private val stopRequested=java.util.concurrent.atomic.AtomicBoolean(false)
    private var action:Job?=null
    private var activeRunJob: Job? = null
    private var catchup:Job?=null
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
                database.invalidationTracker.addObserver(object:InvalidationTracker.Observer("saved_items","custom_folders","note_history_state") {
                    override fun onInvalidated(tables:Set<String>){requestCatchup()}
                })
                (BackupPreferences.files+listOf("capture_file_sessions","quick_note_reference","note_section_drafts")).forEach { file ->
                    val prefs=context.getSharedPreferences(file,Context.MODE_PRIVATE)
                    val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,_ ->
                        if (file in listOf("capture_file_sessions", "quick_note_reference", "note_section_drafts")) draftChanges.update { it + 1 }
                        requestCatchup()
                    }
                    prefs.registerOnSharedPreferenceChangeListener(listener);listeners.add(prefs to listener)
                }
                requestCatchup();BackupWork.schedule(context,settings.state.value)
            }
        }
    }
    fun create(password:String) {
        if(progress.value.running)return
        launchAction("Protecting your backup") {
            val common=context.assets.open("backup/common-passwords.txt").bufferedReader().useLines { lines ->lines.map { it.lowercase(java.util.Locale.ROOT).filterNot(Char::isWhitespace) }.toSet() }
            BackupCrypto.passwordError(password,common)?.let { error(it) }
            val id=UUID.randomUUID().toString();val key=BackupCrypto.key();val recovery=BackupCrypto.recoveryKey()
            val header=BackupCrypto.header(id,key,password,recovery)
            pendingSetup=Triple(id,key,header);recoveryMutable.value=recovery
            mutable.update { it.copy(message="Save your recovery key somewhere you can reach without this phone.") }
        }
    }
    fun confirmRecovery(lastEight:String) {
        val key=recoveryMutable.value ?: return
        if(lastEight != key.takeLast(8)){mutable.update { it.copy(message="Enter the last eight characters of your recovery key.",error=true) };return}
        val setup=pendingSetup ?: return
        launchAction("Saving backup protection") {
            settings.configure(setup.first,setup.second,setup.third)
            setup.second.fill(0);pendingSetup=null;recoveryMutable.value=null
            mutable.update { it.copy(message="Backup protection is ready. Choose a folder to keep your copies.",error=false) }
        }
    }
    fun dismissRecovery(){pendingSetup?.second?.fill(0);pendingSetup=null;recoveryMutable.value=null}
    fun unlockAutomatic(secret:String,recovery:Boolean) {
        launchAction("Unlocking automatic backup") {
            val header=settings.header() ?: error("Backup protection is unavailable. Open your saved folder with Restore.")
            val key=BackupCrypto.unlock(header,secret,recovery)
            try {settings.configure(BackupCrypto.headerId(header),key,header)}finally{key.fill(0)}
            mutable.update {it.copy(message="Automatic backup unlocked. Background sync is active.")};requestCatchup()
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
            require(user.isNotBlank() && user.length<=200 && password.isNotBlank() && password.length<=4096) { "Enter the username and app password for this folder." }
            val destination=BackupDestination("webdav",url.trim().trimEnd('/'),user)
            settings.cloudPassword(destination,password)
            connect(destination)
        }
    }
    private suspend fun connect(destination:BackupDestination) {
        val config=settings.state.value
        require(config.repositoryId.isNotEmpty()) { "Create your backup password and recovery key first." }
        val key=settings.key() ?: error("The saved backup key cannot be opened. Unlock your backup with your password or recovery key.")
        try {
            val storage=storage(destination)
            if(storage.exists("repository.json")) {
                val header=storage.read("repository.json",65536)
                require(BackupCrypto.headerId(header)==config.repositoryId) { "This folder contains another backup. Use Restore a backup to open it, or choose an empty folder." }
                BackupCrypto.verifyHeader(header,key)
            } else {
                // Never claim an arbitrary existing folder for the repository.
                require(storage.list("").isEmpty()) { "Choose an empty folder or an existing Cobalt backup folder." }
                val header=settings.header() ?: error("Backup protection is unavailable. Try unlocking your backup.")
                storage.write("repository.json",header);BackupCrypto.verifyHeader(storage.read("repository.json",65536),key)
            }
            NoteWriteLock.mutex.withLock { journal.enable() }
            val label = if (destination.kind == "device")
                androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(destination.location))?.name.orEmpty()
                else destination.location.toHttpUrl().host
            val destinations=config.destinations.filterNot { it.kind==destination.kind }+destination.copy(label = label)
            settings.save(config.copy(destinations=destinations,policyVersion=config.policyVersion+1))
            BackupWork.schedule(context,settings.state.value)
            mutable.update { it.copy(message="Folder connected. Your notes will sync automatically.") }
            requestCatchup()
        } finally {key.fill(0)}
    }
    private fun storage(destination: BackupDestination,
        transfer: (Long, Long, String) -> Unit = { _, _, _ -> }, checkCancelled: () -> Unit = {}
    ): BackupStorage = if (destination.kind == "device") DocumentBackupStorage(context, destination.location)
        else WebDavBackupStorage(destination.location, destination.username, settings.cloudPassword(destination),
            transfer = transfer, checkCancelled = checkCancelled)
    fun connectNextcloud(server:String,restore:Boolean=false) {
        launchAction("Connecting Nextcloud") {
            val root=server.trim().trimEnd('/').toHttpUrl()
            require(root.isHttps && root.username.isEmpty() && root.password.isEmpty() && root.query==null) { "Enter your Nextcloud HTTPS server address." }
            val client=WebDavBackupStorage.client()
            val response=client.newCall(Request.Builder().url(root.newBuilder().addPathSegments("index.php/login/v2").build()).post(ByteArray(0).toRequestBody()).build()).execute().use {
                require(it.isSuccessful){"Nextcloud sign-in could not start. Check the server address."};JSONObject(it.body!!.byteStream().use { stream ->stream.readLimited(65536) }.toString(Charsets.UTF_8)) }
            val login=response.getString("login").toHttpUrl();val endpoint=response.getJSONObject("poll").getString("endpoint").toHttpUrl();val token=response.getJSONObject("poll").getString("token")
            require(listOf(login,endpoint).all { it.isHttps && it.host==root.host && it.port==root.port } && token.length<=4096)
            withContext(Dispatchers.Main){context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(login.toString())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
            mutable.update { it.copy(message="Finish signing in to Nextcloud in your browser, then return here.") }
            val deadline=System.currentTimeMillis()+10*60*1000
            var credentials:JSONObject?=null
            while(System.currentTimeMillis()<deadline && credentials==null) {
                currentCoroutineContext().ensureActive();delay(1500)
                client.newCall(Request.Builder().url(endpoint).post(okhttp3.FormBody.Builder().add("token",token).build()).build()).execute().use {
                    if(it.code==200)credentials=JSONObject(it.body!!.byteStream().use { stream ->stream.readLimited(65536) }.toString(Charsets.UTF_8))
                    else require(it.code==404) { "Nextcloud sign-in expired. Try connecting again." }
                }
            }
            val result=credentials ?: error("Nextcloud sign-in expired. Try connecting again.")
            val returned=result.getString("server").trimEnd('/').toHttpUrl()
            require(returned.isHttps && returned.host==root.host && returned.port==root.port)
            val user=result.getString("loginName");val password=result.getString("appPassword")
            val folder=returned.newBuilder().addPathSegments("remote.php/dav/files").addPathSegment(user).addPathSegment("CobaltBackups").build().toString()
            if(restore) {
                val rootStorage=WebDavBackupStorage(folder,user,password)
                val candidates=rootStorage.list("").filter { it.directory && it.name.matches(Regex("[a-f0-9-]{36}")) }
                require(candidates.isNotEmpty()) {"No Cobalt backup folders were found in this Nextcloud account."}
                val sources=candidates.map {BackupDestination("webdav","$folder/${it.name}",user)}
                restorePassword=password
                if(sources.size==1)lockedMutable.value=sources.single()else candidatesMutable.value=sources
            } else {val destination=BackupDestination("webdav","$folder/${settings.state.value.repositoryId}",user);settings.cloudPassword(destination,password);connect(destination)}
        }
    }
    /** Reserve before launching: every entry point shares visible ownership and never queues behind a hidden run. */
    @Synchronized private fun reserveRun(owner: Any, operation: String, job: Job): Boolean {
        if (!mutex.tryLock(owner)) return false
        stopRequested.set(false)
        activeRunJob = job
        mutable.value = BackupProgress(running = true, operation = operation, phase = "Preparing backup",
            available = progress.value.available, restoreSource = progress.value.restoreSource)
        return true
    }
    @Synchronized private fun finishRun(owner: Any) {
        if (!mutex.holdsLock(owner)) return
        try {
            runCatching { settings.markFinished() }
            mutable.update { it.copy(running = false, uploadBytesPerSecond = 0) }
            activeRunJob = null
        } finally { mutex.unlock(owner) }
    }
    @Synchronized private fun launchAction(operation: String, block: suspend () -> Unit) {
        val owner = Any()
        val requested = catchupVersion.get()
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try { settings.markInterrupted(); block() }
            catch (cancel: CancellationException) {
                mutable.update { it.copy(message = "Backup paused. Progress was saved.") }
                throw cancel
            } catch (failure: Exception) { mutable.update { it.copy(error = true, message = message(failure)) } }
        }
        if (!reserveRun(owner, operation, job)) { job.cancel(); return }
        // Completion also runs if Stop cancels the job before its first instruction.
        job.invokeOnCompletion {
            finishRun(owner)
            scope.launch {
                runCatching { updatePending() }
                if (!stopRequested.get() && catchupVersion.get() > maxOf(requested, copiedCatchupVersion.get())) requestCatchup()
            }
        }
        action = job
        job.start()
    }
    private fun message(failure:Exception):String = backupFailureMessage(failure)
    @Synchronized fun cancel() {
        stopRequested.set(true)
        mutable.update { it.copy(message = "Stopping backup… Progress will be saved.", phase = "Stopping backup") }
        activeRunJob?.cancel()
        catchup?.cancel()
    }
    fun backupNow(){launchAction("Backing up") {performCatchingUp(true)} }
    fun check(){launchAction("Checking backup") {perform(false,true)} }
    @Synchronized fun requestCatchup() {
        catchupVersion.incrementAndGet()
        if(NoteMigrationManager.shouldPauseBackground(context) || StartupCrashGuard.shouldPause(context))return
        if (databaseReady) scope.launch { runCatching { updatePending() } }
        if(!settings.state.value.automatic || settings.state.value.destinations.none { it.enabled })return
        if(progress.value.running) {BackupWork.catchup(context,settings.state.value);return}
        catchup?.cancel()
        catchup = scope.launch {
            delay(1800)
            updatePending()
            if (pending.value > 0 && eligible(settings.state.value, false)) {
                background(full = false)
            }
        }
        if (pending.value > 0) BackupWork.catchup(context, settings.state.value)
    }
    private suspend fun updatePending(){
        if (!databaseReady) return
        val destinations = settings.state.value.destinations.filter { it.enabled }
        pending.value = if (destinations.isEmpty()) 0 else journal.pending(destinations)
    }
    fun waitingReason():String {
        val config=settings.state.value
        if(!config.automatic)return "Automatic backup is paused. You can still back up now."
        if(!eligible(config,true))return if(config.chargingOnly)"Waiting for your phone to charge." else "Waiting for charging or at least ${config.minimumBattery}% battery."
        return "Android chooses when background work can run."
    }
    private fun eligible(config:BackupConfig,full:Boolean):Boolean {
        val battery=context.registerReceiver(null,android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val charging=battery.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,0)!=0
        val level=battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,0);val scale=battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE,100).coerceAtLeast(1)
        return if(full && config.chargingOnly)charging else charging || level*100/scale>=if(full)config.minimumBattery else 15
    }
    suspend fun background(full: Boolean): Boolean {
        if (!settings.state.value.automatic || !eligible(settings.state.value, full)) return false
        if (!full) {
            updatePending()
            if (pending.value <= 0) return true
        }
        val owner = Any()
        val job = currentCoroutineContext()[Job] ?: return false
        if (!reserveRun(owner, if (full) "Backing up" else "Copying recent changes", job)) return false
        val requested = catchupVersion.get()
        try {
            currentCoroutineContext().ensureActive()
            return performCatchingUp(full, scheduled = true, silent = false)
        } catch (cancel: CancellationException) {
            if (stopRequested.get()) {
                mutable.update { it.copy(message = "Backup paused. Progress was saved.") }
                return true
            }
            throw cancel
        } catch (failure: Exception) {
            mutable.update { it.copy(error = true, message = message(failure)) }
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
        mayContinue = { !stopRequested.get() && settings.state.value.automatic && eligible(settings.state.value, false) },
        onCopiedVersion = copiedCatchupVersion::set,
        copy = { complete ->
            if (!silent) {
                mutable.update { it.copy(operation = if (complete) "Backing up" else "Copying recent changes") }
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
        require(!NoteMigrationManager.shouldPauseBackground(context) && !StartupCrashGuard.shouldPause(context)) {
            "Finish note recovery or the storage update before backing up."
        }
        val config = settings.state.value
        val key = settings.key() ?: error("Unlock your backup with your password or recovery key.")
        val active = config.destinations.filter { it.enabled }
        require(active.isNotEmpty()) { "Choose a save location first." }
        val cancellation = currentCoroutineContext()
        settings.markInterrupted()
        val checkCancelled = { cancellation.ensureActive(); if (stopRequested.get()) throw CancellationException("Transfer stopped") }
        var completed = 0
        var allComplete = true
        val runIssues = ArrayList<BackupIssue>()
        try {
            for (destination in active) {
                checkCancelled()
                if (scheduled && full && System.currentTimeMillis() - destination.lastBackup < config.intervalHours * 60 * 60 * 1000L) {
                    completed++
                    continue
                }
                if (destination.kind != "device" && !check && !cloudAllowed(config)) {
                    allComplete = false
                    mutable.update { it.copy(message = if (config.wifiOnly) "Waiting for Wi-Fi to sync cloud copies." else "Cloud sync paused. Waiting for connection.") }
                    continue
                }
                if (!silent) mutable.update { it.copy(
                    destination = if (destination.kind == "device") "Device folder" else "Cloud storage",
                    cloudTransfer = destination.kind != "device", phase = "Opening save location",
                    processed = 0, total = 0, saved = 0, attention = 0,
                    phaseProcessed = 0, phaseTotal = 0, uploadSent = 0, uploadTotal = 0,
                    uploadedBytes = 0, uploadBytesPerSecond = 0, transferUpdatedAt = 0, networkActivity = ""
                ) }
                fun phase(label: String, done: Int = 0, total: Int = 0) {
                    if (!silent) mutable.update { it.copy(phase = label, phaseProcessed = done, phaseTotal = total) }
                }
                val meter = BackupTransferMeter { sent, total, rate, at, activity, uploaded ->
                    if (!silent) mutable.update { it.copy(uploadSent = sent, uploadTotal = total,
                        uploadedBytes = uploaded, uploadBytesPerSecond = rate, transferUpdatedAt = at, networkActivity = activity) }
                }
                try {
                    val repo = BackupRepository(storage(destination, meter::update, checkCancelled), config.repositoryId, key, checkCancelled) { bytes ->
                        if (!silent) {
                            mutable.update { it.copy(copiedBytes = it.copiedBytes + bytes) }
                        }
                    }
                    val header = repo.storage.read("repository.json", 65536)
                    require(BackupCrypto.headerId(header) == config.repositoryId)
                    BackupCrypto.verifyHeader(header, key)
                    if (check) {
                        val snapshots = repo.checkpoints().map { it.second } + repo.recoveryCheckpoints()
                        require(snapshots.isNotEmpty()) { "Create a backup before running a check." }
                        val adapter = BackupRepository.moshi.adapter(BackupRecord::class.java)
                        val records = snapshots.flatMap { it.records }.distinctBy { adapter.toJson(it.copy(sequence = 0)) }
                        mutable.update { it.copy(operation = "Checking saved versions", total = records.size, processed = 0) }
                        phase("Verifying saved files", 0, records.size)
                        records.forEach {
                            repo.verify(it)
                            mutable.update { state -> state.copy(processed = state.processed + 1, phaseProcessed = state.processed + 1) }
                        }
                        require(repo.warnings.isEmpty()) { repo.warnings.first() }
                        phase("Calculating saved size")
                        destinationStatus(destination) { it.copy(lastCheck = System.currentTimeMillis(), bytes = repo.size(), error = "") }
                        completed++
                        continue
                    }
                    val engine = BackupEngine(context, database, repo, config.deviceId, config.policyVersion,
                        destination.selection, progress = { update ->
                            if (!silent) {
                                mutable.update { it.copy(processed = update.processed, total = update.total,
                                    saved = update.saved, attention = update.attention) }
                            }
                        }, beforePublish = {
                            require(settings.state.value.policyVersion == config.policyVersion) {
                                "Backup choices changed. Your new choices will be used on the next attempt."
                            }
                        }, phase = { label, done, total -> phase(label, done, total) })
                    val result = engine.run(full, destination.recoveredSequence)
                    runIssues.addAll(result.checkpoint.issues)
                    val summary = if (result.complete) "" else
                        "${result.savedItems} ${if (result.savedItems == 1) "item" else "items"} saved; ${result.attentionItems} ${if (result.attentionItems == 1) "needs" else "need"} attention. Open the report, then retry."
                    phase("Calculating saved size")
                    destinationStatus(destination) { it.copy(
                        lastBackup = if (full && result.complete) result.checkpoint.created else it.lastBackup,
                        lastAttempt = result.checkpoint.created,
                        lastRecovery = result.checkpoint.created,
                        recoveredSequence = result.recoveryBoundary,
                        acknowledged = if (full && result.complete) result.checkpoint.boundary else it.acknowledged,
                        savedItems = if (full) result.savedItems else it.savedItems,
                        selectedItems = if (full) result.checkpoint.selectedItems else it.selectedItems,
                        attentionItems = result.attentionItems,
                        issues = result.checkpoint.issues,
                        recoveredItems = if (full && result.complete) emptyMap() else
                            (it.recoveredItems + result.checkpoint.records.filter { row -> row.issues.isEmpty() && !row.tombstone }
                                .associate { row -> row.item.id to row.sequence })
                                .filterValues { sequence -> sequence > result.recoveryBoundary },
                        bytes = repo.size(), error = summary
                    ) }
                    if (full && result.complete && repo.warnings.isEmpty()) {
                        phase("Cleaning up older backup files")
                        runCatching { repo.prune(config.deviceId, result.checkpoint.boundary) }.onFailure {
                            mutable.update { state -> state.copy(message = "All set! Your library is fully backed up.") }
                        }
                    }
                    if (!result.complete) allComplete = false
                    completed++
                } catch (cancel: CancellationException) { throw cancel }
                catch (failure: Exception) {
                    allComplete = false
                    val detail = message(failure)
                    // A full phone may also reject the status preference write. Keep trying other locations;
                    // an unpersisted acknowledgement leaves those changes queued for a safe retry.
                    runCatching { destinationStatus(destination) { it.copy(error = detail) } }
                    mutable.update { it.copy(error = true, message = detail) }
                }
            }
            val acknowledgement = settings.state.value.destinations.filter { it.enabled }.minOfOrNull { it.acknowledged } ?: 0
            if (full && allComplete && completed == active.size) journal.compact(acknowledgement)
            updatePending()
            runCatching { settings.markFinished() }
            val uniqueIssues = runIssues.distinctBy { "${it.itemId}:${it.part}:${it.code}" }
            mutable.update { it.copy(issues = uniqueIssues, attention = uniqueIssues.map { issue -> issue.itemId }.distinct().size) }
            if (uniqueIssues.isNotEmpty()) {
                val skipped = uniqueIssues.map { it.itemId }.distinct().size
                mutable.update { it.copy(error = true,
                    message = "Backup saved with $skipped skipped ${if (skipped == 1) "item" else "items"}. Tap below to view report.") }
            } else if (allComplete && completed == active.size) {
                mutable.update { it.copy(error = false,
                    message = if (check) "Backup check complete. All files are verified." else if (full)
                        "All set! Your library is fully backed up." else "Quick sync complete. Your recent edits are saved.") }
            }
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
    fun requestCloudRestore(url:String,user:String,password:String){restorePassword=password;lockedMutable.value=BackupDestination("webdav",url.trim().trimEnd('/'),user)}
    fun dismissUnlock(){lockedMutable.value=null;restorePassword=""}
    fun unlock(secret:String,recovery:Boolean) {
        val source=lockedMutable.value ?: return
        launchAction("Unlocking backup") {
            val backend=restoreStorage(source);val header=backend.read("repository.json",65536);val key=BackupCrypto.unlock(header,secret,recovery);val id=BackupCrypto.headerId(header)
            restoreKey?.fill(0);restoreKey=key;restoreRepositoryId=id
            val repo=BackupRepository(backend,id,key)
            val checkpoints=repo.checkpoints(verifyPayloads = true).map { it.second }+repo.recoveryCheckpoints()
            require(checkpoints.isNotEmpty()){ "This folder has no complete backups or recent recovery copies yet." }
            lockedMutable.value=null;mutable.update {it.copy(available=checkpoints.sortedByDescending { checkpoint->checkpoint.created },restoreSource=source,message=repo.warnings.firstOrNull().orEmpty())}
        }
    }
    fun dismissRestore(){restoreKey?.fill(0);restoreKey=null;restorePassword="";mutable.update {it.copy(available=emptyList(),restoreSource=null)} }
    suspend fun previewRestore(checkpoint: BackupCheckpoint, recent: Boolean): BackupRestorePreview = withContext(Dispatchers.IO) {
        if (!recent) return@withContext BackupRestorePreview(checkpoint)
        val source = progress.value.restoreSource ?: error("Open the backup folder again before restoring.")
        val key = restoreKey?.copyOf() ?: error("Unlock your backup before restoring.")
        try {
            val repo = BackupRepository(restoreStorage(source), restoreRepositoryId, key)
            val overlay = repo.recovery(checkpoint, verifyPayloads = true)
            val records = (checkpoint.records + overlay).groupBy { it.item.id }.values
                .map { it.maxWith(compareBy<BackupRecord> { row -> row.sequence }.thenBy { row -> row.item.updatedAt }) }
                .filterNot { it.tombstone }
            val latest = repo.recoveryCheckpoints().firstOrNull { it.deviceId == checkpoint.deviceId && it.policyVersion == checkpoint.policyVersion }
            BackupRestorePreview(checkpoint.copy(records = records, selectedItems = records.size,
                folders = latest?.folders ?: checkpoint.folders, preferences = latest?.preferences ?: checkpoint.preferences,
                issues = (checkpoint.issues + latest?.issues.orEmpty()).distinctBy { it.itemId + it.part }), repo.warnings.distinct())
        } finally { key.fill(0) }
    }
    fun restore(checkpoint:BackupCheckpoint,selection:BackupSelection,recent:Boolean,restorePreferences:Boolean) {
        val source=progress.value.restoreSource ?: return;val key=restoreKey ?: return
        launchAction("Restoring backup") {
            val cancellation=currentCoroutineContext();val repo=BackupRepository(restoreStorage(source),restoreRepositoryId,key,{cancellation.ensureActive()})
            val overlay=if(recent && checkpoint.complete)repo.recovery(checkpoint, verifyPayloads = true)else emptyList()
            val records=(checkpoint.records+overlay).groupBy {it.item.id}.values.map {it.maxWith(compareBy<BackupRecord>{record->record.sequence}.thenBy {record->record.item.updatedAt})}.filter {!it.tombstone && selection.includes(it.item)}
            val latest=if(recent)repo.recoveryCheckpoints().firstOrNull {it.deviceId==checkpoint.deviceId && it.policyVersion==checkpoint.policyVersion}else null
            val restorePoint=checkpoint.copy(records=records,folders=latest?.folders ?: checkpoint.folders,preferences=latest?.preferences ?: checkpoint.preferences)
            val result=BackupRestore(context,database).restore(repo,restorePoint,selection,restorePreferences,
                phase={ phase -> mutable.update { it.copy(operation=phase,processed=0) } }){done,total->mutable.update {it.copy(processed=done,total=total)}}
            mutable.update {it.copy(restored=result.first,skipped=result.second,available=emptyList(),restoreSource=null,message="Restored ${result.first} items. ${result.second} were already up to date.")}
            runCatching {com.example.widget.WidgetUpdater.update(context)}
            restoreKey?.fill(0);restoreKey=null
        }
    }
}

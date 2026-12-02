package com.hanan_bhatti.cobalt.notes

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Last measured display values only; maintenance always recalculates its own plan. */
internal object NoteStorageOverview {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val values = ConcurrentHashMap<String, MutableStateFlow<NoteStorageManager.Report?>>()
    private val warmJobs = ConcurrentHashMap<String, Job>()
    private val refreshJobs = ConcurrentHashMap<String, Job>()

    private fun readCached(context: Context): NoteStorageManager.Report? = runCatching {
        val prefs = context.getSharedPreferences("note_storage_management", Context.MODE_PRIVATE)
        decode(prefs.getString("overview_v1", null))
    }.getOrNull()

    private fun value(context: Context) = values.getOrPut(context.applicationInfo.dataDir) {
        MutableStateFlow(readCached(context))
    }

    fun state(context: Context): StateFlow<NoteStorageManager.Report?> = value(context).asStateFlow()

    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        val state = value(context)
        if (state.value == null) {
            val cached = readCached(context)
            state.update { it ?: cached }
        }
    }

    fun publish(context: Context, report: NoteStorageManager.Report) {
        value(context).value = report
        // A cache write failure must never turn a successful read into an error.
        runCatching { context.getSharedPreferences("note_storage_management", Context.MODE_PRIVATE)
            .edit().putString("overview_v1", encode(report)).apply() }
    }

    fun prewarm(context: Context) {
        val app = context.applicationContext
        warmJobs.getOrPut(app.applicationInfo.dataDir) {
            scope.launch {
                load(app)
                noteDatabaseReadiness(app).first { it }
                runCatching { NoteStorageManager(app).scan() }
            }
        }
    }

    /** Quietly debounces a background storage scan after mutations without blocking the UI. */
    fun requestRefresh(context: Context) {
        val app = context.applicationContext
        val key = app.applicationInfo.dataDir
        refreshJobs.remove(key)?.cancel()
        refreshJobs[key] = scope.launch {
            delay(350)
            noteDatabaseReadiness(app).first { it }
            runCatching { NoteStorageManager(app).scan() }
        }
    }

    internal fun encode(report: NoteStorageManager.Report): String = JSONObject().apply {
        put("version", 1)
        with(report) {
            put("current", current); put("older", older); put("recovery", recovery); put("database", database)
            put("cache", cache); put("media", media); put("removable", removable); put("removableFiles", removableFiles)
            put("copiesToKeep", copiesToKeep); put("trash", trash); put("trashCount", trashCount)
            put("unattached", unattached); put("unattachedFiles", unattachedFiles); put("unlinkedRemovable", unlinkedRemovable)
            put("clearableCache", clearableCache); put("freeDatabase", freeDatabase); put("other", other)
            put("images", images); put("video", video); put("audio", audio); put("otherMedia", otherMedia)
            put("liveEditBuffers", liveEditBuffers)
        }
    }.toString()

    internal fun decode(raw: String?): NoteStorageManager.Report? = runCatching {
        if (raw == null) return null
        val json = JSONObject(raw)
        require(json.getInt("version") == 1)
        fun size(name: String) = json.getLong(name).also { require(it >= 0) }
        fun count(name: String) = size(name).also { require(it <= Int.MAX_VALUE) }.toInt()
        val retention = json.getInt("copiesToKeep").also { require(it in NoteStorageManager.RETENTIONS) }
        NoteStorageManager.Report(size("current"), size("older"), size("recovery"), size("database"), size("cache"), size("media"),
            size("removable"), count("removableFiles"), retention, size("trash"), count("trashCount"), size("unattached"),
            count("unattachedFiles"), size("unlinkedRemovable"), size("clearableCache"), size("freeDatabase"), size("other"),
            size("images"), size("video"), size("audio"), size("otherMedia"), size("liveEditBuffers"))
    }.getOrNull()
}

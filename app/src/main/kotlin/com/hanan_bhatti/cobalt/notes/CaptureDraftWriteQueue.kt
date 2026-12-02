package com.hanan_bhatti.cobalt.notes

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Owned by Capture's main thread. A save waits for its own in-flight draft, never the whole queue. */
internal class CaptureDraftWriteQueue<T>(
    private val scope: CoroutineScope,
    private val canWrite: (String, T) -> Boolean = { _, _ -> true },
    private val write: suspend (T) -> Unit,
    private val status: (String, Boolean, Throwable?) -> Unit = { _, _, _ -> }
) {
    private val pending = linkedMapOf<String, T>()
    private val durable = mutableMapOf<String, T>()
    private val committing = mutableSetOf<String>()
    private var worker: Job? = null
    private var writingId: String? = null
    private var writingDone: CompletableDeferred<Unit>? = null

    val pendingValues: List<T> get() = pending.values.toList()

    fun enqueue(id: String, value: T) {
        if (durable[id] == value && writingId != id && !pending.containsKey(id)) {
            status(id, false, null)
            return
        }
        pending[id] = value
        status(id, true, null)
        start()
    }

    private fun start() {
        if (worker?.isActive == true) return
        worker = scope.launch {
            while (true) {
                val next = pending.entries.firstOrNull { it.key !in committing && canWrite(it.key, it.value) } ?: break
                val id = next.key
                val value = next.value
                pending.remove(id)
                val done = CompletableDeferred<Unit>()
                writingId = id
                writingDone = done
                try {
                    write(value)
                    durable[id] = value
                    status(id, pending.containsKey(id), null)
                } catch (failure: Throwable) {
                    if (!pending.containsKey(id)) pending[id] = value
                    if (failure is CancellationException) throw failure
                    status(id, true, failure)
                    break
                } finally {
                    writingId = null
                    writingDone = null
                    done.complete(Unit)
                }
            }
        }
    }

    suspend fun awaitIdle() { worker?.join() }

    suspend fun awaitInFlight(id: String) {
        if (writingId == id) writingDone?.await()
    }

    /** Keep older writes from recreating a draft after the saved item has been published. */
    suspend fun <R> publish(id: String, block: suspend () -> R): R {
        check(committing.add(id)) { "This draft is already being saved" }
        try {
            awaitInFlight(id)
            return block().also {
                pending.remove(id)
                durable.remove(id)
            }
        } finally {
            committing.remove(id)
            start()
        }
    }

    /** Wait for any active write of [id] (unless already publishing) and discard its durable entry. */
    suspend fun discard(id: String, block: suspend () -> Unit) {
        if (id in committing) {
            pending.remove(id)
            durable.remove(id)
            return
        }
        publish(id, block)
    }

    fun remove(id: String) { pending.remove(id); durable.remove(id) }
}

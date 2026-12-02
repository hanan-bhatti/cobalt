package com.hanan_bhatti.cobalt.notes

/** Opaque private-storage identity, never an arbitrary filesystem path. */
data class NoteStorageFile(val directoryKey: String, val name: String, val bytes: Long, val modified: Long) {
    val hash: String? = name.substringBeforeLast('.').takeIf {
        (name.endsWith(".md") || name.endsWith(".delta") || name.endsWith(".tree")) && it.matches(Regex("[0-9a-f]{64}"))
    }
    val isRetiredJournal = name.matches(Regex("[0-9a-f-]{36}\\.edits\\.retired"))
}

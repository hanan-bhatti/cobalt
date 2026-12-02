package com.hanan_bhatti.cobalt.backup

import org.junit.Assert.*
import org.junit.Test

class BackupBoundedReadTest {
    @Test fun incorrectSizeHintsCannotTruncateDataOrBypassTheLimit() {
        val data = ByteArray(1000) { it.toByte() }
        for (hint in listOf(0L, 1L, 999L, 1000L, 1001L, Long.MAX_VALUE)) {
            assertArrayEquals(data, data.inputStream().readLimited(1000, hint))
            assertTrue(runCatching { data.inputStream().readLimited(999, hint) }.isFailure)
        }
        assertArrayEquals(byteArrayOf(), byteArrayOf().inputStream().readLimited(0))
        assertTrue(runCatching { byteArrayOf(1).inputStream().readLimited(0) }.isFailure)
    }
    @Test fun partialReadsAndProgressCoverTheWholeDataWhenTheHintIsTooSmall() {
        val data = ByteArray(1000) { it.toByte() }
        val progress = mutableListOf<Long>()
        val input = object : java.io.FilterInputStream(data.inputStream()) {
            override fun read(buffer: ByteArray, offset: Int, length: Int) = super.read(buffer, offset, minOf(13, length))
        }
        assertArrayEquals(data, input.readLimited(1000, 17) { progress += it })
        assertEquals(1000L, progress.last())
        assertTrue(progress.zipWithNext().all { (before, after) -> after > before })
    }
}

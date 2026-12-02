/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 */

package com.hanan_bhatti.cobalt.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import com.hanan_bhatti.cobalt.data.local.AppDatabase

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CobaltRepositoryChokePointTest {

    @Test
    fun saveItemSanitizesInternalPathTitleForImages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CobaltRepository(context)
        val sharedImage = File(context.cacheDir, "media_c3b71a11-6655-4abc-8def-0123456789ab.jpg")
        val original = ByteArray(777) { it.toByte() }
        sharedImage.writeBytes(original)
        val badItem = SavedItem(
            type = SavedItemType.IMAGE,
            title = "/data/user/0/com.hanan_bhatti.cobalt/cache/media_c3b71a11-6655-4abc-8def-0123456789ab.jpg",
            content = sharedImage.path,
            thumbnailPath = sharedImage.path
        )
        val saved = repo.saveItem(badItem)
        assertEquals("Untitled image", saved.title)
        assertFalse(saved.title.contains("/"))
        assertNotEquals(sharedImage.path, saved.content)
        assertEquals(saved.content, saved.thumbnailPath)
        assertArrayEquals(original, File(saved.content).readBytes())
        assertTrue("The share input must remain usable by concurrent capture consumers.", sharedImage.isFile)
    }

    @Test
    fun saveItemRejectsAnExpiredPrimaryShareAttachmentBeforeSavingMetadata() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val item = SavedItem(type = SavedItemType.IMAGE, title = "Missing shared image",
            content = File(context.cacheDir, "share_media_missing.jpg").path)
        val failure = runCatching { CobaltRepository(context).saveItem(item) }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals("The shared attachment is no longer available. Share it to Cobalt again.", failure?.message)
        assertNull(AppDatabase.getDatabase(context).savedItemDao().getItemById(item.id))
    }

    @Test
    fun saveItemSanitizesInternalPathTitleForVideos() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CobaltRepository(context)
        val badItem = SavedItem(
            type = SavedItemType.VIDEO,
            title = "media_c3b71a11-6655-4abc-8def-0123456789ab.mp4",
            content = "media_c3b71a11-6655-4abc-8def-0123456789ab.mp4"
        )
        val saved = repo.saveItem(badItem)
        assertEquals("Untitled video", saved.title)
    }

    @Test
    fun saveItemRetainsValidUserTitles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CobaltRepository(context)
        val goodItem = SavedItem(
            type = SavedItemType.IMAGE,
            title = "Sunset at the Beach",
            content = "dummy_content"
        )
        val saved = repo.saveItem(goodItem)
        assertEquals("Sunset at the Beach", saved.title)
    }
}

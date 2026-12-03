package com.hanan_bhatti.cobalt.data.model

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class SavedItemMultiImageTest {

    @Test
    fun imageAttachmentJsonRoundTripPreservesPathsAndDescriptions() {
        val attachments = listOf(
            ImageAttachment(path = "/tmp/cover.jpg", description = "Whiteboard diagram"),
            ImageAttachment(path = "/tmp/second.png", description = "Close-up of API table\nline 2"),
            ImageAttachment(path = "/tmp/third.webp", description = "")
        )

        val encoded = ImageAttachment.listToJson(attachments)
        val decoded = ImageAttachment.listFromJson(encoded)

        assertEquals(attachments, decoded)
    }

    @Test
    fun invalidOrBlankJsonFallsBackToEmptyList() {
        assertEquals(emptyList<ImageAttachment>(), ImageAttachment.listFromJson(null))
        assertEquals(emptyList<ImageAttachment>(), ImageAttachment.listFromJson(""))
        assertEquals(emptyList<ImageAttachment>(), ImageAttachment.listFromJson("   "))
        assertEquals(emptyList<ImageAttachment>(), ImageAttachment.listFromJson("{not-valid"))
    }

    @Test
    fun resolvedImageAttachmentsFallsBackToLegacySingleImageAndDedupesCover() {
        val tempDir = createTempDirectory("legacy-best-path").toFile()
        try {
            val thumbFile = File(tempDir, "one_thumb.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val legacyItem = SavedItem(
                id = "legacy-1",
                type = SavedItemType.IMAGE,
                title = "Legacy Photo",
                content = "/media/one.jpg",
                thumbnailPath = thumbFile.absolutePath,
                extractedText = "Legacy caption"
            )
            assertEquals(
                listOf(ImageAttachment(path = "/media/one.jpg", description = "")),
                legacyItem.resolvedImageAttachments()
            )
            assertEquals(thumbFile.absolutePath, legacyItem.getBestImagePath())
        } finally {
            tempDir.deleteRecursively()
        }

        val multiItem = SavedItem(
            id = "multi-1",
            type = SavedItemType.IMAGE,
            title = "Multi Photo",
            content = "/media/cover.jpg",
            imageAttachments = listOf(
                ImageAttachment(path = "/media/cover.jpg", description = "First"),
                ImageAttachment(path = "/media/two.jpg", description = "Second"),
                ImageAttachment(path = "/media/cover.jpg", description = "Duplicate"),
                ImageAttachment(path = "", description = "Empty")
            )
        )
        assertEquals(
            listOf(
                ImageAttachment(path = "/media/cover.jpg", description = "First"),
                ImageAttachment(path = "/media/two.jpg", description = "Second")
            ),
            multiItem.resolvedImageAttachments()
        )
        assertEquals(listOf("/media/cover.jpg", "/media/two.jpg"), multiItem.allImagePaths())
    }

    @Test
    fun calculateSizeBytesSumsUniqueLocalImagesForImageItems() {
        val tempDir = createTempDirectory("multi-image-size-test").toFile()
        try {
            val f1 = File(tempDir, "a.jpg").apply { writeBytes(ByteArray(120)) }
            val f2 = File(tempDir, "b.jpg").apply { writeBytes(ByteArray(280)) }

            val item = SavedItem(
                id = "size-1",
                type = SavedItemType.IMAGE,
                title = "Size Check",
                content = f1.absolutePath,
                thumbnailPath = f1.absolutePath,
                imageAttachments = listOf(
                    ImageAttachment(path = f1.absolutePath, description = "Cover"),
                    ImageAttachment(path = f2.absolutePath, description = "Extra")
                )
            )

            assertEquals(400L, item.calculateSizeBytes())
            assertTrue(item.allImagePaths().containsAll(listOf(f1.absolutePath, f2.absolutePath)))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

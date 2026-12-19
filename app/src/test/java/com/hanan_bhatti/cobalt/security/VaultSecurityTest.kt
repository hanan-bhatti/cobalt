package com.hanan_bhatti.cobalt.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultSecurityTest {

    @Test
    fun `primary and decoy pin verification and lockout work`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PinSlotStore(context)
        store.removeAllPins()

        val primaryDek = store.setupPrimaryPin("123456".toCharArray())
        assertTrue(store.isPrimaryPinSet)
        assertFalse(store.setupDecoyPin("123456".toCharArray()))
        assertTrue(store.setupDecoyPin("654321".toCharArray()))
        assertTrue(store.isDecoyPinSet)

        val primaryResult = store.verifyPin("123456".toCharArray(), now = 1_000L)
        assertTrue(primaryResult is VaultUnlockResult.Primary)
        assertArrayEquals(primaryDek, (primaryResult as VaultUnlockResult.Primary).dek)

        val decoyResult = store.verifyPin("654321".toCharArray(), now = 2_000L)
        assertTrue(decoyResult is VaultUnlockResult.Decoy)
        assertFalse(primaryDek.contentEquals((decoyResult as VaultUnlockResult.Decoy).decoyDek))

        // 5 consecutive failures trigger lockout
        repeat(4) { idx ->
            assertEquals(VaultUnlockResult.Invalid, store.verifyPin("0000".toCharArray(), now = 10_000L + idx))
        }
        val fifth = store.verifyPin("0000".toCharArray(), now = 10_010L)
        assertTrue(fifth is VaultUnlockResult.LockedOut)
        assertTrue((fifth as VaultUnlockResult.LockedOut).remainingMillis > 0L)
        val (rem, total) = store.currentLockoutState(now = 20_010L)
        assertEquals(20_000L, rem)
        assertEquals(30_000L, total)

        // After lockout expires, correct PIN must reset failedAttempts and lockout timer to 0
        val unlocked = store.verifyPin("123456".toCharArray(), now = 50_000L)
        assertTrue(unlocked is VaultUnlockResult.Primary)
        assertEquals(0, store.failedAttempts)
        assertEquals(0L to 0L, store.currentLockoutState(now = 50_000L))
    }

    @Test
    fun `item encryption zeroes plaintext and decrypts only with matching dek`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        val wrongDek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)

        val original = SavedItem(
            id = "secret-note-1",
            type = SavedItemType.TEXT,
            title = "Private Key Note",
            content = "Top secret markdown body",
            preview = "Top secret markdown body",
            extractedText = "OCR secret",
            isLocked = true,
        )

        val encrypted = ItemEncryptionManager.encryptItem(context, original, dek)
        assertTrue(encrypted.isEncrypted)
        assertNotNull(encrypted.encryptedPayload)
        assertEquals("", encrypted.title)
        assertEquals("", encrypted.content)
        assertEquals("", encrypted.preview)
        assertNull(encrypted.extractedText)

        // Wrong DEK must not recover plaintext
        val withWrongKey = ItemEncryptionManager.decryptItemInMemory(context, encrypted, wrongDek)
        assertEquals("", withWrongKey.title)
        assertEquals("", withWrongKey.content)

        // Correct DEK recovers exact plaintext
        val inMemory = ItemEncryptionManager.decryptItemInMemory(context, encrypted, dek)
        assertEquals("Private Key Note", inMemory.title)
        assertEquals("Top secret markdown body", inMemory.content)
        assertEquals("OCR secret", inMemory.extractedText)

        val permanent = ItemEncryptionManager.decryptItemPermanently(context, encrypted, dek)
        assertFalse(permanent.isEncrypted)
        assertNull(permanent.encryptedPayload)
        assertEquals("Private Key Note", permanent.title)
    }

    @Test
    fun `file encryption in place protects bytes and decrypts cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        val file = File(context.filesDir, "secret_test.bin").apply {
            writeBytes("sensitive-binary-payload".toByteArray(Charsets.UTF_8))
        }
        val aad = "cobalt/file/v1/item1/media".toByteArray(Charsets.UTF_8)

        assertTrue(VaultCrypto.encryptFileInPlace(file, dek, aad))
        assertTrue(VaultCrypto.isFileEncrypted(file))
        assertFalse(file.readBytes().decodeToString().contains("sensitive-binary-payload"))

        val decryptedBytes = VaultCrypto.decryptFileToBytes(file, dek, aad)
        assertNotNull(decryptedBytes)
        assertEquals("sensitive-binary-payload", String(decryptedBytes!!, Charsets.UTF_8))

        assertTrue(VaultCrypto.decryptFileInPlace(file, dek, aad))
        assertFalse(VaultCrypto.isFileEncrypted(file))
        assertEquals("sensitive-binary-payload", file.readText())
        file.delete()
    }

    @Test(expected = IllegalStateException::class)
    fun `changing primary pin without existing dek throws instead of rotating key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PinSlotStore(context)
        store.removeAllPins()

        store.setupPrimaryPin("123456".toCharArray())
        assertTrue(store.isPrimaryPinSet)
        // Must refuse to overwrite primary PIN without supplying the current DEK
        store.setupPrimaryPin("654321".toCharArray(), existingDek = null)
    }

    @Test
    fun `decryptItemPermanentlyOrNull returns null on wrong key and never clears payload`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        val wrongDek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)

        val link = SavedItem(
            id = "secret-link-1",
            type = SavedItemType.LINK,
            title = "Example Link",
            content = "https://example.com/private",
            preview = "https://example.com/private",
            linkTitle = "Private Docs",
            linkDescription = "Top secret link description",
            linkImage = "https://example.com/preview.png",
            isLocked = true,
        )

        val encrypted = ItemEncryptionManager.encryptItem(context, link, dek)
        assertTrue(encrypted.isEncrypted)
        assertEquals("", encrypted.content)
        assertNotNull(encrypted.encryptedPayload)

        // Wrong key must return null instead of wiping encryptedPayload
        assertNull(ItemEncryptionManager.decryptItemPermanentlyOrNull(context, encrypted, wrongDek))

        // Correct key restores full link metadata
        val restored = ItemEncryptionManager.decryptItemPermanentlyOrNull(context, encrypted, dek)
        assertNotNull(restored)
        assertFalse(restored!!.isEncrypted)
        assertNull(restored.encryptedPayload)
        assertEquals("Example Link", restored.title)
        assertEquals("https://example.com/private", restored.content)
        assertEquals("Private Docs", restored.linkTitle)
        assertEquals("Top secret link description", restored.linkDescription)
        assertEquals("https://example.com/preview.png", restored.linkImage)
    }

    @Test
    fun `decryptItemInMemory exposes playable temp media without decrypting file at rest`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        val mediaFile = File(context.filesDir, "locked_clip.mp4").apply {
            writeBytes("fake-mp4-container-bytes".toByteArray(Charsets.UTF_8))
        }

        val original = SavedItem(
            id = "secret-video-1",
            type = SavedItemType.VIDEO,
            title = "Private Video",
            content = mediaFile.absolutePath,
            preview = "",
            isLocked = true,
        )

        val encrypted = ItemEncryptionManager.encryptItem(context, original, dek)
        assertTrue(VaultCrypto.isFileEncrypted(mediaFile))

        val inMemory = ItemEncryptionManager.decryptItemInMemory(context, encrypted, dek)
        assertTrue(inMemory.content != mediaFile.absolutePath)
        val tempFile = File(inMemory.content)
        assertTrue(tempFile.isFile)
        assertEquals("fake-mp4-container-bytes", tempFile.readText())
        assertTrue(tempFile.extension == "mp4")
        // Original file on disk must remain encrypted at rest
        assertTrue(VaultCrypto.isFileEncrypted(mediaFile))

        ItemEncryptionManager.clearDecryptedMediaCache(context)
        assertFalse(tempFile.exists())
        // Permanent decrypt restores original file in place
        val restored = ItemEncryptionManager.decryptItemPermanentlyOrNull(context, encrypted, dek)
        assertNotNull(restored)
        assertFalse(VaultCrypto.isFileEncrypted(mediaFile))
        assertEquals("fake-mp4-container-bytes", mediaFile.readText())
        mediaFile.delete()
    }
}

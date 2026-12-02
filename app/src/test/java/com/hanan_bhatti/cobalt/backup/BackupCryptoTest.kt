package com.hanan_bhatti.cobalt.backup

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class BackupCryptoTest {
    @Test fun contentDigestsAndObjectIdentifiersKeepTheirPublishedEncoding() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            BackupCrypto.sha(byteArrayOf()))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            BackupCrypto.sha("abc".toByteArray(Charsets.US_ASCII)))
        // RFC 4231 test case 1 preserves the exact keyed object-name representation.
        assertEquals("b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7",
            BackupCrypto.identity(ByteArray(20) { 0x0b }, "Hi There".toByteArray(Charsets.US_ASCII)))
    }
    @Test fun recoveryKeysHave64RandomUrlSafeCharacters() {
        val values=(1..1000).map {BackupCrypto.recoveryKey()}
        assertEquals(1000,values.toSet().size)
        values.forEach {assertTrue(it.matches(Regex("[A-Za-z0-9_-]{64}")))}
    }
    @Test fun passwordLimitsCommonVariantsAndUnicodeAreChecked() {
        listOf("short","a".repeat(129),"password1234567890","letmeinletmeinletmein","12345678901234567890","correct horse battery staple").forEach {assertNotNull("Accepted $it",BackupCrypto.passwordError(it))}
        assertNull(BackupCrypto.passwordError("a quiet orchard in winter"))
        assertNull(BackupCrypto.passwordError("اردو کی کتابوں کے لیے منفرد جملہ"))
        assertNotNull(BackupCrypto.passwordError("quiet orchard winter",setOf("quietorchardwinter")))
    }
    @Test fun freshDeviceCanUnlockWithPasswordOrRecoveryAndRejectsWrongSecrets() {
        val id=UUID.randomUUID().toString();val key=BackupCrypto.key();val recovery=BackupCrypto.recoveryKey()
        val header=BackupCrypto.header(id,key,"a quiet orchard in winter",recovery)
        assertEquals(1, org.json.JSONObject(header.toString(Charsets.UTF_8)).getInt("version"))
        val future = org.json.JSONObject(header.toString(Charsets.UTF_8)).put("version", 2).toString().toByteArray()
        assertTrue(runCatching { BackupCrypto.headerId(future) }.isFailure)
        assertArrayEquals(key,BackupCrypto.unlock(header,"a quiet orchard in winter",false));assertArrayEquals(key,BackupCrypto.unlock(header,recovery,true))
        assertTrue(runCatching {BackupCrypto.unlock(header,"different uncommon words here",false)}.isFailure)
        assertTrue(runCatching {BackupCrypto.unlock(header,BackupCrypto.recoveryKey(),true)}.isFailure)
    }
    @Test fun encryptionUsesFreshNoncesAndAuthenticatesNamesAndEveryByte() {
        val key=BackupCrypto.key();val data="sensitive content".toByteArray();val first=BackupCrypto.seal(key,"repository:object",data);val second=BackupCrypto.seal(key,"repository:object",data)
        assertFalse(first.contentEquals(second));assertArrayEquals(data,BackupCrypto.open(key,"repository:object",first))
        val standard=Cipher.getInstance("AES/GCM/NoPadding");standard.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,first.copyOfRange(1,13)));standard.updateAAD("repository:object".toByteArray());assertArrayEquals(data,standard.doFinal(first.copyOfRange(13,first.size)))
        assertTrue(runCatching {BackupCrypto.open(key,"another:object",first)}.isFailure)
        first.indices.forEach {at->assertTrue(runCatching {BackupCrypto.open(key,"repository:object",first.copyOf().also {it[at]=(it[at].toInt() xor 1).toByte()})}.isFailure)}
    }
    @Test fun chunkEncryptionIncludesOnlyTheUsedBufferAndAuthenticatesItsMarker() {
        val key = BackupCrypto.key(); val data = ByteArray(65536) { (it % 251).toByte() }
        try {
            for (marker in byteArrayOf(0, 1)) for (length in listOf(0, 1, 31, 65536)) {
                val sealed = BackupCrypto.sealChunk(key, "repository:chunk", marker, data, length)
                assertEquals(length + 30, sealed.size)
                assertArrayEquals(byteArrayOf(marker) + data.copyOf(length), BackupCrypto.open(key, "repository:chunk", sealed))
                assertTrue(runCatching { BackupCrypto.open(key, "other:chunk", sealed) }.isFailure)
            }
        } finally { key.fill(0) }
    }
}

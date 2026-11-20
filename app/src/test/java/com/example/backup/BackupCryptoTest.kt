package com.example.backup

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
}

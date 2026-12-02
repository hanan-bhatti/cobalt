package com.hanan_bhatti.cobalt.backup

import com.hanan_bhatti.cobalt.R

import org.bouncycastle.crypto.generators.SCrypt
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Repository format 1. AES-GCM authenticates names, repository identity and all private metadata. */
object BackupCrypto {
    private val random = SecureRandom()
    private val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    const val MIN_PASSWORD = 15
    const val MAX_PASSWORD = 128
    fun recoveryKey(): String = CharArray(64) { alphabet[random.nextInt(64)] }.concatToString()
    fun key(): ByteArray = ByteArray(32).also(random::nextBytes)
    fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    fun decode(text: String): ByteArray = Base64.getUrlDecoder().decode(text)
    internal fun hex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val output = CharArray(bytes.size * 2)
        bytes.forEachIndexed { index, byte -> val value = byte.toInt() and 255
            output[index * 2] = digits[value ushr 4]; output[index * 2 + 1] = digits[value and 15] }
        return output.concatToString()
    }
    fun sha(bytes: ByteArray): String = sha(bytes, bytes.size)
    internal fun sha(bytes: ByteArray, length: Int): String {
        require(length in 0..bytes.size)
        return hex(MessageDigest.getInstance("SHA-256").apply { update(bytes, 0, length) }.digest())
    }
    fun identity(key: ByteArray, data: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        return hex(mac.doFinal(data))
    }
    @androidx.annotation.StringRes
    fun passwordError(password: String, common: Set<String> = emptySet()): Int? {
        val normalized = Normalizer.normalize(password, Normalizer.Form.NFC)
        val length = normalized.codePointCount(0, normalized.length)
        if (length !in MIN_PASSWORD..MAX_PASSWORD) return R.string.backup_password_length
        if (normalized.any { it.isISOControl() } || normalized.isBlank()) return R.string.backup_password_characters
        val compact = normalized.lowercase(Locale.ROOT).filterNot(Char::isWhitespace)
        val base = compact.replace('0', 'o').replace('3', 'e').replace('@', 'a').replace('$', 's').replace('1', 'i').replace('!', 'i')
        val compactStem=compact.trimEnd {it.isDigit() || !it.isLetterOrDigit()}
        val stem = base.trimEnd { it.isDigit() || !it.isLetterOrDigit() }
        val obvious = listOf("password", "letmein", "qwerty", "iloveyou", "administrator", "welcome", "cobalt", "changeme", "correcthorsebatterystaple")
        if (compact in common || base in common || obvious.any { stem == it || compactStem == it || (stem.length >= it.length && stem.replace(it, "").isEmpty()) } ||
            (1..minOf(16, compact.length / 2)).any { size -> compact.length % size == 0 && compact == compact.take(size).repeat(compact.length / size) } ||
            compact.all { it in "0123456789" } || compact.all { it == compact.first() })
            return R.string.backup_password_guessable
        return null
    }
    fun seal(key: ByteArray, aad: String, plain: ByteArray): ByteArray = sealBytes(key, aad, plain, plain.size)
    internal fun sealChunk(key: ByteArray, aad: String, marker: Byte, data: ByteArray, length: Int): ByteArray =
        sealBytes(key, aad, data, length, marker)
    private fun sealBytes(key: ByteArray, aad: String, plain: ByteArray, length: Int, marker: Byte? = null): ByteArray {
        require(key.size == 32)
        require(length in 0..plain.size)
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        // Write into one bounded result buffer instead of copying a multi-megabyte ciphertext.
        val result = ByteArray(13 + cipher.getOutputSize(length + if (marker == null) 0 else 1))
        result[0] = 1; nonce.copyInto(result, 1)
        var offset = 13
        if (marker != null) offset += cipher.update(byteArrayOf(marker), 0, 1, result, offset)
        offset += cipher.doFinal(plain, 0, length, result, offset)
        check(offset == result.size)
        return result
    }
    fun open(key: ByteArray, aad: String, encrypted: ByteArray): ByteArray {
        if (!(key.size == 32 && encrypted.size >= 29 && encrypted[0] == 1.toByte())) throw BackupFormatException(R.string.backup_format_incomplete)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, encrypted, 1, 12))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(encrypted, 13, encrypted.size - 13)
    }
    private fun passwordKey(password: String, salt: ByteArray): ByteArray = SCrypt.generate(
        Normalizer.normalize(password, Normalizer.Form.NFC).toByteArray(Charsets.UTF_8), salt, 32768, 8, 3, 32)
    private fun recoveryWrappingKey(recovery: String, salt: ByteArray): ByteArray {
        if (!(recovery.length == 64 && recovery.all { it in alphabet })) throw BackupFormatException(R.string.backup_format_recovery_key)
        return MessageDigest.getInstance("SHA-256").digest("cobalt-recovery-v1".toByteArray() + salt + recovery.toByteArray())
    }
    fun header(id: String, key: ByteArray, password: String, recovery: String): ByteArray {
        require(passwordError(password) == null)
        val salt = ByteArray(32).also(random::nextBytes)
        val passwordKey = passwordKey(password, salt)
        val recoveryKey = recoveryWrappingKey(recovery, salt)
        try {
            return JSONObject().put("format", "cobalt-backup").put("version", 1).put("id", id)
                .put("kdf", "scrypt-32768-8-3").put("salt", encode(salt))
                .put("proof", encode(seal(key, "$id:proof", id.toByteArray())))
                .put("password", encode(seal(passwordKey, "$id:password", key)))
                .put("recovery", encode(seal(recoveryKey, "$id:recovery", key)))
                .toString().toByteArray(Charsets.UTF_8)
        } finally { passwordKey.fill(0); recoveryKey.fill(0) }
    }
    fun headerId(header: ByteArray): String {
        if (!(header.size in 1..65536)) throw BackupFormatException(R.string.backup_format_unsupported)
        val json = JSONObject(header.toString(Charsets.UTF_8))
        if (!(json.getString("format") == "cobalt-backup" && json.getInt("version") == 1 && json.getString("kdf") == "scrypt-32768-8-3")) throw BackupFormatException(R.string.backup_format_version)
        return json.getString("id").also { require(it.matches(Regex("[a-f0-9-]{36}"))) }
    }
    fun unlock(header: ByteArray, secret: String, recovery: Boolean): ByteArray {
        val id = headerId(header)
        val json = JSONObject(header.toString(Charsets.UTF_8))
        val salt = decode(json.getString("salt")).also { require(it.size == 32) }
        if (!recovery) require(Normalizer.normalize(secret,Normalizer.Form.NFC).let {it.codePointCount(0,it.length)} in MIN_PASSWORD..MAX_PASSWORD)
        val wrapping = if (recovery) recoveryWrappingKey(secret, salt) else passwordKey(secret, salt)
        return try { open(wrapping, "$id:${if (recovery) "recovery" else "password"}", decode(json.getString(if (recovery) "recovery" else "password"))).also { require(it.size == 32); verifyHeader(header,it) } }
        finally { wrapping.fill(0) }
    }
    fun verifyHeader(header:ByteArray,key:ByteArray) {
        val id=headerId(header)
        val json = JSONObject(header.toString(Charsets.UTF_8))
        require(open(key, "$id:proof", decode(json.getString("proof"))).contentEquals(id.toByteArray()))
    }
}

/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object VaultCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "cobalt_vault_master_v1"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    const val KEY_BYTES = 32
    const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val BLOB_VERSION: Byte = 1
    private val FILE_MAGIC = byteArrayOf('C'.code.toByte(), 'B'.code.toByte(), 'E'.code.toByte(), 1)

    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    fun zeroize(bytes: ByteArray?) {
        bytes?.fill(0)
    }

    fun derivePinKek(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, KEY_BYTES * 8)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun sealBytes(plaintext: ByteArray, key: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return try {
            byteArrayOf(BLOB_VERSION) + cipher.iv + ciphertext
        } finally {
            zeroize(ciphertext)
        }
    }

    fun openBytes(sealed: ByteArray, key: ByteArray, aad: ByteArray): ByteArray? {
        if (sealed.size <= 1 + IV_BYTES || sealed[0] != BLOB_VERSION) return null
        val iv = sealed.copyOfRange(1, 1 + IV_BYTES)
        val ciphertext = sealed.copyOfRange(1 + IV_BYTES, sealed.size)
        return try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertext)
        } catch (_: GeneralSecurityException) {
            null
        } finally {
            zeroize(iv)
            zeroize(ciphertext)
        }
    }

    fun sealWithKeystore(plaintext: ByteArray, aad: ByteArray): ByteArray? {
        val secretKey = getOrCreateKeystoreKey() ?: return null
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return try {
            byteArrayOf(BLOB_VERSION) + cipher.iv + ciphertext
        } finally {
            zeroize(ciphertext)
        }
    }

    fun openWithKeystore(sealed: ByteArray, aad: ByteArray): ByteArray? {
        if (sealed.size <= 1 + IV_BYTES || sealed[0] != BLOB_VERSION) return null
        val secretKey = getKeystoreKey() ?: return null
        val iv = sealed.copyOfRange(1, 1 + IV_BYTES)
        val ciphertext = sealed.copyOfRange(1 + IV_BYTES, sealed.size)
        return try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertext)
        } catch (_: GeneralSecurityException) {
            null
        } finally {
            zeroize(iv)
            zeroize(ciphertext)
        }
    }

    fun isFileEncrypted(file: File): Boolean {
        if (!file.isFile || file.length() < FILE_MAGIC.size + 1 + IV_BYTES) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(FILE_MAGIC.size)
                if (input.read(header) != FILE_MAGIC.size) return false
                header.contentEquals(FILE_MAGIC)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun encryptFileInPlace(file: File, key: ByteArray, aad: ByteArray): Boolean {
        if (!file.isFile || isFileEncrypted(file)) return false
        val plaintext = file.readBytes()
        val sealed = sealBytes(plaintext, key, aad)
        zeroize(plaintext)
        val tmp = File(file.parentFile, "${file.name}.cenc.tmp")
        return try {
            tmp.outputStream().use { out ->
                out.write(FILE_MAGIC)
                out.write(sealed)
                out.fd.sync()
            }
            tmp.renameTo(file)
        } finally {
            zeroize(sealed)
            if (tmp.exists()) tmp.delete()
        }
    }

    fun decryptFileInPlace(file: File, key: ByteArray, aad: ByteArray): Boolean {
        if (!isFileEncrypted(file)) return false
        val all = file.readBytes()
        val sealed = all.copyOfRange(FILE_MAGIC.size, all.size)
        val plain = openBytes(sealed, key, aad) ?: run {
            zeroize(all)
            zeroize(sealed)
            return false
        }
        zeroize(all)
        zeroize(sealed)
        val tmp = File(file.parentFile, "${file.name}.cdec.tmp")
        return try {
            tmp.outputStream().use { out ->
                out.write(plain)
                out.fd.sync()
            }
            tmp.renameTo(file)
        } finally {
            zeroize(plain)
            if (tmp.exists()) tmp.delete()
        }
    }

    fun decryptFileToBytes(file: File, key: ByteArray, aad: ByteArray): ByteArray? {
        if (!isFileEncrypted(file)) return if (file.isFile) file.readBytes() else null
        val all = file.readBytes()
        val sealed = all.copyOfRange(FILE_MAGIC.size, all.size)
        return try {
            openBytes(sealed, key, aad)
        } finally {
            zeroize(all)
            zeroize(sealed)
        }
    }

    private fun getKeystoreKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrCreateKeystoreKey(): SecretKey? {
        getKeystoreKey()?.let { return it }
        return try {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generator.generateKey()
        } catch (_: Exception) {
            null
        }
    }
}

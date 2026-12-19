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

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

sealed class VaultUnlockResult {
    data class Primary(val dek: ByteArray) : VaultUnlockResult()
    data class Decoy(val decoyDek: ByteArray) : VaultUnlockResult()
    data class LockedOut(val remainingMillis: Long) : VaultUnlockResult()
    data object Invalid : VaultUnlockResult()
}

internal class PinSlotStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isPrimaryPinSet: Boolean
        get() = prefs.contains(KEY_PRIMARY_SALT) && prefs.contains(KEY_PRIMARY_WRAPPED_DEK)

    val isDecoyPinSet: Boolean
        get() = prefs.contains(KEY_DECOY_SALT) && prefs.contains(KEY_DECOY_WRAPPED_DEK)

    val failedAttempts: Int
        get() = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)

    fun remainingLockoutMillis(now: Long = System.currentTimeMillis()): Long {
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        return (until - now).coerceAtLeast(0L)
    }

    /**
     * Returns (remainingMs, totalDurationMs) for an active lockout, or (0L, 0L) if none.
     */
    fun currentLockoutState(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val remaining = remainingLockoutMillis(now)
        if (remaining <= 0L) return 0L to 0L
        val total = prefs.getLong(KEY_LOCKOUT_TOTAL_MS, remaining).coerceAtLeast(remaining)
        return remaining to total
    }

    fun clearFailuresOnBiometricSuccess() {
        resetFailures()
    }

    fun setupPrimaryPin(pin: CharArray, existingDek: ByteArray? = null): ByteArray {
        if (isPrimaryPinSet && existingDek == null) {
            throw IllegalStateException("Cannot change an existing primary PIN without the current DEK.")
        }
        val dek = existingDek?.copyOf() ?: VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
        val kek = VaultCrypto.derivePinKek(pin, salt)
        return try {
            val wrapped = VaultCrypto.sealBytes(dek, kek, PRIMARY_AAD + salt)
            val ksWrapped = VaultCrypto.sealWithKeystore(dek, KEYSTORE_DEK_AAD)
            prefs.edit()
                .putString(KEY_PRIMARY_SALT, encode(salt))
                .putString(KEY_PRIMARY_WRAPPED_DEK, encode(wrapped))
                .apply {
                    if (ksWrapped != null) putString(KEY_KEYSTORE_WRAPPED_DEK, encode(ksWrapped))
                }
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .putLong(KEY_LOCKOUT_TOTAL_MS, 0L)
                .commit()
            dek
        } finally {
            VaultCrypto.zeroize(kek)
        }
    }

    fun setupDecoyPin(decoyPin: CharArray): Boolean {
        if (!isPrimaryPinSet) return false
        // Reject if decoyPin matches primaryPin.
        if (verifyPrimaryOnly(decoyPin) != null) return false

        val decoyDek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
        val kek = VaultCrypto.derivePinKek(decoyPin, salt)
        return try {
            val wrapped = VaultCrypto.sealBytes(decoyDek, kek, DECOY_AAD + salt)
            prefs.edit()
                .putString(KEY_DECOY_SALT, encode(salt))
                .putString(KEY_DECOY_WRAPPED_DEK, encode(wrapped))
                .commit()
            true
        } finally {
            VaultCrypto.zeroize(kek)
            VaultCrypto.zeroize(decoyDek)
        }
    }

    fun removeDecoyPin() {
        prefs.edit()
            .remove(KEY_DECOY_SALT)
            .remove(KEY_DECOY_WRAPPED_DEK)
            .commit()
    }

    fun removeAllPins() {
        prefs.edit()
            .remove(KEY_PRIMARY_SALT)
            .remove(KEY_PRIMARY_WRAPPED_DEK)
            .remove(KEY_KEYSTORE_WRAPPED_DEK)
            .remove(KEY_DECOY_SALT)
            .remove(KEY_DECOY_WRAPPED_DEK)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .commit()
    }

    fun verifyPin(pin: CharArray, now: Long = System.currentTimeMillis()): VaultUnlockResult {
        val lockout = remainingLockoutMillis(now)
        if (lockout > 0L) return VaultUnlockResult.LockedOut(lockout)

        verifyPrimaryOnly(pin)?.let { dek ->
            resetFailures()
            return VaultUnlockResult.Primary(dek)
        }

        verifyDecoyOnly(pin)?.let { decoyDek ->
            resetFailures()
            return VaultUnlockResult.Decoy(decoyDek)
        }

        recordFailure(now)
        val newLockout = remainingLockoutMillis(now)
        return if (newLockout > 0L) VaultUnlockResult.LockedOut(newLockout) else VaultUnlockResult.Invalid
    }

    fun unwrapPrimaryWithKeystore(): ByteArray? {
        val encoded = prefs.getString(KEY_KEYSTORE_WRAPPED_DEK, null) ?: return null
        val sealed = decode(encoded) ?: return null
        return VaultCrypto.openWithKeystore(sealed, KEYSTORE_DEK_AAD)
    }

    private fun verifyPrimaryOnly(pin: CharArray): ByteArray? {
        val salt = decode(prefs.getString(KEY_PRIMARY_SALT, null)) ?: return null
        val wrapped = decode(prefs.getString(KEY_PRIMARY_WRAPPED_DEK, null)) ?: return null
        val kek = VaultCrypto.derivePinKek(pin, salt)
        return try {
            VaultCrypto.openBytes(wrapped, kek, PRIMARY_AAD + salt)
        } finally {
            VaultCrypto.zeroize(kek)
        }
    }

    private fun verifyDecoyOnly(pin: CharArray): ByteArray? {
        val salt = decode(prefs.getString(KEY_DECOY_SALT, null)) ?: return null
        val wrapped = decode(prefs.getString(KEY_DECOY_WRAPPED_DEK, null)) ?: return null
        val kek = VaultCrypto.derivePinKek(pin, salt)
        return try {
            VaultCrypto.openBytes(wrapped, kek, DECOY_AAD + salt)
        } finally {
            VaultCrypto.zeroize(kek)
        }
    }

    private fun resetFailures() {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .putLong(KEY_LOCKOUT_TOTAL_MS, 0L)
            .commit()
    }

    private fun recordFailure(now: Long) {
        val next = failedAttempts + 1
        val lockoutMs = when {
            next < 5 -> 0L
            next == 5 -> 30_000L
            next == 6 -> 60_000L
            next == 7 -> 300_000L
            else -> 900_000L
        }
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, next)
            .putLong(KEY_LOCKOUT_UNTIL, if (lockoutMs > 0L) now + lockoutMs else 0L)
            .putLong(KEY_LOCKOUT_TOTAL_MS, lockoutMs)
            .commit()
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String?): ByteArray? =
        text?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }

    companion object {
        private const val PREFS_NAME = "cobalt_security_vault"
        private const val KEY_PRIMARY_SALT = "primary_salt"
        private const val KEY_PRIMARY_WRAPPED_DEK = "primary_wrapped_dek"
        private const val KEY_KEYSTORE_WRAPPED_DEK = "keystore_wrapped_dek"
        private const val KEY_DECOY_SALT = "decoy_salt"
        private const val KEY_DECOY_WRAPPED_DEK = "decoy_wrapped_dek"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
        private const val KEY_LOCKOUT_TOTAL_MS = "lockout_total_ms"

        private val PRIMARY_AAD = "cobalt/pin/primary/v1".toByteArray(Charsets.UTF_8)
        private val DECOY_AAD = "cobalt/pin/decoy/v1".toByteArray(Charsets.UTF_8)
        private val KEYSTORE_DEK_AAD = "cobalt/keystore/dek/v1".toByteArray(Charsets.UTF_8)
    }
}

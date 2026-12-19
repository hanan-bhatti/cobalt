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
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SessionLockState(
    val isPinConfigured: Boolean = false,
    val isDecoyConfigured: Boolean = false,
    val isAppLocked: Boolean = false,
    val isSessionUnlocked: Boolean = false,
    val isDecoyMode: Boolean = false,
    val isHiddenRevealed: Boolean = false,
    val fullAppLockEnabled: Boolean = false,
)

object SessionLockManager : DefaultLifecycleObserver {
    @Volatile private var activeDekBytes: ByteArray? = null
    @Volatile private var backgroundedAtElapsed: Long = 0L
    @Volatile private var initialized = false
    private lateinit var appContext: Context

    private val _state = MutableStateFlow(SessionLockState())
    val state: StateFlow<SessionLockState> = _state.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            val slotStore = PinSlotStore(appContext)
            val settings = SettingsRepository(appContext)
            val pinSet = slotStore.isPrimaryPinSet
            val fullLock = pinSet && settings.fullAppLockEnabled.value
            _state.value = SessionLockState(
                isPinConfigured = pinSet,
                isDecoyConfigured = slotStore.isDecoyPinSet,
                isAppLocked = fullLock,
                isSessionUnlocked = false,
                isDecoyMode = false,
                isHiddenRevealed = false,
                fullAppLockEnabled = fullLock,
            )
            runCatching {
                ProcessLifecycleOwner.get().lifecycle.addObserver(this)
            }
            initialized = true
        }
    }

    fun refreshConfig(context: Context) {
        val ctx = context.applicationContext
        val slotStore = PinSlotStore(ctx)
        val settings = SettingsRepository(ctx)
        val pinSet = slotStore.isPrimaryPinSet
        val fullLock = pinSet && settings.fullAppLockEnabled.value
        _state.update {
            it.copy(
                isPinConfigured = pinSet,
                isDecoyConfigured = slotStore.isDecoyPinSet,
                fullAppLockEnabled = fullLock,
                isAppLocked = if (!pinSet || !fullLock) false else it.isAppLocked,
            )
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAtElapsed = SystemClock.elapsedRealtime()
    }

    override fun onStart(owner: LifecycleOwner) {
        if (!::appContext.isInitialized) return
        val settings = SettingsRepository(appContext)
        val slotStore = PinSlotStore(appContext)
        if (!slotStore.isPrimaryPinSet) return

        val timeoutMs = settings.lockTimeoutMs.value
        val bgAt = backgroundedAtElapsed
        if (bgAt > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - bgAt
            if (elapsed >= timeoutMs) {
                lockSession()
            }
        }
        backgroundedAtElapsed = 0L
    }

    fun unlockPrimary(dek: ByteArray) {
        val wasDecoy = _state.value.isDecoyMode
        VaultCrypto.zeroize(activeDekBytes)
        activeDekBytes = dek.copyOf()
        if (wasDecoy) {
            AppDatabase.switchVaultMode(decoy = false)
        }
        _state.update {
            it.copy(
                isPinConfigured = true,
                isAppLocked = false,
                isSessionUnlocked = true,
                isDecoyMode = false,
            )
        }
    }

    fun unlockDecoy(decoyDek: ByteArray) {
        val wasDecoy = _state.value.isDecoyMode
        VaultCrypto.zeroize(activeDekBytes)
        activeDekBytes = decoyDek.copyOf()
        if (!wasDecoy) {
            AppDatabase.switchVaultMode(decoy = true)
        }
        _state.update {
            it.copy(
                isPinConfigured = true,
                isAppLocked = false,
                isSessionUnlocked = true,
                isDecoyMode = true,
                isHiddenRevealed = false,
            )
        }
    }

    fun lockSession() {
        val wasDecoy = _state.value.isDecoyMode
        VaultCrypto.zeroize(activeDekBytes)
        activeDekBytes = null
        if (::appContext.isInitialized) {
            ItemEncryptionManager.clearDecryptedMediaCache(appContext)
        }
        if (wasDecoy) {
            AppDatabase.switchVaultMode(decoy = false)
        }
        val settings = if (::appContext.isInitialized) SettingsRepository(appContext) else null
        val fullLock = _state.value.isPinConfigured && (settings?.fullAppLockEnabled?.value == true)
        _state.update {
            it.copy(
                isAppLocked = fullLock,
                isSessionUnlocked = false,
                isDecoyMode = false,
                isHiddenRevealed = false,
                fullAppLockEnabled = fullLock,
            )
        }
    }

    fun setHiddenRevealed(revealed: Boolean) {
        _state.update { it.copy(isHiddenRevealed = revealed) }
    }

    fun currentDek(): ByteArray? = activeDekBytes?.copyOf()

    fun isItemProtected(
        item: SavedItem,
        lockedFolders: Set<String>,
        lockedCategories: Set<SavedItemType>,
    ): Boolean {
        if (!_state.value.isPinConfigured) return false
        if (_state.value.isDecoyMode) return false
        return item.isLocked ||
            item.type in lockedCategories ||
            item.folders.any { it in lockedFolders }
    }
}

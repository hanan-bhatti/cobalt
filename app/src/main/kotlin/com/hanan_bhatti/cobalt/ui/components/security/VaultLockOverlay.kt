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

package com.hanan_bhatti.cobalt.ui.components.security

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.security.BiometricHelper
import com.hanan_bhatti.cobalt.security.BiometricHelper.findFragmentActivity
import com.hanan_bhatti.cobalt.security.VaultUnlockResult
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay

@Composable
fun VaultLockScreen(
    viewModel: CobaltViewModel,
    biometricAllowed: Boolean,
    title: String = "Cobalt is locked",
    subtitle: String = "Enter your Cobalt PIN to continue",
    dismissible: Boolean = false,
    onDismiss: () -> Unit = {},
    onUnlocked: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var lockoutRemainingMs by remember { mutableLongStateOf(0L) }
    var isVerifying by remember { mutableStateOf(false) }

    val canUseBiometric = remember(context, biometricAllowed, activity) {
        biometricAllowed && activity != null && BiometricHelper.canAuthenticate(context)
    }

    fun triggerBiometric() {
        val host = activity ?: return
        BiometricHelper.authenticate(
            activity = host,
            title = "Unlock Cobalt",
            subtitle = "Verify your identity",
            negativeButtonText = "Use Cobalt PIN",
            onSuccess = {
                viewModel.unlockWithBiometricKeystore { ok ->
                    if (ok) onUnlocked()
                    else errorText = "Biometric key unavailable; enter PIN"
                }
            },
            onFallbackToPin = {},
            onError = { msg -> errorText = msg },
        )
    }

    LaunchedEffect(canUseBiometric, activity) {
        if (canUseBiometric) {
            delay(150L)
            triggerBiometric()
        }
    }

    LaunchedEffect(lockoutRemainingMs) {
        if (lockoutRemainingMs > 0L) {
            delay(1000L)
            lockoutRemainingMs = (lockoutRemainingMs - 1000L).coerceAtLeast(0L)
        }
    }

    fun submitPin() {
        if (pin.length < 4 || isVerifying || lockoutRemainingMs > 0L) return
        isVerifying = true
        errorText = null
        viewModel.verifyVaultPin(pin) { result ->
            isVerifying = false
            when (result) {
                is VaultUnlockResult.Primary, is VaultUnlockResult.Decoy -> {
                    pin = ""
                    onUnlocked()
                }
                is VaultUnlockResult.LockedOut -> {
                    pin = ""
                    lockoutRemainingMs = result.remainingMillis
                    errorText = "Too many attempts. Try again in ${(result.remainingMillis / 1000L).coerceAtLeast(1)}s"
                }
                VaultUnlockResult.Invalid -> {
                    pin = ""
                    errorText = "Incorrect PIN"
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (dismissible) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_close),
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_lock),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (lockoutRemainingMs > 0L) {
                        "Locked out for ${(lockoutRemainingMs / 1000L).coerceAtLeast(1)}s"
                    } else {
                        errorText ?: subtitle
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorText != null || lockoutRemainingMs > 0L) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                PinDotsRow(length = pin.length)
            }

            PinKeypad(
                pinLength = pin.length,
                canSubmit = pin.length >= 4 && !isVerifying && lockoutRemainingMs == 0L,
                showBiometric = canUseBiometric,
                onDigit = { digit ->
                    if (pin.length < 12 && lockoutRemainingMs == 0L) {
                        errorText = null
                        pin += digit
                    }
                },
                onBackspace = {
                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                },
                onBiometric = { triggerBiometric() },
                onSubmit = { submitPin() },
            )
        }
    }
}

@Composable
fun VaultUnlockDialog(
    viewModel: CobaltViewModel,
    biometricAllowed: Boolean,
    title: String = "Unlock",
    subtitle: String = "Enter your Cobalt PIN to access locked items",
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        VaultLockScreen(
            viewModel = viewModel,
            biometricAllowed = biometricAllowed,
            title = title,
            subtitle = subtitle,
            dismissible = true,
            onDismiss = onDismiss,
            onUnlocked = onUnlocked,
        )
    }
}

@Composable
fun PinSetupDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onConfirmPin: (String) -> Unit,
) {
    var step by remember { mutableStateOf(1) }
    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val activePin = if (step == 1) firstPin else confirmPin

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (step == 1) title else "Confirm PIN",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = errorText ?: if (step == 1) subtitle else "Re-enter the same 4–12 digit PIN",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (errorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                PinDotsRow(length = activePin.length)
                PinKeypad(
                    pinLength = activePin.length,
                    canSubmit = activePin.length >= 4,
                    showBiometric = false,
                    onDigit = { d ->
                        errorText = null
                        if (step == 1 && firstPin.length < 12) firstPin += d
                        else if (step == 2 && confirmPin.length < 12) confirmPin += d
                    },
                    onBackspace = {
                        if (step == 1 && firstPin.isNotEmpty()) firstPin = firstPin.dropLast(1)
                        else if (step == 2 && confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                    },
                    onBiometric = {},
                    onSubmit = {
                        if (step == 1) {
                            step = 2
                        } else if (confirmPin == firstPin) {
                            onConfirmPin(firstPin)
                        } else {
                            confirmPin = ""
                            errorText = "PINs did not match"
                        }
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    if (step == 2) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (confirmPin == firstPin && confirmPin.length >= 4) onConfirmPin(firstPin)
                                else {
                                    confirmPin = ""
                                    errorText = "PINs did not match"
                                }
                            },
                            enabled = confirmPin.length >= 4,
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDotsRow(length: Int) {
    val visibleDots = maxOf(4, length)
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(24.dp),
    ) {
        repeat(visibleDots) { index ->
            val filled = index < length
            Box(
                modifier = Modifier
                    .size(if (filled) 12.dp else 10.dp)
                    .clip(CircleShape)
                    .background(
                        if (filled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
            )
        }
    }
}

@Composable
private fun PinKeypad(
    pinLength: Int,
    canSubmit: Boolean,
    showBiometric: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit,
    onSubmit: () -> Unit,
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { digit ->
                    KeypadButton(label = digit, onClick = { onDigit(digit) })
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBiometric) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable { onBiometric() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_fingerprint),
                            contentDescription = "Biometric unlock",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(enabled = pinLength > 0) { onBackspace() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "⌫",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            KeypadButton(label = "0", onClick = { onDigit("0") })

            if (showBiometric && pinLength > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canSubmit) { onSubmit() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            } else if (showBiometric) {
                Spacer(modifier = Modifier.size(64.dp))
            } else {
                Surface(
                    shape = CircleShape,
                    color = if (canSubmit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canSubmit) { onSubmit() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (canSubmit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (showBiometric && pinLength > 0) {
            TextButton(onClick = onBackspace) {
                Text("Backspace")
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

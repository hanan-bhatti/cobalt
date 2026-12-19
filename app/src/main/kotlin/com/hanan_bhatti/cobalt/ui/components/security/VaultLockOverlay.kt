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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.security.BiometricHelper
import com.hanan_bhatti.cobalt.security.BiometricHelper.findFragmentActivity
import com.hanan_bhatti.cobalt.security.VaultUnlockResult
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun VaultLockScreen(
    viewModel: CobaltViewModel,
    biometricAllowed: Boolean,
    title: String = "Cobalt is locked",
    subtitle: String = "Enter your Cobalt PIN to continue",
    @Suppress("UNUSED_PARAMETER") dismissible: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onDismiss: () -> Unit = {},
    onUnlocked: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val activity = remember(context) { context.findFragmentActivity() }
    val initialLockout = remember(viewModel) { viewModel.currentLockoutState() }
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var lockoutRemainingMs by remember { mutableLongStateOf(initialLockout.first) }
    var lockoutTotalMs by remember { mutableLongStateOf(initialLockout.second) }
    var isVerifying by remember { mutableStateOf(false) }

    SecureWindowEffect()

    val isLockedOut = lockoutRemainingMs > 0L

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

    LaunchedEffect(canUseBiometric, activity, isLockedOut) {
        if (canUseBiometric && !isLockedOut) {
            delay(150L)
            triggerBiometric()
        }
    }

    LaunchedEffect(isLockedOut) {
        if (isLockedOut) {
            while (lockoutRemainingMs > 0L) {
                delay(100L)
                val (remaining, total) = viewModel.currentLockoutState()
                lockoutRemainingMs = remaining
                if (total > lockoutTotalMs) lockoutTotalMs = total
            }
            lockoutTotalMs = 0L
            errorText = null
        }
    }

    fun submitPin() {
        if (pin.length < 4 || isVerifying || isLockedOut) return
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
                    val (_, persistedTotal) = viewModel.currentLockoutState()
                    lockoutTotalMs = maxOf(persistedTotal, result.remainingMillis)
                    lockoutRemainingMs = result.remainingMillis
                    errorText = "Too many attempts"
                    shakeTrigger++
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                VaultUnlockResult.Invalid -> {
                    pin = ""
                    errorText = "Incorrect PIN"
                    shakeTrigger++
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = isLockedOut,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.88f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f)))
                            .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.88f))
                    },
                    label = "lockoutHeaderSwap",
                ) { lockedOut ->
                    if (lockedOut) {
                        LockoutCountdownTimer(
                            remainingMs = lockoutRemainingMs,
                            totalMs = lockoutTotalMs.coerceAtLeast(1L),
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (errorText != null) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                },
                                modifier = Modifier.size(68.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_custom_lock),
                                        contentDescription = null,
                                        tint = if (errorText != null) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = errorText ?: subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (errorText != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            PinDotsRow(
                                length = pin.length,
                                shakeTrigger = shakeTrigger,
                                isError = errorText != null,
                            )
                        }
                    }
                }
            }

            PinKeypad(
                pinLength = pin.length,
                canSubmit = pin.length >= 4 && !isVerifying && !isLockedOut,
                showBiometric = canUseBiometric,
                enabled = !isLockedOut,
                buttonSize = 80.dp,
                rowSpacing = 16.dp,
                columnSpacing = 22.dp,
                onDigit = { digit ->
                    if (pin.length < 12 && !isLockedOut) {
                        errorText = null
                        pin += digit
                    }
                },
                onBackspace = {
                    if (pin.isNotEmpty()) {
                        errorText = null
                        pin = pin.dropLast(1)
                    }
                },
                onBiometric = { triggerBiometric() },
                onSubmit = { submitPin() },
            )
        }
    }
}

@Composable
private fun LockoutCountdownTimer(
    remainingMs: Long,
    totalMs: Long,
) {
    val targetProgress = (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "lockoutProgress",
    )
    val secondsLeft = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    val arcColor = MaterialTheme.colorScheme.error

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(164.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 10.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RollingCountdownText(
                    value = secondsLeft,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = if (secondsLeft == 1) "second" else "seconds",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = "Too many incorrect attempts",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Try again when the timer ends",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
    val haptic = LocalHapticFeedback.current
    var step by remember { mutableStateOf(1) }
    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }

    val activePin = if (step == 1) firstPin else confirmPin

    Dialog(onDismissRequest = onDismiss) {
        SecureWindowEffect()
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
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
                PinDotsRow(
                    length = activePin.length,
                    shakeTrigger = shakeTrigger,
                    isError = errorText != null,
                )
                PinKeypad(
                    pinLength = activePin.length,
                    canSubmit = activePin.length >= 4,
                    showBiometric = false,
                    enabled = true,
                    buttonSize = 68.dp,
                    rowSpacing = 12.dp,
                    columnSpacing = 16.dp,
                    onDigit = { d ->
                        errorText = null
                        if (step == 1 && firstPin.length < 12) firstPin += d
                        else if (step == 2 && confirmPin.length < 12) confirmPin += d
                    },
                    onBackspace = {
                        errorText = null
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
                            shakeTrigger++
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                                if (confirmPin == firstPin && confirmPin.length >= 4) {
                                    onConfirmPin(firstPin)
                                } else {
                                    confirmPin = ""
                                    errorText = "PINs did not match"
                                    shakeTrigger++
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
private fun PinDotsRow(
    length: Int,
    shakeTrigger: Int = 0,
    isError: Boolean = false,
) {
    val visibleDots = maxOf(4, length)
    val shakeOffsetPx = remember { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            val amplitude = with(density) { 14.dp.toPx() }
            val sequence = listOf(-1f, 1f, -0.8f, 0.8f, -0.45f, 0.45f, 0f)
            sequence.forEach { factor ->
                shakeOffsetPx.animateTo(
                    targetValue = factor * amplitude,
                    animationSpec = tween(durationMillis = 46, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(28.dp)
            .offset { IntOffset(shakeOffsetPx.value.roundToInt(), 0) },
    ) {
        repeat(visibleDots) { index ->
            val filled = index < length
            val dotSize by animateDpAsState(
                targetValue = if (filled) 14.dp else 11.dp,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 620f),
                label = "pinDotSize",
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    isError -> MaterialTheme.colorScheme.error
                    filled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
                animationSpec = tween(160),
                label = "pinDotColor",
            )
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun PinKeypad(
    pinLength: Int,
    canSubmit: Boolean,
    showBiometric: Boolean,
    enabled: Boolean,
    buttonSize: Dp,
    rowSpacing: Dp,
    columnSpacing: Dp,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit,
    onSubmit: () -> Unit,
) {
    val rows = remember {
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
        )
    }
    val showFingerprint = showBiometric && pinLength == 0

    Column(
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.alpha(if (enabled) 1f else 0.4f),
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(columnSpacing)) {
                row.forEach { digit ->
                    ExpressiveKeypadButton(
                        size = buttonSize,
                        enabled = enabled,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        onClick = { onDigit(digit) },
                    ) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = if (buttonSize >= 76.dp) 30.sp else 24.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(columnSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = showFingerprint,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f))
                        .togetherWith(fadeOut(tween(110)) + scaleOut(targetScale = 0.8f))
                },
                label = "fingerprintOrBackspace",
            ) { useFingerprint ->
                if (useFingerprint) {
                    ExpressiveKeypadButton(
                        size = buttonSize,
                        enabled = enabled,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onBiometric,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_fingerprint),
                            contentDescription = "Biometric unlock",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(if (buttonSize >= 76.dp) 30.dp else 24.dp),
                        )
                    }
                } else {
                    ExpressiveKeypadButton(
                        size = buttonSize,
                        enabled = enabled && pinLength > 0,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onBackspace,
                    ) {
                        Text(
                            text = "⌫",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (buttonSize >= 76.dp) 26.sp else 22.sp,
                            ),
                            color = if (pinLength > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                        )
                    }
                }
            }

            ExpressiveKeypadButton(
                size = buttonSize,
                enabled = enabled,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                onClick = { onDigit("0") },
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = if (buttonSize >= 76.dp) 30.sp else 24.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            ExpressiveKeypadButton(
                size = buttonSize,
                enabled = canSubmit,
                containerColor = if (canSubmit) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                },
                pressedContainerColor = MaterialTheme.colorScheme.primary,
                onClick = onSubmit,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_check),
                    contentDescription = "Unlock",
                    tint = if (canSubmit) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(if (buttonSize >= 76.dp) 28.dp else 24.dp),
                )
            }
        }
    }
}

/**
 * Material 3 Expressive keypad key that rests as a circle and squashes/morphs
 * smoothly into a rounded squircle on press with haptic feedback.
 */
@Composable
private fun ExpressiveKeypadButton(
    size: Dp,
    enabled: Boolean,
    containerColor: Color,
    pressedContainerColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cornerPercent by animateFloatAsState(
        targetValue = if (isPressed && enabled) 26f else 50f,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = 720f,
        ),
        label = "keypadCornerMorph",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 760f,
        ),
        label = "keypadPressScale",
    )
    val animatedColor by animateColorAsState(
        targetValue = if (isPressed && enabled) pressedContainerColor else containerColor,
        animationSpec = tween(durationMillis = if (isPressed) 70 else 160),
        label = "keypadColor",
    )

    val shape = RoundedCornerShape(percent = cornerPercent.roundToInt().coerceIn(0, 50))

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(animatedColor)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        content()
    }
}

/**
 * Animates only the digits that change from one second to the next
 * (e.g. 234 -> 233 only rolls '4' to '3'; 230 -> 229 rolls '3' and '0').
 */
@Composable
private fun RollingCountdownText(
    value: Int,
    color: Color,
) {
    val text = value.toString()
    val style = MaterialTheme.typography.displayLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { index, ch ->
            // Key by place value from the right (ones = 0, tens = 1, hundreds = 2)
            // so 100 -> 99 rolls the right digits cleanly instead of shifting every digit.
            val placeKey = text.length - 1 - index
            androidx.compose.runtime.key(placeKey) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { -it * 2 / 3 } + fadeIn(tween(170)))
                            .togetherWith(slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it * 2 / 3 } + fadeOut(tween(140)))
                    },
                    label = "countdownDigit_$placeKey",
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = style,
                        color = color,
                    )
                }
            }
        }
    }
}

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

package com.hanan_bhatti.cobalt.ui.components.archive

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.HapticManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.settings.rememberSystemAnimationsEnabled

@Stable
internal class FoldersPullSearchState(
    private val isActiveState: MutableState<Boolean>,
    private val pullOffsetState: MutableFloatState,
    private val coroutineScope: CoroutineScope,
    private val context: Context,
    private val hapticFeedback: HapticFeedback,
    private val keyboardController: SoftwareKeyboardController?,
    private val focusManager: FocusManager,
    val focusRequester: FocusRequester,
    val searchSpace: Dp,
    val searchSpacePx: Float,
    val pullThreshold: Float,
    val maxPullOffset: Float,
    private val isScrolledToTopProvider: State<Boolean>,
    private val canInteractProvider: State<Boolean>,
    private val animationsEnabledProvider: State<Boolean>
) {
    private var pullSettleJob: Job? = null
    internal var pullReleaseVelocity: Float = 0f
    private var hasTriggeredThresholdHaptic: Boolean = false

    var isActive: Boolean
        get() = isActiveState.value
        set(value) {
            isActiveState.value = value
        }

    var pullOffset: Float
        get() = pullOffsetState.floatValue
        private set(value) {
            pullOffsetState.floatValue = value
        }

    val animationsEnabled: Boolean
        get() = animationsEnabledProvider.value

    val searchVisible: Boolean by derivedStateOf { isActive || pullOffset > 0f }
    val searchReady: Boolean by derivedStateOf { pullOffset >= pullThreshold }
    val thresholdFraction: Float get() = pullThreshold / searchSpacePx

    fun revealFraction(): Float = pullOffset / searchSpacePx

    fun settlePull(target: Float, velocity: Float = 0f) {
        pullSettleJob?.cancel()
        if (!animationsEnabledProvider.value) {
            pullOffset = target
            return
        }
        val spec = if (target > 0f) {
            spring<Float>(dampingRatio = 0.76f, stiffness = 420f)
        } else {
            spring<Float>(dampingRatio = 0.86f, stiffness = 460f)
        }
        pullSettleJob = coroutineScope.launch {
            animate(
                initialValue = pullOffset,
                targetValue = target,
                initialVelocity = velocity,
                animationSpec = spec
            ) { value, _ -> pullOffset = value.coerceIn(0f, maxPullOffset) }
            pullOffset = target
        }
    }

    fun submit() {
        keyboardController?.hide()
    }

    fun close(onClearQuery: () -> Unit = {}) {
        isActive = false
        onClearQuery()
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        private fun dragDamping(): Float {
            val fraction = (pullOffset / maxPullOffset).coerceIn(0f, 1f)
            return 0.56f * (1f - fraction * 0.68f)
        }

        private fun track(delta: Float) {
            // Pointer updates are synchronous. Only release uses a coroutine/spring.
            pullSettleJob?.cancel()
            pullOffset = (pullOffset + delta).coerceIn(0f, maxPullOffset)
            if (pullOffset >= pullThreshold && !hasTriggeredThresholdHaptic) {
                hasTriggeredThresholdHaptic = true
                HapticManager.performSwipeTick(context, hapticFeedback)
            } else if (pullOffset < pullThreshold * 0.8f) {
                hasTriggeredThresholdHaptic = false
            }
        }

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || isActive || !canInteractProvider.value) {
                return Offset.Zero
            }
            if (pullOffset > 0f) {
                if (available.y < 0f) {
                    val consumed = available.y.coerceAtLeast(-pullOffset)
                    track(consumed)
                    return Offset(0f, consumed)
                }
                if (available.y > 0f) {
                    track(available.y * dragDamping())
                    return Offset(0f, available.y)
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (
                available.y > 0f &&
                source == NestedScrollSource.UserInput &&
                isScrolledToTopProvider.value &&
                !isActive &&
                canInteractProvider.value
            ) {
                track(available.y * dragDamping())
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (isActive || !canInteractProvider.value || pullOffset <= 0f) return Velocity.Zero
            val velocity = (available.y * dragDamping()).coerceIn(-maxPullOffset * 8f, maxPullOffset * 8f)
            hasTriggeredThresholdHaptic = false
            if (pullOffset >= pullThreshold) {
                pullReleaseVelocity = velocity
                isActive = true
            } else {
                settlePull(0f, velocity)
            }
            // A search/cancel gesture must not also fling the folders grid or the app bar.
            return Velocity(0f, available.y)
        }
    }
}

/**
 * Remembers pull-to-search gesture physics, focus restoration, and threshold haptics for FoldersScreen.
 */
@Composable
internal fun rememberFoldersPullSearchState(
    isScrolledToTop: () -> Boolean,
    canInteract: () -> Boolean = { true }
): FoldersPullSearchState {
    val isActiveState = rememberSaveable { mutableStateOf(false) }
    val pullOffsetState = remember { mutableFloatStateOf(0f) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val searchSpace = 64.dp
    val searchSpacePx = with(density) { searchSpace.toPx() }
    val pullThreshold = with(density) { 58.dp.toPx() }
    val maxPullOffset = with(density) { 108.dp.toPx() }
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val animationsEnabledState = rememberUpdatedState(animationsEnabled)
    val isScrolledToTopState = remember { derivedStateOf { isScrolledToTop() } }
    val canInteractState = remember { derivedStateOf { canInteract() } }

    val state = remember(
        searchSpacePx,
        pullThreshold,
        maxPullOffset,
        context,
        hapticFeedback,
        keyboardController,
        focusManager
    ) {
        FoldersPullSearchState(
            isActiveState = isActiveState,
            pullOffsetState = pullOffsetState,
            coroutineScope = coroutineScope,
            context = context,
            hapticFeedback = hapticFeedback,
            keyboardController = keyboardController,
            focusManager = focusManager,
            focusRequester = focusRequester,
            searchSpace = searchSpace,
            searchSpacePx = searchSpacePx,
            pullThreshold = pullThreshold,
            maxPullOffset = maxPullOffset,
            isScrolledToTopProvider = isScrolledToTopState,
            canInteractProvider = canInteractState,
            animationsEnabledProvider = animationsEnabledState
        )
    }

    LaunchedEffect(state.isActive, animationsEnabled) {
        state.settlePull(if (state.isActive) searchSpacePx else 0f, state.pullReleaseVelocity)
        state.pullReleaseVelocity = 0f
        if (state.isActive) {
            delay(if (animationsEnabled) 90L else 0L)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {}
        }
    }

    return state
}

/**
 * Dedicated compact outlined pull-to-search pill for FoldersScreen with spring reveal physics.
 */
@Composable
internal fun FoldersPullSearchBar(
    state: FoldersPullSearchState,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val animationsEnabled = state.animationsEnabled
    val active = state.isActive
    val ready = state.searchReady

    val editProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.78f, stiffness = 420f)
        } else {
            snap()
        },
        label = "folders_search_editor"
    )

    val readyProgress by animateFloatAsState(
        targetValue = if (ready || active) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.72f, stiffness = 500f)
        } else {
            snap()
        },
        label = "folders_search_ready"
    )

    val thresholdPop = remember { Animatable(1f) }
    var wasReady by remember { mutableStateOf(false) }
    LaunchedEffect(ready, active, animationsEnabled) {
        if (ready && !wasReady && !active && animationsEnabled) {
            thresholdPop.snapTo(1.045f)
            thresholdPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 520f)
            )
        } else if (!animationsEnabled) {
            thresholdPop.snapTo(1f)
        }
        wasReady = ready
    }

    val reveal = state.revealFraction().coerceAtLeast(0f)
    val safeThreshold = state.thresholdFraction.coerceAtLeast(0.05f)
    val rawPull = (reveal / safeThreshold).coerceIn(0f, 1f)
    val frameT = maxOf(rawPull, editProgress)
    val overpull = (reveal - safeThreshold).coerceIn(0f, 0.85f)

    val baseSurface = if (isDark) colors.surfaceContainerLow else colors.surfaceContainerLowest
    val containerColor = lerp(
        baseSurface,
        colors.surface,
        editProgress
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            active -> colors.primary.copy(alpha = 0.9f)
            ready -> colors.primary
            else -> colors.outlineVariant.copy(alpha = if (isDark) 0.72f else 0.9f)
        },
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.85f, stiffness = 480f)
        } else {
            snap()
        },
        label = "folders_search_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (ready || active) 1.5.dp else 1.dp,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.8f, stiffness = 500f)
        } else {
            snap()
        },
        label = "folders_search_border_width"
    )
    val accentTint = lerp(
        colors.onSurfaceVariant,
        colors.primary,
        maxOf(readyProgress, editProgress)
    )
    val entryLiftPx = with(density) { 14.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val compactWidth = minOf(192.dp, maxWidth)
        val expandedWidth = minOf(420.dp, maxWidth)
        val pillWidth = compactWidth + (expandedWidth - compactWidth) * editProgress

        Surface(
            modifier = Modifier
                .width(pillWidth)
                .height(44.dp)
                .testTag("folders_pull_search_bar")
                .graphicsLayer {
                    alpha = (frameT * 1.45f).coerceIn(0f, 1f)
                    if (animationsEnabled) {
                        translationY = -(1f - frameT) * entryLiftPx
                        val pullScale = (0.88f + 0.12f * frameT) * thresholdPop.value
                        scaleX = pullScale + overpull * 0.035f * (1f - editProgress)
                        scaleY = pullScale - overpull * 0.02f * (1f - editProgress)
                    }
                },
            shape = CircleShape,
            color = containerColor,
            contentColor = colors.onSurface,
            border = BorderStroke(borderWidth, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 15.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_search),
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            if (animationsEnabled && !active) {
                                rotationZ = -10f * (1f - readyProgress)
                            }
                        }
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (editProgress < 1f) {
                        Text(
                            text = if (ready) {
                                stringResource(R.string.home_pull_search_release)
                            } else {
                                stringResource(R.string.home_pull_search_pull)
                            },
                            modifier = Modifier.graphicsLayer {
                                alpha = (1f - editProgress * 1.35f).coerceIn(0f, 1f)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (ready) FontWeight.SemiBold else FontWeight.Medium,
                            color = accentTint,
                            maxLines = 1
                        )
                    }

                    val searchDescription = stringResource(R.string.folders_screen_search_folders)
                    if (active || editProgress > 0f) {
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            enabled = active,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { state.submit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 36.dp)
                                .focusRequester(state.focusRequester)
                                .graphicsLayer { alpha = editProgress }
                                .semantics { contentDescription = searchDescription }
                                .testTag("folders_pull_search_input"),
                            decorationBox = { field ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (query.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.folders_screen_search_folders),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    field()
                                }
                            }
                        )
                    }
                }

                if (active || editProgress > 0f) {
                    val actionWidth = if (query.isNotEmpty()) 76.dp else 38.dp
                    Row(
                        modifier = Modifier
                            .width(actionWidth * editProgress)
                            .clipToBounds()
                            .graphicsLayer { alpha = editProgress },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                enabled = active,
                                modifier = Modifier.requiredSize(38.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_custom_close),
                                    contentDescription = stringResource(R.string.folders_screen_a11y_clear_search),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onClose,
                            enabled = active,
                            modifier = Modifier.requiredSize(38.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_chevron_up),
                                contentDescription = stringResource(R.string.home_pull_search_close),
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

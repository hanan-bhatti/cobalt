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

import androidx.compose.foundation.Image
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.BackHandler
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.hanan_bhatti.cobalt.util.displayTitle
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.components.common.FloatingScrollPill
import com.hanan_bhatti.cobalt.ui.components.common.kineticScrollCard
import com.hanan_bhatti.cobalt.ui.components.common.rememberKineticGridScrollState
import com.hanan_bhatti.cobalt.ui.components.common.rememberKineticListScrollState
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyListScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyStaggeredGridScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.*
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import androidx.compose.ui.res.painterResource
import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import coil3.compose.AsyncImage
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.ui.components.common.CaptureFlowStrip
import com.hanan_bhatti.cobalt.ui.components.common.CobaltWelcomeIllustration
import com.hanan_bhatti.cobalt.ui.components.common.HowToCaptureBottomSheet
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Deterministic resolution for all Home screen empty and content states.
 */
enum class HomeEmptyState {
    LOADING,
    CONTENT,
    SEARCH_EMPTY,
    FILTER_EMPTY,
    RETURNING_EMPTY,
    FIRST_TIME_WELCOME
}

fun resolveHomeEmptyState(
    isLoading: Boolean,
    itemCount: Int,
    totalArchiveCount: Int,
    searchQuery: String,
    hasDismissedOnboarding: Boolean
): HomeEmptyState {
    if (isLoading) return HomeEmptyState.LOADING
    if (itemCount > 0) return HomeEmptyState.CONTENT
    if (searchQuery.isNotBlank()) return HomeEmptyState.SEARCH_EMPTY
    if (totalArchiveCount > 0) return HomeEmptyState.FILTER_EMPTY
    if (hasDismissedOnboarding) return HomeEmptyState.RETURNING_EMPTY
    return HomeEmptyState.FIRST_TIME_WELCOME
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)

@Composable
fun SwipeToDismissWrapper(
    item: SavedItem,
    onDismissToDelete: () -> Unit,
    onDismissToArchive: () -> Unit,
    modifier: Modifier = Modifier,
    enable: Boolean = true,
    isScrolling: Boolean = false,
    isDark: Boolean = isSystemInDarkTheme(),
    backgroundShape: Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit
) {
    val isArchived = remember(item.folders) { item.isArchived }
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var cardWidthPx by remember { mutableFloatStateOf(1f) }
    var settleTrigger by remember { mutableIntStateOf(0) }
    val enableState = rememberUpdatedState(enable)
    val deleteState = rememberUpdatedState(onDismissToDelete)
    val archiveState = rememberUpdatedState(onDismissToArchive)

    LaunchedEffect(settleTrigger) {
        if (settleTrigger > 0 && offsetPx != 0f) {
            androidx.compose.animation.core.animate(
                initialValue = offsetPx,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            ) { value, _ ->
                offsetPx = value
            }
            offsetPx = 0f
        }
    }

    // Calculate how far swipe has progressed (-1..1 range)
    val swipeProgress = if (cardWidthPx > 0f) (offsetPx / cardWidthPx).coerceIn(-1f, 1f) else 0f
    val absProgress = kotlin.math.abs(swipeProgress)
    val isPastThreshold = absProgress >= 0.5f

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Background layer — only visible while dragging
        if (absProgress > 0.02f) {
            val isArchiveDirection = offsetPx > 0f
            val bgColor by animateColorAsState(
                targetValue = if (isArchiveDirection) {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
                    } else {
                        if (isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
                    }
                } else {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.error
                    } else {
                        if (isDark) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer
                    }
                },
                animationSpec = tween(200),
                label = "swipe_bg"
            )
            val iconTint by animateColorAsState(
                targetValue = if (isArchiveDirection) {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
                    } else {
                        if (isDark) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    }
                } else {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onError
                    } else {
                        if (isDark) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                    }
                },
                animationSpec = tween(200),
                label = "swipe_tint"
            )
            val iconResId = if (isArchiveDirection) {
                if (isArchived) R.drawable.ic_custom_unarchive else R.drawable.ic_custom_archive
            } else {
                R.drawable.ic_custom_delete
            }
            val text = if (isArchiveDirection) {
                if (isArchived) "Restore" else "Archive"
            } else {
                "Delete"
            }
            val alignment = if (isArchiveDirection) Alignment.CenterStart else Alignment.CenterEnd

            // Scale icon based on progress for satisfying feedback
            val iconScale by animateFloatAsState(
                targetValue = if (isPastThreshold) 1.2f else 0.8f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "icon_scale"
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bgColor, backgroundShape)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                ) {
                    if (isArchiveDirection) {
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = text,
                            tint = iconTint
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = iconTint
                        )
                    } else {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = iconTint
                        )
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = text,
                            tint = iconTint
                        )
                    }
                }
            }
        }

        // Foreground content with GPU-translated horizontal drag (zero relayout)
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = offsetPx }
                .pointerInput(Unit) {
                    val slop = viewConfiguration.touchSlop
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!enableState.value) continue
                            val pointerId = down.id
                            var totalDx = 0f
                            var totalDy = 0f
                            var horizontalLocked = false
                            var aborted = false
                            cardWidthPx = size.width.toFloat().coerceAtLeast(1f)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    if (horizontalLocked) {
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        cardWidthPx = w
                                        val progress = kotlin.math.abs(offsetPx / w)
                                        if (progress >= 0.5f) {
                                            if (offsetPx > 0f) archiveState.value() else deleteState.value()
                                        }
                                        settleTrigger++
                                    }
                                    break
                                }
                                if (change.isConsumed && !horizontalLocked) {
                                    aborted = true
                                    break
                                }
                                val pan = change.positionChange()
                                totalDx += pan.x
                                totalDy += pan.y
                                if (!horizontalLocked) {
                                    val absX = kotlin.math.abs(totalDx)
                                    val absY = kotlin.math.abs(totalDy)
                                    // Require clear horizontal dominance so diagonal thumb-arc scrolls
                                    // always belong to the vertical feed instead of triggering swipe.
                                    if (absY > slop && absY >= absX * 0.7f) {
                                        aborted = true
                                        break
                                    }
                                    if (absX > slop * 1.25f && absX > absY * 1.8f) {
                                        horizontalLocked = true
                                    }
                                }
                                if (horizontalLocked && !aborted) {
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    cardWidthPx = w
                                    change.consume()
                                    offsetPx = (offsetPx + pan.x).coerceIn(-w, w)
                                }
                            }
                            if (horizontalLocked && aborted) settleTrigger++
                        }
                    }
                }
        ) {
            content()
        }
    }
}

@Composable
fun OnboardingSharingGuide(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 34.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 84.dp)) {
                        Text(
                            text = stringResource(R.string.home_screen_your_cobalt_is_ready),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.home_screen_share_from_any_app_or_add_notes_manually),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("dismiss_onboarding_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.home_screen_a11y_dismiss_guide),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                CaptureFlowStrip()

                Text(
                    text = stringResource(R.string.home_manual_step_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Image(
            painter = painterResource(id = R.drawable.ic_kobold_peeking),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 52.dp)
                .size(width = 76.dp, height = 78.dp)
                .zIndex(1f)
        )
    }
}

@Composable
fun SharingGuideVisualMockup() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.size(width = 76.dp, height = 72.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_grid),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.home_screen_any_app),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Icon(
            painter = painterResource(id = R.drawable.ic_custom_arrow_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .size(16.dp)
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.size(width = 82.dp, height = 72.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_cobalt_logo),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.home_screen_cobalt),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun OnboardingStepRow(
    stepNumber: String,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FolderChipItem(
    folder: String,
    isSelected: Boolean,
    painter: androidx.compose.ui.graphics.painter.Painter,
    onClick: () -> Unit,
    accentColor: Color? = null
) {
    val chipAccentColor = accentColor ?: MaterialTheme.colorScheme.primary
    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) {
            chipAccentColor
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                chipAccentColor
            } else if (accentColor != null) {
                accentColor.copy(alpha = if (isDark) 0.55f else 0.40f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .bounceClick()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag("folder_chip_$folder")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    chipAccentColor
                }
            )
            Text(
                text = folder,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}



@Composable
fun RecentCaptureMicroCard(
    item: SavedItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier
            .width(135.dp)
            .height(50.dp)
            .bounceClick(interactionSource)
    ) {
        Row(
            modifier = Modifier
                .padding(6.dp)
                .fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon / Thumbnail Box
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                when (item.type) {
                    SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                        if (item.isUnavailable) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_media_unavailable),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            AsyncImage(
                                model = item.getBestImagePath(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    SavedItemType.LINK -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_link),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    SavedItemType.CODE -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_code),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    SavedItemType.AUDIO -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_voice),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    else -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_text),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Title
            Text(
                text = item.displayTitle(context),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}


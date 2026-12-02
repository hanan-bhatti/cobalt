package com.hanan_bhatti.cobalt.ui.components.archive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme

/**
 * Compact outlined pill for pull-to-search with sleek velocity-carrying spring physics
 * and smooth initial-to-final reveal framing.
 */
@Composable
internal fun HomePullSearchBar(
    revealFraction: () -> Float,
    thresholdFraction: Float,
    ready: Boolean,
    active: Boolean,
    query: String,
    focusRequester: FocusRequester,
    animationsEnabled: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current

    val editProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.78f, stiffness = 420f)
        } else {
            snap()
        },
        label = "home_search_editor"
    )

    val readyProgress by animateFloatAsState(
        targetValue = if (ready || active) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.72f, stiffness = 500f)
        } else {
            snap()
        },
        label = "home_search_ready"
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

    val reveal = revealFraction().coerceAtLeast(0f)
    val safeThreshold = thresholdFraction.coerceAtLeast(0.05f)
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
        label = "home_search_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (ready || active) 1.5.dp else 1.dp,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.8f, stiffness = 500f)
        } else {
            snap()
        },
        label = "home_search_border_width"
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

                    val searchDescription = stringResource(R.string.a11y_search_saved_items)
                    if (active || editProgress > 0f) {
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            enabled = active,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 36.dp)
                                .focusRequester(focusRequester)
                                .graphicsLayer { alpha = editProgress }
                                .semantics { contentDescription = searchDescription },
                            decorationBox = { field ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (query.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.home_pull_search_bar_search_saved_items),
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
                                    contentDescription = stringResource(R.string.home_pull_search_clear),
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

@Composable
internal fun HomeRecentCapturesHeader(expanded: Boolean, onToggle: () -> Unit) {
    Surface(onClick = onToggle, color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.home_pull_search_bar_recent_captures),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_custom_chevron_up else R.drawable.ic_custom_chevron_down),
                contentDescription = if (expanded) {
                    stringResource(R.string.home_recent_captures_collapse)
                } else {
                    stringResource(R.string.home_recent_captures_expand)
                },
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

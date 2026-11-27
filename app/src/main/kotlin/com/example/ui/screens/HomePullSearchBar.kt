package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R

/** The surface and search glyph keep their identity throughout the pull and release. */
@Composable
internal fun HomePullSearchBar(
    revealFraction: () -> Float,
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
    val editProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (animationsEnabled) spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ) else snap(),
        label = "home_search_editor"
    )
    val reveal = revealFraction()
    val progress = reveal.coerceIn(0f, 1f)
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        val compactWidth = minOf(216.dp, maxWidth)
        val width = compactWidth + (maxWidth - compactWidth) * progress
        Surface(
            modifier = Modifier.width(width).height(48.dp + 16.dp * progress)
                .graphicsLayer { alpha = (reveal * 2f).coerceIn(0f, 1f) },
            shape = CircleShape,
            color = lerp(colors.surfaceContainerLow, colors.primaryContainer, progress),
            contentColor = lerp(colors.onSurfaceVariant, colors.onPrimaryContainer, progress)
        ) {
            Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_custom_search), null, Modifier.size(24.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    // Crossfade inside a fixed envelope: no AnimatedContent size transform can move the list.
                    if (editProgress < 1f) Text(
                        if (ready) androidx.compose.ui.res.stringResource(com.example.R.string.home_pull_search_release) else androidx.compose.ui.res.stringResource(com.example.R.string.home_pull_search_pull),
                        modifier = Modifier.graphicsLayer { alpha = 1f - editProgress },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1
                    )
                    val searchDescription = stringResource(R.string.a11y_search_saved_items)
                    if (active || editProgress > 0f) BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        enabled = active,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).focusRequester(focusRequester)
                            .graphicsLayer { alpha = editProgress }
                            .semantics { contentDescription = searchDescription },
                        decorationBox = { field ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text(stringResource(R.string.home_pull_search_bar_search_saved_items), style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant)
                                field()
                            }
                        }
                    )
                }
                if (active || editProgress > 0f) {
                    val actionWidth = if (query.isNotEmpty()) 96.dp else 48.dp
                    Row(Modifier.width(actionWidth * editProgress).clipToBounds()
                        .graphicsLayer { alpha = editProgress }, verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }, enabled = active,
                            modifier = Modifier.requiredSize(48.dp)) {
                            Icon(painterResource(R.drawable.ic_custom_close), androidx.compose.ui.res.stringResource(com.example.R.string.home_pull_search_clear), Modifier.size(20.dp))
                        }
                        IconButton(onClick = onClose, enabled = active, modifier = Modifier.requiredSize(48.dp)) {
                            Icon(painterResource(R.drawable.ic_custom_chevron_up), androidx.compose.ui.res.stringResource(com.example.R.string.home_pull_search_close), Modifier.size(24.dp))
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
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.home_pull_search_bar_recent_captures), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            Icon(painterResource(if (expanded) R.drawable.ic_custom_chevron_up else R.drawable.ic_custom_chevron_down),
                if (expanded) androidx.compose.ui.res.stringResource(com.example.R.string.home_recent_captures_collapse) else androidx.compose.ui.res.stringResource(com.example.R.string.home_recent_captures_expand), Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.secondary)
        }
    }
}

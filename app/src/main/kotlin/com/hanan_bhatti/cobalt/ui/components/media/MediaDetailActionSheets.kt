package com.hanan_bhatti.cobalt.ui.components.media

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.media.mediaStatusLabel
import com.hanan_bhatti.cobalt.ui.theme.StarGold

internal data class MediaStatusVisual(
    val key: String,
    @DrawableRes val iconRes: Int,
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color
)

internal val MEDIA_STATUS_KEYS = listOf(
    "Not Started",
    "Watching",
    "Completed",
    "Rewatching",
    "On Hold",
    "Dropped",
    "Plan to Watch"
)

@Composable
internal fun mediaStatusVisual(status: String?): MediaStatusVisual {
    val colors = MaterialTheme.colorScheme
    return when (status) {
        "Not Started" -> MediaStatusVisual("Not Started", R.drawable.ic_status_not_started, colors.surfaceContainerHigh, colors.onSurfaceVariant)
        "Watching" -> MediaStatusVisual("Watching", R.drawable.ic_custom_eye, colors.primaryContainer, colors.onPrimaryContainer)
        "Completed" -> MediaStatusVisual("Completed", R.drawable.ic_custom_check, colors.tertiaryContainer, colors.onTertiaryContainer)
        "Rewatching" -> MediaStatusVisual("Rewatching", R.drawable.ic_status_rewatching, colors.primaryContainer, colors.onPrimaryContainer)
        "On Hold" -> MediaStatusVisual("On Hold", R.drawable.ic_status_on_hold, colors.secondaryContainer, colors.onSecondaryContainer)
        "Dropped" -> MediaStatusVisual("Dropped", R.drawable.ic_custom_close, colors.errorContainer, colors.onErrorContainer)
        else -> MediaStatusVisual("Plan to Watch", R.drawable.ic_status_planned, colors.secondaryContainer, colors.onSecondaryContainer)
    }
}

/**
 * Compact action row below the hero: Watch Status pill, Your Rating pill (sheet-based to avoid
 * accidental scroll taps), and optional Watchlist toggle pill.
 */
@Composable
internal fun MediaActionStrip(
    item: SavedItem,
    busy: Boolean,
    showWatchlistToggle: Boolean,
    onOpenStatusSheet: () -> Unit,
    onOpenRatingSheet: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentStatus = item.watchStatus ?: "Plan to Watch"
    val visual = mediaStatusVisual(currentStatus)
    val statusLabel = mediaStatusLabel(context, currentStatus, item.mediaType)
    val ratingText = item.userRating?.takeIf { it > 0 }?.let { score ->
        val halfStars = score / 2f
        if (score % 2 == 0) "${halfStars.toInt()} / 5" else "$halfStars / 5"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Watch Status Selector Pill
        Surface(
            onClick = onOpenStatusSheet,
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            color = visual.containerColor,
            contentColor = visual.contentColor,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = visual.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = visual.contentColor
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = visual.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_chevron_down),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = visual.contentColor.copy(alpha = 0.78f)
                )
            }
        }

        // Your Rating Selector Pill (opens expressive sheet instead of accidental inline taps)
        Surface(
            onClick = onOpenRatingSheet,
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_star),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (ratingText != null) StarGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = ratingText ?: stringResource(R.string.media_rate_action),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ratingText != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        // Compact Watchlist Bookmark Toggle (for Trakt items)
        if (showWatchlistToggle) {
            Surface(
                onClick = onToggleWatchlist,
                enabled = !busy,
                shape = RoundedCornerShape(16.dp),
                color = if (item.inWatchlist) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (item.inWatchlist) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                border = if (item.inWatchlist) {
                    null
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                },
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            id = if (item.inWatchlist) R.drawable.ic_custom_bookmark_filled else R.drawable.ic_custom_bookmark
                        ),
                        contentDescription = stringResource(
                            if (item.inWatchlist) R.string.trakt_controls_remove_watchlist else R.string.trakt_controls_add_watchlist
                        ),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Settings-style expressive ModalBottomSheet for selecting Watch Status and managing Watchlist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchStatusExpressiveSheet(
    currentStatus: String?,
    mediaType: String?,
    inWatchlist: Boolean,
    showWatchlistAction: Boolean,
    onSelectStatus: (String) -> Unit,
    onToggleWatchlist: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val resolvedStatus = currentStatus ?: "Plan to Watch"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.media_sheet_watch_status_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MEDIA_STATUS_KEYS, key = { it }) { statusKey ->
                    val isSelected = statusKey.equals(resolvedStatus, ignoreCase = true) ||
                        (statusKey == "Plan to Watch" && resolvedStatus.equals("Planned", ignoreCase = true))
                    val visual = mediaStatusVisual(statusKey)
                    val containerColor = if (isSelected) {
                        visual.containerColor
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    val contentColor = if (isSelected) {
                        visual.contentColor
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        onClick = {
                            onSelectStatus(statusKey)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = containerColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = visual.iconRes),
                                contentDescription = null,
                                tint = if (isSelected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = mediaStatusLabel(context, statusKey, mediaType),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = contentColor,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_check),
                                    contentDescription = stringResource(R.string.expressive_settings_components_a11y_selected),
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (showWatchlistAction) {
                    item(key = "watchlist_divider") {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    }
                    item(key = "watchlist_toggle") {
                        Surface(
                            onClick = {
                                onToggleWatchlist()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (inWatchlist) R.drawable.ic_custom_bookmark_filled else R.drawable.ic_custom_bookmark
                                    ),
                                    contentDescription = null,
                                    tint = if (inWatchlist) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    text = stringResource(
                                        if (inWatchlist) R.string.trakt_controls_remove_watchlist else R.string.trakt_controls_add_watchlist
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (inWatchlist) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Expressive ModalBottomSheet for deliberate star rating selection (prevents accidental scroll taps).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserRatingExpressiveSheet(
    currentRating: Int?,
    onCommitRating: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var draftRating by remember(currentRating) { mutableIntStateOf(currentRating ?: 0) }
    val scoreText = if (draftRating > 0) {
        val halfStars = draftRating / 2f
        if (draftRating % 2 == 0) "${halfStars.toInt()} / 5" else "$halfStars / 5"
    } else {
        stringResource(R.string.trakt_controls_not_rated)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.media_sheet_your_rating_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = scoreText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (draftRating > 0) StarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    StarRatingInput(
                        value = draftRating,
                        onChange = { draftRating = it },
                        onCommit = { committed ->
                            draftRating = committed
                            onCommitRating(committed)
                            onDismiss()
                        }
                    )
                }
            }

            if (currentRating != null && currentRating > 0) {
                TextButton(
                    onClick = {
                        onCommitRating(0)
                        onDismiss()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.trakt_controls_clear_rating))
                }
            }
        }
    }
}

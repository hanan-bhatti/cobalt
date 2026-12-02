package com.hanan_bhatti.cobalt.ui.components.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.NoteStorageManager
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize

private data class StorageSegment(val label: Int, val bytes: Long, val color: Color)

private val EmptyStorageReport = NoteStorageManager.Report(
    current = 0L,
    older = 0L,
    recovery = 0L,
    database = 0L,
    cache = 0L,
    media = 0L,
    removable = 0L,
    removableFiles = 0,
    copiesToKeep = 5
)

/**
 * Instant hero storage card: always displays formatted numbers from the first frame
 * (cached/measured or zero baseline, never loading/skeleton states) and smoothly animates
 * segment weights when background measurements settle.
 */
@Composable
fun StorageUsageCard(
    report: NoteStorageManager.Report?,
    onFreeUpSpace: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val data = report ?: EmptyStorageReport
    val cacheAndSystem = data.cache + data.unattached + data.recovery + data.database + data.other
    val segments = listOf(
        StorageSegment(R.string.storage_usage_notes_media, data.current + data.media, colors.primary),
        StorageSegment(R.string.storage_note_history, data.older, colors.tertiary),
        StorageSegment(R.string.trash_title, data.trash, colors.error),
        StorageSegment(R.string.storage_usage_cache_system, cacheAndSystem, colors.secondary)
    )
    val reclaimable = data.reclaimable
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.storage_usage_card_on_this_device),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = formatNoteSize(context, data.total),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                if (reclaimable > 0L) {
                    val pillModifier = Modifier
                    if (onFreeUpSpace != null) {
                        Surface(
                            onClick = onFreeUpSpace,
                            shape = CircleShape,
                            color = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                            modifier = pillModifier
                        ) {
                            ReclaimablePillContent(
                                iconRes = R.drawable.ic_storage_broom,
                                label = stringResource(R.string.storage_usage_free_up, formatNoteSize(context, reclaimable))
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                            modifier = pillModifier
                        ) {
                            ReclaimablePillContent(
                                iconRes = R.drawable.ic_storage_broom,
                                label = stringResource(R.string.storage_usage_free_up, formatNoteSize(context, reclaimable))
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = colors.secondaryContainer.copy(alpha = 0.7f),
                        contentColor = colors.onSecondaryContainer
                    ) {
                        ReclaimablePillContent(
                            iconRes = null,
                            label = stringResource(R.string.storage_usage_all_clean)
                        )
                    }
                }
            }

            val description = segments.map {
                stringResource(R.string.storage_usage_accessible_segment, stringResource(it.label), formatNoteSize(context, it.bytes))
            }.joinToString()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surfaceContainerHighest)
                    .testTag("storage_usage_bar")
                    .semantics { contentDescription = description },
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (segment in segments) {
                    if (segment.bytes > 0L) {
                        key(segment.label) {
                            val targetFraction = (segment.bytes.toDouble() / data.total.coerceAtLeast(1L))
                                .toFloat()
                                .coerceAtLeast(0.02f)
                            val weight by animateFloatAsState(
                                targetValue = targetFraction,
                                animationSpec = tween(durationMillis = 380),
                                label = "storage_segment_weight"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(weight.coerceAtLeast(0.001f))
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(segment.color)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (pair in segments.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (segment in pair) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(8.dp).background(segment.color, CircleShape))
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = stringResource(segment.label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatNoteSize(context, segment.bytes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (data.media > 0L) {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                val mediaBreakdown = if (data.otherMedia > 0L) {
                    stringResource(
                        R.string.storage_usage_media_with_attachments,
                        formatNoteSize(context, data.images),
                        formatNoteSize(context, data.video),
                        formatNoteSize(context, data.audio),
                        formatNoteSize(context, data.otherMedia)
                    )
                } else {
                    stringResource(
                        R.string.storage_usage_media,
                        formatNoteSize(context, data.images),
                        formatNoteSize(context, data.video),
                        formatNoteSize(context, data.audio)
                    )
                }
                Text(
                    text = mediaBreakdown,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReclaimablePillContent(iconRes: Int?, label: String) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

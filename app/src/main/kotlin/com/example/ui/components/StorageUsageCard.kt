package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notes.NoteStorageManager

private data class StorageSegment(val label: String, val bytes: Long, val color: Color)

/** Stable content from the first frame; the last measured sizes update quietly. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StorageUsageCard(report: NoteStorageManager.Report?) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val cacheAndSystem = (report?.cache ?: 0) + (report?.unattached ?: 0) +
        (report?.recovery ?: 0) + (report?.database ?: 0) + (report?.other ?: 0)
    val segments = listOf(
        StorageSegment("Notes & media", (report?.current ?: 0) + (report?.media ?: 0), colors.primary),
        StorageSegment("History", report?.older ?: 0, colors.tertiary),
        StorageSegment("Trash", report?.trash ?: 0, colors.error),
        StorageSegment("Cache & system", cacheAndSystem, colors.secondary)
    )
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.storage_usage_card_on_this_device), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                Text(report?.let { formatNoteSize(context, it.total) } ?: "—",
                    style = MaterialTheme.typography.displaySmall, color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
            val description = if (report == null) "App storage breakdown" else segments.joinToString {
                "${it.label}: ${formatNoteSize(context, it.bytes)}"
            }
            Row(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(9.dp))
                .background(colors.surfaceContainerHighest).testTag("storage_usage_bar")
                .semantics { contentDescription = description }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (report != null) for (segment in segments.filter { it.bytes > 0 }) key(segment.label) {
                    val fraction = (segment.bytes.toDouble() / report.total.coerceAtLeast(1)).toFloat()
                    Box(Modifier.fillMaxHeight().weight(fraction.coerceAtLeast(0.0001f)).background(segment.color))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (segment in segments) Row(horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(segment.color, CircleShape))
                    Text("${segment.label} · ${report?.let { formatNoteSize(context, segment.bytes) } ?: "—"}",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            Text(if (report == null) "Images, video, audio and other attachments." else
                "Media: ${formatNoteSize(context, report.images)} images · ${formatNoteSize(context, report.video)} video · ${formatNoteSize(context, report.audio)} audio" +
                    if (report.otherMedia > 0) " · ${formatNoteSize(context, report.otherMedia)} attachments" else "",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(stringResource(R.string.storage_usage_card_storage_used_by_cobalt_including_notes_media_and_retain),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

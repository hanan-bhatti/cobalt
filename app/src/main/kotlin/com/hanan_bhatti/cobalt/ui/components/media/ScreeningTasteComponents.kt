package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun TasteSectionTitle(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (action != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                Text(action, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun TasteIcon(icon: Int, modifier: Modifier = Modifier, description: String? = null) {
    Icon(painterResource(icon), description, modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun TastePoster(item: SavedItem?, width: Dp = 48.dp, height: Dp = 68.dp) {
    Box(
        Modifier
            .size(width, height)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        TasteIcon(if (item?.mediaType == "movie") R.drawable.ic_custom_movie else R.drawable.ic_custom_video)
        val image = item?.thumbnailPath?.takeIf { it.isNotBlank() } ?: item?.backdropUrl?.takeIf { it.isNotBlank() }
        if (image != null) AsyncImage(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun TasteMediaHero(item: SavedItem, showTitle: Boolean = false, onOpen: () -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
            val compactVertical = maxWidth < 280.dp || fontScale > 1.45f
            val facts = listOfNotNull(
                item.runtime?.takeIf { it > 0 }?.let { "$it min" },
                item.watchStatusOverride ?: item.watchStatus
            ).filter(String::isNotBlank)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (compactVertical) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TastePoster(item, 64.dp, 90.dp)
                        Text(tasteKind(item), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        if (showTitle) {
                            Text(item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                        if (facts.isNotEmpty()) {
                            Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        TastePoster(item, 68.dp, 96.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tasteKind(item), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            if (showTitle) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (facts.isNotEmpty()) {
                                Text(
                                    facts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.screening_taste_components_open_saved_title))
                }
            }
        }
    }
}

@Composable
internal fun TasteMediaRow(
    item: SavedItem,
    subtitle: String,
    onClick: () -> Unit,
    badge: String? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TastePoster(item)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (badge != null) {
                    Spacer(Modifier.height(2.dp))
                    TasteBadge(badge)
                }
            }
            Icon(
                painterResource(R.drawable.ic_custom_chevron_right),
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun TasteBadge(label: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = CircleShape) {
        Text(
            label,
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
internal fun TasteEmpty(title: String, message: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TasteIcon(R.drawable.ic_custom_ai_brain, Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null && onAction != null) {
                FilledTonalButton(onClick = onAction, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(action)
                }
            }
        }
    }
}

@Composable
internal fun TasteGenreGroup(
    visibleGenres: List<ScreeningGenreTaste>,
    extraGenres: List<ScreeningGenreTaste> = emptyList(),
    expanded: Boolean = false,
    onToggleExpand: (() -> Unit)? = null,
    onGenre: (String) -> Unit
) {
    val hasToggle = extraGenres.isNotEmpty() && onToggleExpand != null
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
        label = "genreExpandChevron"
    )
    val totalCount = visibleGenres.size + (if (expanded) extraGenres.size else 0) + (if (hasToggle) 1 else 0)

    ExpressiveSettingsGroup(
        modifier = Modifier.animateContentSize(
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f)
        )
    ) {
        visibleGenres.forEachIndexed { index, genre ->
            TasteGenreRow(
                genre = genre,
                shape = connectedPillShape(index, totalCount),
                onClick = { onGenre(genre.key) }
            )
        }

        AnimatedVisibility(
            visible = expanded && extraGenres.isNotEmpty(),
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f)
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
            ) + fadeOut(tween(150))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                extraGenres.forEachIndexed { extraIndex, genre ->
                    val globalIndex = visibleGenres.size + extraIndex
                    TasteGenreRow(
                        genre = genre,
                        shape = connectedPillShape(globalIndex, totalCount),
                        onClick = { onGenre(genre.key) }
                    )
                }
            }
        }

        if (hasToggle) {
            Surface(
                onClick = onToggleExpand,
                shape = connectedPillShape(totalCount - 1, totalCount),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (expanded) stringResource(R.string.screening_taste_show_fewer_genres)
                        else stringResource(R.string.screening_taste_show_all_genres, visibleGenres.size + extraGenres.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painterResource(R.drawable.ic_custom_chevron_down),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronRot }
                    )
                }
            }
        }
    }
}

@Composable
private fun TasteGenreRow(genre: ScreeningGenreTaste, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = shape,
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(tasteGenreLabel(genre.key), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(screeningDirectionLabel(genre.direction), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Text(
                    if (genre.titleCount == 0) stringResource(R.string.screening_genre_no_evidence)
                    else pluralStringResource(R.plurals.screening_genre_title_count, genre.titleCount, genre.titleCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            }
            val evidenceDescription = pluralStringResource(
                R.plurals.screening_genre_evidence,
                genre.titleCount,
                tasteGenreLabel(genre.key),
                screeningDirectionLabel(genre.direction),
                genre.titleCount
            )
            Canvas(Modifier.fillMaxWidth().height(7.dp).semantics { contentDescription = evidenceDescription }) {
                val center = size.width / 2
                drawLine(
                    colors.outlineVariant.copy(alpha = .45f),
                    Offset(0f, size.height / 2),
                    Offset(size.width, size.height / 2),
                    size.height,
                    StrokeCap.Round
                )
                val weight = genre.weight?.coerceIn(-1.0, 1.0)
                if (weight != null && weight != 0.0) {
                    drawLine(
                        colors.primary,
                        Offset(center, size.height / 2),
                        Offset(center + (center * weight).toFloat(), size.height / 2),
                        size.height,
                        StrokeCap.Round
                    )
                }
                drawLine(colors.onSurfaceVariant, Offset(center, 0f), Offset(center, size.height), 1.dp.toPx())
            }
        }
    }
}

@Composable
internal fun TasteEvidenceRow(
    evidence: ScreeningEvidence,
    item: SavedItem?,
    shape: Shape = RoundedCornerShape(24.dp),
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("taste_evidence_${evidence.id}")
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item != null) TastePoster(item, 42.dp, 60.dp)
            else SettingsIconBadge(R.drawable.ic_custom_history)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tasteEvidenceTitle(evidence),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(tasteEvidenceLabel(evidence), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (evidence.ignored || !evidence.active) {
                    Text(
                        if (evidence.ignored) stringResource(R.string.screening_details_ignored)
                        else stringResource(R.string.screening_details_removed_or_replaced),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun TasteHistoryRow(change: ScreeningHistoryChange, shape: Shape = RoundedCornerShape(24.dp)) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingsIconBadge(R.drawable.ic_custom_history)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(change.title ?: stringResource(R.string.screening_details_screening), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(tasteHistoryLabel(change), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tasteDate(change.at), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

internal data class TasteReason(val icon: Int, val title: String, val detail: String? = null)

@Composable
internal fun tasteReasons(pick: ScreeningRecommendation): List<TasteReason> {
    val reasons = mutableListOf<TasteReason>()
    val f = pick.features
    when {
        (f["near_finish"] ?: 0.0) > 0 -> reasons += TasteReason(R.drawable.ic_custom_check, stringResource(R.string.screening_explain_close_to_finishing), pick.reason?.text(androidx.compose.ui.platform.LocalContext.current))
        (f["continue"] ?: 0.0) > 0 -> reasons += TasteReason(R.drawable.ic_custom_play, stringResource(R.string.screening_explain_continue_watching), pick.reason?.text(androidx.compose.ui.platform.LocalContext.current))
        (f["rediscovery"] ?: 0.0) > 0 -> reasons += TasteReason(R.drawable.ic_custom_history, stringResource(R.string.screening_explain_rediscover_a_saved_title), stringResource(R.string.screening_explain_saved_date, tasteDate(pick.item.timestamp)))
        else -> reasons += TasteReason(R.drawable.ic_custom_bookmark, stringResource(R.string.screening_explain_from_your_watchlist))
    }
    if ((f["title_preference"] ?: 0.0) > 0) reasons += TasteReason(R.drawable.ic_custom_helpful, stringResource(R.string.screening_explain_you_liked_this_title))
    if ((f["preference"] ?: 0.0) >= 1) reasons += TasteReason(R.drawable.ic_custom_heart, stringResource(R.string.screening_explain_matches_your_genre_feedback))
    if ((f["short_pick"] ?: 0.0) > 0) reasons += TasteReason(R.drawable.ic_custom_movie, stringResource(R.string.screening_explain_a_shorter_movie), "${pick.item.runtime} minutes")
    return reasons.take(3)
}

@Composable
internal fun TasteReasons(reasons: List<TasteReason>) {
    ExpressiveSettingsGroup {
        reasons.forEachIndexed { index, reason ->
            Surface(
                shape = connectedPillShape(index, reasons.size),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsIconBadge(reason.icon)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(reason.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (reason.detail != null) {
                            Text(reason.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TasteScoreCard(
    trace: ScreeningScoreTrace,
    expanded: Boolean = false,
    shape: Shape = RoundedCornerShape(24.dp),
    onClick: () -> Unit
) {
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
        label = "scoreCardChevron"
    )
    val animatedPoints by animateFloatAsState(
        targetValue = trace.rawPoints.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
        label = "scorePoints"
    )
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsIconBadge(R.drawable.ic_custom_bar_chart)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.screening_taste_components_ranking_points), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.screening_taste_components_score_details), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(tastePoints(animatedPoints.toDouble()), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Icon(
                painterResource(R.drawable.ic_custom_chevron_down),
                null,
                Modifier.size(18.dp).graphicsLayer { rotationZ = chevronRot },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TasteSheet(
    title: String,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val horizontalPad = if (maxWidth < 360.dp) 16.dp else 20.dp
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .testTag("taste_detail_sheet")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPad)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            TasteIcon(R.drawable.ic_custom_back, description = stringResource(R.string.screening_details_back_to_genre))
                        }
                    }
                    Text(
                        title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painterResource(R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.screening_details_close_details),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                content()
            }
        }
    }
}

@Composable
internal fun TasteKeyValueRow(
    label: String,
    value: String,
    shape: Shape = RoundedCornerShape(24.dp),
    accentValue: Boolean = false
) {
    val labelStyle = MaterialTheme.typography.bodyMedium
    val valueStyle = MaterialTheme.typography.titleSmall.copy(
        fontWeight = if (accentValue) FontWeight.Bold else FontWeight.SemiBold
    )
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            val availPx = with(density) { (maxWidth - 16.dp).roundToPx().coerceAtLeast(1) }
            val labelWidthPx = remember(label, labelStyle) { measurer.measure(label, style = labelStyle, maxLines = 1).size.width }
            val valueWidthPx = remember(value, valueStyle) { measurer.measure(value, style = valueStyle, maxLines = 1).size.width }
            val fitsOneRow = labelWidthPx + valueWidthPx <= availPx

            if (fitsOneRow) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, Modifier.weight(1f), style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        value,
                        style = valueStyle,
                        color = if (accentValue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        value,
                        style = valueStyle,
                        color = if (accentValue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun TasteScoreDetails(trace: ScreeningScoreTrace) {
    val activeFactors = remember(trace.features) {
        trace.features.filterValues { abs(it) > .000001 }.entries.toList()
    }
    val maxMagnitude = remember(activeFactors) {
        activeFactors.maxOfOrNull { abs(it.value) }?.coerceAtLeast(1.0) ?: 1.0
    }
    val reveal = remember(trace) { Animatable(0f) }
    LaunchedEffect(trace) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 320f))
    }

    val names = mapOf(
        "base" to R.string.screening_details_starting_points,
        "near_finish" to R.string.screening_explain_close_to_finishing,
        "continue" to R.string.screening_explain_continue_watching,
        "rediscovery" to R.string.screening_details_rediscovery,
        "watchlist" to R.string.screening_details_saved_watchlist,
        "recent_progress" to R.string.screening_details_recent_progress,
        "preference" to R.string.screening_details_genre_feedback,
        "title_preference" to R.string.screening_details_your_thumb,
        "age" to R.string.screening_details_time_since_saving,
        "fatigue" to R.string.screening_details_previous_suggestions,
        "short_pick" to R.string.screening_details_shorter_movie
    )

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            SettingsGroupLabel(stringResource(R.string.screening_score_section_total))
            ExpressiveSettingsGroup {
                TasteKeyValueRow(
                    label = stringResource(R.string.screening_detail_ranking_points),
                    value = tastePoints(trace.rawPoints * reveal.value),
                    shape = connectedPillShape(0, 3)
                )
                TasteKeyValueRow(
                    label = stringResource(R.string.screening_detail_variety_adjustment),
                    value = tasteSigned(trace.varietyAdjustment * reveal.value),
                    shape = connectedPillShape(1, 3)
                )
                TasteKeyValueRow(
                    label = stringResource(R.string.screening_detail_selection_points),
                    value = tastePoints(trace.selectionPoints * reveal.value),
                    shape = connectedPillShape(2, 3),
                    accentValue = true
                )
            }
        }

        if (activeFactors.isNotEmpty()) {
            Column {
                SettingsGroupLabel(stringResource(R.string.screening_score_section_factors))
                ExpressiveSettingsGroup {
                    activeFactors.forEachIndexed { index, (key, value) ->
                        val positive = value >= 0.0
                        val fraction = ((abs(value) / maxMagnitude).toFloat() * reveal.value).coerceIn(0f, 1f)
                        val barColor = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        Surface(
                            shape = connectedPillShape(index, activeFactors.size),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = names[key]?.let { stringResource(it) } ?: key,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = tasteSigned(value * reveal.value),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = barColor
                                    )
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(fraction)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column {
            SettingsGroupLabel(stringResource(R.string.screening_score_section_calculation))
            ExpressiveSettingsGroup {
                TasteKeyValueRow(
                    label = stringResource(R.string.screening_score_shortlist_label),
                    value = if (trace.shortlist.isEmpty()) stringResource(R.string.screening_details_no_new_weighted_choice_is_recorded_for)
                    else stringResource(R.string.screening_score_shortlist_value, trace.shortlist.size, trace.poolSize),
                    shape = connectedPillShape(0, 2)
                )
                TasteKeyValueRow(
                    label = stringResource(R.string.screening_score_updated_label),
                    value = tasteDate(trace.generatedAt),
                    shape = connectedPillShape(1, 2)
                )
            }
        }
    }
}

@Composable
internal fun TasteSearchField(
    search: String,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = LocalFocusManager.current
    val color = MaterialTheme.colorScheme
    val searchTitlesDescription = stringResource(R.string.a11y_search_saved_titles)
    BasicTextField(
        value = search,
        onValueChange = onSearch,
        modifier = modifier
            .fillMaxWidth()
            .testTag("taste_title_search")
            .semantics { contentDescription = searchTitlesDescription },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = color.onSurface),
        cursorBrush = SolidColor(color.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { field ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .background(color.surfaceContainerHigh, RoundedCornerShape(24.dp))
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TasteIcon(R.drawable.ic_custom_search)
                Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    if (search.isEmpty()) {
                        Text(
                            stringResource(R.string.screening_taste_components_search_saved_titles),
                            style = MaterialTheme.typography.bodyLarge,
                            color = color.onSurfaceVariant
                        )
                    }
                    field()
                }
                if (search.isNotEmpty()) {
                    IconButton(onClick = { onSearch("") }) {
                        TasteIcon(R.drawable.ic_custom_close, description = stringResource(R.string.screening_details_clear_search))
                    }
                }
            }
        }
    )
}

@Composable
internal fun tasteKind(item: SavedItem): String = when (ScreeningRecommendationEngine.kind(item)) {
    "movie" -> stringResource(R.string.dock_movie)
    "tv" -> stringResource(R.string.screening_widget_kind_show)
    else -> item.mediaType?.replaceFirstChar { it.titlecase() } ?: stringResource(R.string.screening_details_saved_media)
}

@Composable
internal fun tasteEligibilityLabel(state: ScreeningEligibility): String = stringResource(
    when (state.reason.label) {
        R.string.screening_eligibility_ready -> R.string.screening_eligibility_ready
        R.string.screening_eligibility_finished, R.string.screening_eligibility_watched -> R.string.screening_badge_finished
        R.string.screening_eligibility_hidden -> R.string.screening_badge_hidden
        R.string.screening_eligibility_skipped -> R.string.screening_badge_skipped
        R.string.screening_eligibility_caught_up -> R.string.screening_badge_caught_up
        R.string.screening_source_outside -> R.string.screening_badge_outside
        R.string.screening_eligibility_unavailable -> R.string.screening_badge_unavailable
        R.string.screening_eligibility_unsupported -> R.string.screening_badge_unsupported
        R.string.screening_eligibility_unreleased -> R.string.screening_badge_unreleased
        else -> R.string.screening_badge_excluded
    }
)

@Composable
internal fun tasteEvidenceTitle(evidence: ScreeningEvidence): String = evidence.title.ifBlank {
    stringResource(R.string.screening_evidence_missing_title)
}

@Composable
internal fun tasteEvidenceLabel(e: ScreeningEvidence): String = when (e.kind) {
    ScreeningEvidenceKind.RATING -> e.rating?.let { stringResource(R.string.screening_evidence_rating, it) }
        ?: stringResource(R.string.screening_evidence_rating_generic)
    ScreeningEvidenceKind.COMPLETION -> stringResource(R.string.screening_explain_marked_finished)
    ScreeningEvidenceKind.LIKE -> if (e.active) stringResource(R.string.screening_explain_liked) else stringResource(R.string.screening_explain_thumb_cleared)
    ScreeningEvidenceKind.DISLIKE -> if (e.active) stringResource(R.string.screening_explain_not_for_me) else stringResource(R.string.screening_explain_thumb_cleared)
    ScreeningEvidenceKind.RESPONSE -> when (e.feedback) {
        ScreeningFeedback.USEFUL -> stringResource(R.string.screening_history_good_pick)
        ScreeningFeedback.NOT_INTERESTED -> stringResource(R.string.notification_screening_not_interested)
        ScreeningFeedback.NOT_NOW -> stringResource(R.string.screening_history_maybe_later)
        ScreeningFeedback.STILL_WATCHING -> stringResource(R.string.screening_history_still_watching)
        ScreeningFeedback.PAUSED -> stringResource(R.string.screening_history_paused)
        ScreeningFeedback.WATCHED -> stringResource(R.string.screening_history_finished)
        null -> stringResource(R.string.screening_history_feedback_updated)
    }
}

@Composable
internal fun tasteHistoryLabel(c: ScreeningHistoryChange): String = when (c.action) {
    "LIKED" -> stringResource(R.string.screening_history_liked)
    "DISLIKED" -> stringResource(R.string.screening_history_not_for_me)
    "CLEAR" -> stringResource(R.string.screening_history_thumb_cleared)
    "IGNORE" -> stringResource(R.string.screening_history_feedback_ignored)
    "RESTORE" -> stringResource(R.string.screening_history_feedback_restored)
    "ALLOW" -> stringResource(R.string.screening_history_title_allowed_again)
    "RESET" -> stringResource(R.string.screening_history_feedback_reset)
    "RATING_OBSERVED" -> stringResource(R.string.screening_history_rating_updated)
    "USEFUL" -> stringResource(R.string.screening_history_good_pick)
    "NOT_INTERESTED" -> stringResource(R.string.screening_history_not_interested)
    "NOT_NOW" -> stringResource(R.string.screening_history_maybe_later)
    "STILL_WATCHING" -> stringResource(R.string.screening_history_still_watching)
    "PAUSED" -> stringResource(R.string.screening_history_paused)
    "WATCHED" -> stringResource(R.string.screening_history_finished)
    else -> stringResource(R.string.screening_history_feedback_updated)
}

internal fun tastePoints(value: Double): String = String.format(Locale.getDefault(), "%.2f", value)
internal fun tasteSigned(value: Double): String = String.format(Locale.getDefault(), "%+.2f", if (value == 0.0) 0.0 else value)

@Composable
internal fun tasteDate(at: Long?): String = if (at == null || at <= 0) {
    stringResource(R.string.screening_date_unknown)
} else {
    DateFormat.getDateInstance(DateFormat.MEDIUM, LocalConfiguration.current.locales[0]).format(Date(at))
}

@Composable
internal fun tasteSurface(value: String): String = when (value) {
    "Saved personal rating" -> stringResource(R.string.screening_origin_rating)
    "Saved watch status" -> stringResource(R.string.screening_origin_watch_status)
    "Widget settings" -> stringResource(R.string.screening_origin_widget_settings)
    "Widget · imported" -> stringResource(R.string.screening_origin_imported_widget)
    "Morning question" -> stringResource(R.string.screening_origin_morning_question)
    "Review screen" -> stringResource(R.string.screening_origin_review_screen)
    "Your taste" -> stringResource(R.string.screening_origin_your_taste)
    "Screening response · source not recorded" -> stringResource(R.string.screening_origin_response_unknown)
    "Widget" -> stringResource(R.string.screening_history_widget_surface)
    else -> if (value.startsWith("Widget ")) stringResource(R.string.screening_history_widget_surface) else value
}

@Composable
internal fun tasteGenreLabel(key: String): String =
    ScreeningGenres.labelResource(key)?.let { stringResource(it) } ?: ScreeningGenres.label(key)

@Composable
internal fun tasteGenreSummary(values: List<String>): String {
    val locale = LocalConfiguration.current.locales[0]
    val names = android.icu.text.ListFormatter.getInstance(locale).format(values.take(3).map { tasteGenreLabel(it) })
    val remaining = values.size - 3
    return if (remaining > 0) {
        pluralStringResource(R.plurals.screening_genre_summary_remaining, remaining, names, remaining)
    } else names
}

@Composable
internal fun screeningDirectionLabel(direction: ScreeningTasteDirection): String =
    stringResource(
        when (direction) {
            ScreeningTasteDirection.NO_FEEDBACK -> R.string.screening_direction_no_feedback
            ScreeningTasteDirection.BALANCED -> R.string.screening_direction_balanced
            ScreeningTasteDirection.MORE_OFTEN -> R.string.screening_direction_more_often
            ScreeningTasteDirection.LESS_OFTEN -> R.string.screening_direction_less_often
        }
    )

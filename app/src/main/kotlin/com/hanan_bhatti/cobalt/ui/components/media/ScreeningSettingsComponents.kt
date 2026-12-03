package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.recommendation.ScreeningFeedback
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.widget.ScreeningSource

@Composable
fun ScreeningSourceSelectorItem(selected: ScreeningSource, onSelected: (ScreeningSource) -> Unit) {
    ExpressiveSettingsSelectorItem(
        title = stringResource(R.string.screening_recommend_source),
        options = ScreeningSource.entries.associate { it.name to stringResource(it.labelRes) },
        selectedKey = selected.name,
        onSelectionChanged = { onSelected(ScreeningSource.valueOf(it)) },
        shape = RoundedCornerShape(24.dp),
        compact = true,
        sheetContent = { dismiss -> ScreeningSourceSheet(selected, { onSelected(it); dismiss() }, dismiss) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreeningSourceSheet(selected: ScreeningSource, onSelected: (ScreeningSource) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.screening_settings_components_recommend),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.screening_details_close_details))
                }
            }

            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSettingsGroup {
                    SourceRow(ScreeningSource.ALL, selected == ScreeningSource.ALL, { onSelected(ScreeningSource.ALL) }, connectedPillShape(0, 1))
                }

                Column {
                    SettingsGroupLabel(stringResource(R.string.screening_settings_components_title_types))
                    val sources = ScreeningSource.entries.filter { it != ScreeningSource.ALL }
                    ExpressiveSettingsGroup {
                        sources.forEachIndexed { index, source ->
                            SourceRow(source, selected == source, { onSelected(source) }, connectedPillShape(index, sources.size))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceRow(source: ScreeningSource, selected: Boolean, onSelected: () -> Unit, shape: Shape) {
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .selectable(selected, onClick = onSelected, role = Role.RadioButton)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(source.labelRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            RadioButton(selected = selected, onClick = null, modifier = Modifier.size(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreeningFeedbackSheet(title: String, busy: Boolean, onAnswer: (ScreeningFeedback) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.screening_details_close_details))
                }
            }
            ExpressiveSettingsGroup {
                FeedbackRow(
                    stringResource(R.string.screening_history_good_pick),
                    R.drawable.ic_custom_helpful,
                    !busy,
                    connectedPillShape(0, 3)
                ) { onAnswer(ScreeningFeedback.USEFUL) }
                FeedbackRow(
                    stringResource(R.string.notification_screening_not_interested),
                    R.drawable.ic_custom_unhelpful,
                    !busy,
                    connectedPillShape(1, 3)
                ) { onAnswer(ScreeningFeedback.NOT_INTERESTED) }
                FeedbackRow(
                    stringResource(R.string.screening_history_maybe_later),
                    R.drawable.ic_custom_history,
                    !busy,
                    connectedPillShape(2, 3)
                ) { onAnswer(ScreeningFeedback.NOT_NOW) }
            }
        }
    }
}

@Composable
private fun FeedbackRow(title: String, icon: Int, enabled: Boolean, shape: Shape, onClick: () -> Unit) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
internal fun ScreeningFeedbackActionButtons(
    busy: Boolean,
    onAnswer: (ScreeningFeedback) -> Unit,
    modifier: Modifier = Modifier
) {
    val goodLabel = stringResource(R.string.screening_history_good_pick)
    val laterLabel = stringResource(R.string.screening_history_maybe_later)
    val hideLabel = stringResource(R.string.screening_picks_hide)
    val labelStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val chromePerBtnPx = with(density) { (12.dp * 2 + 18.dp + 6.dp + 8.dp).roundToPx() }
        val gapPx = with(density) { 8.dp.roundToPx() }
        val availPx = with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
        val goodW = remember(goodLabel, labelStyle) { measurer.measure(goodLabel, labelStyle, maxLines = 1).size.width + chromePerBtnPx }
        val laterW = remember(laterLabel, labelStyle) { measurer.measure(laterLabel, labelStyle, maxLines = 1).size.width + chromePerBtnPx }
        val hideW = remember(hideLabel, labelStyle) { measurer.measure(hideLabel, labelStyle, maxLines = 1).size.width + chromePerBtnPx }

        val allFitOneRow = goodW + laterW + hideW + gapPx * 2 <= availPx
        val twoFitOneRow = goodW + laterW + gapPx <= availPx

        when {
            allFitOneRow -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackActionPill(goodLabel, R.drawable.ic_custom_helpful, !busy, true, Modifier.weight(1f)) { onAnswer(ScreeningFeedback.USEFUL) }
                FeedbackActionPill(laterLabel, R.drawable.ic_custom_history, !busy, false, Modifier.weight(1f)) { onAnswer(ScreeningFeedback.NOT_NOW) }
                FeedbackActionPill(hideLabel, R.drawable.ic_custom_eye_off, !busy, false, Modifier.weight(0.85f)) { onAnswer(ScreeningFeedback.NOT_INTERESTED) }
            }
            twoFitOneRow -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackActionPill(goodLabel, R.drawable.ic_custom_helpful, !busy, true, Modifier.weight(1f)) { onAnswer(ScreeningFeedback.USEFUL) }
                    FeedbackActionPill(laterLabel, R.drawable.ic_custom_history, !busy, false, Modifier.weight(1f)) { onAnswer(ScreeningFeedback.NOT_NOW) }
                }
                FeedbackActionPill(hideLabel, R.drawable.ic_custom_eye_off, !busy, false, Modifier.fillMaxWidth()) { onAnswer(ScreeningFeedback.NOT_INTERESTED) }
            }
            else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackActionPill(goodLabel, R.drawable.ic_custom_helpful, !busy, true, Modifier.fillMaxWidth()) { onAnswer(ScreeningFeedback.USEFUL) }
                FeedbackActionPill(laterLabel, R.drawable.ic_custom_history, !busy, false, Modifier.fillMaxWidth()) { onAnswer(ScreeningFeedback.NOT_NOW) }
                FeedbackActionPill(hideLabel, R.drawable.ic_custom_eye_off, !busy, false, Modifier.fillMaxWidth()) { onAnswer(ScreeningFeedback.NOT_INTERESTED) }
            }
        }
    }
}

@Composable
private fun FeedbackActionPill(
    label: String,
    iconRes: Int,
    enabled: Boolean,
    primaryTonal: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val content: @Composable RowScope.() -> Unit = {
        Icon(painterResource(iconRes), null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (primaryTonal) {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            content = content
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            content = content
        )
    }
}

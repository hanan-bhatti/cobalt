package com.hanan_bhatti.cobalt.ui.screens.settings

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.data.remote.ai.AiProvider
import com.hanan_bhatti.cobalt.data.remote.ai.AiUsageStore
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsInfoLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsPageScaffold

private data class UsageDay(val time: Long, val label: String, val requests: Int, val tokens: Long, val unknown: Int)

@Composable
fun AiUsageSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val records = remember { AiUsageStore(context).records() }
    val numbers = remember { NumberFormat.getIntegerInstance() }
    var tokenMode by remember { mutableStateOf(true) }
    var selectedDay by remember { mutableIntStateOf(6) }
    val days = remember(records) {
        val label = SimpleDateFormat("EEE", Locale.getDefault())
        (6 downTo 0).map { ago ->
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -ago)
            }
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val bucket = records.filter { it.optLong("time") in start.timeInMillis until end.timeInMillis }
            UsageDay(start.timeInMillis, label.format(start.time), bucket.size,
                bucket.filterNot { it.isNull("tokens") }.sumOf { it.optLong("tokens") }, bucket.count { it.isNull("tokens") })
        }
    }
    val cutoff = days.first().time
    val week = records.filter { it.optLong("time") >= cutoff }
    val reported = week.filterNot { it.isNull("tokens") }
    val tokens = reported.sumOf { it.optLong("tokens") }
    val unknown = week.size - reported.size
    val taskLabels = mapOf("IMAGE" to stringResource(R.string.ai_usage_image_task), "AUDIO" to stringResource(R.string.ai_usage_audio_task), "TEXT" to stringResource(R.string.ai_usage_text_task))
    SettingsPageScaffold(stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_ai_usage_title), stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_ai_usage_subtitle), onBack) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UsageStat(stringResource(R.string.ai_usage_reported_tokens), numbers.format(tokens), Modifier.weight(1f))
                UsageStat(stringResource(R.string.ai_usage_settings_screen_responses), numbers.format(week.size), Modifier.weight(1f))
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(tokenMode, { tokenMode = true }, label = { Text(stringResource(R.string.ai_usage_settings_screen_tokens)) }, shape = CircleShape)
                        FilterChip(!tokenMode, { tokenMode = false }, label = { Text(stringResource(R.string.ai_usage_settings_screen_responses)) }, shape = CircleShape)
                    }
                    val chosen = days[selectedDay]
                    val value = if (tokenMode) chosen.tokens else chosen.requests.toLong()
                    Text(numbers.format(value), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
                    val selectedDate = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date(chosen.time))
                    Text(stringResource(if (tokenMode) R.string.ai_usage_date_tokens else R.string.ai_usage_date_responses, selectedDate),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val maxValue = days.maxOf { if (tokenMode) it.tokens else it.requests.toLong() }.coerceAtLeast(1L)
                    Row(Modifier.fillMaxWidth().height(180.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                        days.forEachIndexed { index, day ->
                            val amount = if (tokenMode) day.tokens else day.requests.toLong()
                            val description = stringResource(
                                if (tokenMode) R.string.ai_usage_bar_tokens else R.string.ai_usage_bar_responses,
                                day.label, numbers.format(amount), numbers.format(day.unknown)
                            )
                            Column(Modifier.weight(1f).fillMaxHeight().clickable { selectedDay = index }
                                .semantics { contentDescription = description },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                    if (amount > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((amount.toFloat() / maxValue).coerceIn(0.025f, 1f))
                                        .background(if (index == selectedDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)))
                                    else Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                                }
                                Text(day.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                            }
                        }
                    }
                    Text(if (week.isEmpty()) stringResource(R.string.ai_usage_empty) else
                        if (unknown > 0) pluralStringResource(R.plurals.ai_usage_missing_tokens, unknown, unknown) else stringResource(R.string.ai_usage_chart_hint),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.ai_usage_settings_screen_section_by_task_responses))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    taskLabels.forEach { (key, label) ->
                        UsageBreakdown(label, week.count { it.optString("task") == key }.toLong(), week.size.toLong(), when (key) {
                            "IMAGE" -> stringResource(R.string.ai_usage_image_help)
                            "AUDIO" -> stringResource(R.string.ai_usage_audio_help)
                            else -> stringResource(R.string.ai_usage_text_help)
                        })
                    }
                }
            }
        }
        if (week.isNotEmpty()) item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.ai_usage_settings_screen_section_by_provider_reported_tokens))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    week.groupBy { it.optString("provider") }.forEach { (providerKey, entries) ->
                        val provider = AiProvider.fromUsageKey(providerKey)?.let { stringResource(it.labelResource) }
                            ?: providerKey
                        val known = entries.filterNot { it.isNull("tokens") }
                        if (known.isEmpty()) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(provider, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(stringResource(R.string.ai_usage_settings_screen_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else UsageBreakdown(provider, known.sumOf { it.optLong("tokens") }, tokens)
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.ai_usage_settings_screen_shows_retained_activity_from_up_to_200_recent_provider),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        }
    }
}

@Composable
private fun UsageStat(label: String, value: String, modifier: Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun UsageBreakdown(label: String, value: Long, total: Long, explanation: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (explanation != null) SettingsInfoLabel(label, explanation, Modifier.weight(1f))
            else Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(NumberFormat.getIntegerInstance().format(value), style = MaterialTheme.typography.labelLarge)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) {
            if (value > 0 && total > 0) Box(Modifier.fillMaxWidth((value.toFloat() / total).coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

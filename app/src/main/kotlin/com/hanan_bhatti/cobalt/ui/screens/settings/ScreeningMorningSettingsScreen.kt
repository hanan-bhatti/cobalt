package com.hanan_bhatti.cobalt.ui.screens.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun ScreeningMorningSettingsScreen(
    onNavigateBack: () -> Unit,
    onBrowsePicks: (() -> Unit)? = null,
    onTaste: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val store = remember { ScreeningStore(context) }
    val readModel = remember(context) { ScreeningReadModel.get(context) }
    val screeningState by readModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(store.enabled) }
    var hour by remember { mutableIntStateOf(store.hour) }
    var minute by remember { mutableIntStateOf(store.minute) }
    var weekends by remember { mutableStateOf(store.weekends) }
    var reset by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = store.enabled
                hour = store.hour
                minute = store.minute
                weekends = store.weekends
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    fun schedule(change: () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    change()
                    ScreeningWork.schedule(context, replace = true)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                enabled = store.enabled
                hour = store.hour
                minute = store.minute
                weekends = store.weekends
                Toast.makeText(
                    context,
                    R.string.toast_screening_morning_settings_screen_couldn_t_update_the_schedule_try_again,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun enable(value: Boolean) {
        enabled = value
        schedule {
            store.enabled = value
            if (!value) ScreeningNotifications.cancelAll(context)
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable(true)
        else Toast.makeText(
            context,
            R.string.toast_screening_morning_settings_screen_allow_notifications_to_enable_morning_questions,
            Toast.LENGTH_LONG
        ).show()
    }

    val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    val nextSampleTitle = screeningState.insights.ranked.firstOrNull()?.item?.title?.takeIf { it.isNotBlank() }

    NoteSettingsPage(
        title = stringResource(R.string.screening_checkin_title),
        subtitle = stringResource(R.string.screening_checkin_subtitle),
        onBack = onNavigateBack,
        itemSpacing = 20.dp
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsIconBadge(R.drawable.ic_custom_reminder)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(
                                if (enabled) R.string.screening_checkin_status_on
                                else R.string.screening_checkin_status_off
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (enabled) {
                                stringResource(
                                    if (weekends) R.string.screening_checkin_schedule_weekends
                                    else R.string.screening_checkin_schedule_weekdays,
                                    formattedTime
                                )
                            } else {
                                stringResource(R.string.screening_checkin_summary)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (enabled && nextSampleTitle != null) {
                            Text(
                                text = stringResource(R.string.screening_checkin_example_question, nextSampleTitle),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsGroupLabel(stringResource(R.string.screening_checkin_section))
            ExpressiveSettingsGroup {
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.screening_checkin_enable),
                    checked = enabled,
                    onCheckedChange = { target ->
                        if (!target) enable(false)
                        else if (ScreeningNotifications.available(context)) enable(true)
                        else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                if (Build.VERSION.SDK_INT >= 26) {
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                } else {
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                                }
                            )
                        }
                    },
                    subtitle = stringResource(R.string.screening_morning_settings_screen_subtitle_ask_about_your_saved_picks),
                    shape = connectedPillShape(0, 3),
                    compact = true
                )
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.nav_screening_morning_settings_screen_morning_time),
                    actionLabel = stringResource(R.string.settings_action_change),
                    onClick = {
                        TimePickerDialog(context, { _, h, m ->
                            if (h in 5..11) {
                                hour = h
                                minute = m
                                schedule { store.hour = h; store.minute = m }
                            } else {
                                Toast.makeText(
                                    context,
                                    R.string.toast_screening_morning_settings_screen_choose_a_morning_time_between_5_00_and_11_59,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }, hour, minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                    },
                    supportingBadge = formattedTime,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_clock) },
                    subtitle = stringResource(R.string.screening_morning_settings_screen_subtitle_local_time_android_may_deliver_a_little_later),
                    shape = connectedPillShape(1, 3),
                    enabled = enabled,
                    compact = true
                )
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.reminders_include_weekends),
                    checked = weekends,
                    onCheckedChange = { value -> weekends = value; schedule { store.weekends = value } },
                    enabled = enabled,
                    shape = connectedPillShape(2, 3),
                    compact = true
                )
            }
        }

        if (enabled) {
            item {
                ExpressiveSettingsGroup {
                    ExpressiveSettingsActionItem(
                        title = stringResource(R.string.screening_checkin_preview_title),
                        actionLabel = stringResource(R.string.settings_action_send),
                        subtitle = stringResource(R.string.screening_checkin_preview_subtitle),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_send) },
                        onClick = {
                            scope.launch {
                                try {
                                    val shown = withContext(Dispatchers.IO) {
                                        val pick = ScreeningService.ranked(context, cooldowns = false).firstOrNull()
                                        if (pick == null || !ScreeningNotifications.available(context)) false
                                        else {
                                            val now = System.currentTimeMillis()
                                            val delivery = store.createDelivery(pick, now, ScreeningSchedule.day(now), false)
                                            delivery != null && ScreeningNotifications.show(context, pick, delivery)
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        if (shown) R.string.screening_preview_sent else R.string.screening_preview_unavailable,
                                        Toast.LENGTH_LONG
                                    ).show()
                                } catch (cancel: CancellationException) {
                                    throw cancel
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        R.string.toast_screening_morning_settings_screen_couldn_t_send_the_preview_try_again,
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        compact = true
                    )
                }
            }
        }

        if (onBrowsePicks != null || onTaste != null) {
            item {
                val links = buildList {
                    if (onBrowsePicks != null) add("picks")
                    if (onTaste != null) add("taste")
                }
                SettingsGroupLabel(stringResource(R.string.screening_picks_more_in_screening))
                ExpressiveSettingsGroup {
                    links.forEachIndexed { index, key ->
                        val shape = connectedPillShape(index, links.size)
                        if (key == "picks") {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.screening_nav_browse_picks),
                                subtitle = stringResource(R.string.screening_nav_browse_picks_subtitle),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_current_pick) },
                                onClick = { onBrowsePicks?.invoke() },
                                shape = shape,
                                compact = true
                            )
                        } else {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.screening_nav_your_taste),
                                subtitle = stringResource(R.string.screening_nav_your_taste_subtitle),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_insights) },
                                onClick = { onTaste?.invoke() },
                                shape = shape,
                                compact = true
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsGroupLabel(stringResource(R.string.screening_taste_section_actions))
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.nav_screening_morning_settings_screen_reset_recommendation_learning),
                    actionLabel = stringResource(R.string.settings_action_reset),
                    onClick = { reset = true },
                    destructive = true,
                    enabled = !busy,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_undo) },
                    subtitle = stringResource(R.string.screening_morning_settings_screen_subtitle_your_saved_titles_and_progress_are_kept),
                    compact = true
                )
            }
        }
    }

    if (reset) {
        AlertDialog(
            onDismissRequest = { reset = false },
            title = { Text(stringResource(R.string.screening_morning_settings_screen_reset_recommendation_learning)) },
            text = { Text(stringResource(R.string.screening_morning_settings_screen_clear_local_preferences_hidden_picks_and_pauses_your_sa)) },
            confirmButton = {
                TextButton(onClick = {
                    reset = false
                    busy = true
                    scope.launch {
                        try {
                            ScreeningService.resetFeedback(context)
                            withContext(Dispatchers.IO) { ScreeningNotifications.cancelAll(context) }
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                R.string.toast_screening_morning_settings_screen_couldn_t_reset_learning_try_again,
                                Toast.LENGTH_LONG
                            ).show()
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(stringResource(R.string.screening_morning_settings_screen_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { reset = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

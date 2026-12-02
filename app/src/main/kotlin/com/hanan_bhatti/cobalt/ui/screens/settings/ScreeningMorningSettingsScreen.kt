package com.hanan_bhatti.cobalt.ui.screens.settings

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsSubsectionHeader
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun ScreeningMorningSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ScreeningStore(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(store.enabled) }
    var hour by remember { mutableIntStateOf(store.hour) }
    var minute by remember { mutableIntStateOf(store.minute) }
    var weekends by remember { mutableStateOf(store.weekends) }
    var reset by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) {
            enabled = store.enabled; hour = store.hour; minute = store.minute; weekends = store.weekends
        } }
        owner.lifecycle.addObserver(observer); onDispose { owner.lifecycle.removeObserver(observer) }
    }
    fun schedule(change: () -> Unit) {
        scope.launch {
            try { withContext(Dispatchers.IO) { change(); ScreeningWork.schedule(context, replace = true) } }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                enabled = store.enabled; hour = store.hour; minute = store.minute; weekends = store.weekends
                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_morning_settings_screen_couldn_t_update_the_schedule_try_again, Toast.LENGTH_LONG).show()
            }
        }
    }
    fun enable(value: Boolean) { enabled = value; schedule { store.enabled = value; if (!value) ScreeningNotifications.cancelAll(context) } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable(true) else Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_morning_settings_screen_allow_notifications_to_enable_morning_questions, Toast.LENGTH_LONG).show()
    }
    NoteSettingsPage(stringResource(com.hanan_bhatti.cobalt.R.string.screening_checkin_title), stringResource(com.hanan_bhatti.cobalt.R.string.screening_checkin_subtitle), onNavigateBack) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.screening_morning_settings_screen_cobalt_screening), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.screening_morning_settings_screen_how_was_this_pick), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.screening_morning_settings_screen_tap_a_question_to_give_feedback_or_update_progress), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            SettingsSubsectionHeader(stringResource(com.hanan_bhatti.cobalt.R.string.screening_checkin_section), description = stringResource(com.hanan_bhatti.cobalt.R.string.screening_checkin_summary),
                tooltipText = stringResource(com.hanan_bhatti.cobalt.R.string.screening_checkin_help))
        }
        item {
            ExpressiveSettingsGroup {
                ExpressiveSettingsSwitchItem(stringResource(com.hanan_bhatti.cobalt.R.string.screening_checkin_enable), enabled, { target ->
                    if (!target) enable(false)
                    else if (ScreeningNotifications.available(context)) enable(true)
                    else if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else context.startActivity(if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}")))
                }, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_morning_settings_screen_subtitle_ask_about_your_saved_picks), shape = connectedPillShape(0, 3))
                ExpressiveSettingsActionItem(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_morning_settings_screen_morning_time),
                    actionLabel = stringResource(R.string.settings_action_change),
                    onClick = {
                        TimePickerDialog(context, { _, h, m ->
                            if (h in 5..11) { hour = h; minute = m; schedule { store.hour = h; store.minute = m } }
                            else Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_morning_settings_screen_choose_a_morning_time_between_5_00_and_11_59, Toast.LENGTH_LONG).show()
                        }, hour, minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                    },
                    supportingBadge = String.format(Locale.getDefault(), "%02d:%02d", hour, minute),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_clock) },
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_morning_settings_screen_subtitle_local_time_android_may_deliver_a_little_later),
                    shape = connectedPillShape(1, 3),
                    enabled = enabled,
                    compact = true
                )
                ExpressiveSettingsSwitchItem(stringResource(com.hanan_bhatti.cobalt.R.string.reminders_include_weekends), weekends, { value -> weekends = value; schedule { store.weekends = value } }, enabled = enabled, shape = connectedPillShape(2, 3))
            }
        }
        item { Text(stringResource(R.string.screening_morning_settings_screen_at_most_once_a_day_unanswered_questions_reduce_how_ofte), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (enabled) item {
            TextButton(onClick = {
                scope.launch {
                    try {
                        val shown = withContext(Dispatchers.IO) {
                            val pick = ScreeningService.ranked(context, cooldowns = false).firstOrNull()
                            if (pick == null || !ScreeningNotifications.available(context)) false else {
                                val now = System.currentTimeMillis()
                                val delivery = store.createDelivery(pick, now, ScreeningSchedule.day(now), false)
                                delivery != null && ScreeningNotifications.show(context, pick, delivery)
                            }
                        }
                        Toast.makeText(context, if (shown) com.hanan_bhatti.cobalt.R.string.screening_preview_sent else com.hanan_bhatti.cobalt.R.string.screening_preview_unavailable, Toast.LENGTH_LONG).show()
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_morning_settings_screen_couldn_t_send_the_preview_try_again, Toast.LENGTH_LONG).show() }
                }
            }) { Text(stringResource(R.string.screening_morning_settings_screen_preview_notification)) }
        }
        item {
            ExpressiveSettingsActionItem(
                title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_morning_settings_screen_reset_recommendation_learning),
                actionLabel = stringResource(R.string.settings_action_reset),
                onClick = { reset = true },
                destructive = true,
                enabled = !busy,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_undo) },
                subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_morning_settings_screen_subtitle_your_saved_titles_and_progress_are_kept),
                compact = true
            )
        }
    }
    if (reset) AlertDialog(onDismissRequest = { reset = false }, title = { Text(stringResource(R.string.screening_morning_settings_screen_reset_recommendation_learning)) },
        text = { Text(stringResource(R.string.screening_morning_settings_screen_clear_local_preferences_hidden_picks_and_pauses_your_sa)) },
        confirmButton = { TextButton(onClick = {
            reset = false; busy = true
            scope.launch {
                try { withContext(Dispatchers.IO) { store.resetLearning(); ScreeningNotifications.cancelAll(context) }; WidgetUpdater.update(context) }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_morning_settings_screen_couldn_t_reset_learning_try_again, Toast.LENGTH_LONG).show() }
                finally { busy = false }
            }
        }) { Text(stringResource(R.string.screening_morning_settings_screen_reset)) } }, dismissButton = { TextButton(onClick = { reset = false }) { Text(stringResource(R.string.common_cancel)) } })
}

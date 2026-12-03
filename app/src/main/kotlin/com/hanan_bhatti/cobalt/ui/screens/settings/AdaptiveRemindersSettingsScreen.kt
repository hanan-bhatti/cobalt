/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.AdaptiveReminderEngine
import com.hanan_bhatti.cobalt.util.AdaptiveReminderNotificationHelper
import com.hanan_bhatti.cobalt.util.AdaptiveReminderStore
import com.hanan_bhatti.cobalt.util.AdaptiveReminderWorker
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.HoldToConfirmButton
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.ReminderTimeSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveRemindersSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onScreening: () -> Unit,
    onMorningCheckIn: () -> Unit = {},
    onTaste: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember { AdaptiveReminderStore(context) }
    val screeningStore = remember { com.hanan_bhatti.cobalt.media.recommendation.ScreeningStore(context) }
    val coroutineScope = rememberCoroutineScope()

    var morningEnabled by remember { mutableStateOf(screeningStore.enabled) }
    var morningHour by remember { mutableIntStateOf(screeningStore.hour) }
    var morningMinute by remember { mutableIntStateOf(screeningStore.minute) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                morningEnabled = screeningStore.enabled
                morningHour = screeningStore.hour
                morningMinute = screeningStore.minute
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var isEnabled by remember { mutableStateOf(store.isRemindersEnabled) }
    var deliveryHour by remember { mutableIntStateOf(store.deliveryHour) }
    var deliveryMinute by remember { mutableIntStateOf(store.deliveryMinute) }
    var inactivityDays by remember { mutableIntStateOf(store.inactivityDaysThreshold) }
    var prioritizeFolders by remember { mutableStateOf(store.prioritizeActiveFolders) }
    var includeWeekends by remember { mutableStateOf(store.includeWeekends) }

    var showResetSheet by remember { mutableStateOf(false) }
    var showTimeSheet by remember { mutableStateOf(false) }
    var showHelpSheet by remember { mutableStateOf(false) }
    val allItems by viewModel.allItems.collectAsState()

    // Permission launcher for Android 13+ (API 33+)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                store.isRemindersEnabled = true
                isEnabled = true
                AdaptiveReminderWorker.schedule(context)
                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_adaptive_reminders_settings_screen_reminders_enabled, Toast.LENGTH_SHORT).show()
            } else {
                store.isRemindersEnabled = false
                isEnabled = false
                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_adaptive_reminders_settings_screen_reminders_are_off_allow_notifications_for_cobal, Toast.LENGTH_LONG).show()
            }
        }
    )

    fun checkAndToggle(targetState: Boolean) {
        if (targetState) {
            val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            }

            if (hasPermission) {
                store.isRemindersEnabled = true
                isEnabled = true
                AdaptiveReminderWorker.schedule(context)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_adaptive_reminders_settings_screen_enable_notifications_for_cobalt_in_device_setti, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            store.isRemindersEnabled = false
            isEnabled = false
            AdaptiveReminderWorker.cancel(context)
        }
    }


    val lazyListState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(lazyListState, maxHeight = 160.dp)
    val topPadding = with(LocalDensity.current) { topBarState.heightPx.toDp() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val formattedTime = remember(deliveryHour, deliveryMinute, context.resources.configuration) {
        val time = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, deliveryHour)
            set(Calendar.MINUTE, deliveryMinute)
        }
        android.text.format.DateFormat.getTimeFormat(context).format(time.time)
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(topBarState.nestedScrollConnection)) {
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(top = topPadding + 12.dp, start = 20.dp, end = 20.dp, bottom = bottomPadding + 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                SettingsGroupLabel(stringResource(R.string.settings_archive))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.settings_reminders),
                        subtitle = stringResource(R.string.reminders_revisit_saved_items_you_haven_t_opened_recent),
                        checked = isEnabled, onCheckedChange = ::checkAndToggle,
                        shape = connectedPillShape(0, 2), compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.reminders_how_reminders_work),
                        subtitle = stringResource(R.string.reminders_how_items_are_chosen_and_when_reminders_arriv),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) },
                        onClick = { showHelpSheet = true },
                        shape = connectedPillShape(1, 2), compact = true
                    )
                }
            }
            if (isEnabled) {
                item {
                    SettingsGroupLabel(stringResource(R.string.reminders_schedule))
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.reminders_reminder_time), trailingBadge = formattedTime,
                            subtitle = stringResource(R.string.reminders_android_may_delay_delivery),
                            onClick = { showTimeSheet = true },
                            shape = connectedPillShape(0, 2), compact = true
                        )
                        ExpressiveSettingsSwitchItem(
                            title = stringResource(R.string.reminders_include_weekends), subtitle = stringResource(R.string.reminders_send_reminders_on_saturdays_and_sundays_too),
                            checked = includeWeekends,
                            onCheckedChange = { includeWeekends = it; store.includeWeekends = it },
                            shape = connectedPillShape(1, 2), compact = true
                        )
                    }
                }
                item {
                    SettingsGroupLabel(stringResource(R.string.reminders_choose_items))
                    ExpressiveSettingsGroup {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = connectedPillShape(0, 2)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.adaptive_reminders_settings_screen_not_opened_for), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(R.string.adaptive_reminders_settings_screen_choose_how_long_an_item_stays_unopened_before_it_can_be),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(3, 7, 14).forEach { days ->
                                        val selected = inactivityDays == days
                                        Surface(
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f).selectable(selected = selected, role = Role.RadioButton,
                                                onClick = { inactivityDays = days; store.inactivityDaysThreshold = days })
                                        ) {
                                            Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                                                Text(pluralStringResource(R.plurals.reminders_days, days, days), style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        ExpressiveSettingsSwitchItem(
                            title = stringResource(R.string.reminders_prioritize_active_folders),
                            subtitle = stringResource(R.string.reminders_favor_overlooked_items_in_folders_used_recent),
                            checked = prioritizeFolders,
                            onCheckedChange = { prioritizeFolders = it; store.prioritizeActiveFolders = it },
                            shape = connectedPillShape(1, 2), compact = true
                        )
                    }
                }
                item {
                    SettingsGroupLabel(stringResource(R.string.reminders_test_and_reset))
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsActionItem(
                            title = stringResource(R.string.reminders_send_test_reminder),
                            actionLabel = stringResource(R.string.settings_action_send),
                            subtitle = stringResource(R.string.reminders_send_a_notification_if_an_eligible_item_is_av),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_send) },
                            onClick = {
                                coroutineScope.launch {
                                    val candidate = withContext(Dispatchers.Default) {
                                        AdaptiveReminderEngine.selectBestCandidate(context, allItems)
                                    }
                                    if (candidate != null) {
                                        val posted = AdaptiveReminderNotificationHelper.showReminderNotification(
                                            context = context,
                                            item = candidate.item,
                                            reason = candidate.reason
                                        )
                                        if (posted) {
                                            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_adaptive_reminders_settings_screen_reminder_notification_sent, Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_adaptive_reminders_settings_screen_couldn_t_send_reminder_enable_notifications_for, Toast.LENGTH_LONG).show()
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.reminders_no_eligible_items_yet_try_a_shorter_inactivit),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            shape = connectedPillShape(0, 2), compact = true
                        )
                        ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.reminders_reset_history),
                            subtitle = stringResource(R.string.reminders_clear_the_activity_used_to_choose_reminders),
                            onClick = { showResetSheet = true },
                            shape = connectedPillShape(1, 2), compact = true
                        )
                    }
                }
            }
            item {
                val morningBadge = if (morningEnabled) {
                    String.format(java.util.Locale.getDefault(), "%02d:%02d", morningHour, morningMinute)
                } else {
                    stringResource(R.string.screening_checkin_status_badge_off)
                }
                SettingsGroupLabel(stringResource(R.string.reminders_movies_and_shows))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.screening_nav_browse_picks),
                        subtitle = stringResource(R.string.screening_nav_browse_picks_subtitle),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_movie) },
                        onClick = onScreening,
                        shape = connectedPillShape(0, 3),
                        compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.screening_checkin_title),
                        subtitle = stringResource(R.string.screening_nav_morning_checkin_subtitle),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_reminder) },
                        trailingBadge = morningBadge,
                        onClick = onMorningCheckIn,
                        shape = connectedPillShape(1, 3),
                        compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.screening_nav_your_taste),
                        subtitle = stringResource(R.string.screening_nav_your_taste_subtitle),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_insights) },
                        onClick = onTaste,
                        shape = connectedPillShape(2, 3),
                        compact = true
                    )
                }
            }
        }
        CollapsibleTopBar(
            title = stringResource(R.string.settings_reminders), subtitle = stringResource(R.string.reminders_revisit_saved_items),
            collapseFraction = topBarState.collapseFraction, headerHeight = topPadding,
            onBackClick = onNavigateBack
        )
    }

    if (showTimeSheet) {
        ReminderTimeSheet(
            initialHour = deliveryHour,
            initialMinute = deliveryMinute,
            onDismiss = { showTimeSheet = false },
            onSave = { hour, minute ->
                deliveryHour = hour
                deliveryMinute = minute
                store.deliveryHour = hour
                store.deliveryMinute = minute
                AdaptiveReminderWorker.schedule(context)
                showTimeSheet = false
            }
        )
    }
    if (showResetSheet) {
        SettingsBottomSheet(
            stringResource(R.string.reminders_reset_history),
            stringResource(R.string.reminders_reset_history_body),
            { showResetSheet = false }
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.adaptive_reminders_settings_screen_press_and_hold_for_five_seconds_release_to_cancel), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                HoldToConfirmButton(
                    enabled = true, label = stringResource(R.string.reminders_reset_hold),
                    accessibilityLabel = stringResource(R.string.reminders_reset_hold_description),
                    testTag = "reset_reminder_history_hold",
                    onConfirmed = {
                        store.resetLearningStats()
                        showResetSheet = false
                        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_adaptive_reminders_settings_screen_reminder_history_reset, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
    if (showHelpSheet) ReminderHelpSheet { showHelpSheet = false }
}

@Composable
private fun ReminderHelpSheet(onDismiss: () -> Unit) {
    SettingsBottomSheet(stringResource(R.string.reminders_how_reminders_work), stringResource(R.string.reminders_cobalt_uses_activity_saved_on_this_device_to), onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ReminderExplanation(R.drawable.ic_custom_history, stringResource(R.string.reminders_items_you_haven_t_opened),
                stringResource(R.string.reminders_an_item_must_be_at_least_a_day_old_and_unopen))
            ReminderExplanation(R.drawable.ic_custom_folder, stringResource(R.string.reminders_how_items_are_chosen),
                stringResource(R.string.reminders_items_never_opened_get_extra_priority_longer))
            ReminderExplanation(R.drawable.ic_custom_history, stringResource(R.string.reminders_space_between_reminders),
                stringResource(R.string.reminders_cobalt_chooses_one_eligible_item_per_schedule))
            ReminderExplanation(R.drawable.ic_custom_info, stringResource(R.string.reminders_when_reminders_arrive),
                stringResource(R.string.reminders_reminders_are_scheduled_daily_around_your_cho))
        }
    }
}

@Composable
private fun ReminderExplanation(icon: Int, title: String, description: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(8.dp).size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

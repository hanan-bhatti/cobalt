package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hanan_bhatti.cobalt.R
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import com.hanan_bhatti.cobalt.util.BatteryOptimizationHelper
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsPageScaffold
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun BackgroundActivitySettingsScreen(
    onBack: () -> Unit,
    onNavigateToPerformanceSettings: (() -> Unit)? = null,
    performanceBadge: String? = null
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var exempt by remember { mutableStateOf(BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    val extraDeviceSettings = remember { BatteryOptimizationHelper.isColorOSDevice() }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) exempt = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun openAppSettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            error = null
        } catch (_: Exception) { error = context.getString(com.hanan_bhatti.cobalt.R.string.background_activity_could_not_open_settings_open_cobalt_s_app_set) }
    }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    SettingsPageScaffold(stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_background_activity_title), stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_background_activity_subtitle), onBack) {
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_settings_screen_section_battery))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsIconBadge(R.drawable.ic_settings_system_health)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (exempt) stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_battery_optimization_off) else stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_battery_optimization_on),
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                            Text(if (exempt) stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_android_battery_optimization_is_off_for_cobal)
                                else stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_android_may_delay_background_updates_to_save),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(onClick = {
                        if (exempt) openAppSettings() else BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context)
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (exempt) stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_open_app_settings) else stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_allow_background_activity))
                    }
                    if (!exempt) TextButton(onClick = ::openAppSettings, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.background_activity_settings_screen_open_app_settings))
                    }
                }
            }
        }
        if (onNavigateToPerformanceSettings != null) {
            item {
                SettingsGroupLabel(stringResource(R.string.settings_performance_title))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.settings_performance_title),
                        subtitle = stringResource(R.string.settings_performance_nav_summary),
                        trailingBadge = performanceBadge,
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_blur_performance) },
                        onClick = onNavigateToPerformanceSettings,
                        compact = true,
                        shape = connectedPillShape(0, 1)
                    )
                }
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_settings_screen_section_background_features))
            ExpressiveSettingsGroup {
                BackgroundFeature(R.drawable.ic_settings_widgets, stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_widget_updates), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_refresh_home_screen_content), 0)
                BackgroundFeature(R.drawable.ic_custom_reminder, stringResource(com.hanan_bhatti.cobalt.R.string.settings_reminders), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_deliver_reminders_you_enable), 1)
                BackgroundFeature(R.drawable.ic_custom_sync, stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_trakt_sync), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_run_the_sync_tasks_you_enable), 2)
            }
            Text(stringResource(R.string.background_activity_settings_screen_each_feature_follows_its_own_settings), Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_settings_screen_section_help))
            ExpressiveSettingsGroup {
                if (extraDeviceSettings) ExpressiveSettingsActionItem(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_device_battery_settings),
                    actionLabel = stringResource(R.string.settings_action_open),
                    actionIcon = R.drawable.ic_custom_link_external,
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_check_extra_restrictions_if_updates_are_delay),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_battery_power) },
                    onClick = ::openAppSettings,
                    compact = true,
                    shape = connectedPillShape(0, 2)
                )
                ExpressiveSettingsNavigationItem(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_about_background_activity), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_battery_limits_and_feature_settings),
                    onClick = { showHelp = true }, compact = true,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) },
                    shape = connectedPillShape(if (extraDeviceSettings) 1 else 0, if (extraDeviceSettings) 2 else 1))
            }
        }
        error?.let { message -> item { Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) } }
    }
    if (showHelp) SettingsBottomSheet(stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_background_activity_title), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_how_android_handles_updates), { showHelp = false }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            BackgroundHelp(stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_battery_limits), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_allowing_background_activity_asks_android_to))
            BackgroundHelp(stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_feature_settings), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_this_permission_does_not_turn_on_reminders_or))
            BackgroundHelp(stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_delayed_updates), stringResource(com.hanan_bhatti.cobalt.R.string.background_activity_some_devices_add_their_own_battery_limits_rev))
        }
    }
}

@Composable
private fun BackgroundFeature(icon: Int, title: String, description: String, index: Int) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = connectedPillShape(index, 3)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingsIconBadge(icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BackgroundHelp(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel(title)
        Text(description, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

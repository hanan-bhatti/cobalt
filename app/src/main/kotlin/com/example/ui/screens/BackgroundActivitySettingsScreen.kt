package com.example.ui.screens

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
import com.example.R
import com.example.ui.components.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import com.example.utils.BatteryOptimizationHelper

@Composable
fun BackgroundActivitySettingsScreen(onBack: () -> Unit) {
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
        } catch (_: Exception) { error = "Could not open settings. Open Cobalt’s app settings from Android Settings." }
    }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    AiSettingsPage(stringResource(com.example.R.string.settings_page_background_activity_title), stringResource(com.example.R.string.settings_page_background_activity_subtitle), onBack) {
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.background_activity_settings_screen_section_battery))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsIconBadge(R.drawable.ic_settings_system_health)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (exempt) "Battery optimization off" else "Battery optimization on",
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                            Text(if (exempt) "Android battery optimization is off for Cobalt."
                                else "Android may delay background updates to save battery.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(onClick = {
                        if (exempt) openAppSettings() else BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context)
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (exempt) "Open app settings" else "Allow background activity")
                    }
                    if (!exempt) TextButton(onClick = ::openAppSettings, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.background_activity_settings_screen_open_app_settings))
                    }
                }
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.background_activity_settings_screen_section_background_features))
            ExpressiveSettingsGroup {
                BackgroundFeature(R.drawable.ic_settings_widgets, "Widget updates", "Refresh home screen content", 0)
                BackgroundFeature(R.drawable.ic_custom_reminder, "Reminders", "Deliver reminders you enable", 1)
                BackgroundFeature(R.drawable.ic_custom_sync, "Trakt sync", "Run the sync tasks you enable", 2)
            }
            Text(stringResource(R.string.background_activity_settings_screen_each_feature_follows_its_own_settings), Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.background_activity_settings_screen_section_help))
            ExpressiveSettingsGroup {
                if (extraDeviceSettings) ExpressiveSettingsNavigationItem(
                    title = "Device battery settings", subtitle = "Check extra restrictions if updates are delayed",
                    onClick = ::openAppSettings, compact = true, shape = connectedPillShape(0, 2))
                ExpressiveSettingsNavigationItem(
                    title = "About background activity", subtitle = "Battery limits and feature settings",
                    onClick = { showHelp = true }, compact = true,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) },
                    shape = connectedPillShape(if (extraDeviceSettings) 1 else 0, if (extraDeviceSettings) 2 else 1))
            }
        }
        error?.let { message -> item { Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) } }
    }
    if (showHelp) SettingsBottomSheet("Background activity", "How Android handles updates", { showHelp = false }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            BackgroundHelp("Battery limits", "Allowing background activity asks Android to stop applying battery optimization to Cobalt. Other device restrictions may still delay updates.")
            BackgroundHelp("Feature settings", "This permission does not turn on reminders or Trakt sync. Enable each feature in its own settings.")
            BackgroundHelp("Delayed updates", "Some devices add their own battery limits. Review Cobalt’s background activity options in Android app settings if updates are delayed.")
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

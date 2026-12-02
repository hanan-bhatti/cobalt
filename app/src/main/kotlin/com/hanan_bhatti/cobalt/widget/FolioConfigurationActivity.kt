package com.hanan_bhatti.cobalt.widget

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.hanan_bhatti.cobalt.ui.screens.settings.FolioWidgetSettingsScreen
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel

/** Used by the launcher picker and its reconfigure action; cancellation never commits edits. */
class FolioConfigurationActivity : ComponentActivity() {
    private val viewModel: CobaltViewModel by viewModels()

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        if (getSharedPreferences("cobalt_settings", MODE_PRIVATE).getBoolean("hide_recents", false)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || info?.provider != ComponentName(this, FolioWidgetProvider::class.java)) { finish(); return }
        val paused = com.hanan_bhatti.cobalt.notes.StartupCrashGuard.shouldPause(this) || com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(this)
        setContent {
            val mode by viewModel.settingsRepository.themeMode.collectAsState()
            val dynamic by viewModel.settingsRepository.dynamicColor.collectAsState()
            val colorTheme by viewModel.settingsRepository.colorTheme.collectAsState()
            val dynamicVariant by viewModel.settingsRepository.dynamicColorVariant.collectAsState()
            val typography by viewModel.settingsRepository.typographyPrefs.collectAsState()
            val dark = when (mode) { "Dark" -> true; "Light" -> false; else -> isSystemInDarkTheme() }
            CobaltTheme(
                darkTheme = dark,
                dynamicColor = dynamic,
                colorTheme = colorTheme,
                dynamicColorVariant = dynamicVariant,
                typographyPrefs = typography,
            ) {
                if (paused) AlertDialog(onDismissRequest = { finish() }, title = { Text(stringResource(R.string.folio_configuration_activity_open_cobalt_first)) },
                    text = { Text(stringResource(R.string.folio_configuration_activity_finish_note_recovery_or_migration_in_cobalt_before_sett)) },
                    confirmButton = { TextButton(onClick = { finish() }) { Text(stringResource(R.string.common_close)) } })
                else FolioWidgetSettingsScreen(viewModel, onNavigateBack = { finish() }, configurationId = id, onConfigured = {
                    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); finish()
                })
            }
        }
    }
}

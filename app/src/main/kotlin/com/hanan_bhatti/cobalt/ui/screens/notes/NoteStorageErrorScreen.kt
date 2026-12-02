package com.hanan_bhatti.cobalt.ui.screens.notes

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.NoteMigrationManager
import com.hanan_bhatti.cobalt.notes.NoteMigrationManager.Phase
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.composable
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.notes.NoteBackSurface
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageNotice
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem

@Composable
fun NoteStorageErrorScreen(onRetry: () -> Unit, onRecovery: () -> Unit, onBack: () -> Unit) {
    NoteBackSurface(enabled = true, onBack = onBack) {
        NoteSettingsPage(stringResource(R.string.note_migration_storage), stringResource(R.string.note_migration_recovery), onBack) {
            item { NoteStorageNotice(stringResource(R.string.note_migration_error), stringResource(R.string.note_migration_error_body)) }
            item {
                Button(onClick = onRetry, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bounceClick()) { Text(stringResource(R.string.note_migration_screen_try_again)) }
            }
            item {
                ExpressiveSettingsNavigationItem(title = stringResource(com.hanan_bhatti.cobalt.R.string.note_migration_screen_title_note_recovery), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.note_migration_screen_subtitle_read_or_export_your_saved_notes), onClick = onRecovery)
            }
        }
    }
}

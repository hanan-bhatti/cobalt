package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.*
import com.hanan_bhatti.cobalt.util.FeedbackSeverity
import com.hanan_bhatti.cobalt.util.UserFeedbackMessage
import kotlinx.coroutines.*

internal val LocalStorageFeedback = compositionLocalOf<(UserFeedbackMessage) -> Unit> { {} }

internal fun inferStorageFeedbackSeverity(message: String): FeedbackSeverity = when {
    message.contains("couldn’t", ignoreCase = true) ||
        message.contains("couldn't", ignoreCase = true) ||
        message.contains("failed", ignoreCase = true) ||
        message.contains("unavailable", ignoreCase = true) ||
        message.contains("error", ignoreCase = true) ||
        message.contains("canceled", ignoreCase = true) -> FeedbackSeverity.ERROR
    message.contains("in use", ignoreCase = true) ||
        message.contains("attention", ignoreCase = true) -> FeedbackSeverity.WARNING
    message.contains("deleted", ignoreCase = true) ||
        message.contains("removed", ignoreCase = true) ||
        message.contains("cleared", ignoreCase = true) ||
        message.contains("freed", ignoreCase = true) ||
        message.contains("restored", ignoreCase = true) ||
        message.contains("recovered", ignoreCase = true) ||
        message.contains("exported", ignoreCase = true) ||
        message.contains("turned on", ignoreCase = true) ||
        message.contains("enabled", ignoreCase = true) ||
        message.contains("compacted", ignoreCase = true) ||
        message.contains("saved", ignoreCase = true) ||
        message.contains("updated", ignoreCase = true) ||
        message.contains("clean", ignoreCase = true) -> FeedbackSeverity.SUCCESS
    else -> FeedbackSeverity.INFO
}

internal fun ((UserFeedbackMessage) -> Unit).showMessage(
    message: String,
    severity: FeedbackSeverity = inferStorageFeedbackSeverity(message),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMs: Long = 4000L
) {
    this(
        UserFeedbackMessage(
            id = System.nanoTime(),
            message = message,
            severity = severity,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMs = durationMs
        )
    )
}

/** One storage hub with focused actions; the existing settings shell owns theme and predictive back. */

@Composable
internal fun StorageMessage(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun StorageActionCard(
    title: String,
    amount: String?,
    description: String
) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            Text(amount ?: "0 B", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


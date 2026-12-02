/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 */

package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.ui.res.stringResource
import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UnavailableMediaPlaceholder(
    modifier: Modifier = Modifier,
    message: String? = null,
    compactMessage: String? = null
) {
    BoxWithConstraints(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        val isCompact = maxHeight < 110.dp || maxWidth < 160.dp
        val isUltraCompact = maxHeight < 70.dp

        val padding = if (isUltraCompact) 4.dp else if (isCompact) 8.dp else 16.dp
        val iconSize = if (isUltraCompact) 18.dp else if (isCompact) 24.dp else 36.dp
        val spacerHeight = if (isUltraCompact) 2.dp else if (isCompact) 4.dp else 8.dp
        val labelStyle = when {
            isUltraCompact -> MaterialTheme.typography.labelSmall
            isCompact -> MaterialTheme.typography.labelMedium
            else -> MaterialTheme.typography.bodySmall
        }
        val maxLines = if (isUltraCompact) 1 else if (isCompact) 2 else 3

        val textToDisplay = when {
            isCompact -> compactMessage ?: androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.media_unavailable_compact)
            else -> message ?: androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.media_unavailable_saved_location)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!isCompact && !isUltraCompact) {
                ExpressiveEmptyStateBadge(
                    iconRes = R.drawable.ic_custom_media_unavailable,
                    polygon = MaterialShapes.Cookie9Sided,
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    iconTint = MaterialTheme.colorScheme.error,
                    badgeSize = 68.dp,
                    iconSize = 30.dp,
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_media_unavailable),
                    contentDescription = stringResource(R.string.unavailable_media_placeholder_a11y_media_unavailable),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                    modifier = Modifier.size(iconSize)
                )
            }
            Spacer(modifier = Modifier.height(spacerHeight))
            Text(
                text = textToDisplay,
                style = labelStyle.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                ),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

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

package com.hanan_bhatti.cobalt.ui.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.getLayoutDirectionForText

/**
 * Stops adding characters once [maxLength] is reached while allowing edits that shorten
 * an existing over-limit value and clamping pastes that start below [maxLength].
 */
fun clampWithCharLimit(current: String, incoming: String, maxLength: Int): String {
    if (incoming.length <= maxLength) return incoming
    if (incoming.length <= current.length) return incoming
    if (current.length >= maxLength) return current
    return incoming.take(maxLength)
}

/**
 * Resolves input [LayoutDirection] from [text] content when non-blank, falling back to ambient direction.
 */
@Composable
fun resolveInputLayoutDirection(text: String): LayoutDirection {
    return if (text.any { !it.isWhitespace() }) {
        getLayoutDirectionForText(text)
    } else {
        LocalLayoutDirection.current
    }
}

/**
 * Small subscript counter ("current/max") aligned to the extreme writing end of [text]:
 * physical left for RTL text and physical right for LTR text.
 */
@Composable
fun CharacterLimitSubscript(
    text: String,
    maxLength: Int,
    modifier: Modifier = Modifier,
    topPadding: Dp = 3.dp
) {
    val currentLength = text.length
    if (currentLength <= 0) return

    val isRtl = resolveInputLayoutDirection(text) == LayoutDirection.Rtl
    val isAtLimit = currentLength == maxLength
    val isOverLimit = currentLength > maxLength
    val color = when {
        isOverLimit -> MaterialTheme.colorScheme.error
        isAtLimit -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topPadding),
        contentAlignment = if (isRtl) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight
    ) {
        Text(
            text = stringResource(R.string.capture_title_character_count, currentLength, maxLength),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isOverLimit || isAtLimit) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = color,
            maxLines = 1
        )
    }
}

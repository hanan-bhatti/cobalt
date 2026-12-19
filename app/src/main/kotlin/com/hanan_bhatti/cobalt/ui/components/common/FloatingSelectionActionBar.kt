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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import dev.chrisbanes.haze.HazeState

/**
 * Single action rendered either inline or inside the overflow popup of [FloatingSelectionActionBar].
 */
data class SelectionBarAction(
    val label: String,
    @param:DrawableRes val iconRes: Int,
    val onClick: () -> Unit,
    val tint: Color? = null,
    val selected: Boolean = false,
    val isDestructive: Boolean = false,
    val showDividerBefore: Boolean = false,
    val testTag: String? = null,
)

/**
 * Reusable blurred floating pill for multi-select bulk actions.
 * Keeps 2-3 primary actions visible with long-press tooltips and moves the rest into a
 * [CobaltOriginPopupMenu] anchored above the overflow button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingSelectionActionBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    primaryActions: List<SelectionBarAction>,
    modifier: Modifier = Modifier,
    overflowActions: List<SelectionBarAction> = emptyList(),
    hazeState: HazeState? = null,
    clearSelectionLabel: String = stringResource(R.string.home_screen_a11y_clear_selection),
    moreActionsLabel: String = "More actions",
) {
    val pillShape = remember { RoundedCornerShape(32.dp) }
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled()
    val blurSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    var showOverflowMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomEnd,
    ) {
        Row(
            modifier = Modifier
                .cobaltBlurSurface(
                    hazeState = hazeState,
                    shape = pillShape,
                    role = CobaltBlurSurfaceRole.FLOATING_PILL,
                    surfaceColor = blurSurfaceColor,
                    settings = blurSettings,
                    enabled = useBlur,
                )
                .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = pillShape,
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            SelectionIconWithTooltip(
                label = clearSelectionLabel,
                iconRes = R.drawable.ic_custom_close,
                tint = MaterialTheme.colorScheme.onSurface,
                iconSize = 18.dp,
                onClick = onClearSelection,
                testTag = "clear_selection_button",
            )

            Text(
                text = selectedCount.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 6.dp),
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )

            primaryActions.forEach { action ->
                val resolvedTint = action.tint ?: when {
                    action.isDestructive -> MaterialTheme.colorScheme.error
                    action.selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
                SelectionIconWithTooltip(
                    label = action.label,
                    iconRes = action.iconRes,
                    tint = resolvedTint,
                    onClick = action.onClick,
                    testTag = action.testTag,
                )
            }

            if (overflowActions.isNotEmpty()) {
                SelectionIconWithTooltip(
                    label = moreActionsLabel,
                    iconRes = R.drawable.ic_custom_more_vert,
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { showOverflowMenu = true },
                    testTag = "selection_more_actions_button",
                )
            }
        }

        if (overflowActions.isNotEmpty()) {
            CobaltOriginPopupMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { showOverflowMenu = false },
                alignment = Alignment.BottomEnd,
                transformOrigin = TransformOrigin(1f, 1f),
                hazeState = hazeState,
                blurSettings = blurSettings,
                useBlur = useBlur,
                verticalOffset = (-60).dp,
                width = 220.dp,
            ) {
                overflowActions.forEach { action ->
                    if (action.showDividerBefore) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                    val resolvedAccent = action.tint ?: when {
                        action.isDestructive -> MaterialTheme.colorScheme.error
                        action.selected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    CobaltCleanMenuItem(
                        label = action.label,
                        iconRes = action.iconRes,
                        accentColor = resolvedAccent,
                        selected = action.selected,
                        isDestructive = action.isDestructive,
                        onClick = {
                            showOverflowMenu = false
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionIconWithTooltip(
    label: String,
    @DrawableRes iconRes: Int,
    tint: Color,
    onClick: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
    testTag: String? = null,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                shape = RoundedCornerShape(10.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        state = rememberTooltipState(),
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(40.dp)
                .bounceClick()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

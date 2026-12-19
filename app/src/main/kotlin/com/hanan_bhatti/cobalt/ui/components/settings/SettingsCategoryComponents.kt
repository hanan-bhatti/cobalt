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

package com.hanan_bhatti.cobalt.ui.components.settings

import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.AppFeatureFlags
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent

/**
 * Settings Categories representing distinct configuration areas in Cobalt.
 * Inspired by PixelPlayer's Material 3 Expressive category architecture.
 */
enum class SettingsCategory(
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int,
    val iconRes: Int
) {
    APPEARANCE(
        titleRes = R.string.profile_category_appearance,
        subtitleRes = R.string.profile_settings_subtitle_themes_dynamic_wallpaper_palette_and_frosted_blur,
        iconRes = R.drawable.ic_settings_appearance
    ),
    ORGANIZATION(
        titleRes = R.string.profile_category_organization,
        subtitleRes = R.string.profile_settings_subtitle_folder_ranking_adaptive_suggestions_and_activity_heatm,
        iconRes = R.drawable.ic_custom_organization
    ),
    REMINDERS(
        titleRes = R.string.profile_category_reminders,
        subtitleRes = R.string.profile_settings_subtitle_self_learning_resurfacing_for_neglected_notes_and_fold,
        iconRes = R.drawable.ic_custom_reminder
    ),
    INTELLIGENCE(
        titleRes = R.string.profile_category_intelligence,
        subtitleRes = R.string.profile_settings_subtitle_providers_text_capture_and_voice_notes,
        iconRes = R.drawable.ic_custom_ai_brain
    ),
    FLOATING_DOCK(
        titleRes = R.string.profile_category_floating_dock,
        subtitleRes = R.string.profile_settings_subtitle_screen_edge_handle_instant_ocr_trigger_and_physics,
        iconRes = R.drawable.ic_settings_floating_dock
    ),
    WIDGETS(
        titleRes = R.string.profile_category_widgets,
        subtitleRes = R.string.profile_settings_subtitle_preview_personalize_and_place_your_collections,
        iconRes = R.drawable.ic_settings_widgets
    ),
    STORAGE_RECOVERY(
        titleRes = R.string.profile_category_storage_recovery,
        subtitleRes = R.string.profile_settings_subtitle_saved_notes_draft_recovery_trash_saved_history_and_cac,
        iconRes = R.drawable.ic_custom_storage
    ),
    DATA_MIGRATION(
        titleRes = R.string.profile_category_data_migration,
        subtitleRes = R.string.profile_settings_subtitle_note_storage_update_and_verification_results,
        iconRes = R.drawable.ic_custom_sync
    ),
    WEB_COMPANION(
        titleRes = R.string.profile_category_web_companion,
        subtitleRes = R.string.profile_settings_subtitle_local_browser_access_rotating_pin_lan_sync,
        iconRes = R.drawable.ic_custom_globe
    ),
    SYSTEM_HEALTH(
        titleRes = R.string.profile_category_system_health,
        subtitleRes = R.string.profile_settings_subtitle_battery_settings_and_background_updates,
        iconRes = R.drawable.ic_settings_system_health
    ),
    SECURITY(
        titleRes = R.string.security_settings_title,
        subtitleRes = R.string.security_settings_subtitle,
        iconRes = R.drawable.ic_custom_shield_tick
    )
}

/**
 * Dual-tone color mapping for Category avatar badges matching PixelPlayer's style.
 * Uses high-contrast, vibrant, and theme-harmonized pairs for pristine clarity in both Light and Dark themes.
 */
fun getSettingsCategoryColors(category: SettingsCategory, isDark: Boolean): Pair<Color, Color> {
    val accent = when (category) {
        SettingsCategory.APPEARANCE -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.APPEARANCE
        SettingsCategory.ORGANIZATION -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.NOTES_FOLDERS
        SettingsCategory.REMINDERS -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.REMINDERS
        SettingsCategory.INTELLIGENCE -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.AI_MODELS
        SettingsCategory.FLOATING_DOCK -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.SIDE_DOCK
        SettingsCategory.WIDGETS -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.WIDGETS
        SettingsCategory.STORAGE_RECOVERY -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.STORAGE
        SettingsCategory.DATA_MIGRATION -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.IMPORT_EXPORT
        SettingsCategory.WEB_COMPANION -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.WEB_COMPANION
        SettingsCategory.SYSTEM_HEALTH -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.BACKGROUND_ACTIVITY
        SettingsCategory.SECURITY -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.APPEARANCE
    }
    return accent.colors(isDark).let { it.container to it.icon }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun SettingsCategory.badgePolygon() = when (this) {
    SettingsCategory.APPEARANCE -> MaterialShapes.Flower
    SettingsCategory.ORGANIZATION -> MaterialShapes.Cookie4Sided
    SettingsCategory.REMINDERS -> MaterialShapes.Sunny
    SettingsCategory.INTELLIGENCE -> MaterialShapes.SoftBurst
    SettingsCategory.FLOATING_DOCK -> MaterialShapes.Pill
    SettingsCategory.WIDGETS -> MaterialShapes.Cookie7Sided
    SettingsCategory.STORAGE_RECOVERY -> MaterialShapes.Clover4Leaf
    SettingsCategory.DATA_MIGRATION -> MaterialShapes.Slanted
    SettingsCategory.WEB_COMPANION -> MaterialShapes.Gem
    SettingsCategory.SYSTEM_HEALTH -> MaterialShapes.Cookie12Sided
    SettingsCategory.SECURITY -> MaterialShapes.Clover4Leaf
}

/**
 * 88dp Category Card with 56dp dual-tone expressive shape avatar, title, subtitle, and chevron.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCategoryItem(
    category: SettingsCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = remember(category, isDark) { getSettingsCategoryColors(category, isDark) }
    val badgeShape = category.badgePolygon().toShape()

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .height(88.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(badgeShape)
                    .background(colors.first)
            ) {
                Icon(
                    painter = painterResource(id = category.iconRes),
                    contentDescription = null,
                    tint = colors.second,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(category.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(category.subtitleRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

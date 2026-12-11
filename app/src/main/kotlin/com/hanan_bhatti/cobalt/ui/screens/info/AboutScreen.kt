/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.hanan_bhatti.cobalt.ui.screens.info

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.AppVersionBadge
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onNavigateToLicenses: () -> Unit,
    onNavigateToFeedback: () -> Unit,
    isDeveloperModeUnlocked: Boolean = false,
    onUnlockDeveloperMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    var mascotTaps by remember { mutableIntStateOf(0) }
    var versionTaps by remember { mutableIntStateOf(0) }
    val isEasterEggActive = mascotTaps >= 5
    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }

    val tiltX by animateFloatAsState(
        targetValue = targetTiltX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "mascotTiltX"
    )
    val tiltY by animateFloatAsState(
        targetValue = targetTiltY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "mascotTiltY"
    )
    val mascotScale by animateFloatAsState(
        targetValue = if (mascotTaps % 2 == 1) 1.04f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "mascotScale"
    )

    val koboldWhispers = remember {
        listOf(
            "Zero cloud. Zero trackers.",
            "Guarding your links & notes locally.",
            "100% yours under AGPL-3.0.",
            "Built for fast capture, not bloat."
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.about_screen_about_cobalt),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.about_screen_universal_local_archive),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_back),
                            contentDescription = stringResource(R.string.common_back),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { uriHandler.openUri("https://github.com/hanan-bhatti/cobalt") }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_github),
                            contentDescription = stringResource(R.string.about_screen_a11y_github_repository),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Interactive Hero Mascot Stage & Identity
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color(0xFF0E1012),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(212.dp)
                        .graphicsLayer {
                            rotationX = tiltX
                            rotationY = tiltY
                            scaleX = mascotScale
                            scaleY = mascotScale
                            cameraDistance = 14f * density
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    targetTiltX = 0f
                                    targetTiltY = 0f
                                },
                                onDragCancel = {
                                    targetTiltX = 0f
                                    targetTiltY = 0f
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                targetTiltY = (targetTiltY + dragAmount.x * 0.08f).coerceIn(-12f, 12f)
                                targetTiltX = (targetTiltX - dragAmount.y * 0.08f).coerceIn(-10f, 10f)
                            }
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            mascotTaps++
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x881D2D5E),
                                        Color(0x221D2D5E),
                                        Color(0x000E1012)
                                    ),
                                    radius = 380f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_kobold_mascot),
                            contentDescription = stringResource(R.string.about_screen_cobalt),
                            modifier = Modifier.size(164.dp)
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = mascotTaps > 0,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp)
                        ) {
                            val line = koboldWhispers[(mascotTaps - 1) % koboldWhispers.size]
                            Surface(
                                shape = CircleShape,
                                color = Color(0xDD1D2D5E),
                                border = BorderStroke(1.dp, Color(0x886B8EFF))
                            ) {
                                AnimatedContent(
                                    targetState = line,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                    label = "koboldWhisper"
                                ) { text ->
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFD6E0FF),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.about_screen_cobalt),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )

                Text(
                    text = stringResource(R.string.about_screen_a_universal_capture_tool_and_private_knowledge_archive),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // Version & Badges Row (tap version badge to copy build diagnostics)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                if (!isDeveloperModeUnlocked) {
                                    versionTaps++
                                    if (versionTaps >= 7) {
                                        onUnlockDeveloperMode()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        Toast.makeText(context, "Developer Options unlocked in Settings", Toast.LENGTH_SHORT).show()
                                    } else if (versionTaps >= 4) {
                                        val remaining = 7 - versionTaps
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        Toast.makeText(context, "$remaining more taps to unlock Developer Options", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val diag = "Cobalt v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
                                        scope.launch {
                                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Cobalt build info", diag)))
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        Toast.makeText(context, "Copied build info", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    val diag = "Cobalt v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
                                    scope.launch {
                                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Cobalt build info", diag)))
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    Toast.makeText(context, "Developer Options unlocked · Copied build info", Toast.LENGTH_SHORT).show()
                                }
                            }
                    ) {
                        AppVersionBadge()
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = stringResource(R.string.about_screen_agpl_3_0),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.about_offline_first_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.about_screen_zero_trackers),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isEasterEggActive,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_heart),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.about_screen_made_with_love_for_personal_knowledge_freedom),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // 2. Core Pillars Cards
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupLabel(stringResource(R.string.about_screen_section_what_makes_cobalt_different))

                ExpressiveSettingsGroup {
                    AboutFeatureRow(
                        title = stringResource(R.string.about_screen_title_local_first_privacy),
                        subtitle = stringResource(R.string.about_screen_subtitle_notes_media_and_database_records_remain_strictly_on_yo),
                        icon = R.drawable.ic_custom_privacy,
                        tint = MaterialTheme.colorScheme.primary,
                        shape = connectedPillShape(0, 3)
                    )
                    AboutFeatureRow(
                        title = stringResource(R.string.about_screen_title_universal_capture),
                        subtitle = stringResource(R.string.about_screen_subtitle_fast_capture_for_raw_thoughts_markdown_notes_code_snip),
                        icon = R.drawable.ic_custom_sparkle,
                        tint = MaterialTheme.colorScheme.secondary,
                        shape = connectedPillShape(1, 3)
                    )
                    AboutFeatureRow(
                        title = stringResource(R.string.about_screen_title_zero_knowledge_protection),
                        subtitle = stringResource(R.string.about_screen_subtitle_state_of_the_art_encrypted_backups_protected_by_your_p),
                        icon = R.drawable.ic_custom_lock,
                        tint = MaterialTheme.colorScheme.tertiary,
                        shape = connectedPillShape(2, 3)
                    )
                }
            }

            // 3. Creator / Philosophy Pinned-Note Card
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupLabel(stringResource(R.string.about_screen_section_the_story))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.about_screen_why_cobalt_was_built),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.about_screen_crafted_by_hanan_bhatti),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = stringResource(R.string.about_screen_creator_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }

            // 4. Community & Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupLabel(stringResource(R.string.about_screen_section_links_software))

                ExpressiveSettingsGroup {
                    ExpressiveSettingsActionItem(
                        title = stringResource(R.string.about_screen_title_source_code_on_github),
                        actionLabel = stringResource(R.string.settings_action_open),
                        actionIcon = R.drawable.ic_custom_link_external,
                        subtitle = stringResource(R.string.about_screen_subtitle_github_com_hanan_bhatti_cobalt_star_or_fork),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_github) },
                        onClick = { uriHandler.openUri("https://github.com/hanan-bhatti/cobalt") },
                        shape = connectedPillShape(0, 3),
                        compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.about_screen_title_send_feedback_report_issues),
                        subtitle = stringResource(R.string.about_screen_subtitle_share_ideas_suggest_features_or_file_bug_reports),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_feedback) },
                        onClick = onNavigateToFeedback,
                        shape = connectedPillShape(1, 3),
                        compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.about_screen_title_open_source_licenses),
                        subtitle = stringResource(R.string.about_screen_subtitle_bundled_fonts_jetpack_libraries_and_assets),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_terms) },
                        onClick = onNavigateToLicenses,
                        shape = connectedPillShape(2, 3),
                        compact = true
                    )
                }
            }

            // 5. Legal & Service Attribution
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.about_screen_cobalt_uses_trakt_and_the_tmdb_api_for_metadata_but_is),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.about_screen_built_with_jetpack_compose_cobalt_2026),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AboutFeatureRow(
    title: String,
    subtitle: String,
    icon: Int,
    tint: Color,
    shape: androidx.compose.ui.graphics.Shape
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(tint.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

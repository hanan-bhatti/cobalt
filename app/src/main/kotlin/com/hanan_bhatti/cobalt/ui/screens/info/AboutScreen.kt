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

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.AppVersionManager
import com.hanan_bhatti.cobalt.ui.components.common.AppVersionBadge
import com.hanan_bhatti.cobalt.ui.components.common.CobaltWelcomeIllustration
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onNavigateToLicenses: () -> Unit,
    onNavigateToFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    var easterEggClicks by remember { mutableIntStateOf(0) }
    val isEasterEggActive = easterEggClicks >= 5

    val logoScale by animateFloatAsState(
        targetValue = if (easterEggClicks % 2 == 1) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "logoScale"
    )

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
            // 1. Hero Illustration & Identity
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .scale(logoScale)
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) { easterEggClicks++ },
                    contentAlignment = Alignment.Center
                ) {
                    CobaltWelcomeIllustration()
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

                // Version & Badges Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppVersionBadge()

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
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_section_what_makes_cobalt_different))

                ExpressiveSettingsGroup {
                    AboutFeatureRow(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_title_local_first_privacy),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_subtitle_notes_media_and_database_records_remain_strictly_on_yo),
                        icon = R.drawable.ic_custom_privacy,
                        tint = MaterialTheme.colorScheme.primary,
                        shape = connectedPillShape(0, 3)
                    )
                    AboutFeatureRow(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_title_universal_capture),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_subtitle_fast_capture_for_raw_thoughts_markdown_notes_code_snip),
                        icon = R.drawable.ic_custom_sparkle,
                        tint = MaterialTheme.colorScheme.secondary,
                        shape = connectedPillShape(1, 3)
                    )
                    AboutFeatureRow(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_title_zero_knowledge_protection),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_subtitle_state_of_the_art_encrypted_backups_protected_by_your_p),
                        icon = R.drawable.ic_custom_lock,
                        tint = MaterialTheme.colorScheme.tertiary,
                        shape = connectedPillShape(2, 3)
                    )
                }
            }

            // 3. Creator / Philosophy Card
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_section_the_story))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_heart),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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

            // 4. Community & Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_section_links_software))

                ExpressiveSettingsGroup {
                    ExpressiveSettingsActionItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_title_source_code_on_github),
                        actionLabel = stringResource(R.string.settings_action_open),
                        actionIcon = R.drawable.ic_custom_link_external,
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_subtitle_github_com_hanan_bhatti_cobalt_star_or_fork),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_github) },
                        onClick = { uriHandler.openUri("https://github.com/hanan-bhatti/cobalt") },
                        shape = connectedPillShape(0, 3),
                        compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_title_send_feedback_report_issues),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_subtitle_share_ideas_suggest_features_or_file_bug_reports),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_feedback) },
                        onClick = onNavigateToFeedback,
                        shape = connectedPillShape(1, 3),
                        compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_title_open_source_licenses),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.about_screen_subtitle_bundled_fonts_jetpack_libraries_and_assets),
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

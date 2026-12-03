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

package com.hanan_bhatti.cobalt.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.util.lerp
import coil3.request.ImageRequest
import coil3.request.transformations
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.shape.CircleShape
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import com.hanan_bhatti.cobalt.util.isRtlText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.crossfade
import com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedHeroAnchor
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedTitleAnchor
import com.hanan_bhatti.cobalt.ui.components.common.maybeSkipToLookaheadSize
import java.text.SimpleDateFormat
import java.util.Date
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.ui.components.media.hasTraktIdentity
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.theme.*
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import com.hanan_bhatti.cobalt.media.getStreamingWatchUrl
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.media.BottomBlurFadeTransformation
import com.hanan_bhatti.cobalt.ui.components.media.FullscreenTrailerDialog
import com.hanan_bhatti.cobalt.ui.components.media.HeroTrailerBackground
import com.hanan_bhatti.cobalt.ui.components.media.MediaActionStrip
import com.hanan_bhatti.cobalt.ui.components.media.MediaMoreInfoContent
import com.hanan_bhatti.cobalt.ui.components.media.MediaRatingsRow
import com.hanan_bhatti.cobalt.ui.components.media.TraktProgressControls
import com.hanan_bhatti.cobalt.ui.components.media.UserRatingExpressiveSheet
import com.hanan_bhatti.cobalt.ui.components.media.WatchStatusExpressiveSheet
import com.hanan_bhatti.cobalt.ui.components.media.YouTubeTrailerPlayer

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MediaDetailSection(
    item: SavedItem,
    viewModel: CobaltViewModel,
    modifier: Modifier = Modifier,
    onWatchStatusChanged: ((String) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    edgeToEdgeHero: Boolean = false,
    scrollOffsetProvider: () -> Int = { 0 }
) {
    var showPosterZoom by remember { mutableStateOf(false) }
    var posterOriginBounds by remember { mutableStateOf<Rect?>(null) }
    var showMoreInfoSheet by remember { mutableStateOf(false) }
    var showFullscreenTrailer by remember { mutableStateOf(false) }
    var showStatusSheet by remember { mutableStateOf(false) }
    var showRatingSheet by remember { mutableStateOf(false) }
    var mediaActionBusy by remember(item.id) { mutableStateOf(false) }
    var isTrailerMuted by remember(item.id) { mutableStateOf(true) }
    var isTrailerPlaying by remember(item.id) { mutableStateOf(false) }
    var showTrailerLayer by remember(item.id) { mutableStateOf(false) }
    var isTrailerAvailable by remember(item.id) { mutableStateOf(!item.trailerUrl.isNullOrBlank()) }
    LaunchedEffect(isTrailerPlaying) {
        if (isTrailerPlaying) {
            kotlinx.coroutines.delay(2200)
            showTrailerLayer = true
        } else {
            showTrailerLayer = false
        }
    }
    val trailerAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (showTrailerLayer) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 450),
        label = "heroTrailerAlpha"
    )
    val context = LocalContext.current
    val blurSettings = LocalCobaltBlurSettings.current
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val useBlur = com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled(blurSettings) && !forceDisableBlur
    val isTransitionSettled = animatedVisibilityScope?.transition?.currentState == EnterExitState.Visible || animatedVisibilityScope == null
    val heroHazeState = remember { HazeState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(item.id) {
        viewModel.enrichMediaItem(item, saveToDb = onWatchStatusChanged == null)
    }

    val formattedMediaType = remember(item.mediaType) {
        when (item.mediaType?.lowercase()) {
            "movie" -> "Movie"
            "tv", "tv show", "tv_show" -> "TV Show"
            "anime" -> "Anime"
            else -> item.mediaType?.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            } ?: "Media"
        }
    }

    val posterPath = remember(item) { item.getBestImagePath() ?: item.thumbnailPath }
    val backdropImage = remember(item) { item.backdropUrl?.takeIf { it.isNotBlank() } ?: posterPath }
    val thumbCacheKey = remember(item.id) { TransitionCoordinator.getThumbCacheKey(item.id) }
    val formattedDate = remember(item.timestamp) {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        sdf.format(Date(item.timestamp))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // EDGE-TO-EDGE HERO TRAILER / BACKDROP HEADER WITH TITLE & INFO OVERLAY
        val heroModifier = if (edgeToEdgeHero) {
            Modifier
                .fillMaxWidth()
                .height(380.dp)
                .clipToBounds()
                .background(MaterialTheme.colorScheme.surfaceVariant)
        } else {
            Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        }
        val bgColor = MaterialTheme.colorScheme.background
        val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current

        Box(
            modifier = Modifier
                .maybeSharedHeroAnchor(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    key = "media_backdrop_${item.id}",
                    clipShape = if (edgeToEdgeHero) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(24.dp),
                    zIndexInOverlay = 2.0f,
                    enabled = edgeToEdgeHero && !backdropImage.isNullOrBlank()
                )
                .then(heroModifier)
                .maybeSkipToLookaheadSize(sharedTransitionScope)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (edgeToEdgeHero) {
                            val sy = scrollOffsetProvider()
                            translationY = (sy * 0.38f).coerceAtLeast(0f)
                            val overscroll = (-sy).coerceAtLeast(0)
                            val scale = 1f + (overscroll / 900f).coerceIn(0f, 0.12f)
                            scaleX = scale
                            scaleY = scale
                        }
                    }
                    .then(if (useBlur) Modifier.hazeSource(state = heroHazeState) else Modifier)
            ) {
                if (!backdropImage.isNullOrBlank()) {
                    val blurTransformation = remember(useBlur, blurSettings.blurRadiusDp) {
                        if (useBlur) BottomBlurFadeTransformation(0.60f, 0.88f, blurSettings.blurRadiusDp) else null
                    }
                    val backdropRequest = remember(context, backdropImage, blurTransformation) {
                        ImageRequest.Builder(context)
                            .data(backdropImage)
                            .apply {
                                if (blurTransformation != null) transformations(blurTransformation)
                            }
                            .build()
                    }
                    AsyncImage(
                        model = backdropRequest,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_movie),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }

                if (edgeToEdgeHero && isTransitionSettled && !item.trailerUrl.isNullOrBlank()) {
                    com.hanan_bhatti.cobalt.ui.components.media.HeroTrailerBackground(
                        trailerUrl = item.trailerUrl,
                        isMuted = isTrailerMuted,
                        onPlayingChanged = { isTrailerPlaying = it },
                        onAvailableChanged = { isTrailerAvailable = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = trailerAlpha }
                    )
                }
            }

            // Top subtle scrim for status bar & floating TopAppBar readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Bottom progressive blur band using app Compose blur settings + gradient melting into background
            val bottomBlurModifier = if (useBlur) {
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.36f)
                    .align(Alignment.BottomCenter)
                    .cobaltHazeEffect(
                        hazeState = heroHazeState,
                        surfaceColor = bgColor,
                        settings = blurSettings,
                        tintAlphaOverride = (blurSettings.tintStrength * 0.45f).coerceIn(0.05f, 0.25f),
                        applyEdgeMask = true,
                        progressiveVertical = true
                    )
            } else {
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.36f)
                    .align(Alignment.BottomCenter)
            }
            Box(modifier = bottomBlurModifier)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (edgeToEdgeHero) {
                                listOf(
                                    Color.Transparent,
                                    bgColor.copy(alpha = if (isDark) 0.16f else 0.22f),
                                    bgColor.copy(alpha = if (isDark) 0.74f else 0.86f),
                                    bgColor
                                )
                            } else {
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.70f),
                                    Color.Black.copy(alpha = 0.92f)
                                )
                            }
                        )
                    )
            )

            val showMuteToggle = edgeToEdgeHero && !item.trailerUrl.isNullOrBlank() && (isTrailerPlaying || isTrailerAvailable)
            val useAnchoredHeroPoster = edgeToEdgeHero

            // Overlay Content at the bottom of the hero
            val badgeBg = if (edgeToEdgeHero && !isDark) {
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f)
            } else {
                Color.Black.copy(alpha = 0.65f)
            }
            val badgeFg = if (edgeToEdgeHero && !isDark) {
                MaterialTheme.colorScheme.onSurface
            } else {
                Color.White
            }
            val heroTitleColor = if (edgeToEdgeHero) MaterialTheme.colorScheme.onBackground else Color.White
            val heroSubtitleColor = if (edgeToEdgeHero) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.80f)
            val heroMetaParts = remember(item.genres, item.watchStatus) {
                buildList {
                    if (item.genres.isNotEmpty()) add(item.genres.take(3).joinToString(" · "))
                    if (!item.watchStatus.isNullOrBlank()) add(item.watchStatus)
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(
                        start = if (edgeToEdgeHero) 24.dp else 16.dp,
                        end = if (showMuteToggle) 72.dp else if (edgeToEdgeHero) 24.dp else 16.dp,
                        top = 16.dp,
                        bottom = 16.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (useAnchoredHeroPoster) {
                    Box(
                        modifier = Modifier
                            .maybeSharedHeroAnchor(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                key = "media_${item.id}",
                                clipShape = RoundedCornerShape(14.dp),
                                zIndexInOverlay = 2.6f,
                                enabled = !posterPath.isNullOrBlank()
                            )
                            .width(92.dp)
                            .aspectRatio(0.68f)
                            .onGloballyPositioned { coords ->
                                posterOriginBounds = coords.boundsInWindow()
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (!posterPath.isNullOrBlank()) showPosterZoom = true
                            }
                    ) {
                        if (!posterPath.isNullOrBlank()) {
                            val posterRequest = remember(context, posterPath, thumbCacheKey) {
                                ImageRequest.Builder(context)
                                    .data(posterPath)
                                    .apply {
                                        if (!thumbCacheKey.isNullOrBlank()) placeholderMemoryCacheKey(thumbCacheKey)
                                    }
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = posterRequest,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_movie),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(28.dp).align(Alignment.Center)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Badges Row (Media Type, Release Year, Star Rating)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg,
                            contentColor = badgeFg
                        ) {
                            Text(
                                text = formattedMediaType.uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        if (!item.releaseYear.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = item.releaseYear,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (item.rating != null && item.rating > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeBg
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("★", color = com.hanan_bhatti.cobalt.ui.theme.StarGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = String.format(Locale.US, "%.1f", item.rating),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeFg
                                    )
                                }
                            }
                        }
                    }

                    // Main Title Overlay
                    val isTitleRtl = remember(item.title) { isRtlText(item.title) }
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isTitleRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = item.title,
                            modifier = Modifier
                                .maybeSharedTitleAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "title_${item.id}",
                                    zIndexInOverlay = 2.7f
                                )
                                .fillMaxWidth(),
                            textAlign = if (isTitleRtl) TextAlign.Right else TextAlign.Left,
                            style = (if (useAnchoredHeroPoster) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium).copy(
                                textDirection = androidx.compose.ui.text.style.TextDirection.Content
                            ),
                            fontWeight = FontWeight.Bold,
                            color = heroTitleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (heroMetaParts.isNotEmpty()) {
                        Text(
                            text = heroMetaParts.joinToString("  •  "),
                            style = MaterialTheme.typography.labelMedium,
                            color = heroSubtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (useAnchoredHeroPoster) {
                        Text(
                            text = stringResource(R.string.screening_explain_saved_date, formattedDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = heroSubtitleColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (showMuteToggle) {
                Surface(
                    onClick = { isTrailerMuted = !isTrailerMuted },
                    shape = CircleShape,
                    color = if (isDark) Color.Black.copy(alpha = 0.50f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    contentColor = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isDark) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 24.dp, bottom = 18.dp)
                        .size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                id = if (isTrailerMuted) R.drawable.ic_custom_volume_muted else R.drawable.ic_custom_volume_on
                            ),
                            contentDescription = if (isTrailerMuted) "Unmute trailer" else "Mute trailer",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (edgeToEdgeHero) Modifier.padding(horizontal = 24.dp) else Modifier),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
        if (!edgeToEdgeHero) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .aspectRatio(0.7f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            if (!posterPath.isNullOrBlank()) showPosterZoom = true
                        }
                ) {
                    if (!posterPath.isNullOrBlank()) {
                        AsyncImage(
                            model = posterPath,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_movie),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp).align(Alignment.Center)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val currentStatus = item.watchStatus ?: "Plan to Watch"
                    val (statusIconRes, statusBgColor, statusContentColor) = when (currentStatus.lowercase()) {
                        "watching" -> Triple(R.drawable.ic_custom_eye, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        "completed" -> Triple(R.drawable.ic_custom_check, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        "dropped" -> Triple(R.drawable.ic_custom_close, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        else -> Triple(R.drawable.ic_custom_star, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusBgColor,
                        contentColor = statusContentColor
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = statusIconRes),
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = statusContentColor
                            )
                            Text(
                                text = com.hanan_bhatti.cobalt.media.mediaStatusLabel(context, currentStatus, item.mediaType),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusContentColor
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.screening_explain_saved_date, formattedDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
        }

        val isTraktItem = onWatchStatusChanged == null && item.hasTraktIdentity()
        val traktConnected by remember(context) {
            com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager.getInstance(context).isConnected
        }.collectAsState()

        fun runTraktAction(action: suspend () -> Result<Unit>) {
            if (mediaActionBusy) return
            mediaActionBusy = true
            coroutineScope.launch {
                try {
                    action().getOrThrow()
                    viewModel.showToast(
                        context.getString(
                            if (traktConnected) R.string.trakt_controls_saved_queued
                            else R.string.trakt_controls_saved_local
                        )
                    )
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    viewModel.showToast(context.getString(R.string.trakt_controls_save_failed))
                } finally {
                    mediaActionBusy = false
                }
            }
        }

        com.hanan_bhatti.cobalt.ui.components.media.MediaActionStrip(
            item = item,
            busy = mediaActionBusy,
            showWatchlistToggle = isTraktItem,
            onOpenStatusSheet = { showStatusSheet = true },
            onOpenRatingSheet = { showRatingSheet = true },
            onToggleWatchlist = {
                if (isTraktItem) {
                    runTraktAction {
                        com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine.toggleWatchlist(
                            context,
                            item,
                            !item.inWatchlist
                        )
                    }
                }
            }
        )

        com.hanan_bhatti.cobalt.ui.components.media.MediaRatingsRow(item.showProgress)

        if (onWatchStatusChanged == null) {
            com.hanan_bhatti.cobalt.ui.components.media.TraktProgressControls(item)
        }

        if (showStatusSheet) {
            com.hanan_bhatti.cobalt.ui.components.media.WatchStatusExpressiveSheet(
                currentStatus = item.watchStatus,
                mediaType = item.mediaType,
                inWatchlist = item.inWatchlist,
                showWatchlistAction = isTraktItem,
                onSelectStatus = { status ->
                    if (isTraktItem) {
                        runTraktAction {
                            com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine.setWatchStatus(context, item, status)
                        }
                    } else if (onWatchStatusChanged != null) {
                        onWatchStatusChanged(status)
                    } else {
                        viewModel.updateSavedItem(item.copy(watchStatus = status))
                        viewModel.showToast(
                            context.getString(
                                R.string.media_status_updated,
                                com.hanan_bhatti.cobalt.media.mediaStatusLabel(context, status, item.mediaType)
                            )
                        )
                    }
                },
                onToggleWatchlist = {
                    if (isTraktItem) {
                        runTraktAction {
                            com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine.toggleWatchlist(
                                context,
                                item,
                                !item.inWatchlist
                            )
                        }
                    }
                },
                onDismiss = { showStatusSheet = false }
            )
        }

        if (showRatingSheet) {
            com.hanan_bhatti.cobalt.ui.components.media.UserRatingExpressiveSheet(
                currentRating = item.userRating,
                onCommitRating = { score ->
                    if (isTraktItem) {
                        runTraktAction {
                            com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine.rateItem(context, item, score)
                        }
                    } else {
                        viewModel.updateSavedItem(item.copy(userRating = score.takeIf { it > 0 }))
                        viewModel.showToast(context.getString(R.string.trakt_controls_saved_local))
                    }
                },
                onDismiss = { showRatingSheet = false }
            )
        }

        item.mediaFacts?.let { facts ->
            val details = listOfNotNull(facts.episodeCount?.let { "$it episodes" }, facts.chapterCount?.let { "$it chapters" },
                facts.volumeCount?.let { "$it volumes" }, facts.publicationStatus)
            if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // GENRES SECTION
        if (item.genres.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.media_detail_screen_genres),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item.genres.forEach { genre ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // WHERE TO WATCH SECTION
        // Provider logos remain untinted; show prices only when supplied, never infer them.
        val providers = item.richWatchProviders.ifEmpty { item.watchProviders.map { com.hanan_bhatti.cobalt.data.model.MediaWatchProvider(it) } }
            .distinctBy { Triple(it.name, it.type, it.url) }
        if (providers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.media_detail_screen_where_to_watch),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(providers, key = { "${it.name}_${it.type}_${it.url}" }) { provider ->
                        val url = provider.url?.takeIf { Uri.parse(it).scheme == "https" } ?: getStreamingWatchUrl(provider.name, item.title)
                        val typeLabel = when (provider.type) {
                            "Stream" -> stringResource(R.string.media_provider_stream)
                            "Buy" -> stringResource(R.string.media_provider_buy)
                            "Rent" -> stringResource(R.string.media_provider_rent)
                            "ADS Stream" -> stringResource(R.string.media_provider_ads)
                            else -> provider.type
                        }
                        val subtitle = listOfNotNull(
                            typeLabel.takeIf { it.isNotBlank() },
                            provider.price?.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")

                        Surface(
                            onClick = { com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(context, url) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!provider.logoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = provider.logoUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_play),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = provider.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_link_external),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // SYNOPSIS / OVERVIEW SECTION
        val cleanSynopsis = item.extractedText?.takeIf { it.isNotBlank() }
            ?: item.content.takeIf { !it.startsWith("http://") && !it.startsWith("https://") }
            ?: ""

        if (!item.tagline.isNullOrBlank() || cleanSynopsis.isNotBlank()) {
            var synopsisExpanded by remember(item.id) { mutableStateOf(false) }
            val isLongSynopsis = cleanSynopsis.length > 220

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.media_detail_screen_synopsis),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (!item.tagline.isNullOrBlank()) {
                    Text(
                        text = "“${item.tagline}”",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (cleanSynopsis.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .then(
                                if (isLongSynopsis && !synopsisExpanded) {
                                    Modifier.heightIn(max = 104.dp).clipToBounds()
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        MarkdownText(
                            markdown = cleanSynopsis,
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (isLongSynopsis) {
                        TextButton(
                            onClick = { synopsisExpanded = !synopsisExpanded },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (synopsisExpanded) "Show less" else "Read more",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        val hasMoreInfo = item.mediaFacts != null || item.showProgress != null || item.traktId != null || item.tmdbId != null || item.imdbId != null ||
            item.tagline?.isNotBlank() == true || item.runtime != null || item.budget != null || item.revenue != null || item.status != null || item.productionCompanies.isNotEmpty()
        val hasSourceUrl = item.content.startsWith("http://") || item.content.startsWith("https://")

        if (hasMoreInfo || hasSourceUrl) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasMoreInfo) {
                    Surface(
                        onClick = { showMoreInfoSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = stringResource(R.string.media_detail_screen_view_more_info),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (hasSourceUrl) {
                    Surface(
                        onClick = { com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(context, item.content) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            if (item.traktId != null && item.traktId > 0) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_trakt),
                                    contentDescription = null,
                                    tint = Color(0xFFED1C24),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.media_detail_screen_view_on_trakt_tv),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_link_external),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.media_detail_screen_open_source_link),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // TRAILER VIDEO PLAYER SECTION
        if (!item.trailerUrl.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_play),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.media_detail_screen_trailer),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Surface(
                        onClick = { showFullscreenTrailer = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_fullscreen),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Fullscreen",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                YouTubeTrailerPlayer(trailerUrl = item.trailerUrl)
            }
        }
        }
    }

    if (showFullscreenTrailer && !item.trailerUrl.isNullOrBlank()) {
        com.hanan_bhatti.cobalt.ui.components.media.FullscreenTrailerDialog(
            trailerUrl = item.trailerUrl,
            onDismiss = { showFullscreenTrailer = false }
        )
    }

    // ORIGIN-BASED POSTER EXPAND & COLLAPSE DIALOG
    if (showPosterZoom && !posterPath.isNullOrBlank()) {
        OriginPosterZoomDialog(
            posterPath = posterPath,
            title = item.title,
            originBounds = posterOriginBounds,
            onDismiss = { showPosterZoom = false }
        )
    }

    // MORE INFO BOTTOM SHEET
    if (showMoreInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreInfoSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            com.hanan_bhatti.cobalt.ui.components.media.MediaMoreInfoContent(item)
        }
    }
}

@Composable
private fun OriginPosterZoomDialog(
    posterPath: String,
    title: String,
    originBounds: Rect?,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 420f))
    }

    fun triggerClose() {
        if (closing) return
        closing = true
        coroutineScope.launch {
            scale = 1f
            offset = Offset.Zero
            progress.animateTo(0f, spring(dampingRatio = 0.90f, stiffness = 480f))
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { triggerClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { triggerClose() }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f * progress.value.coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {
                    if (scale <= 1.01f) triggerClose()
                }
        ) {
            val fullW = with(density) { maxWidth.toPx() }
            val fullH = with(density) { maxHeight.toPx() }
            val t = progress.value.coerceIn(0f, 1f)

            val startRect = originBounds ?: Rect(
                left = fullW * 0.25f,
                top = fullH * 0.25f,
                right = fullW * 0.75f,
                bottom = fullH * 0.75f
            )
            val curLeft = lerp(startRect.left, 0f, t)
            val curTop = lerp(startRect.top, 0f, t)
            val curWidth = lerp(startRect.width.coerceAtLeast(1f), fullW, t)
            val curHeight = lerp(startRect.height.coerceAtLeast(1f), fullH, t)
            val curCorner = with(density) { lerp(14f, 0f, t).dp }

            Box(
                modifier = Modifier
                    .offset {
                        androidx.compose.ui.unit.IntOffset(
                            curLeft.toInt(),
                            curTop.toInt()
                        )
                    }
                    .size(
                        width = with(density) { curWidth.toDp() },
                        height = with(density) { curHeight.toDp() }
                    )
                    .clip(RoundedCornerShape(curCorner))
            ) {
                AsyncImage(
                    model = posterPath,
                    contentDescription = title,
                    contentScale = if (t < 0.85f) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(t > 0.95f) {
                            if (t <= 0.95f) return@pointerInput
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                if (newScale > 1f) {
                                    val maxOffset = (newScale - 1f) * 300f
                                    val newOffset = offset + pan
                                    offset = Offset(
                                        x = newOffset.x.coerceIn(-maxOffset, maxOffset),
                                        y = newOffset.y.coerceIn(-maxOffset, maxOffset)
                                    )
                                } else {
                                    offset = Offset.Zero
                                }
                                scale = newScale
                            }
                        }
                        .pointerInput(t > 0.95f) {
                            if (t <= 0.95f) return@pointerInput
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                },
                                onTap = {
                                    if (scale <= 1.01f) triggerClose()
                                }
                            )
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            Surface(
                onClick = { triggerClose() },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f * t),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(40.dp)
                    .graphicsLayer { alpha = t }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.common_close),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}


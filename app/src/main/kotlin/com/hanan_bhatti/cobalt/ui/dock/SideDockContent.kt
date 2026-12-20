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

package com.hanan_bhatti.cobalt.ui.dock

import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import android.content.ClipData
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.displayTitle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.foundation.isSystemInDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import com.hanan_bhatti.cobalt.ui.theme.SuccessGreen
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.data.remote.MediaSearchResultItem
import com.hanan_bhatti.cobalt.media.toSavedMedia
import com.hanan_bhatti.cobalt.data.repository.CobaltRepository
import com.hanan_bhatti.cobalt.ui.components.markdown.parseMarkdown
import com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher
import com.hanan_bhatti.cobalt.widget.WidgetUpdater
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.hanan_bhatti.cobalt.links.LinkFeedbackMessages
import com.hanan_bhatti.cobalt.links.LinkRulesConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.sideDockActionColors
import com.hanan_bhatti.cobalt.ui.components.common.sideDockActionShape
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer
import com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder
import com.hanan_bhatti.cobalt.util.ClipboardUrlHelper

private enum class SideDockMode {
    MAIN,
    HUB,
    DETAIL
}

private enum class DockInputMode {
    NOTE,
    LINK
}

@Immutable
internal data class DockGlassColors(
    val cardContainer: Color,
    val inputContainer: Color,
    val badgeContainer: Color,
    val floatingPillContainer: Color,
    val border: BorderStroke,
    val badgeBorder: BorderStroke,
    val primaryText: Color = Color.Unspecified,
    val secondaryText: Color = Color.Unspecified
)

internal fun ensureReadableDockTextColor(
    preferred: Color,
    overlaySurface: Color,
    backdropHint: Color,
    minContrast: Double = 4.5
): Color {
    val compositedArgb = androidx.core.graphics.ColorUtils.compositeColors(
        overlaySurface.toArgb(),
        backdropHint.toArgb()
    )
    if (androidx.core.graphics.ColorUtils.calculateContrast(preferred.toArgb(), compositedArgb) >= minContrast) {
        return preferred
    }
    val darkCandidate = Color(0xFF141619)
    val lightCandidate = Color(0xFFF7F6F2)
    val darkRatio = androidx.core.graphics.ColorUtils.calculateContrast(darkCandidate.toArgb(), compositedArgb)
    val lightRatio = androidx.core.graphics.ColorUtils.calculateContrast(lightCandidate.toArgb(), compositedArgb)
    return if (lightRatio >= darkRatio) lightCandidate else darkCandidate
}

@Composable
internal fun rememberDockGlassColors(useBlur: Boolean): DockGlassColors {
    val scheme = MaterialTheme.colorScheme
    val blur = com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings.current
    val cardAlpha = if (useBlur) ((0.38f + blur.tintStrength * 0.42f) * blur.effectAlpha).coerceIn(0.38f, 0.82f) else 1f
    val inputAlpha = if (useBlur) ((0.42f + blur.tintStrength * 0.42f) * blur.effectAlpha).coerceIn(0.40f, 0.86f) else 1f
    val badgeAlpha = if (useBlur) ((0.72f + blur.tintStrength * 0.22f) * (0.5f + 0.5f * blur.effectAlpha)).coerceIn(0.65f, 0.95f) else 1f
    val pillAlpha = if (useBlur) ((0.52f + blur.tintStrength * 0.38f) * blur.effectAlpha).coerceIn(0.48f, 0.90f) else 1f
    val borderMix = if (useBlur) (0.26f + blur.vibrancy * 0.45f).coerceIn(0.20f, 0.75f) else 0f
    val borderColor = lerp(scheme.outlineVariant, Color.White, borderMix).copy(alpha = if (useBlur) 0.36f else 0.45f)
    val baseCard = if (blur.vibrancy > 0.01f && useBlur) {
        lerp(scheme.surfaceContainerLow, scheme.surfaceContainerHighest, blur.vibrancy * 0.35f)
    } else {
        scheme.surfaceContainerLow
    }
    val cardContainer = baseCard.copy(alpha = cardAlpha)
    val primaryText = if (useBlur) {
        ensureReadableDockTextColor(scheme.onSurface, cardContainer, scheme.surface, minContrast = 4.5)
    } else {
        scheme.onSurface
    }
    val secondaryText = if (useBlur) {
        ensureReadableDockTextColor(scheme.onSurfaceVariant, cardContainer, scheme.surface, minContrast = 4.5)
    } else {
        scheme.onSurfaceVariant
    }
    return DockGlassColors(
        cardContainer = cardContainer,
        inputContainer = scheme.surfaceContainerHigh.copy(alpha = inputAlpha),
        badgeContainer = scheme.primaryContainer.copy(alpha = badgeAlpha),
        floatingPillContainer = scheme.surfaceContainerHighest.copy(alpha = pillAlpha),
        border = BorderStroke(0.75.dp, borderColor),
        badgeBorder = BorderStroke(0.75.dp, scheme.primary.copy(alpha = if (useBlur) 0.32f else 0.25f)),
        primaryText = primaryText,
        secondaryText = secondaryText
    )
}

data class SideDockGestureRelease(
    val id: Long,
    val target: Float,
    val velocity: Float
)

/** Fixed-size overlay content; the shared morph surface animates its graphics layer. */
@Composable
fun SideDockContent(
    side: String,
    yPercent: Float,
    handleCenterYDp: Float? = null,
    handleHeightDp: Int = 100,
    handleThicknessDp: Int = 6,
    handleOpacity: Float = 0.7f,
    animPreset: String = "Smooth",
    animStiffness: Float = 340f,
    animDamping: Float = 0.72f,
    useBlur: Boolean = false,
    blurRadius: Int = 25,
    blurOpacity: Float = 0.30f,
    repository: CobaltRepository,
    recentItemsFlow: StateFlow<List<SavedItem>>? = null,
    allFolderEntitiesFlow: StateFlow<List<CustomFolderEntity>>? = null,
    allItemsFlow: StateFlow<List<SavedItem>>? = null,
    dataReadyFlow: StateFlow<Boolean>? = null,
    onRegisterDismiss: ((() -> Unit) -> Unit)? = null,
    onProgressChanged: (Float) -> Unit = {},
    externalGestureProgressFlow: StateFlow<Float?>? = null,
    externalGestureReleaseFlow: StateFlow<SideDockGestureRelease?>? = null,
    onClose: () -> Unit,
    onCloseFinished: () -> Unit,
    onLaunchOcr: () -> Unit,
    onCaptureScreenshot: () -> Unit = {},
    onCaptureScreenRecord: () -> Unit = {},
    onCaptureAudio: () -> Unit = {},
    onLaunchLink: () -> Unit = {},
    onOpenMainApp: (itemId: String?, destination: String?) -> Unit = { _, _ -> },
    standaloneCardWindow: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()

    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isRightSide = side == "Right"

    val perfProfile = com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile.current
    val effectiveAnimPreset = when (perfProfile.motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> "Instant"
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> "Snappy"
        else -> animPreset
    }
    val physics = remember(effectiveAnimPreset, animStiffness, animDamping) {
        sideDockPhysics(effectiveAnimPreset, animStiffness, animDamping)
    }
    val enterSpec = remember(physics) { physics.openingSpec() }
    val exitSpec = remember(physics) { physics.closingSpec() }

    val animProgress = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    fun dismissDock(onDone: () -> Unit = {}) {
        if (isDismissing) return
        isDismissing = true
        keyboardController?.hide()
        coroutineScope.launch {
            animProgress.animateTo(0f, animationSpec = exitSpec)
            onDone()
            onCloseFinished()
        }
    }

    var currentMode by remember { mutableStateOf(SideDockMode.MAIN) }
    var selectedItemForDetail by remember { mutableStateOf<SavedItem?>(null) }
    var dockInputMode by remember { mutableStateOf(DockInputMode.NOTE) }
    var noteText by remember { mutableStateOf("") }
    var linkText by remember { mutableStateOf("") }
    var pendingDockNote by remember { mutableStateOf<String?>(null) }
    var dockSaving by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }

    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    // Predictive back handler for Detail Mode -> return to Main Mode
    PredictiveBackHandler(enabled = currentMode == SideDockMode.DETAIL) { progress ->
        try {
            progress.collect { /* detail predictive progress */ }
            currentMode = SideDockMode.MAIN
            selectedItemForDetail = null
        } catch (_: CancellationException) {
        }
    }

    // Predictive back handler for Hub Mode -> return to Main Mode
    PredictiveBackHandler(enabled = currentMode == SideDockMode.HUB) { progress ->
        try {
            progress.collect { /* hub predictive progress */ }
            currentMode = SideDockMode.MAIN
        } catch (_: CancellationException) {
        }
    }

    // Predictive back handler for Main Mode -> fluid gesture dismiss
    PredictiveBackHandler(enabled = currentMode == SideDockMode.MAIN && !isDismissing) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackProgress = backEvent.progress
            }
            predictiveBackProgress = 0f
            dismissDock()
        } catch (e: CancellationException) {
            Animatable(predictiveBackProgress).animateTo(
                0f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f)
            ) {
                predictiveBackProgress = value
            }
            predictiveBackProgress = 0f
        }
    }

    // Clipboard helper for link mode (read ONCE to avoid repeated Android 12+ clipboard toasts)
    var clipboardText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try {
            val entry = clipboard.getClipEntry()
            val text = entry?.clipData?.let { data ->
                if (data.itemCount > 0) data.getItemAt(0).text?.toString().orEmpty() else ""
            } ?: ""
            clipboardText = text
        } catch (_: Exception) {
            clipboardText = ""
        }
    }
    val clipboardUrl = remember(clipboardText) {
        com.hanan_bhatti.cobalt.util.ClipboardUrlHelper.parseUrl(clipboardText)
    }
    val clipboardDomain = remember(clipboardUrl) {
        clipboardUrl?.let { com.hanan_bhatti.cobalt.util.ClipboardUrlHelper.extractDomain(it) } ?: ""
    }
    val hasClipboardUrl = clipboardUrl != null

    // Pre-warmed service StateFlows avoid flashing "No recent items yet" on dock open.
    val recentInitial = remember {
        CobaltRepository.cachedRecentDockItems
            ?: CobaltRepository.cachedItems
                ?.sortedByDescending { it.timestamp }
                ?.take(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.DOCK_RECENT_ITEMS)
            ?: emptyList()
    }
    var dockFlowLoaded by remember {
        mutableStateOf(CobaltRepository.cachedRecentDockItems != null || CobaltRepository.cachedItems != null)
    }
    val serviceDataReady by dataReadyFlow?.collectAsState() ?: remember { mutableStateOf(dockFlowLoaded) }
    val recentItems by (recentItemsFlow?.collectAsState()
        ?: remember(repository) { repository.getRecentDockItemsFlow() }.collectAsState(initial = recentInitial))
    val allFolderEntities by (allFolderEntitiesFlow?.collectAsState()
        ?: remember(repository) { repository.getAllFolderEntitiesFlow() }.collectAsState(
            initial = CobaltRepository.cachedFolderEntities ?: emptyList()
        ))
    val allItems by (allItemsFlow?.collectAsState()
        ?: remember(repository) { repository.getAllItemsFlow() }.collectAsState(
            initial = CobaltRepository.cachedItems ?: emptyList()
        ))
    LaunchedEffect(recentItemsFlow, repository) {
        if (recentItemsFlow == null && !dockFlowLoaded) {
            repository.getRecentDockItemsFlow().collect { dockFlowLoaded = true }
        }
    }
    val isDockDataReady = serviceDataReady || dockFlowLoaded || recentItems.isNotEmpty()

    // Geometry & Dynamic Morphing Bounds
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val cardGeometry = sideDockCardGeometry(configuration.screenHeightDp, isLandscape)
    val cardWidth = cardGeometry.widthDp.dp
    val cardHeight = cardGeometry.heightDp.dp

    // Dynamically compensate for any ComposeView window screen top offset (e.g. status bar insets)
    val view = LocalView.current
    val density = LocalDensity.current.density
    var viewOffsetY by remember { mutableIntStateOf(0) }
    DisposableEffect(view) {
        val listener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val loc = IntArray(2)
            view.getLocationOnScreen(loc)
            viewOffsetY = loc[1]
        }
        view.addOnLayoutChangeListener(listener)
        val initialLoc = IntArray(2)
        view.getLocationOnScreen(initialLoc)
        viewOffsetY = initialLoc[1]
        onDispose {
            view.removeOnLayoutChangeListener(listener)
        }
    }

    // Exact handle center Y: measured directly from the physical handle View on screen,
    // converted into local Compose window coordinates
    val rawCenterYDp = handleCenterYDp ?: (screenHeight.value * yPercent)
    val placement = sideDockPlacement(screenHeight.value, cardGeometry, rawCenterYDp, isLandscape)
    val effectiveTop = placement.topDp.dp
    val isTopDock = placement.isTopDock

    // Animated morph parameters
    val progressCallback by rememberUpdatedState(onProgressChanged)
    LaunchedEffect(animProgress) {
        snapshotFlow { animProgress.value }.collect { progressCallback(it) }
    }

    val externalProgress by (externalGestureProgressFlow?.collectAsState() ?: remember { mutableStateOf<Float?>(null) })
    val externalRelease by (externalGestureReleaseFlow?.collectAsState() ?: remember { mutableStateOf<SideDockGestureRelease?>(null) })

    LaunchedEffect(externalProgress) {
        val p = externalProgress
        if (p != null && !isDismissing) {
            animProgress.snapTo(p.coerceIn(0f, 1f))
        }
    }

    LaunchedEffect(externalRelease?.id) {
        val rel = externalRelease ?: return@LaunchedEffect
        if (rel.target >= 0.5f) {
            isDismissing = false
            animProgress.animateTo(1f, animationSpec = enterSpec, initialVelocity = rel.velocity)
        } else if (!isDismissing) {
            isDismissing = true
            keyboardController?.hide()
            animProgress.animateTo(0f, animationSpec = exitSpec, initialVelocity = rel.velocity)
            onCloseFinished()
        }
    }

    LaunchedEffect(Unit) {
        onRegisterDismiss?.invoke {
            dismissDock()
        }
        // Only auto-open if not driven by an active handle swipe gesture
        if (externalGestureProgressFlow?.value == null && externalGestureReleaseFlow?.value == null) {
            // Wait 1 frame for initial layout & GPU pipeline warm-up so the spring clock doesn't advance during setup
            withFrameNanos { }
            animProgress.animateTo(1f, animationSpec = enterSpec)
        }
    }

    val morph: () -> SideDockMorph = { sideDockMorph(
        progress = animProgress.value, card = cardGeometry,
        handleHeightDp = handleHeightDp, handleThicknessDp = handleThicknessDp, side = side,
        startOffsetYDp = placement.startOffsetYDp,
        predictiveBackProgress = predictiveBackProgress, isDismissing = isDismissing
    ) }
    val edgeMargin = 12.dp

    fun saveDockNote(content: String) {
        if (dockSaving || content.isEmpty()) return
        pendingDockNote = content
        dockSaving = true
        coroutineScope.launch {
            try {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    val title = content.take(200).lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(40) ?: "Quick Note"
                    repository.saveItem(SavedItem(title = title, content = content, type = SavedItemType.TEXT))
                }
                pendingDockNote = null
                noteText = ""
                WidgetUpdater.update(context)
                Toast.makeText(context, context.getString(R.string.feedback_note_saved), Toast.LENGTH_SHORT).show()
                keyboardController?.hide()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                Toast.makeText(context, context.getString(R.string.dock_note_save_failed), Toast.LENGTH_LONG).show()
            } finally { dockSaving = false }
        }
    }

    // Unified submit handler for Note and Link modes
    fun submitInput() {
        if (dockSaving) return
        if (dockInputMode == DockInputMode.LINK) {
            val rawUrl = linkText.trim()
            if (rawUrl.isBlank()) return

            dockSaving = true
            coroutineScope.launch {
                try {
                    val allItemsList = withContext(Dispatchers.IO) { repository.getAllItems() }
                    val evaluation = LinkRulesConfig.evaluate(rawUrl, allItemsList)
                    val cleanedUrl = evaluation.cleanedUrl.cleanUrl

                    val hostName = try {
                        java.net.URI(cleanedUrl).host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: cleanedUrl
                    } catch (_: Exception) {
                        cleanedUrl
                    }

                    val existing = withContext(Dispatchers.IO) {
                        repository.findExistingLink(cleanedUrl)
                            ?: evaluation.relatedItem?.takeIf { evaluation.type == LinkRulesConfig.LinkHierarchyType.EXACT_MATCH }
                    }

                    if (existing != null) {
                        if (!existing.isDeleted) {
                            // Duplicate prevention: never leak/open locked, hidden, or encrypted items in the overlay dock.
                            val isProtected = !com.hanan_bhatti.cobalt.data.repository.CobaltRepository
                                .filterVisibleForExternalSurfaces(context, listOf(existing)).isNotEmpty()
                            if (isProtected) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Already saved in your protected archive", Toast.LENGTH_SHORT).show()
                                    linkText = ""
                                    keyboardController?.hide()
                                }
                                return@launch
                            }
                            // Duplicate prevention: do not insert duplicate, show witty message, and open existing copy
                            val message = context.getString(LinkFeedbackMessages.resolveSaveMessage(evaluation, isTrashRecovery = false))
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                linkText = ""
                                keyboardController?.hide()
                                selectedItemForDetail = existing
                                currentMode = SideDockMode.DETAIL
                            }
                            return@launch
                        } else {
                            // Item was in Trash: restore it
                            val restored = withContext(Dispatchers.IO) {
                                repository.restoreDeletedItem(existing.id)
                                val updatedFolders = if ("Links" !in existing.folders) (existing.folders + "Links").distinct() else existing.folders
                                val itemToRestore = existing.copy(
                                    folders = updatedFolders,
                                    updatedAt = System.currentTimeMillis()
                                )
                                repository.saveItem(itemToRestore)
                            }
                            val message = context.getString(LinkFeedbackMessages.resolveSaveMessage(evaluation, isTrashRecovery = true))
                            withContext(Dispatchers.Main) {
                                WidgetUpdater.update(context)
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                linkText = ""
                                keyboardController?.hide()
                                selectedItemForDetail = restored
                                currentMode = SideDockMode.DETAIL
                            }
                            return@launch
                        }
                    }

                    // Save new link with tracking parameters stripped
                    val newItem = SavedItem(
                        title = hostName,
                        content = cleanedUrl,
                        type = SavedItemType.LINK,
                        folders = listOf("Links")
                    )
                    withContext(Dispatchers.IO) {
                        repository.saveItem(newItem)
                    }
                    WidgetUpdater.update(context)

                    val toastMessage = if (evaluation.type == LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS ||
                        evaluation.type == LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS) {
                        context.getString(LinkFeedbackMessages.resolveSaveMessage(evaluation))
                    } else {
                        context.getString(R.string.link_feedback_saved)
                    }

                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
                        linkText = ""
                        keyboardController?.hide()
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (e: Exception) {
                    com.hanan_bhatti.cobalt.util.SafeLogger.e("SideDock", "Could not save the link: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.dock_link_save_failed), Toast.LENGTH_LONG).show()
                    }
                } finally {
                    dockSaving = false
                }
            }
        } else {
            saveDockNote(pendingDockNote ?: noteText)
        }
    }

    Box(
        modifier = if (standaloneCardWindow) modifier.fillMaxSize() else modifier.fillMaxSize().imePadding()
    ) {
        if (!standaloneCardWindow) {
            // 1. Outside Touch Interceptor within dock window margins to dismiss
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black, alpha = morph().scrimAlpha) }
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        dismissDock()
                    }
            )
        }

        // 2. Hardware-accelerated Morphing SideDock Card
        SideDockMorphSurface(
            side = side,
            card = cardGeometry,
            morphState = morph,
            useBlur = useBlur,
            blurOpacity = blurOpacity,
            handleOpacity = handleOpacity,
            modifier = if (standaloneCardWindow) {
                Modifier.align(if (isRightSide) Alignment.TopEnd else Alignment.TopStart)
            } else {
                Modifier
                    .align(if (isRightSide) Alignment.TopEnd else Alignment.TopStart)
                    .padding(
                        start = if (!isRightSide) edgeMargin else 0.dp,
                        end = if (isRightSide) edgeMargin else 0.dp,
                        top = effectiveTop
                    )
            },
            interactionModifier = Modifier
                .pointerInput(isRightSide, cardGeometry.widthDp) {
                    val velocityTracker = VelocityTracker()
                    val dragRangePx = (cardGeometry.widthDp * density * 0.75f).coerceAtLeast(1f)
                    detectHorizontalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (isDismissing) return@detectHorizontalDragGestures
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val outwardDelta = if (isRightSide) dragAmount else -dragAmount
                            val nextProgress = (animProgress.value - (outwardDelta / dragRangePx)).coerceIn(0f, 1f)
                            coroutineScope.launch {
                                animProgress.snapTo(nextProgress)
                            }
                        },
                        onDragEnd = {
                            if (isDismissing) return@detectHorizontalDragGestures
                            val vx = velocityTracker.calculateVelocity().x
                            val outwardVel = if (isRightSide) vx else -vx
                            val progressVel = (-outwardVel / dragRangePx).coerceIn(-12f, 12f)
                            val shouldClose = animProgress.value < 0.72f || progressVel < -1.1f
                            coroutineScope.launch {
                                if (shouldClose) {
                                    isDismissing = true
                                    keyboardController?.hide()
                                    animProgress.animateTo(0f, animationSpec = exitSpec, initialVelocity = progressVel)
                                    onCloseFinished()
                                } else {
                                    animProgress.animateTo(1f, animationSpec = enterSpec, initialVelocity = progressVel)
                                }
                            }
                        },
                        onDragCancel = {
                            if (isDismissing) return@detectHorizontalDragGestures
                            coroutineScope.launch {
                                animProgress.animateTo(1f, animationSpec = enterSpec)
                            }
                        }
                    )
                },
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = if (isRightSide) Alignment.TopEnd else Alignment.TopStart
            ) {
                if (useBlur) {
                    // Delicate top glass specular sheen for frosted glass realism
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .graphicsLayer { alpha = animProgress.value.coerceIn(0f, 1f) }
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.05f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                // Fixed-dimension inner card content (reveals gracefully without awkward reflows)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val frame = morph()
                            alpha = frame.contentAlpha
                            translationX = frame.contentTranslationXDp.dp.toPx()
                        }
                ) {
                    val dockGlass = rememberDockGlassColors(useBlur)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        // ── MODULAR REUSABLE UI BLOCKS FOR REACHABILITY UX ──
                        val dockHeader = @Composable {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = dockGlass.badgeContainer,
                                    border = dockGlass.badgeBorder
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_sidedock),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.side_dock_content_cobalt_sidedock),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = dockGlass.inputContainer,
                                    border = dockGlass.border,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    IconButton(
                                        onClick = { dismissDock() },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_dock_close),
                                            contentDescription = stringResource(R.string.common_close),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        var showCapturePill by remember { mutableStateOf(false) }
                        val dockQuickActions = @Composable {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CapturePillMenu(
                                    visible = showCapturePill,
                                    useBlur = useBlur,
                                    onScreenshot = {
                                        showCapturePill = false
                                        dismissDock { onCaptureScreenshot() }
                                    },
                                    onScreenRecord = {
                                        showCapturePill = false
                                        dismissDock { onCaptureScreenRecord() }
                                    },
                                    onAudioRecord = {
                                        showCapturePill = false
                                        dismissDock { onCaptureAudio() }
                                    },
                                    onOcr = {
                                        showCapturePill = false
                                        dismissDock { onLaunchOcr() }
                                    },
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    QuickActionItem(
                                        actionIndex = 0,
                                        iconRes = R.drawable.ic_custom_capture,
                                        label = stringResource(R.string.dock_action_capture),
                                        isSelected = showCapturePill,
                                        useBlur = useBlur,
                                        onClick = {
                                            showCapturePill = !showCapturePill
                                        }
                                    )
                                QuickActionItem(
                                    actionIndex = 1,
                                    iconRes = R.drawable.ic_custom_text,
                                    label = stringResource(R.string.dock_action_note),
                                    isSelected = dockInputMode == DockInputMode.NOTE,
                                    useBlur = useBlur,
                                    onClick = {
                                        dockInputMode = DockInputMode.NOTE
                                        inputFocusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                )
                                QuickActionItem(
                                    actionIndex = 2,
                                    iconRes = R.drawable.ic_custom_link,
                                    label = stringResource(R.string.dock_action_link),
                                    isSelected = dockInputMode == DockInputMode.LINK,
                                    useBlur = useBlur,
                                    onClick = {
                                        dockInputMode = DockInputMode.LINK
                                        inputFocusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                )
                                QuickActionItem(
                                    actionIndex = 3,
                                    iconRes = R.drawable.ic_custom_movie,
                                    label = stringResource(R.string.dock_action_hub),
                                    isSelected = currentMode == SideDockMode.HUB,
                                    useBlur = useBlur,
                                    onClick = {
                                        currentMode = SideDockMode.HUB
                                    }
                                )
                                QuickActionItem(
                                    actionIndex = 4,
                                    iconRes = R.drawable.ic_nav_home_outline,
                                    label = stringResource(R.string.settings_home),
                                    isSelected = false,
                                    useBlur = useBlur,
                                    onClick = {
                                        dismissDock { onOpenMainApp(null, null) }
                                    }
                                )
                                }
                            }
                        }

                        val dockInputField = @Composable {
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(animationSpec = tween(150)),
                                    shape = RoundedCornerShape(14.dp),
                                    color = dockGlass.inputContainer,
                                    border = dockGlass.border
                                ) {
                                    val currentText = if (dockInputMode == DockInputMode.LINK) linkText else noteText
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Leading Mode Icon
                                            Icon(
                                                painter = painterResource(
                                                    id = if (dockInputMode == DockInputMode.LINK) R.drawable.ic_custom_link else R.drawable.ic_custom_text
                                                ),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(vertical = 2.dp)
                                            ) {
                                                if (currentText.isEmpty()) {
                                                    val clipboardValue = if (dockInputMode == DockInputMode.LINK) clipboardUrl.orEmpty() else clipboardText
                                                    val placeholderText = if (clipboardValue.isNotBlank()) {
                                                        stringResource(R.string.dock_paste_value, com.hanan_bhatti.cobalt.util.ItemTitleResolver.truncateSafely(
                                                            clipboardValue.take(160).replace(Regex("\\s+"), " ").trim(), 80))
                                                    } else if (dockInputMode == DockInputMode.LINK) stringResource(R.string.dock_paste_link) else stringResource(R.string.dock_write_note)
                                                    Text(
                                                        text = placeholderText,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                                        ),
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                }
                                                BasicTextField(
                                                    value = currentText,
                                                    enabled = !dockSaving && pendingDockNote == null,
                                                    onValueChange = { newText ->
                                                        if (com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(newText)) {
                                                            dockInputMode = DockInputMode.NOTE
                                                            pendingDockNote = newText
                                                            noteText = com.hanan_bhatti.cobalt.util.ItemTitleResolver.truncateSafely(newText, 512)
                                                        } else if (dockInputMode == DockInputMode.LINK) linkText = newText
                                                        else noteText = newText
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .focusRequester(inputFocusRequester),
                                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    singleLine = false,
                                                    minLines = 1,
                                                    maxLines = 3,
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = if (dockInputMode == DockInputMode.LINK) KeyboardType.Uri else KeyboardType.Text,
                                                        imeAction = if (dockInputMode == DockInputMode.LINK) ImeAction.Done else ImeAction.Default
                                                    ),
                                                    keyboardActions = KeyboardActions(
                                                        onDone = {
                                                            submitInput()
                                                        }
                                                    )
                                                )
                                            }

                                            if (currentText.isNotEmpty() || pendingDockNote != null) {
                                                IconButton(onClick = {
                                                    if (dockInputMode == DockInputMode.LINK) linkText = "" else { noteText = ""; pendingDockNote = null }
                                                }, enabled = !dockSaving, modifier = Modifier.size(24.dp)) {
                                                    Icon(painterResource(R.drawable.ic_dock_close), stringResource(R.string.dock_clear_input),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                                }
                                            } else if (if (dockInputMode == DockInputMode.LINK) hasClipboardUrl else clipboardText.isNotBlank()) {
                                                IconButton(onClick = {
                                                    if (dockInputMode == DockInputMode.LINK) linkText = clipboardUrl.orEmpty()
                                                    else if (com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(clipboardText)) {
                                                        pendingDockNote = clipboardText
                                                        noteText = com.hanan_bhatti.cobalt.util.ItemTitleResolver.truncateSafely(clipboardText, 512)
                                                    } else noteText = clipboardText
                                                    inputFocusRequester.requestFocus()
                                                }, enabled = !dockSaving, modifier = Modifier.size(24.dp)) {
                                                    Icon(painterResource(R.drawable.ic_custom_paste), stringResource(R.string.dock_paste_clipboard),
                                                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Spacer(Modifier.width(4.dp))

                                            // Send Button
                                            val isSendable = !dockSaving && (if (dockInputMode == DockInputMode.LINK) linkText.isNotBlank() else pendingDockNote != null || noteText.isNotEmpty())
                                            if (currentText.isNotBlank() || pendingDockNote != null) FilledIconButton(
                                                onClick = {
                                                    submitInput()
                                                },
                                                enabled = isSendable,
                                                modifier = Modifier.size(24.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                colors = IconButtonDefaults.filledIconButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary)
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_custom_send),
                                                    contentDescription = if (dockInputMode == DockInputMode.LINK) stringResource(R.string.dock_save_link) else stringResource(R.string.dock_save_note),
                                                    tint = if (isSendable) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        if (dockInputMode == DockInputMode.LINK && linkText.isNotBlank()) {
                                            val trimmed = linkText.trim()
                                            val inlineEval = remember(trimmed, allItems) {
                                                if (trimmed.isBlank()) null
                                                else LinkRulesConfig.evaluate(trimmed, allItems)
                                            }
                                            if (inlineEval != null && inlineEval.type != LinkRulesConfig.LinkHierarchyType.NONE) {
                                                val bannerNotice = when (inlineEval.type) {
                                                    LinkRulesConfig.LinkHierarchyType.EXACT_MATCH -> stringResource(R.string.dock_link_saved)
                                                    LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> stringResource(R.string.dock_link_child_saved)
                                                    LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> stringResource(R.string.dock_link_parent_saved)
                                                }
                                                if (bannerNotice.isNotEmpty()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                dockGlass.badgeContainer,
                                                                RoundedCornerShape(6.dp)
                                                            )
                                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_custom_link),
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = bannerNotice,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val dockRecentsSection: @Composable ColumnScope.() -> Unit = {
                            Text(
                                text = stringResource(R.string.side_dock_content_recents),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                            )

                            if (recentItems.isEmpty() && isDockDataReady) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.side_dock_content_no_recent_items_yet),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    )
                                }
                            } else if (recentItems.isEmpty()) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(recentItems, key = { it.id }) { item ->
                                        RecentItemRow(
                                            item = item,
                                            useBlur = useBlur,
                                            onClick = {
                                                selectedItemForDetail = item
                                                currentMode = SideDockMode.DETAIL
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        when (currentMode) {
                            SideDockMode.MAIN -> {
                                if (isTopDock) {
                                    // ═════════ TOP DOCK REACHABILITY: Quick Actions at Bottom ═════════
                                    dockHeader()
                                    Spacer(modifier = Modifier.height(8.dp))
                                    dockRecentsSection()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    dockInputField()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    dockQuickActions()
                                } else {
                                    // ═════════ BOTTOM DOCK REACHABILITY: Quick Actions at Top ═════════
                                    dockHeader()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    dockQuickActions()
                                    Spacer(modifier = Modifier.height(12.dp))
                                    dockInputField()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    dockRecentsSection()
                                }
                            }
                            SideDockMode.HUB -> {
                                // ════════════ MEDIA HUB SUBPAGE ════════════
                                MediaHubSubpageContent(
                                    repository = repository,
                                    isTopDock = isTopDock,
                                    useBlur = useBlur,
                                    onBack = { currentMode = SideDockMode.MAIN },
                                    onClose = { dismissDock() },
                                    onOpenFullHub = {
                                        dismissDock { onOpenMainApp(null, "media_hub") }
                                    },
                                    onOpenItemInApp = { mediaId ->
                                        dismissDock { onOpenMainApp(mediaId, "media_hub") }
                                    }
                                )
                            }
                            SideDockMode.DETAIL -> {
                                // ════════════ INLINE DETAIL VIEWER ════════════
                                selectedItemForDetail?.let { item ->
                                    DockItemDetailContent(
                                        item = item,
                                        customFolderEntities = allFolderEntities,
                                        isTopDock = isTopDock,
                                        useBlur = useBlur,
                                        onBack = {
                                            currentMode = SideDockMode.MAIN
                                            selectedItemForDetail = null
                                        },
                                        onClose = { dismissDock() },
                                        onOpenInApp = {
                                            dismissDock { onOpenMainApp(item.id, null) }
                                        },
                                        onOpenLink = { url ->
                                            dismissDock {
                                                CobaltCustomTabsLauncher.launch(context, url)
                                            }
                                        }
                                    )
                                } ?: run {
                                    currentMode = SideDockMode.MAIN
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionItem(
    actionIndex: Int,
    iconRes: Int,
    label: String,
    isSelected: Boolean = false,
    useBlur: Boolean = false,
    onClick: () -> Unit
) {
    val activeScale by animateFloatAsState(
        targetValue = if (isSelected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "quickActionScale"
    )
    val actionColors = com.hanan_bhatti.cobalt.ui.components.common.sideDockActionColors(
        index = actionIndex,
        isSelected = isSelected,
        useBlur = useBlur
    )
    val actionShape = com.hanan_bhatti.cobalt.ui.components.common.sideDockActionShape(actionIndex)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = activeScale
                    scaleY = activeScale
                },
            shape = actionShape,
            color = actionColors.container,
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 0.75.dp,
                color = actionColors.border
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = label,
                    tint = actionColors.content,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = actionColors.label
            )
        )
    }
}

private fun isRawUrlOrPath(text: String?): Boolean {
    if (text.isNullOrBlank()) return false
    val t = text.trim()
    return ItemTitleResolver.isInternalPathOrGeneratedName(t) ||
            t.startsWith("/") ||
            t.startsWith("file://") ||
            t.startsWith("content://") ||
            t.startsWith("https://firebasestorage.") ||
            t.startsWith("http://") ||
            t.startsWith("https://")
}

private fun getCleanItemTitle(item: SavedItem, context: android.content.Context? = null): String {
    return item.displayTitle(context)
}

private fun getCleanItemDescription(item: SavedItem): String {
    val raw = when (item.type) {
        SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO -> {
            // For images and videos, NEVER show raw file paths or storage URLs!
            // Only show clean extracted OCR text / transcription if available.
            item.extractedText?.trim().orEmpty()
        }
        SavedItemType.LINK -> {
            if (!item.linkDescription.isNullOrBlank() && !isRawUrlOrPath(item.linkDescription)) {
                item.linkDescription.trim()
            } else {
                try {
                    val uri = java.net.URI(item.content)
                    uri.host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: ""
                } catch (_: Exception) {
                    ""
                }
            }
        }
        SavedItemType.MEDIA -> {
            if (!item.content.isNullOrBlank() && !isRawUrlOrPath(item.content)) {
                item.content.trim()
            } else {
                ""
            }
        }
        SavedItemType.TEXT, SavedItemType.CODE -> {
            val cleanTitle = getCleanItemTitle(item)
            val lines = item.content.lines().filter { it.isNotBlank() }
            if (lines.size > 1 && cleanTitle == lines.first().trim()) {
                lines.drop(1).joinToString(" ").trim()
            } else if (item.content.trim() != cleanTitle) {
                item.content.trim()
            } else {
                ""
            }
        }
    }
    return ItemTitleResolver.getDisplaySafeDescription(raw, item.type)
}

@Composable
private fun dockItemTypeVisuals(type: SavedItemType): Pair<Int, Color> {
    return when (type) {
        SavedItemType.LINK -> R.drawable.ic_custom_link to CategoryLink
        SavedItemType.IMAGE -> R.drawable.ic_custom_image to CategoryImage
        SavedItemType.VIDEO -> R.drawable.ic_custom_video to CategoryVideo
        SavedItemType.AUDIO -> R.drawable.ic_custom_voice to MaterialTheme.colorScheme.primary
        SavedItemType.MEDIA -> R.drawable.ic_custom_movie to CategoryMedia
        SavedItemType.CODE -> R.drawable.ic_custom_code to CategoryCode
        else -> R.drawable.ic_custom_text to MaterialTheme.colorScheme.primary
    }
}

@Composable
private fun RecentItemRow(
    item: SavedItem,
    useBlur: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val (iconRes, iconTint) = dockItemTypeVisuals(item.type)
    val dockGlass = rememberDockGlassColors(useBlur)

    val thumbUrl = remember(item) { item.getBestImagePath() ?: item.linkImage }
    val displayTitle = remember(item) { getCleanItemTitle(item, context) }
    val displayDescription = remember(item) { getCleanItemDescription(item) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = dockGlass.cardContainer,
        border = dockGlass.border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!thumbUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(9.dp),
                    color = iconTint.copy(alpha = 0.15f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(9.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (displayDescription.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = displayDescription,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun formatTimestamp(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    val oneMinute = 60 * 1000L
    val oneHour = 60 * oneMinute
    val oneDay = 24 * oneHour

    return when {
        diff < oneMinute -> stringResource(R.string.dock_just_now)
        diff < oneHour -> stringResource(R.string.dock_minutes_ago, diff / oneMinute)
        diff < oneDay -> stringResource(R.string.dock_hours_ago, diff / oneHour)
        diff < 7 * oneDay -> stringResource(R.string.dock_days_ago, diff / oneDay)
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}

@Composable
private fun DockItemDetailContent(
    item: SavedItem,
    customFolderEntities: List<CustomFolderEntity> = emptyList(),
    isTopDock: Boolean,
    useBlur: Boolean = false,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenInApp: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    DockSelectionContextMenu {
        DockItemDetailBody(item, customFolderEntities, isTopDock, useBlur, onBack, onClose, onOpenInApp, onOpenLink)
    }
}

@Composable
private fun DockItemDetailBody(
    item: SavedItem,
    customFolderEntities: List<CustomFolderEntity> = emptyList(),
    isTopDock: Boolean,
    useBlur: Boolean = false,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenInApp: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val dockGlass = rememberDockGlassColors(useBlur)

    val (iconRes, iconTint) = dockItemTypeVisuals(item.type)

    val displayTitle = remember(item) { getCleanItemTitle(item, context) }
    val fallbackBody = item.preview.ifEmpty { item.content }
    val fallbackPreviewResult = remember(item.id, item.byteLength, fallbackBody) {
        DockNotePreviewResult(
            text = fallbackBody.take(DOCK_NOTE_PREVIEW_CHARACTERS),
            isTruncated = fallbackBody.length > DOCK_NOTE_PREVIEW_CHARACTERS || item.byteLength > DOCK_NOTE_PREVIEW_CHARACTERS
        )
    }
    val notePreviewResult by produceState(
        initialValue = fallbackPreviewResult,
        item.id, item.contentHash, item.updatedAt
    ) {
        if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) {
            try { value = loadDockNotePreview(context, item) }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { /* Retain the metadata preview if the body is unavailable. */ }
        }
    }
    val notePreview = notePreviewResult.text
    val isNoteTruncated = (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) && notePreviewResult.isTruncated

    val copyContent = {
        val textToCopy = when {
            item.type == SavedItemType.LINK -> item.content
            item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE -> notePreview
            !item.extractedText.isNullOrBlank() -> item.extractedText
            else -> item.content
        }
        coroutineScope.launch {
            val clipData = ClipData.newPlainText(if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) context.getString(R.string.dock_clip_note_preview) else context.getString(R.string.dock_clip_content), textToCopy)
            clipboard.setClipEntry(clipData.toClipEntry())
            Toast.makeText(context, if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) context.getString(R.string.dock_preview_copied) else context.getString(R.string.dock_copied), Toast.LENGTH_SHORT).show()
        }
    }

    val shareContent = {
        if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) {
            // Share complete Markdown through the main app; never share a preview as a full body.
            onOpenInApp()
            Toast.makeText(context, context.getString(R.string.dock_share_full_note), Toast.LENGTH_SHORT).show()
        } else {
        onClose()
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, if (item.type == SavedItemType.LINK) item.content else item.extractedText ?: item.content)
            type = "text/plain"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(sendIntent, context.getString(com.hanan_bhatti.cobalt.R.string.detail_screen_a11y_share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ════════════ HEADER (CLEAN & NON-DUPLICATED) ════════════
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = dockGlass.inputContainer,
                border = dockGlass.border,
                modifier = Modifier.size(28.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_back),
                        contentDescription = stringResource(R.string.common_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = if (useBlur) 0.18f else 0.15f),
                border = BorderStroke(0.75.dp, iconTint.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(item.type.labelResource),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = iconTint
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Surface(
                shape = CircleShape,
                color = dockGlass.inputContainer,
                border = dockGlass.border,
                modifier = Modifier.size(28.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_dock_close),
                        contentDescription = stringResource(R.string.common_close),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // The scroll viewport extends behind the pill; end padding keeps the final line reachable.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 62.dp)
            ) {
                // Title
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )

                // Metadata row
                Row(
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTimestamp(item.timestamp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    )
                    if (item.folders.isNotEmpty()) {
                        val folderName = item.folders.first()
                        val folderEntity = customFolderEntities.find { it.name.equals(folderName, ignoreCase = true) }
                        val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                        val resolvedColor = parseHexColor(folderEntity?.colorHex, defaultColor = MaterialTheme.colorScheme.primary, isDark = isDark)
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = resolvedColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, resolvedColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = getFolderIconRes(folderEntity?.iconName)),
                                    contentDescription = null,
                                    tint = resolvedColor,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = resolvedColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }

                // Adaptive content & media representation by item type:
                when (item.type) {
                    SavedItemType.AUDIO -> {
                        val audioSource = item.thumbnailPath?.takeIf { it.isNotBlank() } ?: item.content
                        if (item.isUnavailable || audioSource.isBlank()) {
                            com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer(
                                audioUri = audioSource,
                                isUnavailable = item.isUnavailable,
                                accentColor = iconTint,
                                containerColor = dockGlass.cardContainer,
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val transcriptText = item.extractedText?.takeIf { it.isNotBlank() }
                            ?: item.content.takeIf { it.isNotBlank() && !isRawUrlOrPath(it) }
                        if (!transcriptText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.dock_transcript),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = iconTint,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = dockGlass.cardContainer,
                                border = dockGlass.border,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = parseMarkdown(
                                            text = transcriptText.trim(),
                                            primaryColor = MaterialTheme.colorScheme.primary,
                                            onLinkClick = onOpenLink,
                                            codeFontFamily = LocalCobaltTypography.current.codeFontFamily
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                        val thumbUrl = item.getBestImagePath() ?: item.linkImage
                        if (item.isUnavailable) {
                            com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        } else if (!thumbUrl.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = dockGlass.cardContainer,
                                border = dockGlass.border,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenInApp() }
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(thumbUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = displayTitle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 110.dp, max = 200.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                    if (item.type == SavedItemType.VIDEO) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.48f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .size(44.dp)
                                                .align(Alignment.Center)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_custom_play),
                                                    contentDescription = stringResource(R.string.dock_play_video),
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        } else if (item.type == SavedItemType.VIDEO) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = dockGlass.cardContainer,
                                border = dockGlass.border,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenInApp() }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = iconTint.copy(alpha = 0.18f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_play),
                                                contentDescription = stringResource(R.string.dock_play_video),
                                                tint = iconTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.dock_play_video),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (!item.extractedText.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.dock_extracted_text),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = iconTint,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = dockGlass.cardContainer,
                                border = dockGlass.border,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = parseMarkdown(
                                            text = item.extractedText.trim(),
                                            primaryColor = MaterialTheme.colorScheme.primary,
                                            onLinkClick = onOpenLink,
                                            codeFontFamily = LocalCobaltTypography.current.codeFontFamily
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    SavedItemType.LINK -> {
                        val linkThumb = item.getBestImagePath() ?: item.linkImage
                        if (!linkThumb.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(linkThumb)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(124.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        val host = try { java.net.URI(item.content).host?.removePrefix("www.") } catch (_: Exception) { null }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = dockGlass.cardContainer,
                            border = dockGlass.border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLink(item.content) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_globe),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = host ?: stringResource(R.string.dock_visit_link),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = MaterialTheme.colorScheme.primary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_link_external),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        if (!item.linkDescription.isNullOrBlank() && !isRawUrlOrPath(item.linkDescription)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = parseMarkdown(
                                    text = item.linkDescription.trim(),
                                    primaryColor = MaterialTheme.colorScheme.primary,
                                    onLinkClick = onOpenLink,
                                    codeFontFamily = LocalCobaltTypography.current.codeFontFamily
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    SavedItemType.MEDIA -> {
                        val posterUrl = item.getBestImagePath()
                        val mediaTypeLabel = when (item.mediaType?.lowercase()) {
                            "movie" -> stringResource(R.string.dock_movie)
                            "tv", "tv show", "tv_show" -> stringResource(R.string.dock_tv)
                            "anime" -> stringResource(R.string.screening_source_anime_label)
                            else -> item.mediaType?.replaceFirstChar { it.uppercase() } ?: stringResource(R.string.dock_movie)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = dockGlass.cardContainer,
                            border = dockGlass.border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenInApp() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (!posterUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(posterUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = displayTitle,
                                        modifier = Modifier
                                            .width(74.dp)
                                            .height(108.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    val metaLine = buildList {
                                        add(mediaTypeLabel)
                                        if (!item.releaseYear.isNullOrBlank()) add(item.releaseYear)
                                        if (item.rating != null && item.rating > 0) add("★ ${String.format(Locale.US, "%.1f", item.rating)}")
                                    }.joinToString(" • ")
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    val statusText = item.watchStatus?.takeIf { it.isNotBlank() }
                                    if (statusText != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = dockGlass.badgeContainer,
                                            border = dockGlass.badgeBorder
                                        ) {
                                            Text(
                                                text = com.hanan_bhatti.cobalt.media.mediaStatusLabel(context, statusText, item.mediaType),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (item.genres.isNotEmpty()) {
                                        Text(
                                            text = item.genres.take(3).joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (item.content.isNotBlank() && !isRawUrlOrPath(item.content)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = parseMarkdown(
                                    text = item.content.trim(),
                                    primaryColor = MaterialTheme.colorScheme.primary,
                                    onLinkClick = onOpenLink,
                                    codeFontFamily = LocalCobaltTypography.current.codeFontFamily
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }

                    SavedItemType.TEXT, SavedItemType.CODE -> {
                        val allowOffscreen = com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile.current.allowOffscreenEffects
                        val fadeModifier = if (isNoteTruncated && allowOffscreen) {
                            Modifier
                                .fillMaxWidth()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val fadeHeightPx = 36.dp.toPx().coerceAtMost(size.height * 0.45f)
                                    val startY = (size.height - fadeHeightPx).coerceAtLeast(0f)
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0f to Color.Black,
                                                (startY / size.height.coerceAtLeast(1f)) to Color.Black,
                                                1f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                        } else {
                            Modifier.fillMaxWidth()
                        }

                        Box(modifier = fadeModifier) {
                            if (item.type == SavedItemType.CODE) {
                                SelectionContainer {
                                    Text(
                                        notePreview,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = LocalCobaltTypography.current.codeFontFamily
                                        )
                                    )
                                }
                            } else {
                                com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText(
                                    markdown = notePreview,
                                    onLinkClick = onOpenLink,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (isNoteTruncated) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onOpenInApp() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.dock_more_lines_hint),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Frosted floating dock action bar
            val hasTextToCopy = when (item.type) {
                SavedItemType.TEXT, SavedItemType.CODE -> notePreview.isNotBlank()
                SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO -> !item.extractedText.isNullOrBlank()
                else -> item.content.isNotBlank()
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                shape = CircleShape,
                color = dockGlass.floatingPillContainer,
                border = dockGlass.border,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (hasTextToCopy) {
                            DockPreviewAction(
                                icon = R.drawable.ic_custom_copy,
                                label = if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) stringResource(R.string.dock_copy_preview) else stringResource(R.string.dock_copy),
                                chipColor = dockGlass.inputContainer,
                                onClick = { copyContent() }
                            )
                        }
                        if (item.type == SavedItemType.LINK && item.content.startsWith("http")) {
                            DockPreviewAction(
                                icon = R.drawable.ic_custom_globe,
                                label = stringResource(R.string.dock_open_link),
                                chipColor = dockGlass.inputContainer,
                                onClick = { onOpenLink(item.content) }
                            )
                        } else if (item.type == SavedItemType.MEDIA) {
                            DockPreviewAction(
                                icon = R.drawable.ic_custom_movie,
                                label = stringResource(R.string.dock_open_hub),
                                chipColor = dockGlass.inputContainer,
                                onClick = onOpenInApp
                            )
                        } else {
                            DockPreviewAction(
                                icon = R.drawable.ic_custom_share,
                                label = stringResource(R.string.dock_share),
                                chipColor = dockGlass.inputContainer,
                                onClick = { shareContent() }
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (useBlur) 0.90f else 1f),
                            modifier = Modifier
                                .height(32.dp)
                                .clip(CircleShape)
                                .clickable { onOpenInApp() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.dock_open_short),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_link_external),
                                    contentDescription = stringResource(R.string.dock_open_cobalt),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DockPreviewAction(
    icon: Int,
    label: String,
    chipColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(positioning = TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                shape = RoundedCornerShape(8.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 2.dp
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        },
        state = rememberTooltipState()
    ) {
        Surface(
            shape = CircleShape,
            color = chipColor,
            modifier = Modifier.size(32.dp)
        ) {
            IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxSize()) {
                Icon(
                    painterResource(icon),
                    contentDescription = label,
                    modifier = Modifier.size(16.dp),
                    tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
        }
    }
}

@Composable
private fun MediaHubSubpageContent(
    repository: CobaltRepository,
    isTopDock: Boolean,
    useBlur: Boolean = false,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenFullHub: () -> Unit,
    onOpenItemInApp: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val dockGlass = rememberDockGlassColors(useBlur)
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<MediaSearchResultItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var retrySearch by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, retrySearch) {
        searchError = null
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            searchResults = emptyList()
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        delay(350) // Debounce
        try {
            searchResults = repository.searchMedia(trimmed) { if (query.trim() == trimmed) searchError = it }
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) {
            searchResults = emptyList()
        } finally {
            isLoading = false
        }
    }

    val searchErrorRow = @Composable {
        searchError?.let { message ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { retrySearch++ }) { Text(stringResource(R.string.side_dock_content_retry)) }
            }
        }
    }
    val searchHeader = @Composable {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_back),
                    contentDescription = stringResource(R.string.common_back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_movie),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.side_dock_content_media_hub),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenFullHub,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_link_external),
                    contentDescription = stringResource(R.string.side_dock_content_a11y_open_full_media_hub),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_dock_close),
                    contentDescription = stringResource(R.string.common_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    val searchInputBar = @Composable {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(14.dp),
            color = dockGlass.inputContainer,
            border = dockGlass.border
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_search),
                    contentDescription = stringResource(R.string.side_dock_content_a11y_search),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.side_dock_content_search_movies_tv_shows_anime),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        )
                    )
                }
                if (isLoading) {
                    Spacer(modifier = Modifier.width(6.dp))
                    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                    LoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (query.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier
                            .size(22.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_dock_close),
                            contentDescription = stringResource(R.string.side_dock_content_a11y_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }

    val searchResultsContent: @Composable ColumnScope.() -> Unit = {
        if (isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                LoadingIndicator(
                    modifier = Modifier.size(32.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else if (query.isBlank()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.side_dock_content_type_a_title_to_search),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                )
            }
        } else if (searchResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.side_dock_content_no_results_found),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(searchResults, key = { it.id }) { item ->
                    var isSaved by remember { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                coroutineScope.launch {
                                    try {
                                        val saved = repository.saveNewMediaItem(item.toSavedMedia())
                                        onOpenItemInApp(saved.id)
                                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                                    catch (_: Exception) { Toast.makeText(context, context.getString(R.string.feedback_save_retry), Toast.LENGTH_SHORT).show() }
                                }
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = dockGlass.cardContainer,
                        border = dockGlass.border
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!item.posterUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(item.posterUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(width = 30.dp, height = 42.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(width = 30.dp, height = 42.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_movie),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                val typeLabel = when (item.mediaType.lowercase()) {
                                    "movie" -> stringResource(R.string.dock_movie)
                                    "tv", "tv show", "tv_show" -> stringResource(R.string.dock_tv)
                                    "anime" -> stringResource(R.string.screening_source_anime_label)
                                    else -> item.mediaType.replaceFirstChar { it.uppercase() }
                                }
                                val meta = if (!item.releaseYear.isNullOrBlank()) stringResource(R.string.dock_media_type_year, typeLabel, item.releaseYear) else typeLabel
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Button(
                                onClick = {
                                    if (isSaved) return@Button
                                    coroutineScope.launch {
                                        try {
                                            repository.saveNewMediaItem(item.toSavedMedia())
                                            isSaved = true
                                            Toast.makeText(context, context.getString(R.string.feedback_saved_title, item.title), Toast.LENGTH_SHORT).show()
                                        } catch (_: Exception) {
                                            Toast.makeText(context, context.getString(R.string.feedback_save_retry), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSaved) SuccessGreen else MaterialTheme.colorScheme.primary,
                                    contentColor = if (isSaved) Color.White else MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(
                                    text = if (isSaved) "✓" else "Save",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isTopDock) {
            // ═════════ TOP DOCK REACHABILITY: Search Bar at Bottom ═════════
            searchHeader()
            Spacer(modifier = Modifier.height(6.dp))
            searchResultsContent()
            Spacer(modifier = Modifier.height(8.dp))
            searchInputBar()
            searchErrorRow()
        } else {
            // ═════════ BOTTOM DOCK REACHABILITY: Search Bar at Top ═════════
            searchHeader()
            Spacer(modifier = Modifier.height(8.dp))
            searchInputBar()
            searchErrorRow()
            Spacer(modifier = Modifier.height(8.dp))
            searchResultsContent()
        }
    }
}

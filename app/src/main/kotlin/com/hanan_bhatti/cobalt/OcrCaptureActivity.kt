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

package com.hanan_bhatti.cobalt
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.ClipboardManager
import android.content.ClipData
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.folderSuggestionShimmer
import com.hanan_bhatti.cobalt.ui.components.archive.InlineNewFolderCreator
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.components.notes.ImageMarkingCanvas
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.GoogleApiErrorMapper
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import kotlin.math.cos
import kotlin.math.sin
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import com.hanan_bhatti.cobalt.util.MediaProjectionCache

@android.annotation.SuppressLint("InvalidFragmentVersionForActivityResult")
class OcrCaptureActivity : ComponentActivity(), ScreenCaptureService.CaptureCallback {

    private val viewModel: CobaltViewModel by viewModels()
    private lateinit var mediaProjectionManager: MediaProjectionManager

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(newBase))
    }

    // Activity state
    private var capturedBitmapState = mutableStateOf<Bitmap?>(null)
    private var errorMessageState = mutableStateOf<String?>(null)
    private var isCapturingState = mutableStateOf(false)

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val timeoutRunnable = Runnable {
        if (isCapturingState.value) {
            isCapturingState.value = false
            Toast.makeText(this, com.hanan_bhatti.cobalt.R.string.toast_ocr_capture_activity_screen_capture_timed_out_try_again, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            com.hanan_bhatti.cobalt.util.MediaProjectionCache.resultCode = result.resultCode
            com.hanan_bhatti.cobalt.util.MediaProjectionCache.resultData = result.data
            isCapturingState.value = true

            // Wait for the system consent dialog to fully dismiss before capturing,
            // otherwise the screenshot includes the dialog/transition itself.
            handler.postDelayed({
                startCaptureService(result.resultCode, result.data!!)
            }, 400)
        } else {
            Toast.makeText(this, com.hanan_bhatti.cobalt.R.string.toast_ocr_capture_activity_screen_capture_permission_denied, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (com.hanan_bhatti.cobalt.notes.StartupCrashGuard.isSafeMode || com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(this)) {
            startActivity(android.content.Intent(this, MainActivity::class.java))
            finish()
            return
        }
        mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        // Set ScreenCaptureService callback
        ScreenCaptureService.callback = this

        // Safety timeout: 5 seconds
        handler.postDelayed(timeoutRunnable, 5000)

        // Always trigger a fresh projection system dialog on launch on Android 14+ to prevent SecurityException (no token reuse)
        com.hanan_bhatti.cobalt.util.MediaProjectionCache.clear()
        isCapturingState.value = false
        val captureIntent = mediaProjectionManager.createScreenCaptureIntent()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val config = android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()
            captureIntent.putExtra("android.media.projection.extra.EXTRA_MEDIA_PROJECTION_CONFIG", config)
        }
        projectionLauncher.launch(captureIntent)

        setContent {
            val themeMode by viewModel.settingsRepository.themeMode.collectAsState()
            val dynamicColorEnabled by viewModel.settingsRepository.dynamicColor.collectAsState()
            val colorTheme by viewModel.settingsRepository.colorTheme.collectAsState()
            val dynamicColorVariant by viewModel.settingsRepository.dynamicColorVariant.collectAsState()
            val typographyPrefs by viewModel.settingsRepository.typographyPrefs.collectAsState()
            val isDarkTheme = when (themeMode) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemInDarkTheme()
            }

            CobaltTheme(
                darkTheme = isDarkTheme,
                dynamicColor = dynamicColorEnabled,
                colorTheme = colorTheme,
                dynamicColorVariant = dynamicColorVariant,
                typographyPrefs = typographyPrefs
            ) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val customTabsUriHandler = androidx.compose.runtime.remember(context, isDarkTheme) {
                    object : androidx.compose.ui.platform.UriHandler {
                        override fun openUri(uri: String) {
                            com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                                context = context,
                                url = uri,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }
                }
                val perfProfile by viewModel.performanceProfile.collectAsState()
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalUriHandler provides customTabsUriHandler,
                    com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile provides perfProfile
                ) {
                    OcrOverlayUI()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        // Restart safety timeout
        handler.removeCallbacks(timeoutRunnable)
        handler.postDelayed(timeoutRunnable, 5000)

        // Trigger a fresh projection screen capture prompt
        com.hanan_bhatti.cobalt.util.MediaProjectionCache.clear()
        isCapturingState.value = false
        val captureIntent = mediaProjectionManager.createScreenCaptureIntent()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val config = android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()
            captureIntent.putExtra("android.media.projection.extra.EXTRA_MEDIA_PROJECTION_CONFIG", config)
        }
        projectionLauncher.launch(captureIntent)
    }

    private fun startCaptureService(resultCode: Int, data: Intent) {
        val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
            putExtra("result_code", resultCode)
            putExtra("result_data", data)
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } catch (e: Exception) {
            com.hanan_bhatti.cobalt.util.SafeLogger.e("OcrCaptureActivity", "Failed to start capture service: ${e.message}", e)
        }
    }

    override fun onBitmapCaptured(bitmap: Bitmap) {
        runOnUiThread {
            handler.removeCallbacks(timeoutRunnable)
            isCapturingState.value = false
            capturedBitmapState.value = bitmap
            viewModel.startFloatingOcrCapture(bitmap)
        }
    }

    override fun onError(error: String) {
        runOnUiThread {
            handler.removeCallbacks(timeoutRunnable)
            isCapturingState.value = false
            errorMessageState.value = error
            Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeoutRunnable)
        ScreenCaptureService.callback = null
        super.onDestroy()
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun OcrOverlayUI() {
        val capturedBitmap by capturedBitmapState
        val isCapturing by isCapturingState
        val errorMessage by errorMessageState

        val activeItem by viewModel.activeCaptureItem.collectAsState()
        val isOcrLoading by viewModel.isOcrLoading.collectAsState()
        val isSaving by viewModel.isSaving.collectAsState()
        val extractedLinks by viewModel.extractedLinksToReview.collectAsState()
        val ocrError by viewModel.ocrError.collectAsState()
        var isSavingLinks by remember { mutableStateOf(false) }

        androidx.activity.compose.BackHandler(enabled = isSaving || isSavingLinks) {}

        val coroutineScope = rememberCoroutineScope()
        val context = LocalContext.current
        var shownToast by remember { mutableStateOf(false) }

        val blurSettings by viewModel.blurSettings.collectAsState()
        val useBlur = com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled(blurSettings)
        val hazeState = remember { HazeState() }
        val ocrSurface = MaterialTheme.colorScheme.surface

        LaunchedEffect(capturedBitmap) {
            if (capturedBitmap != null && !shownToast) {
                Toast.makeText(
                    context,
                    context.getString(R.string.ocr_capture_select_region),
                    Toast.LENGTH_LONG
                ).show()
                shownToast = true
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
        ) {
            if (capturedBitmap != null) {
                // Show visual screenshot selection interface
                Box(modifier = Modifier.fillMaxSize()) {
                    // Selection Canvas wrapped in hazeSource for background blur
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (useBlur) Modifier.hazeSource(state = hazeState) else Modifier)
                    ) {
                        ImageMarkingCanvas(
                            bitmap = capturedBitmap!!,
                            onRegionSelected = { x, y, w, h ->
                                viewModel.performRegionOcr(x, y, w, h)
                            },
                            enabled = !isOcrLoading,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Floating Exit / Close Button (Always visible at top-right)
                    Surface(
                        shape = CircleShape,
                        color = if (useBlur) Color.Transparent else ocrSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 16.dp, end = 16.dp)
                            .size(38.dp)
                            .then(
                                if (useBlur) {
                                    Modifier
                                        .clip(CircleShape)
                                        .cobaltHazeEffect(
                                            hazeState = hazeState,
                                            surfaceColor = ocrSurface,
                                            settings = blurSettings
                                        )
                                } else Modifier
                            )
                            .clickable {
                                viewModel.clearOcrError()
                                viewModel.cancelCapture(preserveDraft = false)
                                finish()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_close),
                                contentDescription = stringResource(R.string.ocr_capture_activity_a11y_exit_ocr_capture),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // OCR Progress Overlay (Redesigned with frosted glass & funny rotating messages)
                    if (isOcrLoading) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            LocalCobaltBlurSettings provides blurSettings
                        ) {
                            OcrProgressOverlay(
                                hazeState = hazeState,
                                useBlur = useBlur,
                                blurRadius = blurSettings.blurRadiusDp,
                                blurOpacity = blurSettings.tintStrength,
                                onCancel = {
                                    viewModel.clearOcrError()
                                    viewModel.cancelCapture(preserveDraft = false)
                                    finish()
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    // Extracted Results / Error bottom review panel
                    var userSelectedTab by remember { mutableStateOf<String?>(null) }
                    val activeTab = userSelectedTab ?: if (extractedLinks.isNotEmpty()) "Links" else "Note"
                    // The ViewModel owns the AI title and tracks manual edits across OCR requests.
                    val noteTitle = activeItem?.title.orEmpty()
                    var isPreviewMode by remember { mutableStateOf(true) }
                    val customFolders by viewModel.customFolders.collectAsState()
                    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
                    val allArchiveItems by viewModel.allItems.collectAsState()
                    val isFolderRankingEnabled by viewModel.isFolderRankingEnabled.collectAsState()
                    val rankedFolders = remember(customFolders, customFolderEntities, allArchiveItems, noteTitle, activeItem?.extractedText, isFolderRankingEnabled) {
                        com.hanan_bhatti.cobalt.util.FolderRankingEngine.rankFolders(
                            folders = customFolders,
                            folderEntities = customFolderEntities,
                            allItems = allArchiveItems,
                            currentItemType = SavedItemType.TEXT,
                            currentItemTitle = noteTitle,
                            currentItemContent = activeItem?.extractedText,
                            rankingEnabled = isFolderRankingEnabled
                        )
                    }
                    var selectedFolders by remember { mutableStateOf(emptySet<String>()) }
                    var showNewFolderDialog by remember { mutableStateOf(false) }
                    var newFolderName by remember { mutableStateOf("") }

                    AnimatedVisibility(
                        visible = !isOcrLoading && (activeItem?.extractedText != null || extractedLinks.isNotEmpty() || ocrError != null),
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                    ) {
                        val sheetModifier = if (useBlur) {
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .cobaltHazeEffect(
                                    hazeState = hazeState,
                                    surfaceColor = ocrSurface,
                                    settings = blurSettings
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(ocrSurface, RoundedCornerShape(28.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                        }

                        Surface(
                            modifier = sheetModifier,
                            shape = RoundedCornerShape(28.dp),
                            color = Color.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(20.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (ocrError != null) stringResource(R.string.ocr_capture_error_title) else stringResource(R.string.ocr_capture_title),
                                        fontWeight = FontWeight.Black,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (ocrError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = {
                                            viewModel.clearOcrError()
                                            viewModel.cancelCapture(preserveDraft = false)
                                            finish()
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(painter = painterResource(id = R.drawable.ic_custom_close), contentDescription = stringResource(R.string.common_close), modifier = Modifier.size(18.dp))
                                    }
                                }

                                if (ocrError != null) {
                                    // Dedicated friendly error presentation
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        val cleanErrorMessage = GoogleApiErrorMapper.formatUserFriendlyError(context, ocrError)

                                        Text(
                                            text = cleanErrorMessage,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            ),
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.clearOcrError()
                                                    viewModel.cancelCapture(preserveDraft = false)
                                                    finish()
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.weight(1f).height(44.dp)
                                            ) {
                                                Text(stringResource(R.string.common_close), fontWeight = FontWeight.SemiBold)
                                            }

                                            Button(
                                                onClick = {
                                                    if (capturedBitmap != null) {
                                                        viewModel.startFloatingOcrCapture(capturedBitmap!!)
                                                    } else {
                                                        viewModel.cancelCapture(preserveDraft = false)
                                                        finish()
                                                    }
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary
                                                ),
                                                modifier = Modifier.weight(1f).height(44.dp)
                                            ) {
                                                Text(stringResource(R.string.ocr_capture_activity_select_again), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                } else {
                                    // Gorgeous Pill-shaped Tab Selector (Switch between Links and Note)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50))
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val tabs = listOf("Links", "Note")
                                        tabs.forEach { tab ->
                                            val isSelected = activeTab == tab
                                            val hasContent = if (tab == "Links") extractedLinks.isNotEmpty() else activeItem?.extractedText != null

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.primary
                                                        else Color.Transparent
                                                    )
                                                    .clickable(enabled = hasContent) { userSelectedTab = tab }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = if (tab == "Links") R.drawable.ic_custom_link else R.drawable.ic_custom_text),
                                                        contentDescription = null,
                                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                               else if (hasContent) MaterialTheme.colorScheme.onSurface
                                                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = if (tab == "Links") stringResource(R.string.ocr_capture_links_count, extractedLinks.size) else stringResource(R.string.dock_action_note),
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                               else if (hasContent) MaterialTheme.colorScheme.onSurface
                                                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Content rendering based on selected Tab
                                    if (activeTab == "Links" && extractedLinks.isNotEmpty()) {
                                        // Beautifully styled, compact extracted link listing
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            extractedLinks.forEach { reviewItem ->
                                                val host = remember(reviewItem.url) {
                                                    try {
                                                        val cleanUrl = if (!reviewItem.url.startsWith("http://") && !reviewItem.url.startsWith("https://")) {
                                                            "https://${reviewItem.url}"
                                                        } else reviewItem.url
                                                        java.net.URI(cleanUrl).host?.removePrefix("www.") ?: "link"
                                                    } catch (_: Exception) {
                                                        "link"
                                                    }
                                                }

                                                Surface(
                                                    onClick = {
                                                        viewModel.toggleExtractedLinkSelection(reviewItem.id, !reviewItem.isSelected)
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (reviewItem.isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (reviewItem.isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .bounceClick()
                                                        .testTag("extracted_link_card_${reviewItem.id}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(14.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        // Top Row: Selection Check Pill + Domain Badge + Copy
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                            ) {
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = if (reviewItem.isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                                    border = BorderStroke(
                                                                        1.5.dp,
                                                                        if (reviewItem.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                                                    ),
                                                                    modifier = Modifier.size(20.dp)
                                                                ) {
                                                                    if (reviewItem.isSelected) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Icon(
                                                                                painter = painterResource(id = R.drawable.ic_custom_check),
                                                                                contentDescription = null,
                                                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                                                modifier = Modifier.size(12.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                }

                                                                Surface(
                                                                    shape = RoundedCornerShape(8.dp),
                                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                    ) {
                                                                        Icon(
                                                                            painter = painterResource(id = R.drawable.ic_custom_link),
                                                                            contentDescription = null,
                                                                            tint = MaterialTheme.colorScheme.primary,
                                                                            modifier = Modifier.size(12.dp)
                                                                        )
                                                                        Text(
                                                                            text = host,
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = MaterialTheme.colorScheme.primary
                                                                        )
                                                                    }
                                                                }
                                                            }

                                                            IconButton(
                                                                onClick = {
                                                                    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                                    clipboardManager.setPrimaryClip(ClipData.newPlainText(context.getString(com.hanan_bhatti.cobalt.R.string.clipboard_link), reviewItem.url))
                                                                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_ocr_capture_activity_url_copied, Toast.LENGTH_SHORT).show()
                                                                },
                                                                modifier = Modifier.size(28.dp).bounceClick()
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(id = R.drawable.ic_custom_copy),
                                                                    contentDescription = stringResource(R.string.ocr_capture_activity_a11y_copy_url),
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.size(15.dp)
                                                                )
                                                            }
                                                        }

                                                        // Clean Description Text
                                                        if (reviewItem.description.isNotBlank()) {
                                                            Text(
                                                                text = reviewItem.description,
                                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    textDirection = TextDirection.Content
                                                                ),
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }

                                                        // Clean Monospace Editable URL Box
                                                        BasicTextField(
                                                            value = reviewItem.url,
                                                            onValueChange = { viewModel.updateExtractedLink(reviewItem.id, it) },
                                                            singleLine = true,
                                                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                                                color = MaterialTheme.colorScheme.primary,
                                                                fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily
                                                            ),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                                                                .border(
                                                                    0.5.dp,
                                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                                    RoundedCornerShape(10.dp)
                                                                )
                                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                                            decorationBox = { inner ->
                                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                                    inner()
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else if (activeTab == "Note" && activeItem?.extractedText != null) {
                                        // Beautifully styled note view with markdown editing, styled preview, and Urdu/English bidirectional support
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            // Title field
                                            OutlinedTextField(
                                                value = noteTitle,
                                                onValueChange = { title ->
                                                    viewModel.updateActiveCaptureItem { it.copy(title = title) }
                                                },
                                                label = { Text(stringResource(R.string.ocr_capture_activity_note_title)) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                                    textDirection = TextDirection.Content
                                                ),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )

                                            // Edit vs. View toggle
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable { isPreviewMode = !isPreviewMode }
                                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .bounceClick(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = if (isPreviewMode) R.drawable.ic_custom_edit else R.drawable.ic_custom_text),
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = if (isPreviewMode) stringResource(R.string.ocr_capture_edit_text) else stringResource(R.string.ocr_capture_preview),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }

                                            if (isPreviewMode) {
                                                // Styled formatted preview card with scrollable MarkdownText matching card background
                                                Card(
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = Color.Transparent
                                                    ),
                                                    shape = RoundedCornerShape(16.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 280.dp)
                                                        .padding(vertical = 4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(14.dp)
                                                            .verticalScroll(rememberScrollState())
                                                    ) {
                                                        MarkdownText(
                                                            markdown = activeItem?.extractedText ?: "",
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            } else {
                                                // Raw markdown editing field with bidirectional Urdu + English support
                                                OutlinedTextField(
                                                    value = activeItem?.extractedText ?: "",
                                                    onValueChange = { newValue ->
                                                        viewModel.updateActiveCaptureItem { it.copy(extractedText = newValue) }
                                                    },
                                                    minLines = 4,
                                                    maxLines = 8,
                                                    textStyle = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body.copy(
                                                        textDirection = TextDirection.Content
                                                    ),
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }

                                    // REDESIGNED FOLDER ASSIGNMENT ZONE (Immediately above Save action buttons)
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(painter = painterResource(id = R.drawable.ic_custom_folder), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = stringResource(R.string.ocr_capture_activity_select_folders_tags),
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { showNewFolderDialog = true }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_custom_plus),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = stringResource(R.string.ocr_capture_activity_new_folder),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        if (showNewFolderDialog) {
                                            InlineNewFolderCreator(
                                                onAddFolder = { name, icon ->
                                                    viewModel.createFolder(name, iconName = icon)
                                                    selectedFolders = selectedFolders + name
                                                    showNewFolderDialog = false
                                                },
                                                onCancel = { showNewFolderDialog = false }
                                            )
                                        }

                                        // Horizontal scroll list of visual folder choice pills
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val isDark = isSystemInDarkTheme()
                                            rankedFolders.forEach { ranked ->
                                                val folder = ranked.name
                                                val isFolderSelected = selectedFolders.contains(folder)
                                                val folderEntity = ranked.entity ?: customFolderEntities.find { it.name.equals(folder, ignoreCase = true) }
                                                val resolvedColor = parseHexColor(
                                                    folderEntity?.colorHex,
                                                    defaultColor = MaterialTheme.colorScheme.primary,
                                                    isDark = isDark
                                                )
                                                val folderIconRes = getFolderIconRes(folderEntity?.iconName)

                                                Surface(
                                                    onClick = {
                                                        selectedFolders = if (isFolderSelected) {
                                                            selectedFolders - folder
                                                        } else {
                                                            selectedFolders + folder
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(50),
                                                    color = if (isFolderSelected) {
                                                        resolvedColor.copy(alpha = 0.16f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                                    },
                                                    border = BorderStroke(
                                                        width = if (isFolderSelected) 1.5.dp else 1.dp,
                                                        color = if (isFolderSelected) {
                                                            resolvedColor
                                                        } else if (ranked.isSuggested) {
                                                            resolvedColor.copy(alpha = 0.65f)
                                                        } else {
                                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                                        }
                                                    ),
                                                    modifier = Modifier
                                                        .padding(vertical = 4.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .folderSuggestionShimmer(
                                                            color = resolvedColor,
                                                            enabled = ranked.isSuggested && !isFolderSelected
                                                        )
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = folderIconRes),
                                                            contentDescription = null,
                                                            tint = if (isFolderSelected) resolvedColor else if (ranked.isSuggested) resolvedColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = folder,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = if (isFolderSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isFolderSelected) resolvedColor else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (isFolderSelected) {
                                                            Icon(
                                                                painter = painterResource(id = R.drawable.ic_custom_check),
                                                                contentDescription = null,
                                                                tint = resolvedColor,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Action buttons depending on active tab selection
                                    if (activeTab == "Links") {
                                        val selectedCount = extractedLinks.count { it.isSelected && it.url.isNotBlank() }
                                        Button(
                                            onClick = {
                                                if (!isSavingLinks) {
                                                    isSavingLinks = true
                                                    viewModel.confirmAndSaveExtractedLinks(selectedFolders.toList()) { savedCount ->
                                                        isSavingLinks = false
                                                        if (savedCount > 0) {
                                                            Toast.makeText(context.applicationContext, com.hanan_bhatti.cobalt.R.string.toast_ocr_capture_activity_saved_selected_links_to_cobalt, Toast.LENGTH_SHORT).show()
                                                            finish()
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = selectedCount > 0 && !isSavingLinks,
                                            shape = RoundedCornerShape(20.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Icon(painter = painterResource(id = R.drawable.ic_custom_link), contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (selectedCount > 0) pluralStringResource(R.plurals.ocr_capture_save_links, selectedCount, selectedCount) else stringResource(R.string.ocr_capture_no_links_selected),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                if (!isSaving) {
                                                    viewModel.saveOcrNote(noteTitle, selectedFolders.toList()) {
                                                        Toast.makeText(context.applicationContext, com.hanan_bhatti.cobalt.R.string.toast_ocr_capture_activity_saved_formatted_note_to_cobalt, Toast.LENGTH_SHORT).show()
                                                        finish()
                                                    }
                                                }
                                            },
                                            enabled = !isSaving,
                                            shape = RoundedCornerShape(20.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Icon(painter = painterResource(id = R.drawable.ic_custom_text), contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.ocr_capture_activity_save_formatted_note_to_cobalt),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OcrProgressOverlay(
    hazeState: HazeState,
    useBlur: Boolean,
    blurRadius: Int,
    blurOpacity: Float,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages = stringArrayResource(R.array.ocr_loading_messages).toList().distinct()
    var currentMessage by remember(messages) { mutableStateOf(messages.random()) }

    LaunchedEffect(messages) {
        while (isActive && messages.size > 1) {
            delay(8_000L)
            currentMessage = messages.filterNot { it == currentMessage }.random()
        }
    }

    val blurSettings = LocalCobaltBlurSettings.current
    val cardSurface = MaterialTheme.colorScheme.surface
    val cardModifier = if (useBlur) {
        modifier
            .padding(horizontal = 28.dp)
            .widthIn(max = 310.dp)
            .clip(RoundedCornerShape(32.dp))
            .cobaltHazeEffect(
                hazeState = hazeState,
                surfaceColor = cardSurface,
                settings = blurSettings
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f)
                    )
                ),
                shape = RoundedCornerShape(32.dp)
            )
    } else {
        modifier
            .padding(horizontal = 28.dp)
            .widthIn(max = 310.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(32.dp)
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(32.dp)
            )
    }

    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(32.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Modern Expressive Progress Indicator
            LoadingIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )

            // Headline (Clean, no mention of Gemini!)
            Text(
                text = stringResource(R.string.ocr_capture_activity_reading_selection),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                )
            )

            // Animated witty / sarcastic polite messages
            AnimatedContent(
                targetState = currentMessage,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(500)) + slideInVertically { it / 3 })
                        .togetherWith(fadeOut(animationSpec = tween(350)) + slideOutVertically { -it / 3 })
                },
                label = "ocr_loading_message"
            ) { msg ->
                Text(
                    text = msg,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                )
            }

            // Subtle cancel button so the user can abort anytime
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCancel)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.common_cancel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(R.string.common_cancel),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    }
}

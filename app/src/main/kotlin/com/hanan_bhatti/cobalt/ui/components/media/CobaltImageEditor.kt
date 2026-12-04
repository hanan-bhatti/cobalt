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

package com.hanan_bhatti.cobalt.ui.components.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.share.getImageRotation
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTool(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    CROP_TRANSFORM(R.string.image_editor_tab_crop, R.drawable.ic_custom_crop),
    ADJUST(R.string.image_editor_tab_adjust, R.drawable.ic_custom_adjust),
    FILTERS(R.string.image_editor_tab_filters, R.drawable.ic_custom_filter),
    MARKUP(R.string.image_editor_tab_markup, R.drawable.ic_custom_edit)
}

private enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    THREE_FOUR("3:4", 3f / 4f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    NINE_SIXTEEN("9:16", 9f / 16f)
}

private enum class AdjustMetric(@StringRes val labelRes: Int) {
    BRIGHTNESS(R.string.image_editor_adjust_brightness),
    CONTRAST(R.string.image_editor_adjust_contrast),
    SATURATION(R.string.image_editor_adjust_saturation),
    WARMTH(R.string.image_editor_adjust_warmth)
}

private enum class ImageFilterPreset(@StringRes val labelRes: Int) {
    ORIGINAL(R.string.image_editor_filter_original),
    VIVID(R.string.image_editor_filter_vivid),
    WARM(R.string.image_editor_filter_warm),
    COOL(R.string.image_editor_filter_cool),
    BW(R.string.image_editor_filter_bw),
    NOIR(R.string.image_editor_filter_noir),
    FADE(R.string.image_editor_filter_fade)
}

private enum class CropHandle {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    TOP,
    RIGHT,
    BOTTOM,
    BODY
}

private data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    fun isFull(): Boolean =
        left <= 0.002f && top <= 0.002f && right >= 0.998f && bottom >= 0.998f

    fun rotateCW(): NormalizedCropRect = NormalizedCropRect(
        left = (1f - bottom).coerceIn(0f, 1f),
        top = left.coerceIn(0f, 1f),
        right = (1f - top).coerceIn(0f, 1f),
        bottom = right.coerceIn(0f, 1f)
    )

    fun rotateCCW(): NormalizedCropRect = NormalizedCropRect(
        left = top.coerceIn(0f, 1f),
        top = (1f - right).coerceIn(0f, 1f),
        right = bottom.coerceIn(0f, 1f),
        bottom = (1f - left).coerceIn(0f, 1f)
    )

    fun flipH(): NormalizedCropRect = NormalizedCropRect(
        left = (1f - right).coerceIn(0f, 1f),
        top = top,
        right = (1f - left).coerceIn(0f, 1f),
        bottom = bottom
    )

    fun flipV(): NormalizedCropRect = NormalizedCropRect(
        left = left,
        top = (1f - bottom).coerceIn(0f, 1f),
        right = right,
        bottom = (1f - top).coerceIn(0f, 1f)
    )
}

private data class MarkupStroke(
    val points: List<Offset>,
    val color: Color,
    val widthRatio: Float
)

private const val MIN_CROP_SPAN = 0.08f

private val MARKUP_COLORS = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF141418),
    Color(0xFFFF4D4F),
    Color(0xFFFFC53D),
    Color(0xFF38BDF8),
    Color(0xFF34D399)
)

private val MARKUP_STROKE_RATIOS = listOf(0.006f, 0.012f, 0.022f)

/**
 * Full-screen non-destructive image editor overlay supporting free/preset cropping,
 * 90-degree rotation, horizontal/vertical flip, tonal adjustments, visual filters, and freehand markup.
 */
@Composable
fun CobaltImageEditorOverlay(
    imagePath: String,
    accentColor: Color,
    onApplyEditedBitmap: suspend (Bitmap) -> Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val editorHazeState = remember { HazeState() }
    val pillBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    val dockBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isDark) 0.30f else 0.42f
    )

    var fullBitmap by remember(imagePath) { mutableStateOf<Bitmap?>(null) }
    var basePreviewBitmap by remember(imagePath) { mutableStateOf<Bitmap?>(null) }
    var isLoadingImage by remember(imagePath) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    var activeTool by remember { mutableStateOf(EditorTool.CROP_TRANSFORM) }
    var rotationSteps by remember(imagePath) { mutableIntStateOf(0) } // 0, 1, 2, 3 (* 90 deg CW)
    var flipHorizontal by remember(imagePath) { mutableStateOf(false) }
    var flipVertical by remember(imagePath) { mutableStateOf(false) }
    var cropRect by remember(imagePath) { mutableStateOf(NormalizedCropRect()) }
    var selectedAspect by remember(imagePath) { mutableStateOf(CropAspectPreset.FREE) }

    var activeAdjustMetric by remember { mutableStateOf(AdjustMetric.BRIGHTNESS) }
    var brightness by remember(imagePath) { mutableFloatStateOf(0f) }
    var contrast by remember(imagePath) { mutableFloatStateOf(0f) }
    var saturation by remember(imagePath) { mutableFloatStateOf(0f) }
    var warmth by remember(imagePath) { mutableFloatStateOf(0f) }
    var selectedFilter by remember(imagePath) { mutableStateOf(ImageFilterPreset.ORIGINAL) }

    val markupStrokes = remember(imagePath) { mutableStateListOf<MarkupStroke>() }
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedMarkupColor by remember { mutableStateOf(MARKUP_COLORS[2]) }
    var selectedStrokeIndex by remember { mutableIntStateOf(1) }

    LaunchedEffect(imagePath) {
        isLoadingImage = true
        val loaded = withContext(Dispatchers.IO) {
            loadEditableBitmap(context, imagePath, maxDimension = 3072)
        }
        fullBitmap = loaded
        basePreviewBitmap = loaded?.let { src ->
            withContext(Dispatchers.Default) {
                downscaleIfNeeded(src, maxDimension = 1600)
            }
        }
        isLoadingImage = false
    }

    var orientedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(basePreviewBitmap, rotationSteps, flipHorizontal, flipVertical) {
        val base = basePreviewBitmap
        if (base == null) {
            orientedPreviewBitmap = null
        } else {
            orientedPreviewBitmap = withContext(Dispatchers.Default) {
                orientBitmap(base, rotationSteps, flipHorizontal, flipVertical)
            }
        }
    }

    val filterThumbnailBitmap = remember(orientedPreviewBitmap) {
        orientedPreviewBitmap?.let { downscaleIfNeeded(it, maxDimension = 144) }
    }

    val colorMatrixValues = remember(selectedFilter, brightness, contrast, saturation, warmth) {
        buildEditColorMatrixFloats(
            filter = selectedFilter,
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            warmth = warmth
        )
    }
    val liveColorFilter = remember(colorMatrixValues) {
        ColorFilter.colorMatrix(ColorMatrix(colorMatrixValues))
    }

    val hasEdits = rotationSteps != 0 ||
        flipHorizontal ||
        flipVertical ||
        !cropRect.isFull() ||
        brightness != 0f ||
        contrast != 0f ||
        saturation != 0f ||
        warmth != 0f ||
        selectedFilter != ImageFilterPreset.ORIGINAL ||
        markupStrokes.isNotEmpty()

    fun resetAllEdits() {
        rotationSteps = 0
        flipHorizontal = false
        flipVertical = false
        cropRect = NormalizedCropRect()
        selectedAspect = CropAspectPreset.FREE
        brightness = 0f
        contrast = 0f
        saturation = 0f
        warmth = 0f
        selectedFilter = ImageFilterPreset.ORIGINAL
        markupStrokes.clear()
        activeStrokePoints = emptyList()
    }

    fun requestCancel() {
        if (isSaving) return
        if (hasEdits) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        requestCancel()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Haze source layer: stage background + live editable canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .cobaltHazeSource(state = editorHazeState, enabled = useBlur)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val preview = orientedPreviewBitmap
                if (isLoadingImage || preview == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accentColor)
                    }
                } else {
                    val bitmapAspect = preview.width.toFloat() / preview.height.toFloat().coerceAtLeast(1f)
                    val topClearance = 74.dp
                    val bottomClearance = 196.dp

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(
                                top = topClearance,
                                bottom = bottomClearance,
                                start = 16.dp,
                                end = 16.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val stageWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                        if (activeTool == EditorTool.CROP_TRANSFORM) {
                            val displayRect = fitAspectRect(stageWidthPx, stageHeightPx, bitmapAspect)
                            CropTransformStage(
                                previewBitmap = preview,
                                colorFilter = liveColorFilter,
                                displayRect = displayRect,
                                cropRect = cropRect,
                                lockedAspect = selectedAspect.ratio,
                                strokes = markupStrokes,
                                onCropChange = { cropRect = it },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val croppedPhysicalAspect =
                                ((cropRect.width * preview.width) / (cropRect.height * preview.height).coerceAtLeast(1f))
                                    .coerceIn(0.15f, 6f)
                            val displayRect = fitAspectRect(stageWidthPx, stageHeightPx, croppedPhysicalAspect)
                            CroppedPreviewAndMarkupStage(
                                previewBitmap = preview,
                                colorFilter = liveColorFilter,
                                displayRect = displayRect,
                                cropRect = cropRect,
                                strokes = markupStrokes,
                                activeStrokePoints = activeStrokePoints,
                                activeStrokeColor = selectedMarkupColor,
                                activeStrokeWidthRatio = MARKUP_STROKE_RATIOS[selectedStrokeIndex],
                                enableDrawing = activeTool == EditorTool.MARKUP,
                                onActiveStrokeChange = { activeStrokePoints = it },
                                onCommitStroke = { points ->
                                    if (points.size >= 2) {
                                        markupStrokes.add(
                                            MarkupStroke(
                                                points = points,
                                                color = selectedMarkupColor,
                                                widthRatio = MARKUP_STROKE_RATIOS[selectedStrokeIndex]
                                            )
                                        )
                                    }
                                    activeStrokePoints = emptyList()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Floating Top Header (outside hazeSource)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CobaltFloatingIconPill(
                    iconRes = R.drawable.ic_custom_close,
                    contentDescription = stringResource(R.string.common_cancel),
                    hazeState = editorHazeState,
                    surfaceColor = pillBg,
                    borderColor = borderColor,
                    useBlur = useBlur,
                    onClick = ::requestCancel
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .cobaltBlurSurface(
                                hazeState = editorHazeState,
                                shape = CircleShape,
                                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                surfaceColor = pillBg,
                                settings = blurSettings,
                                enabled = useBlur
                            )
                            .border(0.5.dp, borderColor, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.image_editor_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    AnimatedVisibility(
                        visible = hasEdits && !isSaving,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .cobaltBlurSurface(
                                    hazeState = editorHazeState,
                                    shape = CircleShape,
                                    role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                    surfaceColor = pillBg,
                                    settings = blurSettings,
                                    enabled = useBlur
                                )
                                .border(0.5.dp, borderColor, CircleShape)
                                .clip(CircleShape)
                                .clickable { resetAllEdits() }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_undo),
                                contentDescription = stringResource(R.string.image_editor_reset),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.image_editor_reset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                val canSave = hasEdits && !isSaving && fullBitmap != null
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .then(
                            if (canSave) {
                                Modifier.background(accentColor, CircleShape)
                            } else {
                                Modifier
                                    .cobaltBlurSurface(
                                        hazeState = editorHazeState,
                                        shape = CircleShape,
                                        role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                        surfaceColor = pillBg,
                                        settings = blurSettings,
                                        enabled = useBlur
                                    )
                                    .border(0.5.dp, borderColor, CircleShape)
                            }
                        )
                        .clickable(enabled = canSave) {
                            val src = fullBitmap ?: return@clickable
                            isSaving = true
                            coroutineScope.launch {
                                val exported = withContext(Dispatchers.Default) {
                                    renderFinalEditedBitmap(
                                        sourceBitmap = src,
                                        rotationSteps = rotationSteps,
                                        flipHorizontal = flipHorizontal,
                                        flipVertical = flipVertical,
                                        cropRect = cropRect,
                                        colorMatrixValues = colorMatrixValues,
                                        strokes = markupStrokes.toList()
                                    )
                                }
                                val saved = onApplyEditedBitmap(exported)
                                isSaving = false
                                if (saved) {
                                    onDismiss()
                                } else {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.image_editor_save_failed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_check),
                            contentDescription = null,
                            tint = if (canSave) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.image_editor_apply),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (canSave) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            // Floating Bottom Editing Dock (outside hazeSource)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cobaltBlurSurface(
                            hazeState = editorHazeState,
                            shape = RoundedCornerShape(26.dp),
                            role = CobaltBlurSurfaceRole.CHROME,
                            surfaceColor = dockBg,
                            settings = blurSettings,
                            enabled = useBlur
                        )
                        .border(0.5.dp, borderColor, RoundedCornerShape(26.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AnimatedContent(
                            targetState = activeTool,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "editor_tool_panel"
                        ) { tool ->
                            when (tool) {
                                EditorTool.CROP_TRANSFORM -> {
                                    CropTransformControls(
                                        accentColor = accentColor,
                                        selectedAspect = selectedAspect,
                                        onRotateLeft = {
                                            rotationSteps = (rotationSteps + 3) % 4
                                            cropRect = cropRect.rotateCCW()
                                        },
                                        onRotateRight = {
                                            rotationSteps = (rotationSteps + 1) % 4
                                            cropRect = cropRect.rotateCW()
                                        },
                                        onFlipHorizontal = {
                                            flipHorizontal = !flipHorizontal
                                            cropRect = cropRect.flipH()
                                        },
                                        onFlipVertical = {
                                            flipVertical = !flipVertical
                                            cropRect = cropRect.flipV()
                                        },
                                        onSelectAspect = { preset ->
                                            selectedAspect = preset
                                            val preview = orientedPreviewBitmap
                                            if (preview != null) {
                                                val bmpAspect = preview.width.toFloat() / preview.height.toFloat().coerceAtLeast(1f)
                                                cropRect = preset.ratio?.let { targetRatio ->
                                                    snapCropToAspect(targetRatio, bmpAspect)
                                                } ?: NormalizedCropRect()
                                            }
                                        }
                                    )
                                }

                                EditorTool.ADJUST -> {
                                    val metricValue = when (activeAdjustMetric) {
                                        AdjustMetric.BRIGHTNESS -> brightness
                                        AdjustMetric.CONTRAST -> contrast
                                        AdjustMetric.SATURATION -> saturation
                                        AdjustMetric.WARMTH -> warmth
                                    }
                                    AdjustmentControls(
                                        accentColor = accentColor,
                                        activeMetric = activeAdjustMetric,
                                        activeValue = metricValue,
                                        hasChangesForMetric = { m ->
                                            when (m) {
                                                AdjustMetric.BRIGHTNESS -> brightness != 0f
                                                AdjustMetric.CONTRAST -> contrast != 0f
                                                AdjustMetric.SATURATION -> saturation != 0f
                                                AdjustMetric.WARMTH -> warmth != 0f
                                            }
                                        },
                                        onSelectMetric = { activeAdjustMetric = it },
                                        onValueChange = { v ->
                                            when (activeAdjustMetric) {
                                                AdjustMetric.BRIGHTNESS -> brightness = v
                                                AdjustMetric.CONTRAST -> contrast = v
                                                AdjustMetric.SATURATION -> saturation = v
                                                AdjustMetric.WARMTH -> warmth = v
                                            }
                                        }
                                    )
                                }

                                EditorTool.FILTERS -> {
                                    FilterPresetStrip(
                                        thumbnail = filterThumbnailBitmap,
                                        selectedFilter = selectedFilter,
                                        accentColor = accentColor,
                                        onSelectFilter = { selectedFilter = it }
                                    )
                                }

                                EditorTool.MARKUP -> {
                                    MarkupControls(
                                        accentColor = accentColor,
                                        canUndo = markupStrokes.isNotEmpty(),
                                        selectedColor = selectedMarkupColor,
                                        selectedStrokeIndex = selectedStrokeIndex,
                                        onSelectColor = { selectedMarkupColor = it },
                                        onSelectStrokeSize = { selectedStrokeIndex = it },
                                        onUndo = {
                                            if (markupStrokes.isNotEmpty()) {
                                                markupStrokes.removeAt(markupStrokes.lastIndex)
                                            }
                                        },
                                        onClearAll = {
                                            markupStrokes.clear()
                                        }
                                    )
                                }
                            }
                        }

                        // Primary 4-tool switcher row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorTool.entries.forEach { tool ->
                                val isSelected = tool == activeTool
                                val itemColor = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) accentColor.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                                        )
                                        .border(
                                            width = if (isSelected) 1.dp else 0.dp,
                                            color = if (isSelected) accentColor.copy(alpha = 0.45f) else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { activeTool = tool }
                                        .padding(vertical = 9.dp, horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(id = tool.iconRes),
                                        contentDescription = null,
                                        tint = itemColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(tool.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = itemColor,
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

    if (showDiscardDialog) {
        ExpressiveConfirmationDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = stringResource(R.string.image_editor_discard_title),
            message = stringResource(R.string.image_editor_discard_message),
            confirmButtonText = stringResource(R.string.image_editor_discard_confirm),
            onConfirm = {
                showDiscardDialog = false
                onDismiss()
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            isDestructive = true
        )
    }
}

@Composable
private fun CropTransformStage(
    previewBitmap: Bitmap,
    colorFilter: ColorFilter,
    displayRect: RectF,
    cropRect: NormalizedCropRect,
    lockedAspect: Float?,
    strokes: List<MarkupStroke>,
    onCropChange: (NormalizedCropRect) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val imageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
    val bitmapAspect = previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f)
    val latestCrop by rememberUpdatedState(cropRect)
    val latestLockedAspect by rememberUpdatedState(lockedAspect)
    val latestDisplayRect by rememberUpdatedState(displayRect)
    val latestBitmapAspect by rememberUpdatedState(bitmapAspect)
    var activeHandle by remember { mutableStateOf<CropHandle?>(null) }

    val handleHitRadiusPx = with(density) { 26.dp.toPx() }

    Canvas(
        modifier = modifier.pointerInput(previewBitmap) {
            detectDragGestures(
                onDragStart = { startOffset ->
                    val rect = latestDisplayRect
                    if (rect.width() <= 0f || rect.height() <= 0f) return@detectDragGestures
                    val norm = latestCrop
                    val cropLeftPx = rect.left + norm.left * rect.width()
                    val cropTopPx = rect.top + norm.top * rect.height()
                    val cropRightPx = rect.left + norm.right * rect.width()
                    val cropBottomPx = rect.top + norm.bottom * rect.height()
                    activeHandle = detectCropHandle(
                        point = startOffset,
                        left = cropLeftPx,
                        top = cropTopPx,
                        right = cropRightPx,
                        bottom = cropBottomPx,
                        hitRadius = handleHitRadiusPx
                    )
                },
                onDragEnd = { activeHandle = null },
                onDragCancel = { activeHandle = null },
                onDrag = { change, dragAmount ->
                    val handle = activeHandle ?: return@detectDragGestures
                    val rect = latestDisplayRect
                    if (rect.width() <= 0f || rect.height() <= 0f) return@detectDragGestures
                    change.consume()
                    val dxNorm = dragAmount.x / rect.width()
                    val dyNorm = dragAmount.y / rect.height()
                    onCropChange(
                        updateCropRectWithDrag(
                            current = latestCrop,
                            handle = handle,
                            dx = dxNorm,
                            dy = dyNorm,
                            lockedAspect = latestLockedAspect,
                            bitmapAspect = latestBitmapAspect
                        )
                    )
                }
            )
        }
    ) {
        val dstOffset = IntOffset(displayRect.left.roundToInt(), displayRect.top.roundToInt())
        val dstSize = IntSize(displayRect.width().roundToInt().coerceAtLeast(1), displayRect.height().roundToInt().coerceAtLeast(1))
        drawImage(
            image = imageBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(imageBitmap.width, imageBitmap.height),
            dstOffset = dstOffset,
            dstSize = dstSize,
            colorFilter = colorFilter
        )

        // Draw existing markup strokes inside oriented image bounds
        if (strokes.isNotEmpty()) {
            val basePx = min(displayRect.width(), displayRect.height())
            clipRect(
                left = displayRect.left,
                top = displayRect.top,
                right = displayRect.right,
                bottom = displayRect.bottom
            ) {
                strokes.forEach { stroke ->
                    drawNormalizedStroke(
                        stroke = stroke,
                        originX = displayRect.left,
                        originY = displayRect.top,
                        widthPx = displayRect.width(),
                        heightPx = displayRect.height(),
                        strokeWidthPx = stroke.widthRatio * basePx
                    )
                }
            }
        }

        // Dimmed mask outside active crop rectangle
        val cl = displayRect.left + cropRect.left * displayRect.width()
        val ct = displayRect.top + cropRect.top * displayRect.height()
        val cr = displayRect.left + cropRect.right * displayRect.width()
        val cb = displayRect.top + cropRect.bottom * displayRect.height()
        val scrimColor = Color.Black.copy(alpha = 0.62f)

        if (ct > displayRect.top) {
            drawRect(scrimColor, Offset(displayRect.left, displayRect.top), Size(displayRect.width(), ct - displayRect.top))
        }
        if (cb < displayRect.bottom) {
            drawRect(scrimColor, Offset(displayRect.left, cb), Size(displayRect.width(), displayRect.bottom - cb))
        }
        if (cl > displayRect.left) {
            drawRect(scrimColor, Offset(displayRect.left, ct), Size(cl - displayRect.left, cb - ct))
        }
        if (cr < displayRect.right) {
            drawRect(scrimColor, Offset(cr, ct), Size(displayRect.right - cr, cb - ct))
        }

        // Rule of thirds grid
        val cropW = cr - cl
        val cropH = cb - ct
        val gridAlpha = if (activeHandle != null) 0.55f else 0.28f
        val gridStroke = 0.8.dp.toPx()
        for (i in 1..2) {
            val x = cl + cropW * (i / 3f)
            val y = ct + cropH * (i / 3f)
            drawLine(Color.White.copy(alpha = gridAlpha), Offset(x, ct), Offset(x, cb), strokeWidth = gridStroke)
            drawLine(Color.White.copy(alpha = gridAlpha), Offset(cl, y), Offset(cr, y), strokeWidth = gridStroke)
        }

        // Outer crop border
        drawRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(cl, ct),
            size = Size(cropW, cropH),
            style = Stroke(width = 1.4.dp.toPx())
        )

        // Corner L-brackets
        val cornerLen = min(20.dp.toPx(), min(cropW, cropH) * 0.3f)
        val bracketStroke = 3.2.dp.toPx()
        val cap = StrokeCap.Round
        // Top-left
        drawLine(Color.White, Offset(cl, ct), Offset(cl + cornerLen, ct), bracketStroke, cap)
        drawLine(Color.White, Offset(cl, ct), Offset(cl, ct + cornerLen), bracketStroke, cap)
        // Top-right
        drawLine(Color.White, Offset(cr, ct), Offset(cr - cornerLen, ct), bracketStroke, cap)
        drawLine(Color.White, Offset(cr, ct), Offset(cr, ct + cornerLen), bracketStroke, cap)
        // Bottom-left
        drawLine(Color.White, Offset(cl, cb), Offset(cl + cornerLen, cb), bracketStroke, cap)
        drawLine(Color.White, Offset(cl, cb), Offset(cl, cb - cornerLen), bracketStroke, cap)
        // Bottom-right
        drawLine(Color.White, Offset(cr, cb), Offset(cr - cornerLen, cb), bracketStroke, cap)
        drawLine(Color.White, Offset(cr, cb), Offset(cr, cb - cornerLen), bracketStroke, cap)

        // Edge midpoint handles
        val edgeLen = min(22.dp.toPx(), min(cropW, cropH) * 0.25f)
        val midX = (cl + cr) / 2f
        val midY = (ct + cb) / 2f
        drawLine(Color.White, Offset(midX - edgeLen / 2f, ct), Offset(midX + edgeLen / 2f, ct), bracketStroke, cap)
        drawLine(Color.White, Offset(midX - edgeLen / 2f, cb), Offset(midX + edgeLen / 2f, cb), bracketStroke, cap)
        drawLine(Color.White, Offset(cl, midY - edgeLen / 2f), Offset(cl, midY + edgeLen / 2f), bracketStroke, cap)
        drawLine(Color.White, Offset(cr, midY - edgeLen / 2f), Offset(cr, midY + edgeLen / 2f), bracketStroke, cap)
    }
}

@Composable
private fun CroppedPreviewAndMarkupStage(
    previewBitmap: Bitmap,
    colorFilter: ColorFilter,
    displayRect: RectF,
    cropRect: NormalizedCropRect,
    strokes: List<MarkupStroke>,
    activeStrokePoints: List<Offset>,
    activeStrokeColor: Color,
    activeStrokeWidthRatio: Float,
    enableDrawing: Boolean,
    onActiveStrokeChange: (List<Offset>) -> Unit,
    onCommitStroke: (List<Offset>) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
    val latestDisplayRect by rememberUpdatedState(displayRect)
    val latestCrop by rememberUpdatedState(cropRect)
    val latestActivePoints by rememberUpdatedState(activeStrokePoints)
    val latestEnableDrawing by rememberUpdatedState(enableDrawing)

    fun toOrientedNorm(offset: Offset): Offset {
        val rect = latestDisplayRect
        val crop = latestCrop
        val localX = ((offset.x - rect.left) / rect.width().coerceAtLeast(1f)).coerceIn(0f, 1f)
        val localY = ((offset.y - rect.top) / rect.height().coerceAtLeast(1f)).coerceIn(0f, 1f)
        return Offset(
            x = (crop.left + localX * crop.width).coerceIn(0f, 1f),
            y = (crop.top + localY * crop.height).coerceIn(0f, 1f)
        )
    }

    Canvas(
        modifier = modifier.pointerInput(previewBitmap, cropRect, enableDrawing) {
            if (!latestEnableDrawing) return@pointerInput
            detectDragGestures(
                onDragStart = { startOffset ->
                    val rect = latestDisplayRect
                    if (rect.contains(startOffset.x, startOffset.y)) {
                        onActiveStrokeChange(listOf(toOrientedNorm(startOffset)))
                    }
                },
                onDrag = { change, _ ->
                    if (latestActivePoints.isNotEmpty()) {
                        change.consume()
                        onActiveStrokeChange(latestActivePoints + toOrientedNorm(change.position))
                    }
                },
                onDragEnd = {
                    if (latestActivePoints.isNotEmpty()) {
                        onCommitStroke(latestActivePoints)
                    }
                },
                onDragCancel = { onActiveStrokeChange(emptyList()) }
            )
        }
    ) {
        val srcLeft = (cropRect.left * imageBitmap.width).roundToInt().coerceIn(0, imageBitmap.width - 1)
        val srcTop = (cropRect.top * imageBitmap.height).roundToInt().coerceIn(0, imageBitmap.height - 1)
        val srcWidth = (cropRect.width * imageBitmap.width).roundToInt().coerceIn(1, imageBitmap.width - srcLeft)
        val srcHeight = (cropRect.height * imageBitmap.height).roundToInt().coerceIn(1, imageBitmap.height - srcTop)

        val dstOffset = IntOffset(displayRect.left.roundToInt(), displayRect.top.roundToInt())
        val dstSize = IntSize(displayRect.width().roundToInt().coerceAtLeast(1), displayRect.height().roundToInt().coerceAtLeast(1))

        drawImage(
            image = imageBitmap,
            srcOffset = IntOffset(srcLeft, srcTop),
            srcSize = IntSize(srcWidth, srcHeight),
            dstOffset = dstOffset,
            dstSize = dstSize,
            colorFilter = colorFilter
        )

        // Full oriented virtual canvas dimensions mapped onto displayRect so strokes line up seamlessly
        val fullW = displayRect.width() / cropRect.width.coerceAtLeast(0.001f)
        val fullH = displayRect.height() / cropRect.height.coerceAtLeast(0.001f)
        val fullOriginX = displayRect.left - cropRect.left * fullW
        val fullOriginY = displayRect.top - cropRect.top * fullH
        val basePx = min(fullW, fullH)

        clipRect(
            left = displayRect.left,
            top = displayRect.top,
            right = displayRect.right,
            bottom = displayRect.bottom
        ) {
            strokes.forEach { stroke ->
                drawNormalizedStroke(
                    stroke = stroke,
                    originX = fullOriginX,
                    originY = fullOriginY,
                    widthPx = fullW,
                    heightPx = fullH,
                    strokeWidthPx = stroke.widthRatio * basePx
                )
            }
            if (activeStrokePoints.size > 1) {
                drawNormalizedStroke(
                    stroke = MarkupStroke(
                        points = activeStrokePoints,
                        color = activeStrokeColor,
                        widthRatio = activeStrokeWidthRatio
                    ),
                    originX = fullOriginX,
                    originY = fullOriginY,
                    widthPx = fullW,
                    heightPx = fullH,
                    strokeWidthPx = activeStrokeWidthRatio * basePx
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNormalizedStroke(
    stroke: MarkupStroke,
    originX: Float,
    originY: Float,
    widthPx: Float,
    heightPx: Float,
    strokeWidthPx: Float
) {
    if (stroke.points.size < 2) return
    val path = Path().apply {
        val first = stroke.points.first()
        moveTo(originX + first.x * widthPx, originY + first.y * heightPx)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            lineTo(originX + pt.x * widthPx, originY + pt.y * heightPx)
        }
    }
    drawPath(
        path = path,
        color = stroke.color,
        style = Stroke(
            width = strokeWidthPx.coerceAtLeast(2f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

@Composable
private fun CropTransformControls(
    accentColor: Color,
    selectedAspect: CropAspectPreset,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onSelectAspect: (CropAspectPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Quick orientation transforms
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TransformActionPill(
                iconRes = R.drawable.ic_custom_rotate_left,
                label = stringResource(R.string.image_editor_rotate_left),
                onClick = onRotateLeft,
                modifier = Modifier.weight(1f)
            )
            TransformActionPill(
                iconRes = R.drawable.ic_custom_rotate_right,
                label = stringResource(R.string.image_editor_rotate_right),
                onClick = onRotateRight,
                modifier = Modifier.weight(1f)
            )
            TransformActionPill(
                iconRes = R.drawable.ic_custom_flip_horizontal,
                label = stringResource(R.string.image_editor_flip_h),
                onClick = onFlipHorizontal,
                modifier = Modifier.weight(1f)
            )
            TransformActionPill(
                iconRes = R.drawable.ic_custom_flip_vertical,
                label = stringResource(R.string.image_editor_flip_v),
                onClick = onFlipVertical,
                modifier = Modifier.weight(1f)
            )
        }

        // Aspect ratio presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CropAspectPreset.entries.forEach { preset ->
                val selected = preset == selectedAspect
                Surface(
                    onClick = { onSelectAspect(preset) },
                    shape = CircleShape,
                    color = if (selected) accentColor.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (selected) 1.dp else 0.5.dp,
                        color = if (selected) accentColor.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Text(
                        text = if (preset == CropAspectPreset.FREE) {
                            stringResource(R.string.image_editor_aspect_free)
                        } else preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransformActionPill(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = modifier.bounceClick()
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdjustmentControls(
    accentColor: Color,
    activeMetric: AdjustMetric,
    activeValue: Float,
    hasChangesForMetric: (AdjustMetric) -> Boolean,
    onSelectMetric: (AdjustMetric) -> Unit,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(activeMetric.labelRes),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val rounded = activeValue.roundToInt()
                Text(
                    text = if (rounded > 0) "+$rounded" else "$rounded",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (rounded != 0) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rounded != 0) {
                    Text(
                        text = stringResource(R.string.image_editor_reset),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onValueChange(0f) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        val clampedValue = activeValue.coerceIn(-100f, 100f)
        val sliderState = rememberSliderState(
            value = clampedValue,
            trackRange = -100f..100f
        )
        LaunchedEffect(clampedValue) {
            if (sliderState.value != clampedValue) {
                sliderState.value = clampedValue
            }
        }

        Slider(
            state = sliderState,
            onValueChange = { next ->
                sliderState.value = next
                onValueChange(next)
            },
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AdjustMetric.entries.forEach { metric ->
                val selected = metric == activeMetric
                val modified = hasChangesForMetric(metric)
                Surface(
                    onClick = { onSelectMetric(metric) },
                    shape = CircleShape,
                    color = if (selected) accentColor.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (selected) 1.dp else 0.5.dp,
                        color = if (selected) accentColor.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (modified) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = stringResource(metric.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPresetStrip(
    thumbnail: Bitmap?,
    selectedFilter: ImageFilterPreset,
    accentColor: Color,
    onSelectFilter: (ImageFilterPreset) -> Unit
) {
    val thumbImage = remember(thumbnail) { thumbnail?.asImageBitmap() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ImageFilterPreset.entries.forEach { preset ->
            val selected = preset == selectedFilter
            val filterMatrix = remember(preset) {
                ColorFilter.colorMatrix(
                    ColorMatrix(
                        buildEditColorMatrixFloats(
                            filter = preset,
                            brightness = 0f,
                            contrast = 0f,
                            saturation = 0f,
                            warmth = 0f
                        )
                    )
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectFilter(preset) }
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .border(
                            width = if (selected) 2.dp else 0.5.dp,
                            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp)
                        )
                ) {
                    if (thumbImage != null) {
                        Image(
                            bitmap = thumbImage,
                            contentDescription = stringResource(preset.labelRes),
                            contentScale = ContentScale.Crop,
                            colorFilter = filterMatrix,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Text(
                    text = stringResource(preset.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MarkupControls(
    accentColor: Color,
    canUndo: Boolean,
    selectedColor: Color,
    selectedStrokeIndex: Int,
    onSelectColor: (Color) -> Unit,
    onSelectStrokeSize: (Int) -> Unit,
    onUndo: () -> Unit,
    onClearAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MARKUP_COLORS.forEach { swatch ->
                    val selected = swatch == selectedColor
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                            .clickable { onSelectColor(swatch) }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(6.dp, 10.dp, 15.dp).forEachIndexed { idx, dotSize ->
                    val selected = idx == selectedStrokeIndex
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) accentColor.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                            )
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) accentColor else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { onSelectStrokeSize(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(selectedColor)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onUndo,
                enabled = canUndo,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (canUndo) 0.55f else 0.25f),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_undo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canUndo) 1f else 0.38f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.image_editor_markup_undo),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canUndo) 1f else 0.38f)
                    )
                }
            }
            Surface(
                onClick = onClearAll,
                enabled = canUndo,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (canUndo) 0.35f else 0.15f),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = if (canUndo) 1f else 0.38f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.image_editor_markup_clear),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = if (canUndo) 1f else 0.38f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CobaltFloatingIconPill(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    hazeState: HazeState,
    surfaceColor: Color,
    borderColor: Color,
    useBlur: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val blurSettings = LocalCobaltBlurSettings.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .cobaltBlurSurface(
                hazeState = hazeState,
                shape = CircleShape,
                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                surfaceColor = surfaceColor,
                settings = blurSettings,
                enabled = useBlur
            )
            .border(0.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .bounceClick()
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun fitAspectRect(stageW: Float, stageH: Float, aspect: Float): RectF {
    if (stageW <= 0f || stageH <= 0f || aspect <= 0f) return RectF(0f, 0f, 1f, 1f)
    val stageAspect = stageW / stageH
    val w: Float
    val h: Float
    if (aspect > stageAspect) {
        w = stageW
        h = stageW / aspect
    } else {
        h = stageH
        w = stageH * aspect
    }
    val left = (stageW - w) / 2f
    val top = (stageH - h) / 2f
    return RectF(left, top, left + w, top + h)
}

private fun snapCropToAspect(targetAspect: Float, bitmapAspect: Float): NormalizedCropRect {
    val normRatio = (targetAspect / bitmapAspect.coerceAtLeast(0.01f)).coerceIn(0.05f, 20f)
    val nw: Float
    val nh: Float
    if (normRatio >= 1f) {
        nw = 1f
        nh = (1f / normRatio).coerceIn(MIN_CROP_SPAN, 1f)
    } else {
        nh = 1f
        nw = normRatio.coerceIn(MIN_CROP_SPAN, 1f)
    }
    val left = (1f - nw) / 2f
    val top = (1f - nh) / 2f
    return NormalizedCropRect(left = left, top = top, right = left + nw, bottom = top + nh)
}

private fun detectCropHandle(
    point: Offset,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    hitRadius: Float
): CropHandle? {
    fun near(a: Float, b: Float) = abs(a - b) <= hitRadius
    val inX = point.x in (left - hitRadius)..(right + hitRadius)
    val inY = point.y in (top - hitRadius)..(bottom + hitRadius)
    if (!inX || !inY) return null

    if (near(point.x, left) && near(point.y, top)) return CropHandle.TOP_LEFT
    if (near(point.x, right) && near(point.y, top)) return CropHandle.TOP_RIGHT
    if (near(point.x, left) && near(point.y, bottom)) return CropHandle.BOTTOM_LEFT
    if (near(point.x, right) && near(point.y, bottom)) return CropHandle.BOTTOM_RIGHT

    val midX = (left + right) / 2f
    val midY = (top + bottom) / 2f
    val edgeThreshold = max(hitRadius, min(right - left, bottom - top) * 0.28f)
    if (near(point.y, top) && abs(point.x - midX) <= (right - left) / 2f) return CropHandle.TOP
    if (near(point.y, bottom) && abs(point.x - midX) <= (right - left) / 2f) return CropHandle.BOTTOM
    if (near(point.x, left) && abs(point.y - midY) <= (bottom - top) / 2f) return CropHandle.LEFT
    if (near(point.x, right) && abs(point.y - midY) <= (bottom - top) / 2f) return CropHandle.RIGHT

    if (point.x in (left - edgeThreshold * 0.25f)..(right + edgeThreshold * 0.25f) &&
        point.y in (top - edgeThreshold * 0.25f)..(bottom + edgeThreshold * 0.25f)
    ) {
        return CropHandle.BODY
    }
    return null
}

private fun updateCropRectWithDrag(
    current: NormalizedCropRect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    lockedAspect: Float?,
    bitmapAspect: Float
): NormalizedCropRect {
    if (handle == CropHandle.BODY) {
        val w = current.width
        val h = current.height
        val newLeft = (current.left + dx).coerceIn(0f, 1f - w)
        val newTop = (current.top + dy).coerceIn(0f, 1f - h)
        return NormalizedCropRect(newLeft, newTop, newLeft + w, newTop + h)
    }

    if (lockedAspect == null) {
        var l = current.left
        var t = current.top
        var r = current.right
        var b = current.bottom
        when (handle) {
            CropHandle.TOP_LEFT -> {
                l = (l + dx).coerceIn(0f, r - MIN_CROP_SPAN)
                t = (t + dy).coerceIn(0f, b - MIN_CROP_SPAN)
            }
            CropHandle.TOP_RIGHT -> {
                r = (r + dx).coerceIn(l + MIN_CROP_SPAN, 1f)
                t = (t + dy).coerceIn(0f, b - MIN_CROP_SPAN)
            }
            CropHandle.BOTTOM_LEFT -> {
                l = (l + dx).coerceIn(0f, r - MIN_CROP_SPAN)
                b = (b + dy).coerceIn(t + MIN_CROP_SPAN, 1f)
            }
            CropHandle.BOTTOM_RIGHT -> {
                r = (r + dx).coerceIn(l + MIN_CROP_SPAN, 1f)
                b = (b + dy).coerceIn(t + MIN_CROP_SPAN, 1f)
            }
            CropHandle.LEFT -> l = (l + dx).coerceIn(0f, r - MIN_CROP_SPAN)
            CropHandle.RIGHT -> r = (r + dx).coerceIn(l + MIN_CROP_SPAN, 1f)
            CropHandle.TOP -> t = (t + dy).coerceIn(0f, b - MIN_CROP_SPAN)
            CropHandle.BOTTOM -> b = (b + dy).coerceIn(t + MIN_CROP_SPAN, 1f)
            CropHandle.BODY -> Unit
        }
        return NormalizedCropRect(l, t, r, b)
    }

    // Aspect-locked resize around opposite corner/center
    val normRatio = (lockedAspect / bitmapAspect.coerceAtLeast(0.01f)).coerceIn(0.05f, 20f)
    val anchorX: Float
    val anchorY: Float
    var candW: Float
    var candH: Float
    val moveLeft: Boolean
    val moveTop: Boolean

    when (handle) {
        CropHandle.TOP_LEFT, CropHandle.LEFT, CropHandle.TOP -> {
            anchorX = current.right
            anchorY = current.bottom
            moveLeft = true
            moveTop = true
            val rawW = anchorX - (current.left + if (handle == CropHandle.TOP) 0f else dx)
            val rawH = anchorY - (current.top + if (handle == CropHandle.LEFT) 0f else dy)
            if (handle == CropHandle.TOP) {
                candH = rawH
                candW = candH * normRatio
            } else if (handle == CropHandle.LEFT) {
                candW = rawW
                candH = candW / normRatio
            } else {
                if (abs(dx) >= abs(dy)) {
                    candW = rawW
                    candH = candW / normRatio
                } else {
                    candH = rawH
                    candW = candH * normRatio
                }
            }
        }
        CropHandle.TOP_RIGHT -> {
            anchorX = current.left
            anchorY = current.bottom
            moveLeft = false
            moveTop = true
            val rawW = (current.right + dx) - anchorX
            val rawH = anchorY - (current.top + dy)
            if (abs(dx) >= abs(dy)) {
                candW = rawW
                candH = candW / normRatio
            } else {
                candH = rawH
                candW = candH * normRatio
            }
        }
        CropHandle.BOTTOM_LEFT -> {
            anchorX = current.right
            anchorY = current.top
            moveLeft = true
            moveTop = false
            val rawW = anchorX - (current.left + dx)
            val rawH = (current.bottom + dy) - anchorY
            if (abs(dx) >= abs(dy)) {
                candW = rawW
                candH = candW / normRatio
            } else {
                candH = rawH
                candW = candH * normRatio
            }
        }
        CropHandle.BOTTOM_RIGHT, CropHandle.RIGHT, CropHandle.BOTTOM -> {
            anchorX = current.left
            anchorY = current.top
            moveLeft = false
            moveTop = false
            val rawW = (current.right + if (handle == CropHandle.BOTTOM) 0f else dx) - anchorX
            val rawH = (current.bottom + if (handle == CropHandle.RIGHT) 0f else dy) - anchorY
            if (handle == CropHandle.BOTTOM) {
                candH = rawH
                candW = candH * normRatio
            } else if (handle == CropHandle.RIGHT) {
                candW = rawW
                candH = candW / normRatio
            } else {
                if (abs(dx) >= abs(dy)) {
                    candW = rawW
                    candH = candW / normRatio
                } else {
                    candH = rawH
                    candW = candH * normRatio
                }
            }
        }
        CropHandle.BODY -> return current
    }

    val maxW = if (moveLeft) anchorX else 1f - anchorX
    val maxH = if (moveTop) anchorY else 1f - anchorY
    val minW = max(MIN_CROP_SPAN, MIN_CROP_SPAN * normRatio)
    val clampedMaxW = min(maxW, maxH * normRatio)
    if (clampedMaxW < minW) return current

    candW = candW.coerceIn(minW, clampedMaxW)
    candH = (candW / normRatio).coerceIn(MIN_CROP_SPAN, maxH)

    val l = if (moveLeft) anchorX - candW else anchorX
    val r = if (moveLeft) anchorX else anchorX + candW
    val t = if (moveTop) anchorY - candH else anchorY
    val b = if (moveTop) anchorY else anchorY + candH
    return NormalizedCropRect(l, t, r, b)
}

private fun buildEditColorMatrixFloats(
    filter: ImageFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float
): FloatArray {
    val result = AndroidColorMatrix()

    // 1. Visual Filter Preset
    val presetMatrix = AndroidColorMatrix()
    when (filter) {
        ImageFilterPreset.ORIGINAL -> Unit
        ImageFilterPreset.VIVID -> {
            val sat = AndroidColorMatrix().apply { setSaturation(1.32f) }
            val con = AndroidColorMatrix(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, -15f,
                    0f, 1.12f, 0f, 0f, -15f,
                    0f, 0f, 1.12f, 0f, -15f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            presetMatrix.postConcat(sat)
            presetMatrix.postConcat(con)
        }
        ImageFilterPreset.WARM -> {
            presetMatrix.set(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 10f,
                    0f, 1.02f, 0f, 0f, 3f,
                    0f, 0f, 0.90f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        ImageFilterPreset.COOL -> {
            presetMatrix.set(
                floatArrayOf(
                    0.92f, 0f, 0f, 0f, -6f,
                    0f, 1.01f, 0f, 0f, 2f,
                    0f, 0f, 1.12f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        ImageFilterPreset.BW -> {
            presetMatrix.setSaturation(0f)
        }
        ImageFilterPreset.NOIR -> {
            val bw = AndroidColorMatrix().apply { setSaturation(0f) }
            val con = AndroidColorMatrix(
                floatArrayOf(
                    1.34f, 0f, 0f, 0f, -38f,
                    0f, 1.34f, 0f, 0f, -38f,
                    0f, 0f, 1.34f, 0f, -38f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            presetMatrix.postConcat(bw)
            presetMatrix.postConcat(con)
        }
        ImageFilterPreset.FADE -> {
            val sat = AndroidColorMatrix().apply { setSaturation(0.84f) }
            val lift = AndroidColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, 18f,
                    0f, 0.90f, 0f, 0f, 18f,
                    0f, 0f, 0.92f, 0f, 20f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            presetMatrix.postConcat(sat)
            presetMatrix.postConcat(lift)
        }
    }
    result.postConcat(presetMatrix)

    // 2. Saturation (-100..100)
    if (saturation != 0f) {
        val satFactor = (1f + saturation / 100f).coerceIn(0f, 2f)
        result.postConcat(AndroidColorMatrix().apply { setSaturation(satFactor) })
    }

    // 3. Contrast (-100..100)
    if (contrast != 0f) {
        val scale = if (contrast >= 0f) 1f + contrast * 0.01f else 1f + contrast * 0.007f
        val translate = 128f * (1f - scale)
        result.postConcat(
            AndroidColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    // 4. Brightness (-100..100)
    if (brightness != 0f) {
        val shift = brightness * 1.1f
        result.postConcat(
            AndroidColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, shift,
                    0f, 1f, 0f, 0f, shift,
                    0f, 0f, 1f, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    // 5. Warmth (-100..100)
    if (warmth != 0f) {
        val rShift = warmth * 0.30f
        val bShift = -warmth * 0.30f
        result.postConcat(
            AndroidColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, rShift,
                    0f, 1f, 0f, 0f, warmth * 0.06f,
                    0f, 0f, 1f, 0f, bShift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    return result.array.copyOf()
}

private suspend fun loadEditableBitmap(
    context: Context,
    path: String,
    maxDimension: Int
): Bitmap? {
    if (path.isBlank()) return null
    val rawBitmap = if (path.startsWith("http://") || path.startsWith("https://")) {
        runCatching {
            val loader = SingletonImageLoader.get(context)
            val req = ImageRequest.Builder(context)
                .data(path)
                .allowHardware(false)
                .build()
            (loader.execute(req) as? SuccessResult)?.image?.toBitmap()
        }.getOrNull()
    } else if (path.startsWith("content://")) {
        runCatching {
            val uri = Uri.parse(path)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
    } else {
        runCatching {
            val file = File(path)
            if (!file.isFile) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }.getOrNull()
    }
    if (rawBitmap == null) return null

    val exifRotation = getImageRotation(context, path)
    if (exifRotation == 0) return rawBitmap
    val matrix = Matrix().apply { postRotate(exifRotation.toFloat()) }
    return Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
}

private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (width / sample > maxDim || height / sample > maxDim) {
        sample *= 2
    }
    return sample
}

private fun downscaleIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDimension) return bitmap
    val scale = maxDimension.toFloat() / maxSide.toFloat()
    val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
    val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
}

private fun orientBitmap(
    source: Bitmap,
    rotationSteps: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean
): Bitmap {
    if (rotationSteps == 0 && !flipHorizontal && !flipVertical) return source
    val matrix = Matrix()
    if (rotationSteps != 0) {
        matrix.postRotate(rotationSteps * 90f)
    }
    if (flipHorizontal || flipVertical) {
        matrix.postScale(if (flipHorizontal) -1f else 1f, if (flipVertical) -1f else 1f)
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun renderFinalEditedBitmap(
    sourceBitmap: Bitmap,
    rotationSteps: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    cropRect: NormalizedCropRect,
    colorMatrixValues: FloatArray,
    strokes: List<MarkupStroke>
): Bitmap {
    val oriented = orientBitmap(sourceBitmap, rotationSteps, flipHorizontal, flipVertical)
    val ow = oriented.width
    val oh = oriented.height

    val srcLeft = (cropRect.left * ow).roundToInt().coerceIn(0, ow - 1)
    val srcTop = (cropRect.top * oh).roundToInt().coerceIn(0, oh - 1)
    val outW = (cropRect.width * ow).roundToInt().coerceIn(1, ow - srcLeft)
    val outH = (cropRect.height * oh).roundToInt().coerceIn(1, oh - srcTop)

    val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(output)

    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(AndroidColorMatrix(colorMatrixValues))
    }
    canvas.drawBitmap(
        oriented,
        Rect(srcLeft, srcTop, srcLeft + outW, srcTop + outH),
        Rect(0, 0, outW, outH),
        bitmapPaint
    )

    if (strokes.isNotEmpty()) {
        val baseDim = min(ow, oh).toFloat()
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            strokePaint.color = stroke.color.toArgb()
            strokePaint.strokeWidth = (stroke.widthRatio * baseDim).coerceAtLeast(3f)
            val path = AndroidPath().apply {
                val p0 = stroke.points.first()
                moveTo(p0.x * ow - srcLeft, p0.y * oh - srcTop)
                for (i in 1 until stroke.points.size) {
                    val p = stroke.points[i]
                    lineTo(p.x * ow - srcLeft, p.y * oh - srcTop)
                }
            }
            canvas.drawPath(path, strokePaint)
        }
    }

    if (oriented !== sourceBitmap) {
        oriented.recycle()
    }
    return output
}

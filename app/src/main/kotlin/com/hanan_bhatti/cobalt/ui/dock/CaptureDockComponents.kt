package com.hanan_bhatti.cobalt.ui.dock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.AudioCaptureState
import com.hanan_bhatti.cobalt.util.CaptureLiveNotificationHelper
import java.io.File

@Composable
private fun rememberOverlayPillColors(useBlur: Boolean): DockGlassColors {
    val base = rememberDockGlassColors(useBlur)
    return if (useBlur) {
        base
    } else {
        // Keep floating window overlays frosted and translucent even when cross-window blur is off.
        base.copy(
            cardContainer = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
            inputContainer = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
        )
    }
}

@Composable
fun CapturePillMenu(
    visible: Boolean,
    useBlur: Boolean = false,
    onScreenshot: () -> Unit,
    onScreenRecord: () -> Unit,
    onAudioRecord: () -> Unit,
    onOcr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockGlass = rememberOverlayPillColors(useBlur)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) +
            expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                expandFrom = Alignment.Bottom
            ) +
            scaleIn(
                initialScale = 0.95f,
                animationSpec = tween(160)
            ),
        exit = fadeOut(tween(120)) +
            shrinkVertically(
                animationSpec = tween(130),
                shrinkTowards = Alignment.Bottom
            ) +
            scaleOut(targetScale = 0.95f, animationSpec = tween(120)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = dockGlass.cardContainer,
            border = dockGlass.border,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CapturePillAction(
                    iconRes = R.drawable.ic_custom_screenshot,
                    label = stringResource(R.string.capture_pill_screenshot),
                    labelColor = dockGlass.primaryText,
                    onClick = onScreenshot
                )
                CapturePillAction(
                    iconRes = R.drawable.ic_custom_screen_record,
                    label = stringResource(R.string.capture_pill_screen_record),
                    labelColor = dockGlass.primaryText,
                    onClick = onScreenRecord
                )
                CapturePillAction(
                    iconRes = R.drawable.ic_custom_voice,
                    label = stringResource(R.string.capture_pill_audio),
                    labelColor = dockGlass.primaryText,
                    onClick = onAudioRecord
                )
                CapturePillAction(
                    iconRes = R.drawable.ic_custom_ocr,
                    label = stringResource(R.string.capture_pill_ocr),
                    labelColor = dockGlass.primaryText,
                    onClick = onOcr
                )
            }
        }
    }
}

@Composable
private fun CapturePillAction(
    iconRes: Int,
    label: String,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = labelColor.copy(alpha = 0.95f)
        )
    }
}

@Composable
fun AudioFloatingCaptureWidget(
    state: AudioCaptureState,
    isExpanded: Boolean,
    useBlur: Boolean = false,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onTogglePause: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit,
    onDragStart: () -> Unit = {},
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = isExpanded,
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(180)
            )) togetherWith (fadeOut(tween(120)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(120)
            )) using SizeTransform(
                clip = false,
                sizeAnimationSpec = { _, _ ->
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                }
            )
        },
        label = "audio_pill_expand",
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { onDragStart() },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragEnd() }
            ) { change, dragAmount ->
                change.consume()
                onDrag(dragAmount.x, dragAmount.y)
            }
        }
    ) { expanded ->
        if (expanded) {
            AudioWaveformCard(
                state = state,
                useBlur = useBlur,
                onTogglePause = onTogglePause,
                onStopAndSave = onStopAndSave,
                onDiscard = onDiscard,
                onCollapse = onCollapse
            )
        } else {
            AudioFloatingIndicatorPill(
                state = state,
                useBlur = useBlur,
                onExpand = onExpand
            )
        }
    }
}

@Composable
fun AudioFloatingIndicatorPill(
    state: AudioCaptureState,
    useBlur: Boolean = false,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockGlass = rememberOverlayPillColors(useBlur)
    val pulse = rememberInfiniteTransition(label = "rec_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = dockGlass.cardContainer,
        border = dockGlass.border,
        tonalElevation = if (useBlur) 0.dp else 6.dp,
        shadowElevation = if (useBlur) 4.dp else 10.dp,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.isPaused) MaterialTheme.colorScheme.outline
                        else Color(0xFFEF4444).copy(alpha = dotAlpha)
                    )
            )
            Icon(
                painter = painterResource(R.drawable.ic_custom_voice),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = CaptureLiveNotificationHelper.formatDuration(state.elapsedMs),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun AudioWaveformCard(
    state: AudioCaptureState,
    useBlur: Boolean = false,
    onTogglePause: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockGlass = rememberOverlayPillColors(useBlur)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = dockGlass.cardContainer,
        border = dockGlass.border,
        tonalElevation = if (useBlur) 0.dp else 8.dp,
        shadowElevation = if (useBlur) 4.dp else 14.dp,
        modifier = modifier.width(292.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.isPaused) MaterialTheme.colorScheme.outline
                                else Color(0xFFEF4444)
                            )
                    )
                    Text(
                        text = stringResource(
                            if (state.isPaused) R.string.capture_audio_paused
                            else R.string.capture_audio_recording
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = CaptureLiveNotificationHelper.formatDuration(state.elapsedMs),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(dockGlass.inputContainer)
                            .clickable(onClick = onCollapse)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.common_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(dockGlass.inputContainer)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bars = if (state.amplitudes.isEmpty()) List(32) { 0.08f } else state.amplitudes
                bars.forEach { amp ->
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height((amp * 34f).coerceAtLeast(4f).dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (state.isPaused) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onDiscard)
                ) {
                    Text(
                        text = stringResource(R.string.capture_discard),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onTogglePause)
                ) {
                    Text(
                        text = stringResource(
                            if (state.isPaused) R.string.capture_resume else R.string.capture_pause
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onStopAndSave)
                ) {
                    Text(
                        text = stringResource(R.string.capture_stop_save),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ScreenshotBatchPill(
    paths: List<String>,
    useBlur: Boolean = false,
    onOpenEditor: () -> Unit,
    onAddAnother: () -> Unit,
    onClear: () -> Unit,
    onDragStart: () -> Unit = {},
    onDrag: (dx: Float, dy: Float) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dockGlass = rememberOverlayPillColors(useBlur)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = dockGlass.cardContainer,
        border = dockGlass.border,
        tonalElevation = if (useBlur) 0.dp else 6.dp,
        shadowElevation = if (useBlur) 4.dp else 10.dp,
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { onDragStart() },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragEnd() }
            ) { change, dragAmount ->
                change.consume()
                onDrag(dragAmount.x, dragAmount.y)
            }
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.widthIn(max = 168.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(paths, key = { it }) { path ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable(onClick = onOpenEditor)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(File(path))
                                .size(96)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenEditor)
            ) {
                Text(
                    text = stringResource(R.string.capture_edit_short),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(dockGlass.inputContainer)
                    .clickable(onClick = onAddAnother)
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(dockGlass.inputContainer)
                    .clickable(onClick = onClear)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_close),
                    contentDescription = stringResource(R.string.common_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
fun ScreenRecordOptionsCard(
    recordMic: Boolean,
    recordSystemAudio: Boolean,
    useBlur: Boolean = false,
    onToggleMic: (Boolean) -> Unit,
    onToggleSystemAudio: (Boolean) -> Unit,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockGlass = rememberOverlayPillColors(useBlur)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = dockGlass.cardContainer,
        border = dockGlass.border,
        tonalElevation = if (useBlur) 0.dp else 8.dp,
        shadowElevation = if (useBlur) 4.dp else 14.dp,
        modifier = modifier.width(284.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_screen_record),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.capture_record_options_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(dockGlass.inputContainer)
                        .clickable(onClick = onDismiss)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.common_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = dockGlass.inputContainer,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    RecordAudioSwitchRow(
                        title = stringResource(R.string.capture_record_mic),
                        subtitle = stringResource(R.string.capture_record_mic_desc),
                        checked = recordMic,
                        onCheckedChange = onToggleMic
                    )
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        )
                        RecordAudioSwitchRow(
                            title = stringResource(R.string.capture_record_system),
                            subtitle = stringResource(R.string.capture_record_system_desc),
                            checked = recordSystemAudio,
                            onCheckedChange = onToggleSystemAudio
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onStart)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.capture_record_start),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordAudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
fun ScreenRecordCountdownBadge(
    secondsLeft: Int,
    useBlur: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dockGlass = rememberOverlayPillColors(useBlur)
    Surface(
        shape = CircleShape,
        color = dockGlass.cardContainer,
        border = dockGlass.border,
        tonalElevation = if (useBlur) 0.dp else 10.dp,
        shadowElevation = if (useBlur) 6.dp else 16.dp,
        modifier = modifier.size(88.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = secondsLeft,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 1.25f, animationSpec = tween(200))) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.75f, animationSpec = tween(140)))
                },
                label = "record_countdown"
            ) { count ->
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.TrashPolicy
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.MarkerOrange
import com.hanan_bhatti.cobalt.ui.theme.SkySticker
import com.hanan_bhatti.cobalt.ui.theme.SproutSticker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile

/**
 * Interactive, theme-adaptive Compose Canvas mascot ("Spotless Note Buddy") for the empty Trash
 * screen. Built purely with scalable vector geometry and spring physics (zero raster bloat).
 */
@Composable
fun TrashMascotEmptyState(
    trashEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    val hopY = remember { Animatable(0f) }
    val binWobble = remember { Animatable(0f) }
    val dusterKick = remember { Animatable(0f) }
    val sparkleBurst = remember { Animatable(0f) }

    var eyesClosed by remember { mutableStateOf(false) }
    var excited by remember { mutableStateOf(false) }
    var quipIndex by remember { mutableIntStateOf(0) }
    var reactionRevision by remember { mutableIntStateOf(0) }

    val quips = listOf(
        stringResource(R.string.trash_empty_quip_1),
        stringResource(R.string.trash_empty_quip_2),
        stringResource(R.string.trash_empty_quip_3, TrashPolicy.RETENTION_DAYS),
        stringResource(R.string.trash_empty_quip_4)
    )

    // Natural randomized eye blink loop (skipped when resting with Trash Off unless poked)
    LaunchedEffect(trashEnabled) {
        while (true) {
            delay(Random.nextLong(2400L, 4800L))
            if (trashEnabled && !excited) {
                eyesClosed = true
                delay(125L)
                eyesClosed = false
            }
        }
    }

    // Brief celebration state reset after tapping the mascot
    LaunchedEffect(reactionRevision) {
        if (reactionRevision > 0) {
            excited = true
            delay(1150L)
            excited = false
        }
    }

    val allowInfinite = LocalPerformanceProfile.current.allowInfiniteAnimations
    val idlePhase: Float
    val twinklePhase: Float
    if (allowInfinite) {
        val infinite = rememberInfiniteTransition(label = "trash_mascot_idle")
        idlePhase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "idle_phase"
        ).value
        twinklePhase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "twinkle_phase"
        ).value
    } else {
        idlePhase = 0f
        twinklePhase = 0f
    }

    val mascotDescription = stringResource(R.string.trash_buddy_a11y)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .semantics {
                    contentDescription = mascotDescription
                    role = Role.Image
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            scope.launch {
                                scaleX.animateTo(1.16f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                            }
                            scope.launch {
                                scaleY.animateTo(0.84f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                            }
                            scope.launch {
                                hopY.animateTo(10f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                            }
                            val released = tryAwaitRelease()
                            if (released) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                reactionRevision++
                                quipIndex = (quipIndex + 1) % quips.size
                            }
                            scope.launch {
                                scaleX.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
                            }
                            scope.launch {
                                scaleY.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
                            }
                            scope.launch {
                                hopY.animateTo(if (released) -22f else 0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
                                if (released) hopY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                            }
                            if (released) {
                                scope.launch {
                                    binWobble.animateTo(-14f, tween(90, easing = FastOutSlowInEasing))
                                    binWobble.animateTo(11f, tween(110, easing = FastOutSlowInEasing))
                                    binWobble.animateTo(0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
                                }
                                scope.launch {
                                    dusterKick.animateTo(22f, tween(110))
                                    dusterKick.animateTo(-14f, tween(120))
                                    dusterKick.animateTo(0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
                                }
                                scope.launch {
                                    sparkleBurst.snapTo(1f)
                                    sparkleBurst.animateTo(0f, tween(700, easing = FastOutSlowInEasing))
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val haloColor = if (trashEnabled) {
                colors.primaryContainer.copy(alpha = if (isDark) 0.20f else 0.42f)
            } else {
                colors.surfaceContainerHighest.copy(alpha = if (isDark) 0.35f else 0.65f)
            }
            val groundShadowColor = colors.onSurface.copy(alpha = if (isDark) 0.32f else 0.11f)
            val outlineColor = if (isDark) Color(0xFF232734) else Color(0xFF2D3142)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val u = size.minDimension / 240f
                val breathY = sin(idlePhase) * (if (trashEnabled) 3.5f else 2.2f) * u
                val breathTilt = sin(idlePhase * 0.5f) * 1.4f
                val bandanaFlutter = sin(idlePhase * 2f) * 7f
                val dusterSway = sin(idlePhase * 1.5f) * 5.5f + dusterKick.value

                // 1. Soft adaptive ambient backdrop circle
                val haloScale = 1f + sin(idlePhase) * 0.025f + sparkleBurst.value * 0.06f
                drawCircle(
                    color = haloColor,
                    radius = 88f * u * haloScale,
                    center = Offset(120f * u, 120f * u)
                )

                // 2. Ground shadows stay pinned to floor while mascot hops
                val hopRatio = (1f - ((-hopY.value) / 28f).coerceIn(0f, 0.35f))
                drawOval(
                    color = groundShadowColor,
                    topLeft = Offset(58f * u, 194f * u),
                    size = Size(72f * u * hopRatio, 13f * u * hopRatio)
                )
                drawOval(
                    color = groundShadowColor,
                    topLeft = Offset(146f * u, 195f * u),
                    size = Size(58f * u, 11f * u)
                )

                // 3. Spotless Note Buddy character
                translate(top = breathY + hopY.value * u) {
                    scale(scaleX = scaleX.value, scaleY = scaleY.value, pivot = Offset(94f * u, 188f * u)) {
                        rotate(degrees = breathTilt, pivot = Offset(94f * u, 165f * u)) {
                            drawNoteBuddy(
                                u = u,
                                isDark = isDark,
                                outlineColor = outlineColor,
                                trashEnabled = trashEnabled,
                                eyesClosed = eyesClosed,
                                excited = excited,
                                bandanaFlutter = bandanaFlutter,
                                dusterAngle = dusterSway
                            )
                        }
                    }
                }

                // 4. Empty tilted wastebasket on the right
                rotate(degrees = -12f + binWobble.value, pivot = Offset(174f * u, 182f * u)) {
                    drawEmptyBasket(u = u, isDark = isDark, outlineColor = outlineColor)
                }

                // 5. Four-point sparkles twinkling around the empty basket
                val sparkleAlpha = if (trashEnabled) 1f else 0.45f
                val burst = sparkleBurst.value
                drawFourPointSparkle(
                    center = Offset((42f - burst * 6f) * u, (72f - burst * 5f) * u),
                    radius = (8.5f + sin(twinklePhase) * 1.8f + burst * 3f) * u,
                    color = Color(0xFFFBBF24).copy(alpha = sparkleAlpha),
                    rotation = sin(twinklePhase) * 10f
                )
                drawFourPointSparkle(
                    center = Offset((170f + burst * 5f) * u, (56f - burst * 8f) * u),
                    radius = (11.5f + sin(twinklePhase + 1.4f) * 2.2f + burst * 4f) * u,
                    color = MarkerOrange.copy(alpha = sparkleAlpha),
                    rotation = sin(twinklePhase + 1f) * 12f
                )
                drawFourPointSparkle(
                    center = Offset((194f + burst * 7f) * u, (78f - burst * 3f) * u),
                    radius = (7.2f + sin(twinklePhase + 2.6f) * 1.6f + burst * 2.5f) * u,
                    color = SkySticker.copy(alpha = sparkleAlpha),
                    rotation = -sin(twinklePhase) * 10f
                )
                drawFourPointSparkle(
                    center = Offset((156f - burst * 3f) * u, (88f - burst * 6f) * u),
                    radius = (6.8f + sin(twinklePhase + 3.8f) * 1.5f + burst * 2f) * u,
                    color = Color(0xFFFBBF24).copy(alpha = sparkleAlpha),
                    rotation = 15f
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (trashEnabled) stringResource(R.string.trash_is_empty) else stringResource(R.string.trash_empty_off_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (trashEnabled) {
            AnimatedContent(
                targetState = quipIndex,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "trash_empty_quip"
            ) { index ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.surfaceContainerLow
                ) {
                    Text(
                        text = quips[index],
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.trash_empty_off_subtitle, TrashPolicy.RETENTION_DAYS),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun DrawScope.drawNoteBuddy(
    u: Float,
    isDark: Boolean,
    outlineColor: Color,
    trashEnabled: Boolean,
    eyesClosed: Boolean,
    excited: Boolean,
    bandanaFlutter: Float,
    dusterAngle: Float
) {
    val strokeW = 2.8f * u
    val paperFill = if (isDark) Color(0xFFF6F1E6) else Color(0xFFFFFDF7)
    val paperShade = Color(0xFFE7DFCF)
    val lineColor = Color(0xFFD9CFC0)
    val marginColor = Color(0xFFF29C8E).copy(alpha = 0.65f)
    val bandanaColor = MarkerOrange
    val bandanaDark = Color(0xFFD94F04)

    // Stubby feet
    val footLeft = Rect(72f * u, 168f * u, 88f * u, 194f * u)
    val footRight = Rect(102f * u, 168f * u, 118f * u, 194f * u)
    for (foot in listOf(footLeft, footRight)) {
        drawRoundRect(
            color = paperFill,
            topLeft = foot.topLeft,
            size = foot.size,
            cornerRadius = CornerRadius(8f * u, 8f * u)
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = foot.topLeft,
            size = foot.size,
            cornerRadius = CornerRadius(8f * u, 8f * u),
            style = Stroke(width = strokeW)
        )
    }

    // Bandana fluttering tails behind left edge
    rotate(degrees = bandanaFlutter, pivot = Offset(52f * u, 96f * u)) {
        val tailPath = Path().apply {
            moveTo(52f * u, 95f * u)
            quadraticTo(33f * u, 86f * u, 28f * u, 92f * u)
            quadraticTo(35f * u, 98f * u, 47f * u, 99f * u)
            quadraticTo(35f * u, 104f * u, 31f * u, 111f * u)
            quadraticTo(42f * u, 111f * u, 52f * u, 102f * u)
            close()
        }
        drawPath(tailPath, color = bandanaColor, style = Fill)
        drawPath(tailPath, color = outlineColor, style = Stroke(width = strokeW * 0.9f, join = StrokeJoin.Round))
    }

    // Right stubby arm holding basket rim
    val rightArm = Path().apply {
        moveTo(138f * u, 128f * u)
        quadraticTo(156f * u, 126f * u, 155f * u, 138f * u)
        quadraticTo(152f * u, 146f * u, 138f * u, 144f * u)
        close()
    }
    drawPath(rightArm, color = paperFill)
    drawPath(rightArm, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Main rounded notebook sheet with folded top-right dog-ear corner
    val fold = 22f * u
    val left = 48f * u
    val top = 46f * u
    val right = 140f * u
    val bottom = 176f * u
    val r = 14f * u

    val bodyPath = Path().apply {
        moveTo(left + r, top)
        lineTo(right - fold, top)
        lineTo(right, top + fold)
        lineTo(right, bottom - r)
        quadraticTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadraticTo(left, bottom, left, bottom - r)
        lineTo(left, top + r)
        quadraticTo(left, top, left + r, top)
        close()
    }
    drawPath(bodyPath, color = paperFill)

    // Subtle right/bottom paper bevel shading
    val shadePath = Path().apply {
        moveTo(left + r, bottom - 6f * u)
        lineTo(right - r, bottom - 6f * u)
        quadraticTo(right - 4f * u, bottom - 6f * u, right - 5f * u, bottom - r)
        lineTo(right, bottom - r)
        quadraticTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadraticTo(left, bottom, left, bottom - r)
        lineTo(left + 4f * u, bottom - r)
        quadraticTo(left + 4f * u, bottom - 6f * u, left + r, bottom - 6f * u)
        close()
    }
    drawPath(shadePath, color = paperShade)

    // Notebook lines (left margin + faint ruled rows)
    drawLine(
        color = marginColor,
        start = Offset(left + 16f * u, top + 6f * u),
        end = Offset(left + 16f * u, bottom - 10f * u),
        strokeWidth = 1.6f * u
    )
    for (rowY in listOf(76f, 94f, 112f, 152f)) {
        drawLine(
            color = lineColor,
            start = Offset(left + 10f * u, rowY * u),
            end = Offset(right - 10f * u, rowY * u),
            strokeWidth = 1.3f * u,
            cap = StrokeCap.Round
        )
    }

    // Crisp outer outline on paper body
    drawPath(bodyPath, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Dog-ear folded corner flap
    val cornerPath = Path().apply {
        moveTo(right - fold, top)
        lineTo(right - fold, top + fold - 4f * u)
        quadraticTo(right - fold, top + fold, right - fold + 4f * u, top + fold)
        lineTo(right, top + fold)
        close()
    }
    drawPath(cornerPath, color = paperShade)
    drawPath(cornerPath, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Orange neck bandana draped cleanly across lower body
    val bandanaPath = Path().apply {
        moveTo(left + 1f * u, 116f * u)
        quadraticTo(94f * u, 136f * u, right - 1f * u, 116f * u)
        lineTo(right - 1f * u, 130f * u)
        quadraticTo(94f * u, 154f * u, left + 1f * u, 130f * u)
        close()
    }
    drawPath(bandanaPath, color = bandanaColor)
    drawLine(
        color = bandanaDark,
        start = Offset(left + 12f * u, 128f * u),
        end = Offset(right - 12f * u, 128f * u),
        strokeWidth = 2f * u,
        cap = StrokeCap.Round
    )
    drawPath(bandanaPath, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Rosy cheeks
    val cheekColor = Color(0xFFFF8A65).copy(alpha = 0.55f)
    drawOval(color = cheekColor, topLeft = Offset(66f * u, 96f * u), size = Size(12f * u, 7f * u))
    drawOval(color = cheekColor, topLeft = Offset(110f * u, 96f * u), size = Size(12f * u, 7f * u))

    // Expressive eyes
    val leftEyeCenter = Offset(79f * u, 88f * u)
    val rightEyeCenter = Offset(109f * u, 88f * u)
    if (!trashEnabled && !excited) {
        // Resting closed eyelids when Trash is off
        for (eye in listOf(leftEyeCenter, rightEyeCenter)) {
            drawArc(
                color = outlineColor,
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(eye.x - 7f * u, eye.y - 3f * u),
                size = Size(14f * u, 8f * u),
                style = Stroke(width = 2.6f * u, cap = StrokeCap.Round)
            )
        }
    } else if (eyesClosed) {
        for (eye in listOf(leftEyeCenter, rightEyeCenter)) {
            drawLine(
                color = outlineColor,
                start = Offset(eye.x - 6f * u, eye.y),
                end = Offset(eye.x + 6f * u, eye.y),
                strokeWidth = 2.8f * u,
                cap = StrokeCap.Round
            )
        }
    } else {
        // Left eye winks cheerfully on tap celebration or smiles warmly; right eye gleams big!
        if (excited) {
            drawArc(
                color = outlineColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(leftEyeCenter.x - 7f * u, leftEyeCenter.y - 4f * u),
                size = Size(14f * u, 9f * u),
                style = Stroke(width = 2.8f * u, cap = StrokeCap.Round)
            )
        } else {
            drawCircle(color = outlineColor, radius = 6.2f * u, center = leftEyeCenter)
            drawCircle(color = Color.White, radius = 2.3f * u, center = Offset(leftEyeCenter.x + 1.8f * u, leftEyeCenter.y - 1.8f * u))
        }
        drawCircle(color = outlineColor, radius = 6.8f * u, center = rightEyeCenter)
        drawCircle(color = Color.White, radius = 2.5f * u, center = Offset(rightEyeCenter.x + 2f * u, rightEyeCenter.y - 2f * u))
        drawCircle(color = Color.White, radius = 1.1f * u, center = Offset(rightEyeCenter.x - 2f * u, rightEyeCenter.y + 2f * u))
    }

    // Expressive mouth
    if (excited) {
        val grinPath = Path().apply {
            moveTo(86f * u, 96f * u)
            lineTo(102f * u, 96f * u)
            quadraticTo(101f * u, 108f * u, 94f * u, 108f * u)
            quadraticTo(87f * u, 108f * u, 86f * u, 96f * u)
            close()
        }
        drawPath(grinPath, color = outlineColor)
        drawArc(
            color = Color(0xFFFF7A7A),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(89.5f * u, 101f * u),
            size = Size(9f * u, 6f * u)
        )
        drawPath(grinPath, color = outlineColor, style = Stroke(width = 2f * u, join = StrokeJoin.Round))
    } else if (!trashEnabled) {
        drawLine(
            color = outlineColor,
            start = Offset(90f * u, 100f * u),
            end = Offset(98f * u, 100f * u),
            strokeWidth = 2.4f * u,
            cap = StrokeCap.Round
        )
    } else {
        drawArc(
            color = outlineColor,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(87f * u, 94f * u),
            size = Size(14f * u, 10f * u),
            style = Stroke(width = 2.6f * u, cap = StrokeCap.Round)
        )
    }

    // Left arm + animated green feather duster
    rotate(degrees = dusterAngle, pivot = Offset(48f * u, 134f * u)) {
        // Duster wooden handle
        drawLine(
            color = Color(0xFFB46B38),
            start = Offset(40f * u, 146f * u),
            end = Offset(68f * u, 125f * u),
            strokeWidth = 5.5f * u,
            cap = StrokeCap.Round
        )
        drawLine(
            color = outlineColor,
            start = Offset(40f * u, 146f * u),
            end = Offset(68f * u, 125f * u),
            strokeWidth = strokeW * 0.75f,
            cap = StrokeCap.Round
        )
        // Green feather head
        val plumePath = Path().apply {
            moveTo(64f * u, 128f * u)
            quadraticTo(64f * u, 108f * u, 77f * u, 106f * u)
            quadraticTo(82f * u, 114f * u, 90f * u, 110f * u)
            quadraticTo(90f * u, 120f * u, 96f * u, 121f * u)
            quadraticTo(86f * u, 132f * u, 76f * u, 136f * u)
            quadraticTo(71f * u, 134f * u, 64f * u, 128f * u)
            close()
        }
        drawPath(plumePath, color = SproutSticker)
        drawLine(
            color = Color(0xFF86EFAC),
            start = Offset(68f * u, 126f * u),
            end = Offset(85f * u, 117f * u),
            strokeWidth = 2.2f * u,
            cap = StrokeCap.Round
        )
        drawPath(plumePath, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

        // Arm curving around handle
        val armPath = Path().apply {
            moveTo(48f * u, 116f * u)
            quadraticTo(28f * u, 128f * u, 42f * u, 145f * u)
            quadraticTo(52f * u, 150f * u, 57f * u, 140f * u)
            quadraticTo(50f * u, 133f * u, 48f * u, 128f * u)
            close()
        }
        drawPath(armPath, color = paperFill)
        drawPath(armPath, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawEmptyBasket(
    u: Float,
    isDark: Boolean,
    outlineColor: Color
) {
    val strokeW = 2.8f * u
    val left = 144f * u
    val right = 204f * u
    val rimTop = 104f * u
    val rimH = 26f * u
    val bottomY = 186f * u

    val bodyGradient = Brush.horizontalGradient(
        colors = if (isDark) {
            listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFF64748B))
        } else {
            listOf(Color(0xFFCBD5E1), Color(0xFFE2E8F0), Color(0xFF94A3B8))
        },
        startX = left,
        endX = right
    )

    val binBody = Path().apply {
        moveTo(left, rimTop + rimH / 2f)
        lineTo(left + 7f * u, bottomY - 8f * u)
        quadraticTo(174f * u, bottomY + 6f * u, right - 7f * u, bottomY - 8f * u)
        lineTo(right, rimTop + rimH / 2f)
        close()
    }
    drawPath(binBody, brush = bodyGradient)
    drawPath(binBody, color = outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Rim lip + hollow empty interior
    drawOval(
        color = if (isDark) Color(0xFFE2E8F0) else Color(0xFFF1F5F9),
        topLeft = Offset(left - 2f * u, rimTop),
        size = Size(right - left + 4f * u, rimH)
    )
    drawOval(
        color = outlineColor,
        topLeft = Offset(left - 2f * u, rimTop),
        size = Size(right - left + 4f * u, rimH),
        style = Stroke(width = strokeW)
    )

    val innerLeft = left + 5f * u
    val innerWidth = right - left - 10f * u
    val innerBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF334155), Color(0xFF64748B)),
        startY = rimTop + 4f * u,
        endY = rimTop + rimH - 3f * u
    )
    drawOval(
        brush = innerBrush,
        topLeft = Offset(innerLeft, rimTop + 4f * u),
        size = Size(innerWidth, rimH - 8f * u)
    )
    drawOval(
        color = outlineColor,
        topLeft = Offset(innerLeft, rimTop + 4f * u),
        size = Size(innerWidth, rimH - 8f * u),
        style = Stroke(width = strokeW * 0.85f)
    )
}

private fun DrawScope.drawFourPointSparkle(
    center: Offset,
    radius: Float,
    color: Color,
    rotation: Float = 0f
) {
    rotate(degrees = rotation, pivot = center) {
        val inner = radius * 0.24f
        val star = Path().apply {
            moveTo(center.x, center.y - radius)
            quadraticTo(center.x, center.y, center.x + radius, center.y)
            quadraticTo(center.x, center.y, center.x, center.y + radius)
            quadraticTo(center.x, center.y, center.x - radius, center.y)
            quadraticTo(center.x, center.y, center.x, center.y - radius)
            close()
        }
        drawPath(star, color = color)
        drawCircle(color = Color.White.copy(alpha = color.alpha * 0.35f), radius = inner, center = center)
    }
}

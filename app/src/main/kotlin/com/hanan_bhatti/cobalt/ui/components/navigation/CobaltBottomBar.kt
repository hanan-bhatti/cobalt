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

package com.hanan_bhatti.cobalt.ui.components.navigation

import androidx.compose.ui.platform.testTag
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.adaptiveSpring
import com.hanan_bhatti.cobalt.ui.components.common.adaptiveTween
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled

data class CobaltBottomBarItem(
    val route: String,
    val iconResId: Int,
    val label: String,
    val selectedIconResId: Int? = null
)

@OptIn(ExperimentalHazeApi::class)
@Composable
fun CobaltBottomBar(
    items: List<CobaltBottomBarItem>,
    currentRoute: String?,
    hazeState: HazeState,
    viewModel: CobaltViewModel,
    useMaterialNavBar: Boolean = false,
    onNavigate: (String) -> Unit
) {
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val blurSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)

    AnimatedContent(
        targetState = useMaterialNavBar,
        transitionSpec = {
            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
        },
        label = "bottomBarStyleTransition"
    ) { materialStyle ->
        if (materialStyle) {
            CobaltMaterialNavigationBar(
                items = items,
                currentRoute = currentRoute,
                hazeState = hazeState,
                useBlur = useBlur,
                blurSurfaceColor = blurSurfaceColor,
                blurSettings = blurSettings,
                onNavigate = onNavigate
            )
        } else {
            CobaltFloatingNavigationBar(
                items = items,
                currentRoute = currentRoute,
                hazeState = hazeState,
                useBlur = useBlur,
                blurSurfaceColor = blurSurfaceColor,
                blurSettings = blurSettings,
                onNavigate = onNavigate
            )
        }
    }
}

@Composable
private fun CobaltMaterialNavigationBar(
    items: List<CobaltBottomBarItem>,
    currentRoute: String?,
    hazeState: HazeState,
    useBlur: Boolean,
    blurSurfaceColor: Color,
    blurSettings: CobaltBlurSettings,
    onNavigate: (String) -> Unit
) {
    val barModifier = Modifier
        .fillMaxWidth()
        .cobaltBlurSurface(
            hazeState = hazeState,
            role = CobaltBlurSurfaceRole.CHROME,
            surfaceColor = blurSurfaceColor,
            settings = blurSettings,
            enabled = useBlur
        )
    Column(modifier = barModifier) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
        NavigationBar(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets
        ) {
            items.forEach { item ->
                val isSelected = currentRoute == item.route
                val currentIconRes = if (isSelected && item.selectedIconResId != null) item.selectedIconResId else item.iconResId
                NavigationBarItem(
                    modifier = Modifier.testTag("nav_${item.route}"),
                    selected = isSelected,
                    onClick = {
                        if (!isSelected) {
                            onNavigate(item.route)
                        }
                    },
                    icon = {
                        Icon(
                            painter = painterResource(id = currentIconRes),
                            contentDescription = item.label,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    label = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
internal fun CobaltFloatingNavigationBar(
    items: List<CobaltBottomBarItem>,
    currentRoute: String?,
    hazeState: HazeState,
    useBlur: Boolean,
    blurSurfaceColor: Color,
    blurSettings: CobaltBlurSettings,
    onNavigate: (String) -> Unit
) {
    val pillShape = RoundedCornerShape(32.dp)
    val rowModifier = Modifier
        .fillMaxWidth()
        .cobaltBlurSurface(
            hazeState = hazeState,
            shape = pillShape,
            role = CobaltBlurSurfaceRole.CHROME,
            surfaceColor = blurSurfaceColor,
            settings = blurSettings,
            enabled = useBlur
        )
        // Absorb pointer hit-testing across the pill surface (including gaps between icons)
        // so taps/drags do not pass through to content beneath the floating bar.
        .pointerInput(Unit) {}
        .padding(horizontal = 4.dp, vertical = 8.dp)

    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    var lastSelectedIndex by remember { mutableIntStateOf(selectedIndex) }
    val selectionImpulse = remember { Animatable(0f) }
    val perfProfile = LocalPerformanceProfile.current

    val fluidColorEasing = remember { CubicBezierEasing(0.32f, 0.72f, 0f, 1f) }
    LaunchedEffect(selectedIndex, perfProfile.motionTier) {
        if (lastSelectedIndex != selectedIndex) {
            lastSelectedIndex = selectedIndex
            if (perfProfile.motionTier.level >= com.hanan_bhatti.cobalt.core.performance.MotionTier.BALANCED.level) {
                selectionImpulse.snapTo(1f)
                selectionImpulse.animateTo(
                    targetValue = 0f,
                    animationSpec = perfProfile.adaptiveSpring(
                        dampingRatio = 0.46f,
                        stiffness = 260f
                    )
                )
            } else {
                selectionImpulse.snapTo(0f)
            }
        }
    }

    Box(
        modifier = Modifier
            .padding(start = 16.dp, bottom = 16.dp, end = 92.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = currentRoute == item.route
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val pressScale by animateFloatAsState(
                    targetValue = if (isPressed && perfProfile.motionTier != com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL) 0.88f else 1f,
                    animationSpec = perfProfile.adaptiveSpring(
                        dampingRatio = 0.50f,
                        stiffness = 420f,
                        reducedTweenMillis = 100
                    ),
                    label = "pressScale"
                )

                val backgroundColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = perfProfile.adaptiveTween(240, easing = fluidColorEasing),
                    label = "backgroundColor"
                )

                val iconColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = perfProfile.adaptiveTween(240, easing = fluidColorEasing),
                    label = "iconColor"
                )

                val horizontalPadding by animateDpAsState(
                    targetValue = if (isSelected) 12.dp else 8.dp,
                    animationSpec = perfProfile.adaptiveSpring(
                        dampingRatio = 0.60f,
                        stiffness = 300f,
                        reducedTweenMillis = 120
                    ),
                    label = "horizontalPadding"
                )

                val distanceFromSelected = index - selectedIndex

                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            val impulse = selectionImpulse.value
                            if (distanceFromSelected == 0) {
                                // Rubber-band stretch & squash on the active capsule
                                scaleX = (1f + impulse * 0.10f) * pressScale
                                scaleY = (1f - impulse * 0.07f) * pressScale
                            } else {
                                // Neighboring icons recoil outward and compress proportionally by distance
                                val absDist = abs(distanceFromSelected)
                                val falloff = 1f / (absDist * 0.85f + 0.15f)
                                val direction = if (distanceFromSelected < 0) -1f else 1f
                                val maxPushPx = 6.dp.toPx()
                                translationX = maxPushPx * direction * falloff * impulse
                                val neighborScale = (1f - 0.11f * falloff * impulse) * pressScale
                                scaleX = neighborScale
                                scaleY = neighborScale
                            }
                        }
                        .testTag("nav_${item.route}")
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            if (!isSelected) {
                                onNavigate(item.route)
                            }
                        }
                        .background(backgroundColor)
                        .padding(horizontal = horizontalPadding, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val currentIconRes = if (isSelected && item.selectedIconResId != null) item.selectedIconResId else item.iconResId
                    Icon(
                        painter = painterResource(id = currentIconRes),
                        contentDescription = item.label,
                        tint = iconColor,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                if (isSelected) {
                                    val pop = 1f + selectionImpulse.value * 0.14f
                                    scaleX = pop
                                    scaleY = pop
                                }
                            }
                    )

                    AnimatedVisibility(
                        visible = isSelected,
                        enter = fadeIn(animationSpec = tween(220, easing = fluidColorEasing)) + expandHorizontally(
                            animationSpec = spring(
                                dampingRatio = 0.58f,
                                stiffness = 300f
                            ),
                            expandFrom = Alignment.Start
                        ),
                        exit = fadeOut(animationSpec = tween(150, easing = fluidColorEasing)) + shrinkHorizontally(
                            animationSpec = spring(
                                dampingRatio = 0.74f,
                                stiffness = 340f
                            ),
                            shrinkTowards = Alignment.Start
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = item.label,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

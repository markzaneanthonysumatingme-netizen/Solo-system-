package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.viewmodel.AppTab

/**
 * Floating Dark Liquid Glass capsule navigation bar.
 *
 * Performance: The stretching active pill is laid out once at 1-slot width and driven
 * exclusively through GPU [graphicsLayer] `translationX` + `scaleX` (zero relayout per frame).
 */
@Composable
fun FluidFloatingBottomBar(
    tabs: List<AppTab>,
    selectedTab: AppTab,
    tabIcons: (AppTab) -> Pair<ImageVector, ImageVector>,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppColors
    val isDark = palette.isDark
    val reducedMotion = LocalReducedMotion.current
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    var previousIndex by remember { mutableIntStateOf(selectedIndex) }
    val movingRight = selectedIndex >= previousIndex

    val startEdgeSpec = when {
        reducedMotion -> tween<Float>(0)
        movingRight -> FluidMotion.trailingEdgeSpring
        else -> FluidMotion.leadingEdgeSpring
    }
    val endEdgeSpec = when {
        reducedMotion -> tween<Float>(0)
        movingRight -> FluidMotion.leadingEdgeSpring
        else -> FluidMotion.trailingEdgeSpring
    }

    val animatedStart by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = startEdgeSpec,
        label = "nav_pill_start"
    )
    val animatedEnd by animateFloatAsState(
        targetValue = (selectedIndex + 1).toFloat(),
        animationSpec = endEdgeSpec,
        label = "nav_pill_end"
    )

    if (previousIndex != selectedIndex) previousIndex = selectedIndex

    val dockShape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(26.dp)

    val pillFillBrush = remember(palette.primary, isDark) {
        Brush.verticalGradient(
            colors = listOf(
                palette.primary.copy(alpha = if (isDark) 0.24f else 0.16f),
                palette.primary.copy(alpha = if (isDark) 0.10f else 0.07f)
            )
        )
    }
    val pillRimColor = remember(palette.primary, isDark) {
        palette.primary.copy(alpha = if (isDark) 0.42f else 0.28f)
    }
    val dockBorder = glassBorderStroke()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = glassFillColor(baseColor = palette.dockBg, isDock = true),
            shape = dockShape,
            border = dockBorder,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 14.dp else 10.dp,
                    shape = dockShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.09f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.09f)
                )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .glassSpecularSheen(isDark, strength = 0.90f)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val slotCount = tabs.size.coerceAtLeast(1)
                val slotWidthPx = constraints.maxWidth.toFloat() / slotCount
                val slotWidthDp = with(LocalDensity.current) { slotWidthPx.toDp() }

                // GPU-only sliding/stretching glass active pill indicator (zero per-frame relayout)
                Box(
                    modifier = Modifier
                        .width(slotWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            val clampedStart = animatedStart.coerceIn(0f, slotCount.toFloat())
                            val clampedEnd = animatedEnd.coerceIn(0f, slotCount.toFloat())
                            val span = (clampedEnd - clampedStart).coerceAtLeast(0.68f)
                            translationX = clampedStart * slotWidthPx
                            scaleX = span
                        }
                        .clip(pillShape)
                        .background(pillFillBrush)
                        .border(BorderStroke(0.85.dp, pillRimColor), pillShape)
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val (activeIcon, inactiveIcon) = tabIcons(tab)
                        val interactionSource = remember { MutableInteractionSource() }

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) palette.primary else palette.textSecondary,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 0 else FluidMotion.SMALL_INTERACTION_MS,
                                easing = FluidMotion.smoothEasing
                            ),
                            label = "nav_tint_${tab.name}"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected && !reducedMotion) 1.06f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else FluidMotion.snappySpring,
                            label = "nav_scale_${tab.name}"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp))
                                .fluidPressScale(interactionSource, pressedScale = 0.93f)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelectTab(tab) }
                                )
                                .semantics {
                                    selected = isSelected
                                    contentDescription = tab.label
                                }
                                .testTag("nav_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) activeIcon else inactiveIcon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.navLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

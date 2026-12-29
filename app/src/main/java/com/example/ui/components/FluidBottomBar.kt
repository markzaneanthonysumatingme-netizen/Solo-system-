package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.viewmodel.AppTab
import kotlin.math.roundToInt

/**
 * Floating rounded bottom navigation bar with a single smoothly moving, subtly stretching active pill.
 * Uses centralized AppColors (`dockBg`, `navActiveIndicator`, `primary`, `borderSubtle`).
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val dockShape = RoundedCornerShape(28.dp)
        Surface(
            color = glassFillColor(baseColor = palette.dockBg, isDock = true),
            shape = dockShape,
            border = glassBorderStroke(),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (palette.isDark) 12.dp else 10.dp,
                    shape = dockShape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.40f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.40f else 0.08f)
                )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .glassSpecularSheen(palette.isDark, strength = 0.85f)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val totalWidthPx = constraints.maxWidth.toFloat()
                val slotCount = tabs.size.coerceAtLeast(1)
                val slotWidthPx = totalWidthPx / slotCount

                val pillLeftPx = animatedStart.coerceIn(0f, slotCount.toFloat()) * slotWidthPx
                val pillRightPx = animatedEnd.coerceIn(0f, slotCount.toFloat()) * slotWidthPx
                val pillWidthDp = with(LocalDensity.current) {
                    (pillRightPx - pillLeftPx).coerceAtLeast(slotWidthPx * 0.65f).toDp()
                }

                // Single continuous sliding frosted pill indicator
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = palette.primary.copy(alpha = if (palette.isDark) 0.36f else 0.24f)
                    ),
                    modifier = Modifier
                        .offset { IntOffset(pillLeftPx.roundToInt(), 0) }
                        .width(pillWidthDp)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        palette.primary.copy(alpha = if (palette.isDark) 0.24f else 0.15f),
                                        palette.primary.copy(alpha = if (palette.isDark) 0.11f else 0.07f)
                                    )
                                )
                            )
                    )
                }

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
                            targetValue = if (isSelected && !reducedMotion) 1.05f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else FluidMotion.snappySpring,
                            label = "nav_scale_${tab.name}"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(18.dp))
                                .fluidPressScale(interactionSource, pressedScale = 0.94f)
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

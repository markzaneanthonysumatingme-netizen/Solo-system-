package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppColors

/**
 * Circular Dark Liquid Glass floating action button inspired by translucent frosted lenses.
 *
 * Uses cached gradients via [drawWithCache] and GPU-only press scaling via [fluidPressScale]
 * for smooth, responsive interaction without real-time blur overhead.
 */
@Composable
fun LiquidGlassFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Add,
    size: Dp = 56.dp,
    iconSize: Dp = 24.dp,
    testTag: String? = null,
    accentTinted: Boolean = true
) {
    val palette = AppColors
    val isDark = palette.isDark
    val interactionSource = remember { MutableInteractionSource() }

    val rimBrush = remember(isDark, palette.primary, accentTinted) {
        val topLeft = if (accentTinted) {
            lerp(Color.White, palette.primary, 0.35f).copy(alpha = if (isDark) 0.52f else 0.75f)
        } else {
            Color.White.copy(alpha = if (isDark) 0.42f else 0.85f)
        }
        val mid = Color.White.copy(alpha = if (isDark) 0.16f else 0.45f)
        val bottomRight = Color.White.copy(alpha = if (isDark) 0.06f else 0.25f)
        Brush.linearGradient(colors = listOf(topLeft, mid, bottomRight))
    }

    val fillBase = remember(palette.dockBg, palette.primary, isDark, accentTinted) {
        if (accentTinted) {
            lerp(palette.dockBg, palette.primary, if (isDark) 0.24f else 0.16f)
                .copy(alpha = if (isDark) 0.84f else 0.90f)
        } else {
            palette.dockBg.copy(alpha = if (isDark) 0.84f else 0.92f)
        }
    }

    val iconTint = if (isDark) Color.White else palette.textPrimary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .fluidPressScale(interactionSource, pressedScale = 0.91f)
            .shadow(
                elevation = if (isDark) 12.dp else 10.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f),
                spotColor = if (accentTinted) palette.primary.copy(alpha = if (isDark) 0.28f else 0.18f)
                else Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f)
            )
            .clip(CircleShape)
            .background(fillBase)
            .drawWithCache {
                val radius = this.size.minDimension / 2f
                val highlightCenter = Offset(this.size.width * 0.30f, this.size.height * 0.24f)
                val topLensBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.26f else 0.55f),
                        Color.White.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = highlightCenter,
                    radius = radius * 1.15f
                )
                val bottomDepthBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = if (isDark) 0.20f else 0.04f)
                    )
                )
                onDrawBehind {
                    drawCircle(brush = topLensBrush)
                    drawRect(brush = bottomDepthBrush)
                }
            }
            .border(BorderStroke(1.dp, rimBrush), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = palette.primary.copy(alpha = 0.30f)),
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = contentDescription
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppGlass
import com.example.ui.theme.CardBorderStyle
import com.example.ui.theme.GlassSurfaceStyle

/**
 * Minimal high-performance Dark Liquid Glass backdrop.
 *
 * Uses pre-feathered static radial gradients cached with [drawWithCache] instead of
 * a continuous full-screen RenderEffect blur + infinite animation loop, keeping the
 * GPU idle between interactions across Android 7–16 (including Mali-class GPUs).
 */
@Composable
fun AmbientGlassBackdrop(modifier: Modifier = Modifier) {
    val palette = AppColors
    val glass = AppGlass
    val isDark = palette.isDark

    val bgTopColor = if (isDark) {
        lerp(palette.bgTop, Color(0xFF0A141D), 0.35f)
    } else {
        lerp(palette.bgTop, palette.primary, 0.03f)
    }
    val bgMidColor = palette.bgBottom
    val bgBottomColor = if (isDark) {
        lerp(palette.bgBottom, Color.Black, 0.24f)
    } else {
        lerp(palette.bgBottom, palette.secondaryBg, 0.65f)
    }

    // Restrained cool teal/slate ambient light washes so frosted panels visibly refract depth
    val ambientIntensity = (0.55f + glass.blurIntensity * 0.45f).coerceIn(0.45f, 1f)
    val tealGlow = Color(0xFF2DD4BF).copy(alpha = (if (isDark) 0.095f else 0.08f) * ambientIntensity)
    val primaryGlow = palette.primary.copy(alpha = (if (isDark) 0.075f else 0.07f) * ambientIntensity)
    val slateGlow = (if (isDark) Color(0xFF38BDF8) else palette.inkSky)
        .copy(alpha = (if (isDark) 0.055f else 0.06f) * ambientIntensity)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val baseBrush = Brush.verticalGradient(
                    colors = listOf(bgTopColor, bgMidColor, bgBottomColor)
                )
                val orb1Center = Offset(w * 0.14f, h * 0.10f)
                val orb1Radius = w * 0.85f
                val orb1Brush = Brush.radialGradient(
                    colors = listOf(tealGlow, Color.Transparent),
                    center = orb1Center,
                    radius = orb1Radius
                )
                val orb2Center = Offset(w * 0.90f, h * 0.34f)
                val orb2Radius = w * 0.78f
                val orb2Brush = Brush.radialGradient(
                    colors = listOf(primaryGlow, Color.Transparent),
                    center = orb2Center,
                    radius = orb2Radius
                )
                val orb3Center = Offset(w * 0.30f, h * 0.88f)
                val orb3Radius = w * 0.76f
                val orb3Brush = Brush.radialGradient(
                    colors = listOf(slateGlow, Color.Transparent),
                    center = orb3Center,
                    radius = orb3Radius
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    if (glass.ambientLightingEnabled) {
                        drawCircle(brush = orb1Brush, radius = orb1Radius, center = orb1Center)
                        drawCircle(brush = orb2Brush, radius = orb2Radius, center = orb2Center)
                        drawCircle(brush = orb3Brush, radius = orb3Radius, center = orb3Center)
                    }
                }
            }
    )
}

/**
 * Directional frosted-glass specular border reflecting subtle light on the top-left rim.
 * Uses [remember] so brushes are not re-allocated on unrelated recompositions.
 */
@Composable
fun glassBorderStroke(
    borderStyle: CardBorderStyle = AppGlass.cardBorderStyle,
    accentTint: Color? = null
): BorderStroke? {
    val palette = AppColors
    val isDark = palette.isDark
    return remember(borderStyle, isDark, accentTint, palette.borderSubtle) {
        when (borderStyle) {
            CardBorderStyle.MINIMAL -> null
            CardBorderStyle.HAIRLINE -> BorderStroke(
                width = 0.8.dp,
                color = if (isDark) Color.White.copy(alpha = 0.12f) else palette.borderSubtle.copy(alpha = 0.72f)
            )
            CardBorderStyle.SPECULAR -> {
                val topLeft = accentTint?.copy(alpha = if (isDark) 0.42f else 0.50f)
                    ?: if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.90f)
                val mid = if (isDark) Color.White.copy(alpha = 0.08f) else palette.borderSubtle.copy(alpha = 0.58f)
                val bottomRight = if (isDark) Color.White.copy(alpha = 0.03f) else palette.borderSubtle.copy(alpha = 0.36f)
                BorderStroke(
                    width = 0.85.dp,
                    brush = Brush.linearGradient(colors = listOf(topLeft, mid, bottomRight))
                )
            }
        }
    }
}

/**
 * Translucent Dark Liquid Glass fill color honoring user-selected transparency and Dark/Light mode.
 */
@Composable
fun glassFillColor(
    baseColor: Color = AppColors.panelBg,
    isDock: Boolean = false,
    isDialog: Boolean = false
): Color {
    val palette = AppColors
    val glass = AppGlass
    val alpha = when {
        isDialog -> glass.effectiveDialogAlpha(palette.isDark)
        isDock -> glass.effectiveDockAlpha(palette.glassStyle, palette.isDark)
        else -> glass.effectiveCardAlpha(palette.glassStyle, palette.isDark)
    }
    val tintBase = if (palette.glassStyle == GlassSurfaceStyle.SOLID) {
        baseColor
    } else if (palette.isDark) {
        lerp(baseColor, Color.White, 0.045f)
    } else {
        lerp(baseColor, Color.White, 0.48f)
    }
    return tintBase.copy(alpha = alpha)
}

/**
 * Cached top-left glass specular sheen overlay drawn without allocating a [Brush] per frame.
 */
fun Modifier.glassSpecularSheen(isDark: Boolean, strength: Float = 1f): Modifier = this.drawWithCache {
    val peak = (if (isDark) 0.085f else 0.28f) * strength
    val sheenBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = peak),
            0.28f to Color.White.copy(alpha = peak * 0.28f),
            0.65f to Color.Transparent,
            1.0f to Color.Black.copy(alpha = if (isDark) 0.05f else 0.015f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width * 0.88f, size.height * 0.88f)
    )
    onDrawWithContent {
        drawContent()
        drawRect(brush = sheenBrush)
    }
}

/**
 * Core Dark Liquid Glass card used across the app for cohesive layered depth.
 * Keeps shadows lightweight for list items (`isElevated = false`) to preserve smooth scrolling.
 */
@Composable
fun GlassSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(22.dp),
    padding: PaddingValues = PaddingValues(16.dp),
    containerColor: Color = AppColors.panelBg,
    accentBorderTint: Color? = null,
    sheenStrength: Float = 1f,
    isElevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = AppColors
    val fill = glassFillColor(baseColor = containerColor)
    val border = glassBorderStroke(accentTint = accentBorderTint)
    val shadowDp = when {
        palette.glassStyle == GlassSurfaceStyle.SOLID -> if (palette.isDark) 1.dp else 2.dp
        isElevated -> if (palette.isDark) 10.dp else 9.dp
        palette.isDark -> 0.dp // Avoid heavy shadow overdraw on every LazyColumn card
        else -> 3.dp
    }
    val shadowColor = if (palette.isDark) {
        Color.Black.copy(alpha = 0.42f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    val baseMod = modifier
        .fillMaxWidth()
        .then(
            if (shadowDp > 0.dp) {
                Modifier.shadow(
                    elevation = shadowDp,
                    shape = shape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor
                )
            } else Modifier
        )
        .clip(shape)

    val effectiveSheen = if (palette.glassStyle == GlassSurfaceStyle.SOLID) 0.15f else sheenStrength

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = fill,
            border = border,
            modifier = baseMod.fluidPressScale(interactionSource, pressedScale = 0.98f)
        ) {
            Column(
                modifier = Modifier
                    .glassSpecularSheen(palette.isDark, strength = effectiveSheen)
                    .padding(padding),
                content = content
            )
        }
    } else {
        Surface(
            shape = shape,
            color = fill,
            border = border,
            modifier = baseMod
        ) {
            Column(
                modifier = Modifier
                    .glassSpecularSheen(palette.isDark, strength = effectiveSheen)
                    .padding(padding),
                content = content
            )
        }
    }
}

/**
 * Reusable frosted-glass modal container for dialogs, sheets, pop-ups, and editors.
 */
@Composable
fun GlassDialogSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable () -> Unit
) {
    val palette = AppColors
    val fill = glassFillColor(baseColor = palette.dialogBg, isDialog = true)
    val border = glassBorderStroke(CardBorderStyle.SPECULAR)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.56f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.56f else 0.18f)
            )
            .clip(shape)
            .background(fill)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .glassSpecularSheen(palette.isDark, strength = 0.95f)
    ) {
        content()
    }
}

/**
 * Translucent glass squircle icon badge with crisp hairline rim.
 */
@Composable
fun GlassIconBadge(
    icon: ImageVector,
    tint: Color = AppColors.primary,
    bgColor: Color = tint.copy(alpha = if (AppColors.isDark) 0.14f else 0.12f),
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgColor)
            .border(
                width = 0.75.dp,
                color = if (AppColors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Subtle translucent pill badge for status, priority, or trend labels.
 */
@Composable
fun GlassPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(
                width = 0.65.dp,
                color = if (AppColors.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.65f),
                shape = shape
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Frosted rounded text field colors for search bars, editors, and quick-add inputs.
 */
@Composable
fun glassOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = glassFillColor(baseColor = AppColors.panelBgElevated, isDock = true),
    unfocusedContainerColor = glassFillColor(baseColor = AppColors.secondaryBg),
    disabledContainerColor = AppColors.secondaryBg.copy(alpha = 0.45f),
    errorContainerColor = AppColors.danger.copy(alpha = if (AppColors.isDark) 0.10f else 0.06f),
    focusedBorderColor = AppColors.primary.copy(alpha = 0.90f),
    unfocusedBorderColor = if (AppColors.isDark) Color.White.copy(alpha = 0.14f) else AppColors.borderSubtle.copy(alpha = 0.90f),
    disabledBorderColor = AppColors.borderSubtle.copy(alpha = 0.45f),
    errorBorderColor = AppColors.danger.copy(alpha = 0.85f),
    focusedLabelColor = AppColors.primary,
    unfocusedLabelColor = AppColors.textSecondary,
    disabledLabelColor = AppColors.textMuted,
    errorLabelColor = AppColors.danger,
    focusedTextColor = AppColors.textPrimary,
    unfocusedTextColor = AppColors.textPrimary,
    disabledTextColor = AppColors.textMuted,
    focusedPlaceholderColor = AppColors.textMuted,
    unfocusedPlaceholderColor = AppColors.textMuted,
    focusedLeadingIconColor = AppColors.primary,
    unfocusedLeadingIconColor = AppColors.textMuted,
    focusedTrailingIconColor = AppColors.textSecondary,
    unfocusedTrailingIconColor = AppColors.textMuted,
    cursorColor = AppColors.primary
)

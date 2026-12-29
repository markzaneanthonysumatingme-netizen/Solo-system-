package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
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
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.cos
import kotlin.math.sin

/**
 * Atmospheric ambient backdrop behind the entire app shell so translucent frosted-glass
 * cards, floating bars, and dialogs visibly refract soft color lighting.
 * Blur is applied exclusively to the background light layer (never foreground text).
 */
@Composable
fun AmbientGlassBackdrop(modifier: Modifier = Modifier) {
    val palette = AppColors
    val glass = AppGlass
    val reduced = LocalReducedMotion.current

    val driftPhase = if (!reduced && glass.ambientLightingEnabled) {
        val transition = rememberInfiniteTransition(label = "ambient_drift")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_phase"
        )
        p
    } else 0f

    val blurDp = (glass.blurIntensity * 56f).coerceIn(14f, 64f).dp
    val isDark = palette.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(
                            lerp(palette.bgTop, palette.primary, 0.035f),
                            palette.bgBottom,
                            lerp(palette.bgBottom, Color.Black, 0.18f)
                        )
                    } else {
                        listOf(
                            lerp(palette.bgTop, palette.primary, 0.03f),
                            palette.bgBottom,
                            lerp(palette.bgBottom, palette.secondaryBg, 0.65f)
                        )
                    }
                )
            )
    ) {
        if (glass.ambientLightingEnabled) {
            // Subtle accent-harmonized ambient washes behind frosted-glass panels (never distracting neon)
            val orb1Color = palette.primary.copy(alpha = if (isDark) 0.16f else 0.12f)
            val orb2Color = lerp(palette.primary, palette.secondary, 0.55f)
                .copy(alpha = if (isDark) 0.11f else 0.09f)
            val orb3Color = lerp(palette.bgTop, palette.inkSky, if (isDark) 0.45f else 0.35f)
                .copy(alpha = if (isDark) 0.08f else 0.09f)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(blurDp)
                        else Modifier
                    )
            ) {
                val w = size.width
                val h = size.height
                val dx = sin(driftPhase) * (w * 0.035f)
                val dy = cos(driftPhase) * (h * 0.022f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb1Color, Color.Transparent),
                        center = Offset(w * 0.16f + dx, h * 0.12f + dy),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * 0.16f + dx, h * 0.12f + dy)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb2Color, Color.Transparent),
                        center = Offset(w * 0.88f - dx, h * 0.38f - dy),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.88f - dx, h * 0.38f - dy)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb3Color, Color.Transparent),
                        center = Offset(w * 0.32f - dx * 0.6f, h * 0.82f + dy * 0.6f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.32f - dx * 0.6f, h * 0.82f + dy * 0.6f)
                )
            }
        }
    }
}

/**
 * Computes a directional frosted-glass border brush reflecting subtle light on the top-left rim.
 */
@Composable
fun glassBorderStroke(
    borderStyle: CardBorderStyle = AppGlass.cardBorderStyle,
    accentTint: Color? = null
): BorderStroke? {
    val palette = AppColors
    val isDark = palette.isDark
    return when (borderStyle) {
        CardBorderStyle.MINIMAL -> null
        CardBorderStyle.HAIRLINE -> BorderStroke(
            width = 0.8.dp,
            color = if (isDark) Color.White.copy(alpha = 0.10f) else palette.borderSubtle.copy(alpha = 0.72f)
        )
        CardBorderStyle.SPECULAR -> {
            val topLeft = accentTint?.copy(alpha = if (isDark) 0.38f else 0.48f)
                ?: if (isDark) Color.White.copy(alpha = 0.19f) else Color.White.copy(alpha = 0.90f)
            val mid = if (isDark) Color.White.copy(alpha = 0.07f) else palette.borderSubtle.copy(alpha = 0.58f)
            val bottomRight = if (isDark) Color.White.copy(alpha = 0.035f) else palette.borderSubtle.copy(alpha = 0.36f)
            BorderStroke(
                width = 0.9.dp,
                brush = Brush.linearGradient(colors = listOf(topLeft, mid, bottomRight))
            )
        }
    }
}

/**
 * Translucent glass fill color honoring user-selected transparency and Dark/Light mode.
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
        lerp(baseColor, palette.panelBgElevated, 0.38f)
    } else {
        lerp(baseColor, Color.White, 0.48f)
    }
    return tintBase.copy(alpha = alpha)
}

/**
 * Subtle top-left glass reflection overlay drawn cleanly inside translucent cards and modals.
 */
fun Modifier.glassSpecularSheen(isDark: Boolean, strength: Float = 1f): Modifier = this.drawWithContent {
    drawContent()
    val peak = (if (isDark) 0.075f else 0.28f) * strength
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = peak),
                0.35f to Color.White.copy(alpha = peak * 0.25f),
                0.70f to Color.Transparent,
                1.0f to Color.Black.copy(alpha = if (isDark) 0.04f else 0.015f)
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width * 0.9f, size.height * 0.9f)
        )
    )
}

/**
 * Core frosted-glass card used everywhere across the app for cohesive layered depth.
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
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = AppColors
    val glass = AppGlass
    val fill = glassFillColor(baseColor = containerColor)
    val border = glassBorderStroke(accentTint = accentBorderTint)
    val shadowDp = if (palette.glassStyle == GlassSurfaceStyle.SOLID) {
        if (palette.isDark) 2.dp else 3.dp
    } else if (palette.isDark) {
        (glass.blurIntensity * 10f).dp
    } else {
        (glass.blurIntensity * 11f).dp
    }
    val shadowColor = if (palette.isDark) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    val surfaceModifier = modifier
        .fillMaxWidth()
        .shadow(
            elevation = shadowDp,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
        .clip(shape)

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = fill,
            border = border,
            modifier = surfaceModifier.fluidPressScale(interactionSource, pressedScale = 0.982f)
        ) {
            Column(
                modifier = Modifier
                    .glassSpecularSheen(palette.isDark, strength = if (palette.glassStyle == GlassSurfaceStyle.SOLID) 0.2f else sheenStrength)
                    .padding(padding),
                content = content
            )
        }
    } else {
        Surface(
            shape = shape,
            color = fill,
            border = border,
            modifier = surfaceModifier
        ) {
            Column(
                modifier = Modifier
                    .glassSpecularSheen(palette.isDark, strength = if (palette.glassStyle == GlassSurfaceStyle.SOLID) 0.2f else sheenStrength)
                    .padding(padding),
                content = content
            )
        }
    }
}

/**
 * Reusable frosted-glass modal container for dialogs, pop-ups, and editors.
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
                elevation = 22.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.18f)
            )
            .clip(shape)
            .background(fill)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .glassSpecularSheen(palette.isDark, strength = 0.9f)
    ) {
        content()
    }
}

/**
 * Soft translucent glass squircle icon badge.
 */
@Composable
fun GlassIconBadge(
    icon: ImageVector,
    tint: Color = AppColors.primary,
    bgColor: Color = tint.copy(alpha = if (AppColors.isDark) 0.18f else 0.14f),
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
                width = 0.6.dp,
                color = if (AppColors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.65f),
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
 * Frosted rounded text field colors for search bars and quick-add inputs.
 */
@Composable
fun glassOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = glassFillColor(baseColor = AppColors.panelBgElevated, isDock = true),
    unfocusedContainerColor = glassFillColor(baseColor = AppColors.secondaryBg),
    disabledContainerColor = AppColors.secondaryBg.copy(alpha = 0.45f),
    errorContainerColor = AppColors.danger.copy(alpha = if (AppColors.isDark) 0.10f else 0.06f),
    focusedBorderColor = AppColors.primary.copy(alpha = 0.88f),
    unfocusedBorderColor = if (AppColors.isDark) Color.White.copy(alpha = 0.13f) else AppColors.borderSubtle.copy(alpha = 0.90f),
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

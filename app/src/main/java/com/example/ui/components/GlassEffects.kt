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

    val blurDp = (glass.blurIntensity * 68f).coerceIn(18f, 84f).dp
    val isDark = palette.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(
                            lerp(palette.bgTop, Color(0xFF0A0F1B), 0.25f),
                            palette.bgBottom,
                            lerp(palette.bgBottom, Color(0xFF07090F), 0.35f)
                        )
                    } else {
                        listOf(
                            lerp(palette.bgTop, Color(0xFFF6F8FC), 0.45f),
                            palette.bgBottom,
                            lerp(palette.bgBottom, Color(0xFFECEFF7), 0.50f)
                        )
                    }
                )
            )
    ) {
        if (glass.ambientLightingEnabled) {
            // Soft blurred ambient orbs so frosted cards catch delicate accent lighting
            val orb1Color = if (isDark) palette.primary.copy(alpha = 0.24f) else palette.primary.copy(alpha = 0.20f)
            val orb2Color = if (isDark) Color(0xFF7C5CFA).copy(alpha = 0.20f) else Color(0xFF9F8CFF).copy(alpha = 0.18f)
            val orb3Color = if (isDark) Color(0xFF22D3EE).copy(alpha = 0.12f) else Color(0xFF81C7F5).copy(alpha = 0.18f)
            val orb4Color = if (isDark) lerp(palette.primary, Color(0xFFEC4899), 0.45f).copy(alpha = 0.10f) else Color(0xFFF5B7D6).copy(alpha = 0.15f)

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
                val dx = sin(driftPhase) * (w * 0.045f)
                val dy = cos(driftPhase) * (h * 0.03f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb1Color, Color.Transparent),
                        center = Offset(w * 0.18f + dx, h * 0.14f + dy),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.18f + dx, h * 0.14f + dy)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb2Color, Color.Transparent),
                        center = Offset(w * 0.88f - dx, h * 0.34f - dy),
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.88f - dx, h * 0.34f - dy)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb3Color, Color.Transparent),
                        center = Offset(w * 0.24f - dx * 0.7f, h * 0.74f + dy),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.24f - dx * 0.7f, h * 0.74f + dy)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb4Color, Color.Transparent),
                        center = Offset(w * 0.82f + dx * 0.6f, h * 0.88f - dy * 0.7f),
                        radius = w * 0.56f
                    ),
                    radius = w * 0.56f,
                    center = Offset(w * 0.82f + dx * 0.6f, h * 0.88f - dy * 0.7f)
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
            width = 0.85.dp,
            color = if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.68f)
        )
        CardBorderStyle.SPECULAR -> {
            val topLeft = accentTint?.copy(alpha = if (isDark) 0.42f else 0.55f)
                ?: if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.88f)
            val mid = if (isDark) Color.White.copy(alpha = 0.08f) else palette.borderSubtle.copy(alpha = 0.52f)
            val bottomRight = if (isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.28f)
            BorderStroke(
                width = 1.dp,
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
        lerp(baseColor, Color(0xFF1E2433), 0.22f)
    } else {
        lerp(baseColor, Color.White, 0.42f)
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
    val shadowDp = if (palette.isDark) (glass.blurIntensity * 12f).dp else (glass.blurIntensity * 14f).dp
    val shadowColor = if (palette.isDark) {
        Color.Black.copy(alpha = 0.42f)
    } else {
        palette.primary.copy(alpha = 0.11f)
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
    focusedContainerColor = glassFillColor(isDock = true),
    unfocusedContainerColor = glassFillColor(),
    focusedBorderColor = AppColors.primary.copy(alpha = 0.85f),
    unfocusedBorderColor = if (AppColors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
    focusedTextColor = AppColors.textPrimary,
    unfocusedTextColor = AppColors.textPrimary,
    focusedPlaceholderColor = AppColors.textMuted,
    unfocusedPlaceholderColor = AppColors.textMuted
)

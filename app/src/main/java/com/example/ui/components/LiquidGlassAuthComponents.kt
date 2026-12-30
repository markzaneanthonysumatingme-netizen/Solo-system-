package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PlusJakartaFamily

/**
 * Available visual presets for the customizable Dark Liquid Glass system.
 */
enum class LiquidGlassStyle {
    FROSTED,
    CLEAR,
    DARK,
    CRYSTAL,
    METALLIC
}

/**
 * Immutable visual tuning model for Dark Liquid Glass surfaces and wave backdrops.
 * Every optical property can be tuned independently without rewriting screen layouts.
 */
@Immutable
data class LiquidGlassConfig(
    val style: LiquidGlassStyle = LiquidGlassStyle.FROSTED,
    val glassTransparency: Float = 0.24f,
    val blurIntensity: Float = 0.65f,
    val glassBrightness: Float = 1.0f,
    val borderOpacity: Float = 0.56f,
    val reflectionIntensity: Float = 0.68f,
    val glowIntensity: Float = 0.58f,
    val backgroundTop: Color = Color(0xFF020408),
    val backgroundMid: Color = Color(0xFF000000),
    val backgroundBottom: Color = Color(0xFF030509),
    val waveTint: Color = Color(0xFFC8D6EC)
) {
    fun clamped(): LiquidGlassConfig = copy(
        glassTransparency = glassTransparency.coerceIn(0f, 1f),
        blurIntensity = blurIntensity.coerceIn(0f, 1f),
        glassBrightness = glassBrightness.coerceIn(0.2f, 1.5f),
        borderOpacity = borderOpacity.coerceIn(0f, 1f),
        reflectionIntensity = reflectionIntensity.coerceIn(0f, 1f),
        glowIntensity = glowIntensity.coerceIn(0f, 1f)
    )

    companion object {
        val AuthBackdrop = LiquidGlassConfig(
            style = LiquidGlassStyle.CRYSTAL,
            glassTransparency = 0.18f,
            blurIntensity = 0.72f,
            glassBrightness = 1.04f,
            borderOpacity = 0.60f,
            reflectionIntensity = 0.74f,
            glowIntensity = 0.66f,
            backgroundTop = Color(0xFF03050A),
            backgroundMid = Color(0xFF000000),
            backgroundBottom = Color(0xFF04070D),
            waveTint = Color(0xFFC9D8F0)
        )

        val EmblemBadgeDark = LiquidGlassConfig(
            style = LiquidGlassStyle.DARK,
            glassTransparency = 0.20f,
            blurIntensity = 0.75f,
            glassBrightness = 1.08f,
            borderOpacity = 0.70f,
            reflectionIntensity = 0.78f,
            glowIntensity = 0.85f,
            waveTint = Color(0xFFDCE7F9)
        )

        val GoogleButtonFrosted = LiquidGlassConfig(
            style = LiquidGlassStyle.FROSTED,
            glassTransparency = 0.34f,
            blurIntensity = 0.80f,
            glassBrightness = 1.05f,
            borderOpacity = 0.72f,
            reflectionIntensity = 0.78f,
            glowIntensity = 0.70f,
            waveTint = Color(0xFFC4D1E4)
        )

        val EmailButtonDark = LiquidGlassConfig(
            style = LiquidGlassStyle.DARK,
            glassTransparency = 0.14f,
            blurIntensity = 0.50f,
            glassBrightness = 0.88f,
            borderOpacity = 0.44f,
            reflectionIntensity = 0.48f,
            glowIntensity = 0.32f,
            waveTint = Color(0xFFB7C4D8)
        )

        val EmailCardDark = LiquidGlassConfig(
            style = LiquidGlassStyle.DARK,
            glassTransparency = 0.22f,
            blurIntensity = 0.72f,
            glassBrightness = 0.96f,
            borderOpacity = 0.42f,
            reflectionIntensity = 0.55f,
            glowIntensity = 0.38f,
            waveTint = Color(0xFFC8D5E8)
        )

        fun forStyle(style: LiquidGlassStyle): LiquidGlassConfig = when (style) {
            LiquidGlassStyle.FROSTED -> GoogleButtonFrosted
            LiquidGlassStyle.CLEAR -> LiquidGlassConfig(
                style = style,
                glassTransparency = 0.10f,
                blurIntensity = 0.25f,
                glassBrightness = 1.0f,
                borderOpacity = 0.50f,
                reflectionIntensity = 0.80f,
                glowIntensity = 0.42f
            )
            LiquidGlassStyle.DARK -> EmailButtonDark
            LiquidGlassStyle.CRYSTAL -> LiquidGlassConfig(
                style = style,
                glassTransparency = 0.22f,
                blurIntensity = 0.55f,
                glassBrightness = 1.18f,
                borderOpacity = 0.82f,
                reflectionIntensity = 0.92f,
                glowIntensity = 0.80f
            )
            LiquidGlassStyle.METALLIC -> LiquidGlassConfig(
                style = style,
                glassTransparency = 0.42f,
                blurIntensity = 0.60f,
                glassBrightness = 1.12f,
                borderOpacity = 0.78f,
                reflectionIntensity = 0.95f,
                glowIntensity = 0.52f,
                waveTint = Color(0xFFD5DCE6)
            )
        }
    }
}

/**
 * Pure-black obsidian backdrop layered with sweeping, curved translucent cubic-Bézier
 * liquid-glass ribbons in the upper-left and lower-right corners.
 * All paths and brushes are cached per size/config via [drawWithCache] for smooth GPU rendering.
 */
@Composable
fun LiquidGlassWaveBackground(
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = LiquidGlassConfig.AuthBackdrop
) {
    val cfg = remember(config) { config.clamped() }
    val reducedMotion = LocalReducedMotion.current

    // Very restrained ambient sheen shift (disabled when reduced motion is enabled)
    val ambientDrift = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "glass_wave_drift")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave_sheen_phase"
        )
        value
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val tint = cfg.waveTint
                val bright = cfg.glassBrightness
                val alphaScale = (0.55f + cfg.glassTransparency * 1.45f) * bright.coerceAtMost(1.25f)
                val glowScale = cfg.glowIntensity
                val rimScale = cfg.borderOpacity
                val reflectScale = cfg.reflectionIntensity
                val softDepth = 0.65f + cfg.blurIntensity * 0.6f

                val bgBrush = Brush.verticalGradient(
                    0.0f to cfg.backgroundTop,
                    0.46f to cfg.backgroundMid,
                    1.0f to cfg.backgroundBottom
                )

                // Soft atmospheric side bloom behind upper-right of emblem (matches reference depth)
                val rightAmbientBloom = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.09f * softDepth * bright).coerceIn(0f, 0.22f)),
                        tint.copy(alpha = (0.03f * softDepth).coerceIn(0f, 0.08f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.78f, h * 0.34f),
                    radius = w * 0.62f
                )

                // --- Upper-left flowing liquid-glass ribbons ---
                val ulOuterPath = Path().apply {
                    moveTo(-w * 0.08f, -h * 0.04f)
                    lineTo(w * 0.44f, -h * 0.04f)
                    cubicTo(
                        w * 0.33f, h * 0.09f,
                        w * 0.14f, h * 0.19f,
                        -w * 0.08f, h * 0.27f
                    )
                    close()
                }
                val ulOuterFill = Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.20f * alphaScale).coerceIn(0f, 0.42f)),
                        tint.copy(alpha = (0.075f * alphaScale).coerceIn(0f, 0.22f)),
                        tint.copy(alpha = (0.02f * alphaScale).coerceIn(0f, 0.10f))
                    ),
                    start = Offset(w * 0.02f, h * 0.02f),
                    end = Offset(w * 0.36f, h * 0.18f)
                )

                val ulFoldPath = Path().apply {
                    moveTo(-w * 0.06f, h * 0.07f)
                    cubicTo(
                        w * 0.08f, h * 0.09f,
                        w * 0.28f, h * 0.05f,
                        w * 0.56f, -h * 0.04f
                    )
                    lineTo(w * 0.36f, -h * 0.04f)
                    cubicTo(
                        w * 0.23f, h * 0.07f,
                        w * 0.09f, h * 0.14f,
                        -w * 0.06f, h * 0.19f
                    )
                    close()
                }
                val ulFoldFill = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.14f * reflectScale * bright).coerceIn(0f, 0.32f)),
                        tint.copy(alpha = (0.065f * alphaScale).coerceIn(0f, 0.20f)),
                        Color.Transparent
                    ),
                    start = Offset(w * 0.12f, h * 0.0f),
                    end = Offset(w * 0.05f, h * 0.18f)
                )

                val ulLowerVeil = Path().apply {
                    moveTo(-w * 0.08f, h * 0.26f)
                    cubicTo(
                        w * 0.08f, h * 0.21f,
                        w * 0.24f, h * 0.14f,
                        w * 0.44f, -h * 0.02f
                    )
                    lineTo(w * 0.62f, -h * 0.02f)
                    cubicTo(
                        w * 0.40f, h * 0.15f,
                        w * 0.18f, h * 0.28f,
                        -w * 0.08f, h * 0.36f
                    )
                    close()
                }
                val ulVeilFill = Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.065f * alphaScale).coerceIn(0f, 0.16f)),
                        tint.copy(alpha = (0.025f * alphaScale).coerceIn(0f, 0.08f)),
                        Color.Transparent
                    ),
                    start = Offset(0f, h * 0.18f),
                    end = Offset(w * 0.48f, h * 0.08f)
                )

                val ulCrestCurve = Path().apply {
                    moveTo(-w * 0.05f, h * 0.26f)
                    cubicTo(
                        w * 0.14f, h * 0.18f,
                        w * 0.32f, h * 0.09f,
                        w * 0.44f, -h * 0.02f
                    )
                }
                val ulInnerArcCurve = Path().apply {
                    moveTo(-w * 0.05f, h * 0.13f)
                    cubicTo(
                        w * 0.11f, h * 0.12f,
                        w * 0.24f, h * 0.08f,
                        w * 0.35f, -h * 0.02f
                    )
                }
                val ulCrestBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.04f * rimScale).coerceIn(0f, 0.2f)),
                        Color.White.copy(alpha = (0.52f * rimScale * bright).coerceIn(0f, 0.85f)),
                        tint.copy(alpha = (0.28f * rimScale).coerceIn(0f, 0.6f)),
                        Color.Transparent
                    ),
                    start = Offset(0f, h * 0.25f),
                    end = Offset(w * 0.44f, -h * 0.02f)
                )
                val ulCrestGlowBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = (0.16f * glowScale * bright).coerceIn(0f, 0.40f)),
                        tint.copy(alpha = (0.08f * glowScale).coerceIn(0f, 0.24f)),
                        Color.Transparent
                    ),
                    start = Offset(0f, h * 0.24f),
                    end = Offset(w * 0.42f, -h * 0.01f)
                )
                val ulCornerBloom = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.22f * glowScale * bright).coerceIn(0f, 0.38f)),
                        tint.copy(alpha = (0.07f * glowScale).coerceIn(0f, 0.16f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.06f, h * 0.06f),
                    radius = w * 0.48f
                )

                // --- Lower-right flowing liquid-glass ribbons ---
                val lrOuterPath = Path().apply {
                    moveTo(w * 0.12f, h * 1.03f)
                    cubicTo(
                        w * 0.32f, h * 0.89f,
                        w * 0.62f, h * 0.77f,
                        w * 1.06f, h * 0.70f
                    )
                    lineTo(w * 1.06f, h * 1.03f)
                    close()
                }
                val lrOuterFill = Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.025f * alphaScale).coerceIn(0f, 0.10f)),
                        tint.copy(alpha = (0.095f * alphaScale).coerceIn(0f, 0.24f)),
                        tint.copy(alpha = (0.17f * alphaScale).coerceIn(0f, 0.38f))
                    ),
                    start = Offset(w * 0.24f, h * 0.96f),
                    end = Offset(w * 0.98f, h * 0.74f)
                )

                val lrFoldPath = Path().apply {
                    moveTo(w * 0.42f, h * 1.03f)
                    cubicTo(
                        w * 0.56f, h * 0.88f,
                        w * 0.77f, h * 0.79f,
                        w * 1.06f, h * 0.76f
                    )
                    lineTo(w * 1.06f, h * 1.03f)
                    close()
                }
                val lrFoldFill = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = (0.075f * alphaScale).coerceIn(0f, 0.20f)),
                        Color.White.copy(alpha = (0.12f * reflectScale * bright).coerceIn(0f, 0.26f))
                    ),
                    start = Offset(w * 0.48f, h * 0.96f),
                    end = Offset(w * 0.98f, h * 0.80f)
                )

                val lrArchIntersection = Path().apply {
                    moveTo(w * 0.58f, h * 1.03f)
                    cubicTo(
                        w * 0.54f, h * 0.90f,
                        w * 0.44f, h * 0.84f,
                        w * 0.22f, h * 0.85f
                    )
                    cubicTo(
                        w * 0.36f, h * 0.80f,
                        w * 0.56f, h * 0.76f,
                        w * 0.72f, h * 0.78f
                    )
                    cubicTo(
                        w * 0.67f, h * 0.85f,
                        w * 0.67f, h * 0.94f,
                        w * 0.70f, h * 1.03f
                    )
                    close()
                }
                val lrArchFill = Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.08f * alphaScale).coerceIn(0f, 0.20f)),
                        tint.copy(alpha = (0.02f * alphaScale).coerceIn(0f, 0.08f))
                    ),
                    start = Offset(w * 0.40f, h * 0.82f),
                    end = Offset(w * 0.66f, h * 1.0f)
                )

                val lrCrestCurve = Path().apply {
                    moveTo(w * 0.14f, h * 1.02f)
                    cubicTo(
                        w * 0.33f, h * 0.88f,
                        w * 0.62f, h * 0.77f,
                        w * 1.04f, h * 0.70f
                    )
                }
                val lrSecondCurve = Path().apply {
                    moveTo(w * 0.42f, h * 1.02f)
                    cubicTo(
                        w * 0.56f, h * 0.88f,
                        w * 0.77f, h * 0.79f,
                        w * 1.04f, h * 0.76f
                    )
                }
                val lrInnerArchCurve = Path().apply {
                    moveTo(w * 0.60f, h * 1.02f)
                    cubicTo(
                        w * 0.57f, h * 0.88f,
                        w * 0.61f, h * 0.80f,
                        w * 0.78f, h * 0.75f
                    )
                }
                val lrCrestBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = (0.28f * rimScale).coerceIn(0f, 0.55f)),
                        Color.White.copy(alpha = (0.50f * rimScale * bright).coerceIn(0f, 0.82f)),
                        tint.copy(alpha = (0.22f * rimScale).coerceIn(0f, 0.48f))
                    ),
                    start = Offset(w * 0.16f, h * 1.0f),
                    end = Offset(w * 1.02f, h * 0.70f)
                )
                val lrCrestGlowBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = (0.09f * glowScale).coerceIn(0f, 0.24f)),
                        Color.White.copy(alpha = (0.16f * glowScale * bright).coerceIn(0f, 0.36f)),
                        Color.Transparent
                    ),
                    start = Offset(w * 0.22f, h * 0.98f),
                    end = Offset(w * 1.0f, h * 0.72f)
                )
                val lrCornerBloom = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.18f * glowScale * bright).coerceIn(0f, 0.34f)),
                        tint.copy(alpha = (0.06f * glowScale).coerceIn(0f, 0.14f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.92f),
                    radius = w * 0.50f
                )

                val glowStroke = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                val midGlowStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                val crispRimStroke = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
                val faintRimStroke = Stroke(width = 0.75.dp.toPx(), cap = StrokeCap.Round)

                onDrawBehind {
                    drawRect(bgBrush)
                    drawRect(rightAmbientBloom)

                    // Subtle drift opacity pulse on glow blooms only (cheap alpha modulation)
                    val pulse = 0.92f + ambientDrift * 0.16f

                    // Upper-left layered translucent waves
                    drawRect(ulCornerBloom, alpha = pulse)
                    drawPath(ulLowerVeil, ulVeilFill)
                    drawPath(ulOuterPath, ulOuterFill)
                    drawPath(ulFoldPath, ulFoldFill)

                    drawPath(ulCrestCurve, ulCrestGlowBrush, style = glowStroke, alpha = pulse)
                    drawPath(ulCrestCurve, ulCrestGlowBrush, style = midGlowStroke)
                    drawPath(ulCrestCurve, ulCrestBrush, style = crispRimStroke)
                    drawPath(ulInnerArcCurve, ulCrestBrush, style = faintRimStroke, alpha = 0.65f)

                    // Lower-right layered translucent waves
                    drawRect(lrCornerBloom, alpha = pulse)
                    drawPath(lrOuterPath, lrOuterFill)
                    drawPath(lrArchIntersection, lrArchFill)
                    drawPath(lrFoldPath, lrFoldFill)

                    drawPath(lrCrestCurve, lrCrestGlowBrush, style = glowStroke, alpha = pulse)
                    drawPath(lrCrestCurve, lrCrestBrush, style = crispRimStroke)
                    drawPath(lrSecondCurve, lrCrestGlowBrush, style = midGlowStroke, alpha = 0.85f)
                    drawPath(lrSecondCurve, lrCrestBrush, style = faintRimStroke, alpha = 0.78f)
                    drawPath(lrInnerArchCurve, lrCrestBrush, style = faintRimStroke, alpha = 0.34f)
                }
            }
    )
}

/**
 * Rounded-square dark frosted-glass container with luminous top-left and bottom-right
 * specular corner glow framing the authentic silver geometric SYSTEM emblem.
 */
@Composable
fun LiquidGlassEmblemBadge(
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    config: LiquidGlassConfig = LiquidGlassConfig.EmblemBadgeDark
) {
    val cfg = remember(config) { config.clamped() }

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val cornerPx = 28.dp.toPx()
                val cr = CornerRadius(cornerPx, cornerPx)
                val rect = Rect(Offset.Zero, this.size)
                val roundRect = RoundRect(rect, cr)
                val clipShape = Path().apply { addRoundRect(roundRect) }
                val tint = cfg.waveTint
                val bright = cfg.glassBrightness
                val glow = cfg.glowIntensity
                val border = cfg.borderOpacity
                val reflect = cfg.reflectionIntensity

                val fillBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1A1F28).copy(alpha = (0.72f + cfg.glassTransparency * 0.45f).coerceIn(0f, 0.94f)),
                        Color(0xFF06080C).copy(alpha = 0.94f),
                        Color(0xFF121721).copy(alpha = (0.80f + cfg.glassTransparency * 0.30f).coerceIn(0f, 0.96f))
                    ),
                    start = Offset.Zero,
                    end = Offset(this.size.width, this.size.height)
                )

                val topLeftBloom = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.34f * glow * bright).coerceIn(0f, 0.58f)),
                        tint.copy(alpha = (0.12f * glow).coerceIn(0f, 0.25f)),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width * 0.08f, this.size.height * 0.08f),
                    radius = this.size.width * 0.62f
                )

                val bottomRightBloom = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.30f * glow * bright).coerceIn(0f, 0.50f)),
                        tint.copy(alpha = (0.11f * glow).coerceIn(0f, 0.24f)),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width * 0.92f, this.size.height * 0.92f),
                    radius = this.size.width * 0.56f
                )

                val innerGlassSheen = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.16f * reflect * bright).coerceIn(0f, 0.30f)),
                        Color.Transparent,
                        Color.Transparent,
                        tint.copy(alpha = (0.10f * reflect).coerceIn(0f, 0.22f))
                    ),
                    start = Offset.Zero,
                    end = Offset(this.size.width, this.size.height)
                )

                val borderBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.82f * border * bright).coerceIn(0f, 0.95f)),
                        tint.copy(alpha = (0.20f * border).coerceIn(0f, 0.45f)),
                        tint.copy(alpha = (0.16f * border).coerceIn(0f, 0.38f)),
                        Color.White.copy(alpha = (0.76f * border * bright).coerceIn(0f, 0.92f))
                    ),
                    start = Offset.Zero,
                    end = Offset(this.size.width, this.size.height)
                )

                val softHaloBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.22f * glow * bright).coerceIn(0f, 0.42f)),
                        Color.Transparent,
                        Color.Transparent,
                        Color.White.copy(alpha = (0.18f * glow * bright).coerceIn(0f, 0.36f))
                    ),
                    start = Offset.Zero,
                    end = Offset(this.size.width, this.size.height)
                )

                val haloStroke = Stroke(width = 5.5.dp.toPx())
                val rimStroke = Stroke(width = 1.15.dp.toPx())

                onDrawBehind {
                    // Subtle outer corner glow halo
                    drawRoundRect(brush = softHaloBrush, cornerRadius = cr, style = haloStroke)

                    // Clipped interior fill + luminous corner blooms + soft diagonal sheen
                    clipPath(clipShape) {
                        drawRect(fillBrush)
                        drawRect(topLeftBloom)
                        drawRect(bottomRightBloom)
                        drawRect(innerGlassSheen)
                    }

                    // Crisp luminous rim border peaking at top-left and bottom-right corners
                    drawRoundRect(brush = borderBrush, cornerRadius = cr, style = rimStroke)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_system_emblem_silver),
            contentDescription = "System emblem",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        )
    }
}

/**
 * Wide horizontal liquid-glass capsule authentication button with left icon slot,
 * thin vertical separator, centered label, right-facing chevron, specular edge glow,
 * and smooth spring press scale feedback.
 */
@Composable
fun LiquidGlassAuthButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = LiquidGlassConfig.GoogleButtonFrosted,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    loadingText: String = text,
    contentColor: Color = Color(0xFFF3F6FC),
    leftIcon: @Composable () -> Unit
) {
    val cfg = remember(config) { config.clamped() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val shape = RoundedCornerShape(30.dp)

    // Subtle entrance glass glint that sweeps once across the surface
    val glintProgress = remember { Animatable(-0.4f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion && cfg.style == LiquidGlassStyle.FROSTED) {
            glintProgress.animateTo(
                targetValue = 1.4f,
                animationSpec = tween(durationMillis = 1250, delayMillis = 280, easing = FastOutSlowInEasing)
            )
        } else {
            glintProgress.snapTo(1.4f)
        }
    }

    val effectiveAlpha = if (enabled || isLoading) 1f else 0.56f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .graphicsLayer { alpha = effectiveAlpha }
            .fluidPressScale(interactionSource, pressedScale = 0.976f)
            .drawWithCache {
                val cornerPx = size.height / 2f
                val cr = CornerRadius(cornerPx, cornerPx)
                val clipShape = Path().apply {
                    addRoundRect(RoundRect(Rect(Offset.Zero, size), cr))
                }
                val tint = cfg.waveTint
                val bright = cfg.glassBrightness
                val glow = cfg.glowIntensity
                val border = cfg.borderOpacity
                val reflect = cfg.reflectionIntensity
                val transp = cfg.glassTransparency

                val isFrosted = cfg.style == LiquidGlassStyle.FROSTED ||
                    cfg.style == LiquidGlassStyle.CRYSTAL ||
                    cfg.style == LiquidGlassStyle.METALLIC

                val surfaceFill = if (isFrosted) {
                    Brush.horizontalGradient(
                        0.0f to tint.copy(alpha = (transp * 1.18f * bright).coerceIn(0f, 0.58f)),
                        0.28f to Color(0xFF1F2734).copy(alpha = (0.52f + transp * 0.65f).coerceIn(0f, 0.85f)),
                        0.66f to Color(0xFF141A24).copy(alpha = (0.58f + transp * 0.55f).coerceIn(0f, 0.86f)),
                        1.0f to tint.copy(alpha = (transp * 0.86f * bright).coerceIn(0f, 0.48f))
                    )
                } else {
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF131822).copy(alpha = (0.48f + transp * 0.90f).coerceIn(0f, 0.82f)),
                        0.45f to Color(0xFF070A0F).copy(alpha = (0.56f + transp * 0.80f).coerceIn(0f, 0.86f)),
                        1.0f to Color(0xFF0A0E16).copy(alpha = (0.52f + transp * 0.85f).coerceIn(0f, 0.84f))
                    )
                }

                // Luminous icy glow concentrated near top-left of frosted button
                val leftSpecularBloom = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.28f * glow * bright).coerceIn(0f, 0.48f)),
                        tint.copy(alpha = (0.10f * glow).coerceIn(0f, 0.22f)),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.22f),
                    radius = size.width * 0.34f
                )

                val rightSpecularBloom = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = (0.18f * glow * bright).coerceIn(0f, 0.34f)),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.82f),
                    radius = size.width * 0.28f
                )

                // Top specular glass highlight strip
                val topReflection = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = (0.20f * reflect * bright).coerceIn(0f, 0.36f)),
                    0.42f to Color.White.copy(alpha = (0.04f * reflect).coerceIn(0f, 0.10f)),
                    0.55f to Color.Transparent,
                    1.0f to tint.copy(alpha = (0.07f * reflect).coerceIn(0f, 0.16f))
                )

                // Glass rim border stronger on top-left and bottom-right curves
                val rimBorder = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = (0.86f * border * bright).coerceIn(0f, 0.96f)),
                    0.26f to tint.copy(alpha = (0.48f * border).coerceIn(0f, 0.72f)),
                    0.64f to tint.copy(alpha = (0.30f * border).coerceIn(0f, 0.56f)),
                    1.0f to Color.White.copy(alpha = (0.68f * border * bright).coerceIn(0f, 0.86f))
                )

                val outerGlowBrush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = (0.20f * glow * bright).coerceIn(0f, 0.38f)),
                    0.5f to tint.copy(alpha = (0.06f * glow).coerceIn(0f, 0.18f)),
                    1.0f to Color.White.copy(alpha = (0.14f * glow * bright).coerceIn(0f, 0.30f))
                )

                val glowStroke = Stroke(width = 5.dp.toPx())
                val rimStroke = Stroke(width = if (isFrosted) 1.15.dp.toPx() else 0.9.dp.toPx())

                onDrawBehind {
                    val pressBoost = if (isPressed) 1.25f else 1.0f
                    if (glow > 0.05f) {
                        drawRoundRect(
                            brush = outerGlowBrush,
                            cornerRadius = cr,
                            style = glowStroke,
                            alpha = (if (isFrosted) 1f else 0.55f) * pressBoost.coerceAtMost(1.3f)
                        )
                    }

                    clipPath(clipShape) {
                        drawRect(surfaceFill)
                        if (isFrosted) {
                            drawRect(leftSpecularBloom, alpha = pressBoost.coerceAtMost(1.2f))
                            drawRect(rightSpecularBloom)
                        } else {
                            drawRect(leftSpecularBloom, alpha = 0.28f)
                        }
                        drawRect(topReflection)

                        // One-shot soft specular glint sweep
                        val gp = glintProgress.value
                        if (gp > -0.35f && gp < 1.35f) {
                            val gx = size.width * gp
                            val glintBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.16f * reflect),
                                    Color.Transparent
                                ),
                                start = Offset(gx - size.width * 0.18f, 0f),
                                end = Offset(gx + size.width * 0.18f, size.height)
                            )
                            drawRect(glintBrush)
                        }

                        if (isPressed) {
                            drawRect(Color.White.copy(alpha = 0.05f))
                        }
                    }

                    drawRoundRect(
                        brush = rimBorder,
                        cornerRadius = cr,
                        style = rimStroke,
                        alpha = if (isPressed) 1f else 0.94f
                    )
                }
            }
            .clip(shape)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.18f)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(34.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.dp,
                        color = contentColor
                    )
                } else {
                    leftIcon()
                }
            }

            Spacer(Modifier.width(10.dp))

            // Thin vertical frosted separator
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .drawWithCache {
                        val b = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (cfg.style == LiquidGlassStyle.FROSTED) 0.34f else 0.22f),
                                Color.Transparent
                            )
                        )
                        onDrawBehind { drawRect(b) }
                    }
            )

            Text(
                text = if (isLoading) loadingText else text,
                fontFamily = PlusJakartaFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.5.sp,
                letterSpacing = 0.15.sp,
                color = contentColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )

            Box(
                modifier = Modifier.width(24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (!isLoading) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Crisp 4-color official Google 'G' mark rendered natively via Compose Canvas.
 */
@Composable
fun GoogleGLogo(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.21f
        val inset = stroke / 2f
        val arcSize = Size(w - stroke, w - stroke)
        val topLeft = Offset(inset, inset)

        // Blue right-side + horizontal bar
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -8f,
            sweepAngle = 54f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 44f,
            sweepAngle = 98f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 216f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar reaching center
        val barTop = w * 0.5f - stroke * 0.44f
        drawRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(w * 0.50f, barTop),
            size = Size(w * 0.49f, stroke * 0.88f)
        )
    }
}

/**
 * Minimal crisp white outlined envelope icon matching the reference email button.
 */
@Composable
fun CrispEnvelopeIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = Color(0xFFF3F6FC)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val rectTop = h * 0.19f
        val rectHeight = h * 0.62f
        val corner = CornerRadius(w * 0.10f, w * 0.10f)

        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, rectTop),
            size = Size(w * 0.84f, rectHeight),
            cornerRadius = corner,
            style = stroke
        )
        val flap = Path().apply {
            moveTo(w * 0.11f, rectTop + h * 0.05f)
            lineTo(w * 0.50f, h * 0.55f)
            lineTo(w * 0.89f, rectTop + h * 0.05f)
        }
        drawPath(path = flap, color = tint, style = stroke)
    }
}

/**
 * Minimal outlined shield with checkmark icon matching the reference security row.
 */
@Composable
fun CrispShieldCheckIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = Color(0xFFAEB8C7)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.09f)
            lineTo(w * 0.84f, h * 0.22f)
            cubicTo(w * 0.84f, h * 0.54f, w * 0.72f, h * 0.78f, w * 0.50f, h * 0.91f)
            cubicTo(w * 0.28f, h * 0.78f, w * 0.16f, h * 0.54f, w * 0.16f, h * 0.22f)
            close()
        }
        drawPath(path = shield, color = tint, style = stroke)

        val check = Path().apply {
            moveTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.62f)
            lineTo(w * 0.67f, h * 0.39f)
        }
        drawPath(path = check, color = tint, style = stroke)
    }
}

/**
 * Elegant horizontal hairline divider with centered label ("or").
 */
@Composable
fun OrGlassDivider(
    modifier: Modifier = Modifier,
    label: String = "or",
    lineColor: Color = Color(0xFF8B95A6),
    textColor: Color = Color(0xFF9EA8B8)
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(0.85.dp)
                .drawWithCache {
                    val b = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, lineColor.copy(alpha = 0.28f))
                    )
                    onDrawBehind { drawRect(b) }
                }
        )
        Text(
            text = label,
            fontFamily = PlusJakartaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            color = textColor,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(0.85.dp)
                .drawWithCache {
                    val b = Brush.horizontalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                    onDrawBehind { drawRect(b) }
                }
        )
    }
}

/**
 * Shield icon paired with the subtle security assurance message.
 */
@Composable
fun SecurityNoticeRow(
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CrispShieldCheckIcon(size = 18.dp, tint = Color(0xFFA0AABA))
        Text(
            text = text,
            fontFamily = PlusJakartaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            letterSpacing = 0.2.sp,
            color = Color(0xFF99A3B3),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Minimal SYSTEM footer anchored cleanly at the bottom with delicate flanking hairlines.
 */
@Composable
fun SystemMinimalFooter(
    modifier: Modifier = Modifier,
    brand: String = "SYSTEM"
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(0.8.dp)
                .drawWithCache {
                    val b = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.22f))
                    )
                    onDrawBehind { drawRect(b) }
                }
        )
        Text(
            text = brand,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Light,
            fontSize = 10.5.sp,
            letterSpacing = 5.5.sp,
            color = Color(0xFF99A2B0),
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(0.8.dp)
                .drawWithCache {
                    val b = Brush.horizontalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                    )
                    onDrawBehind { drawRect(b) }
                }
        )
    }
}

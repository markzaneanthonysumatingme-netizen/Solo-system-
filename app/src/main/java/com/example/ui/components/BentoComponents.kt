package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppColors
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.min

/**
 * Pastel squircle icon badge used across Dashboard V20 cards, lists, and menus.
 */
@Composable
fun PastelSquircleIcon(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    GlassIconBadge(
        icon = icon,
        tint = iconTint,
        bgColor = iconTint.copy(alpha = if (AppColors.isDark) 0.18f else 0.13f),
        size = size,
        iconSize = iconSize,
        cornerRadius = cornerRadius,
        modifier = modifier
    )
}

/**
 * Compact rounded glass status/trend/priority pill badge.
 */
@Composable
fun PastelBadgePill(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    GlassPillBadge(
        text = text,
        bgColor = textColor.copy(alpha = if (AppColors.isDark) 0.16f else 0.12f),
        textColor = textColor,
        modifier = modifier
    )
}

/**
 * Soft lavender bento hero banner inspired by Dashboard V20.
 * Renders subtle floating translucent bubbles and a minimalist botanical motif via native Canvas.
 */
@Composable
fun PastelHeroBanner(
    greeting: String,
    summaryText: String,
    badgeText: String? = null,
    ctaLabel: String,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppColors
    val shape = RoundedCornerShape(26.dp)
    val titleColor = palette.textPrimary
    val subColor = palette.textSecondary

    GlassSurfaceCard(
        modifier = modifier,
        shape = shape,
        padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        accentBorderTint = palette.primary,
        sheenStrength = 1.15f,
        isElevated = true
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Cached subtle ambient accent light halo tucked softly on the right edge
            val glowColor = palette.primary.copy(alpha = if (palette.isDark) 0.14f else 0.10f)
            val secondGlow = palette.inkMint.copy(alpha = if (palette.isDark) 0.08f else 0.07f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val r1 = size.maxDimension * 0.52f
                        val c1 = Offset(size.width * 0.90f, size.height * 0.16f)
                        val b1 = Brush.radialGradient(listOf(glowColor, Color.Transparent), center = c1, radius = r1)
                        val r2 = size.maxDimension * 0.40f
                        val c2 = Offset(size.width * 0.14f, size.height * 0.94f)
                        val b2 = Brush.radialGradient(listOf(secondGlow, Color.Transparent), center = c2, radius = r2)
                        onDrawBehind {
                            drawCircle(brush = b1, radius = r1, center = c1)
                            drawCircle(brush = b2, radius = r2, center = c2)
                        }
                    }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!badgeText.isNullOrBlank()) {
                    GlassPillBadge(
                        text = badgeText,
                        bgColor = palette.primary.copy(alpha = if (palette.isDark) 0.18f else 0.12f),
                        textColor = if (palette.isDark) palette.primary else palette.inkLavender
                    )
                }
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onCtaClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.buttonColor.copy(alpha = 0.94f),
                        contentColor = palette.onButton
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hero_cta_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(ctaLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Crisp bento KPI card matching the 4 pastel summary tiles in Dashboard V20.
 */
@Composable
fun BentoKpiCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    label: String,
    value: String,
    subtitle: String,
    trendText: String? = null,
    trendBg: Color = iconBg,
    trendTint: Color = iconTint,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    MinimalCard(
        onClick = onClick,
        padding = androidx.compose.foundation.layout.PaddingValues(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PastelSquircleIcon(
                icon = icon,
                backgroundColor = iconBg,
                iconTint = iconTint,
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            if (!trendText.isNullOrBlank()) {
                PastelBadgePill(
                    text = trendText,
                    bgColor = trendBg,
                    textColor = trendTint
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = AppColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Smooth vertical rounded gradient bar chart matching the "Revenue Overview" card in Dashboard V20.
 */
@Composable
fun WeeklyProgressBarChart(
    title: String,
    subtitle: String,
    values: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    val palette = AppColors
    val reduced = LocalReducedMotion.current
    val maxVal = (values.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(if (reduced) 0 else 550, easing = FastOutSlowInEasing),
        label = "bar_chart_reveal"
    )

    MinimalCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
            PastelBadgePill(
                text = "${values.sumOf { it.second }} total",
                bgColor = palette.pastelLavender,
                textColor = palette.inkLavender
            )
        }
        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val latestBrush = androidx.compose.runtime.remember(palette.primary, palette.inkMint) {
                Brush.verticalGradient(listOf(palette.inkMint, palette.primary))
            }
            val barFillBrush = androidx.compose.runtime.remember(palette.primary, palette.isDark) {
                Brush.verticalGradient(
                    listOf(
                        palette.primary.copy(alpha = 0.88f),
                        palette.primary.copy(alpha = if (palette.isDark) 0.34f else 0.45f)
                    )
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = values.size.coerceAtLeast(1)
                val gridLines = 3
                for (i in 0..gridLines) {
                    val y = size.height * (i.toFloat() / gridLines.toFloat())
                    drawLine(
                        color = palette.chartGrid.copy(alpha = 0.42f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val slotW = size.width / count
                val barW = min(slotW * 0.44f, 22.dp.toPx())

                values.forEachIndexed { idx, (_, raw) ->
                    val cx = slotW * idx + slotW / 2f
                    val ratio = (raw.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val barH = (size.height * ratio * animProgress).coerceAtLeast(if (raw > 0) 8.dp.toPx() else 4.dp.toPx())
                    val top = size.height - barH
                    val isLatest = idx == values.lastIndex

                    // Subtle background glass track
                    drawRoundRect(
                        color = palette.trackBg.copy(alpha = 0.40f),
                        topLeft = Offset(cx - barW / 2f, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )

                    if (raw == 0) {
                        drawRoundRect(
                            color = palette.trackBg.copy(alpha = 0.7f),
                            topLeft = Offset(cx - barW / 2f, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    } else {
                        drawRoundRect(
                            brush = if (isLatest) latestBrush else barFillBrush,
                            topLeft = Offset(cx - barW / 2f, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            values.forEachIndexed { idx, (label, _) ->
                val isToday = idx == values.lastIndex
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (isToday) palette.primary else palette.textMuted
                    )
                }
            }
        }
    }
}

/**
 * Clean multi-segment ring chart matching the "Lead Sources" card in Dashboard V20.
 */
@Composable
fun CategoryDonutCard(
    title: String,
    subtitle: String,
    segments: List<Triple<String, Float, Color>>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val palette = AppColors
    val total = segments.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(0f)

    MinimalCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 14.dp.toPx()
                    val pad = strokeW / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    drawArc(
                        color = palette.trackBg,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    if (total > 0f) {
                        var startAngle = -90f
                        segments.filter { it.second > 0f }.forEach { (_, value, color) ->
                            val sweep = (value / total) * 360f
                            val drawSweep = (sweep - if (segments.count { it.second > 0f } > 1) 6f else 0f).coerceAtLeast(2f)
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            startAngle += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = centerValue,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = centerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                segments.forEach { (label, value, color) ->
                    val pct = if (total > 0f) ((value / total) * 100f).toInt() else 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${value.toInt()} ($pct%)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Soft pastel rounded input colors shared across quick-add and search bars.
 */
@Composable
fun bentoOutlinedFieldColors() = glassOutlinedFieldColors()

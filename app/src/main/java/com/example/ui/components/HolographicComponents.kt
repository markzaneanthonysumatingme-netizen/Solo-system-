package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AttributeType
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.Rank
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SoloColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Calm, atmospheric OS glass backdrop driven by the active SoloThemeStyle.
 */
@Composable
fun SystemBackground(
    modifier: Modifier = Modifier,
    penaltyTint: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoloColors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
                )
            )
            .drawBehind {
                val topOrb = if (penaltyTint) palette.danger else palette.orbTop
                val midOrb = if (penaltyTint) Color(0xFF9333EA) else palette.orbMid
                val bottomOrb = if (penaltyTint) Color(0xFFF43F5E) else palette.orbBottom
                val topAlpha = if (palette.isDark) 0.24f else 0.28f
                val midAlpha = if (palette.isDark) 0.18f else 0.22f
                val botAlpha = if (palette.isDark) 0.14f else 0.20f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topOrb.copy(alpha = topAlpha), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.06f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * 0.16f, size.height * 0.06f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(midOrb.copy(alpha = midAlpha), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.36f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.88f, size.height * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bottomOrb.copy(alpha = botAlpha), Color.Transparent),
                        center = Offset(size.width * 0.30f, size.height * 0.88f),
                        radius = size.width * 0.8f
                    ),
                    radius = size.width * 0.8f,
                    center = Offset(size.width * 0.30f, size.height * 0.88f)
                )
            },
        content = content
    )
}

/**
 * Adaptive glass card respecting both Theme Style and Glass Surface Mode (Frosted / Clear / Solid).
 */
@Composable
fun HoloPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = SoloColors.primary,
    backgroundColor: Color = SoloColors.panelBg,
    showCornerBrackets: Boolean = false,
    contentPadding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoloColors
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.sheenTop,
                        palette.sheenMid,
                        Color.Transparent
                    )
                )
            )
            .border(
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.borderLight,
                            accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.28f),
                            palette.borderSubtle
                        )
                    )
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

private val ACRONYMS = setOf("AI", "EXP", "STR", "INT", "VIT", "DISC", "FOC", "CHA", "LV")

private fun smartTitleCase(raw: String): String {
    return raw.split(" ").joinToString(" ") { word ->
        if (word.uppercase() in ACRONYMS) word.uppercase()
        else if (word.contains("-")) {
            word.split("-").joinToString("-") { part ->
                part.lowercase().replaceFirstChar { it.uppercase() }
            }
        } else if (word.any { it.isLetter() }) {
            word.lowercase().replaceFirstChar { it.uppercase() }
        } else {
            word
        }
    }
}

/**
 * Clean OS section header with subtle accent dot and proper acronym/hyphen casing.
 */
@Composable
fun SystemHeaderTag(
    label: String,
    modifier: Modifier = Modifier,
    accentColor: Color = SoloColors.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = SoloColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = smartTitleCase(label),
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun RankBadge(
    rank: Rank,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onDarkSurface: Boolean = false
) {
    val palette = SoloColors
    val rankColor = Color(rank.colorHex)
    val badgeBg = if (onDarkSurface) rankColor.copy(alpha = 0.24f) else rankColor.copy(alpha = 0.16f)
    val borderColor = if (onDarkSurface) Color.White.copy(alpha = 0.28f) else palette.borderLight
    val textColor = when {
        rank == Rank.NATIONAL -> palette.tertiary
        onDarkSurface && rank == Rank.E -> Color(0xFFCBD5E1)
        else -> rankColor
    }
    Surface(
        modifier = modifier,
        color = badgeBg,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = if (compact) rank.code else rank.displayName,
            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            color = textColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun GlowingProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    startColor: Color = SoloColors.primary,
    endColor: Color = SoloColors.secondary,
    height: Dp = 8.dp,
    trackColor: Color = SoloColors.trackBg
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "glass_progress"
    )
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor)
    ) {
        if (animated > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(startColor, endColor)))
            )
        }
    }
}

@Composable
fun AttributeRadarChart(
    player: PlayerProfileEntity,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    val attributes = AttributeType.entries
    val rawValues = attributes.map { player.statValue(it).toFloat() }
    val maxVal = (rawValues.maxOrNull() ?: 20f).coerceAtLeast(25f) * 1.15f

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(30.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minOf(size.width, size.height) / 2f)
            val count = attributes.size

            fun vertex(index: Int, fraction: Float): Offset {
                val angle = (-PI / 2.0 + (2.0 * PI * index / count)).toFloat()
                return Offset(
                    center.x + radius * fraction * cos(angle),
                    center.y + radius * fraction * sin(angle)
                )
            }

            listOf(0.33f, 0.66f, 1.0f).forEach { ring ->
                val path = Path().apply {
                    for (i in 0 until count) {
                        val pt = vertex(i, ring)
                        if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                    close()
                }
                drawPath(
                    path = path,
                    color = palette.chartGrid.copy(alpha = if (ring == 1f) 0.22f else 0.10f),
                    style = Stroke(width = 1.2f)
                )
            }

            for (i in 0 until count) {
                drawLine(
                    color = palette.chartGrid,
                    start = center,
                    end = vertex(i, 1f),
                    strokeWidth = 1f
                )
            }

            val statPath = Path().apply {
                for (i in 0 until count) {
                    val frac = (rawValues[i] / maxVal).coerceIn(0.14f, 1f)
                    val pt = vertex(i, frac)
                    if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
                close()
            }

            drawPath(
                path = statPath,
                brush = Brush.radialGradient(
                    colors = listOf(palette.primary.copy(alpha = 0.36f), palette.secondary.copy(alpha = 0.18f)),
                    center = center,
                    radius = radius
                )
            )
            drawPath(
                path = statPath,
                color = palette.primary.copy(alpha = 0.92f),
                style = Stroke(width = 2.5f, join = StrokeJoin.Round)
            )

            for (i in 0 until count) {
                val frac = (rawValues[i] / maxVal).coerceIn(0.14f, 1f)
                val pt = vertex(i, frac)
                drawCircle(color = Color(attributes[i].colorHex), radius = 5.dp.toPx(), center = pt)
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = pt)
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RadarLabel(attributes[0], player.statValue(attributes[0]))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RadarLabel(attributes[5], player.statValue(attributes[5]))
                RadarLabel(attributes[1], player.statValue(attributes[1]))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RadarLabel(attributes[4], player.statValue(attributes[4]))
                RadarLabel(attributes[2], player.statValue(attributes[2]))
            }
            RadarLabel(attributes[3], player.statValue(attributes[3]))
        }
    }
}

@Composable
private fun RadarLabel(attr: AttributeType, value: Int) {
    val palette = SoloColors
    Surface(
        color = palette.innerTileBg,
        border = BorderStroke(0.5.dp, palette.borderSubtle),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = attr.code,
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                color = Color(attr.colorHex)
            )
            Text(
                text = value.toString(),
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
fun HolographicLineChart(
    labels: List<String>,
    values: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = SoloColors.primary,
    fillColor: Color = SoloColors.secondary
) {
    if (values.isEmpty()) return
    val palette = SoloColors
    val maxVal = (values.maxOrNull() ?: 100f).coerceAtLeast(10f)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = size.height * (1f - frac)
                drawLine(
                    color = palette.chartGrid,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            val linePath = Path()
            val fillPath = Path()
            values.forEachIndexed { i, v ->
                val x = if (values.size > 1) i * stepX else size.width / 2f
                val y = size.height - (v / maxVal).coerceIn(0f, 1f) * size.height
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            if (values.size > 1) {
                fillPath.lineTo((values.size - 1) * stepX, size.height)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.28f), fillColor.copy(alpha = 0.0f))
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            values.forEachIndexed { i, v ->
                val x = if (values.size > 1) i * stepX else size.width / 2f
                val y = size.height - (v / maxVal).coerceIn(0f, 1f) * size.height
                drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(x, y))
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(x, y))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { label ->
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }
    }
}

@Composable
fun HolographicBarChart(
    labels: List<String>,
    values: List<Float>,
    modifier: Modifier = Modifier,
    barStart: Color = SoloColors.primary,
    barEnd: Color = SoloColors.secondary
) {
    if (values.isEmpty()) return
    val palette = SoloColors
    val maxVal = (values.maxOrNull() ?: 60f).coerceAtLeast(10f)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            val slotW = size.width / values.size
            val barW = (slotW * 0.52f).coerceAtLeast(8.dp.toPx())
            val radius = CornerRadius(barW / 2f, barW / 2f)
            values.forEachIndexed { i, v ->
                val h = (v / maxVal).coerceIn(0f, 1f) * size.height
                val left = i * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = palette.trackBg,
                    topLeft = Offset(left, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = radius
                )
                if (h > 4f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(barEnd, barStart),
                            startY = size.height - h,
                            endY = size.height
                        ),
                        topLeft = Offset(left, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = radius
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { label ->
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }
    }
}

@Composable
fun CompletionArcRing(
    percentage: Float,
    label: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = SoloColors.primary
) {
    val palette = SoloColors
    val clamped = percentage.coerceIn(0f, 1f)
    Box(modifier = modifier.size(110.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            drawArc(
                color = palette.trackBg,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(accentColor, palette.secondary, accentColor)),
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

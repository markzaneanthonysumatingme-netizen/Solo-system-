package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.TrainingCategory
import com.example.ui.theme.AppColors
import kotlin.math.min

fun trainingCategoryIcon(category: TrainingCategory): ImageVector = when (category) {
    TrainingCategory.STRENGTH -> Icons.Rounded.FitnessCenter
    TrainingCategory.CALISTHENICS -> Icons.Rounded.SportsGymnastics
    TrainingCategory.STRETCHING -> Icons.Rounded.AccessibilityNew
    TrainingCategory.YOGA -> Icons.Rounded.SelfImprovement
    TrainingCategory.MOBILITY -> Icons.Rounded.Loop
    TrainingCategory.CARDIO -> Icons.Rounded.DirectionsRun
    TrainingCategory.PILATES -> Icons.Rounded.AllInclusive
    TrainingCategory.FULL_BODY -> Icons.Rounded.Bolt
    TrainingCategory.WARM_UP -> Icons.Rounded.WbSunny
    TrainingCategory.COOLDOWN -> Icons.Rounded.Bedtime
    TrainingCategory.CUSTOM -> Icons.Rounded.Tune
}

/**
 * Clean minimal frosted-glass statistic tile used on Overview & Progress dashboards.
 */
@Composable
fun TrainingStatCard(
    label: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    tint: Color = AppColors.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    GlassSurfaceCard(
        onClick = onClick,
        padding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassIconBadge(icon = icon, tint = tint, size = 32.dp, iconSize = 17.dp, cornerRadius = 10.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Minimal geometric Canvas illustration for each movement family.
 * Adapts automatically to Dark/Light mode and customizable accent color.
 */
@Composable
fun MovementIllustration(
    illustrationKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    tint: Color = AppColors.primary
) {
    val shape = RoundedCornerShape(22.dp)
    val bgTint = tint.copy(alpha = if (AppColors.isDark) 0.14f else 0.10f)
    val rim = if (AppColors.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.72f)
    val secondaryStroke = AppColors.textPrimary.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgTint)
            .border(0.8.dp, rim, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.72f)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val sw = min(w, h) * 0.068f
            val stroke = Stroke(width = sw, cap = StrokeCap.Round)

            // Soft horizon ground line for grounding
            drawLine(
                color = tint.copy(alpha = 0.25f),
                start = Offset(w * 0.14f, h * 0.86f),
                end = Offset(w * 0.86f, h * 0.86f),
                strokeWidth = sw * 0.75f,
                cap = StrokeCap.Round
            )

            when (illustrationKey.lowercase()) {
                "strength" -> {
                    // Minimal balanced barbell silhouette
                    drawLine(tint, Offset(w * 0.14f, cy), Offset(w * 0.86f, cy), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.22f, h * 0.28f), Offset(w * 0.22f, h * 0.72f), sw * 1.45f, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.78f, h * 0.28f), Offset(w * 0.78f, h * 0.72f), sw * 1.45f, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.13f, h * 0.36f), Offset(w * 0.13f, h * 0.64f), sw * 1.1f, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.87f, h * 0.36f), Offset(w * 0.87f, h * 0.64f), sw * 1.1f, StrokeCap.Round)
                }
                "yoga" -> {
                    // Calm seated lotus / balance silhouette
                    drawCircle(tint, radius = w * 0.10f, center = Offset(cx, h * 0.22f), style = stroke)
                    drawLine(secondaryStroke, Offset(cx, h * 0.34f), Offset(cx, h * 0.64f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(cx, h * 0.42f), Offset(w * 0.25f, h * 0.56f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(cx, h * 0.42f), Offset(w * 0.75f, h * 0.56f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(cx, h * 0.64f), Offset(w * 0.28f, h * 0.78f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(cx, h * 0.64f), Offset(w * 0.72f, h * 0.78f), sw, StrokeCap.Round)
                    drawCircle(tint.copy(alpha = 0.18f), radius = w * 0.36f, center = Offset(cx, cy), style = Stroke(sw * 0.4f))
                }
                "stretch" -> {
                    // Graceful overhead side reach line figure
                    drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.46f, h * 0.24f), style = stroke)
                    drawLine(secondaryStroke, Offset(w * 0.48f, h * 0.35f), Offset(w * 0.50f, h * 0.62f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.48f, h * 0.38f), Offset(w * 0.72f, h * 0.18f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.48f, h * 0.44f), Offset(w * 0.30f, h * 0.56f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.38f, h * 0.84f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.64f, h * 0.84f), sw, StrokeCap.Round)
                }
                "mobility" -> {
                    // Joint range arc + central pivot
                    drawArc(
                        color = tint,
                        startAngle = -140f,
                        sweepAngle = 250f,
                        useCenter = false,
                        style = stroke,
                        topLeft = Offset(w * 0.16f, h * 0.14f),
                        size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.68f)
                    )
                    drawCircle(secondaryStroke, radius = w * 0.10f, center = Offset(cx, h * 0.48f), style = stroke)
                    drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.78f, h * 0.28f))
                }
                "cardio" -> {
                    // Forward stride runner silhouette
                    drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.62f, h * 0.22f), style = stroke)
                    drawLine(secondaryStroke, Offset(w * 0.56f, h * 0.34f), Offset(w * 0.44f, h * 0.58f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.54f, h * 0.38f), Offset(w * 0.76f, h * 0.46f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.54f, h * 0.38f), Offset(w * 0.30f, h * 0.48f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.44f, h * 0.58f), Offset(w * 0.68f, h * 0.82f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(w * 0.44f, h * 0.58f), Offset(w * 0.22f, h * 0.76f), sw, StrokeCap.Round)
                }
                "calisthenics", "pilates" -> {
                    // Clean dynamic plank / core line
                    drawCircle(tint, radius = w * 0.085f, center = Offset(w * 0.74f, h * 0.38f), style = stroke)
                    drawLine(secondaryStroke, Offset(w * 0.64f, h * 0.46f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.64f, h * 0.46f), Offset(w * 0.66f, h * 0.82f), sw, StrokeCap.Round)
                    drawLine(tint.copy(alpha = 0.45f), Offset(w * 0.22f, h * 0.50f), Offset(w * 0.52f, h * 0.28f), sw * 0.6f, StrokeCap.Round)
                }
                "warmup", "cooldown" -> {
                    // Rising/settling breath rings
                    drawCircle(tint.copy(alpha = 0.28f), radius = w * 0.34f, center = Offset(cx, h * 0.48f), style = Stroke(sw * 0.6f))
                    drawCircle(tint.copy(alpha = 0.55f), radius = w * 0.22f, center = Offset(cx, h * 0.48f), style = Stroke(sw * 0.8f))
                    drawCircle(tint, radius = w * 0.10f, center = Offset(cx, h * 0.48f))
                }
                else -> {
                    // Full body balanced star-stance figure
                    drawCircle(tint, radius = w * 0.09f, center = Offset(cx, h * 0.20f), style = stroke)
                    drawLine(secondaryStroke, Offset(cx, h * 0.32f), Offset(cx, h * 0.60f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.22f, h * 0.42f), Offset(w * 0.78f, h * 0.42f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(cx, h * 0.60f), Offset(w * 0.30f, h * 0.84f), sw, StrokeCap.Round)
                    drawLine(secondaryStroke, Offset(cx, h * 0.60f), Offset(w * 0.70f, h * 0.84f), sw, StrokeCap.Round)
                }
            }
        }
    }
}

/**
 * Minimal animated weekly/monthly bar chart using the user's selected accent color.
 * Displays pure training duration/session counts (no calorie/weight/appearance scoring).
 */
@Composable
fun TrainingMiniBarChart(
    labels: List<String>,
    values: List<Float>,
    unitSuffix: String = "m",
    modifier: Modifier = Modifier
) {
    val maxVal = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Row(
        modifier = modifier.fillMaxWidth().height(118.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        labels.indices.forEach { i ->
            val v = values.getOrElse(i) { 0f }
            val targetFrac = (v / maxVal).coerceIn(0f, 1f)
            val animFrac by animateFloatAsState(
                targetValue = targetFrac,
                animationSpec = tween(420),
                label = "bar_$i"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (v > 0f) "${v.toInt()}$unitSuffix" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.textMuted,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height((animFrac * 68f).coerceAtLeast(6f).dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (v > 0f) AppColors.primary
                            else AppColors.textMuted.copy(alpha = 0.16f)
                        )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = labels[i],
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

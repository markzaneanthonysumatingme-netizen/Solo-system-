package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.LevelUpEvent
import com.example.ui.theme.SoloColors
import kotlinx.coroutines.delay

@Composable
fun AwakeningSplashOverlay(
    onEnterSystem: () -> Unit
) {
    val palette = SoloColors
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(500)
        stage = 1
        delay(650)
        stage = 2
        delay(600)
        stage = 3
    }

    val pulseTransition = rememberInfiniteTransition(label = "glass_pulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )

    SystemBackground {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.45f)
            val baseR = size.minDimension * 0.30f
            drawCircle(
                color = palette.primary.copy(alpha = 0.14f),
                radius = baseR * ringScale,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = palette.borderLight.copy(alpha = 0.35f),
                radius = baseR * 1.25f * (2f - ringScale),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HoloPanel(
                accentColor = palette.primary,
                contentPadding = 28.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = palette.primarySoft,
                        border = BorderStroke(1.dp, palette.borderLight),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "System Online",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Solo System",
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Real Life Leveling",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))

                    AnimatedVisibility(visible = stage >= 1, enter = fadeIn()) {
                        Text(
                            text = "Player detected",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.success
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    AnimatedVisibility(visible = stage >= 2, enter = fadeIn()) {
                        Text(
                            text = "Your journey begins now.",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    AnimatedVisibility(visible = stage >= 3, enter = fadeIn() + scaleIn()) {
                        Button(
                            onClick = onEnterSystem,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("awakening_enter_button")
                        ) {
                            Text(
                                text = "Get Started",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LevelUpOverlay(
    event: LevelUpEvent,
    onDismiss: () -> Unit
) {
    val palette = SoloColors
    val isRankUp = event.newRank != event.previousRank
    val accent = if (isRankUp) palette.tertiary else palette.primary
    val contentOnAccent = if (isRankUp && palette.isDark) Color(0xFF060912) else palette.onPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.overlayScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        HoloPanel(
            accentColor = accent,
            backgroundColor = palette.dialogBg,
            contentPadding = 26.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Level Up",
                            tint = accent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (isRankUp) "Rank Promotion" else "Level Up",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent
                )
                Spacer(Modifier.height(6.dp))
                if (event.newLevel > event.previousLevel) {
                    Text(
                        text = "Lv. ${event.previousLevel}  →  Lv. ${event.newLevel}",
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.textPrimary
                    )
                }
                if (isRankUp) {
                    Spacer(Modifier.height(10.dp))
                    RankBadge(rank = event.newRank)
                }
                if (event.statPointsGained > 0) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = palette.innerTileBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "+${event.statPointsGained} Stat Points Available",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                if (event.newlyUnlockedAchievements.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Achievements Unlocked",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    event.newlyUnlockedAchievements.forEach { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.tertiary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (event.newlyUnlockedRewards.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Rewards Unlocked",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    event.newlyUnlockedRewards.forEach { name ->
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = contentOnAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("level_up_dismiss_button")
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleMedium,
                        color = contentOnAccent
                    )
                }
            }
        }
    }
}

@Composable
fun QuestToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        if (message != null) {
            Surface(
                color = palette.dockBg,
                border = BorderStroke(1.dp, palette.borderLight),
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

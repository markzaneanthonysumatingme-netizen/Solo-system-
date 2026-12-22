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
    player: com.example.data.model.PlayerProfileEntity,
    equippedAuraId: String? = null,
    dailiesRemaining: Int = 0,
    dailiesTotal: Int = 0,
    recoveryRemaining: Int = 0,
    isFirstTime: Boolean = !player.hasSeenAwakening,
    onEnterSystem: () -> Unit
) {
    val palette = SoloColors
    val isPenalty = !isFirstTime && player.penaltyActive && recoveryRemaining > 0
    val accent = if (isPenalty) palette.danger else palette.primary
    val auraColor = auraAccentColor(equippedAuraId, palette.primary)
    val hunterClass = remember(player) {
        com.example.data.model.ProgressionCalculator.deriveHunterClass(player)
    }
    val powerScore = remember(player) {
        com.example.data.model.ProgressionCalculator.calculatePowerScore(player)
    }

    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(isFirstTime) {
        if (isFirstTime) {
            delay(250)
            stage = 1
            delay(450)
            stage = 2
            delay(400)
            stage = 3
        } else {
            delay(120)
            stage = 1
            delay(180)
            stage = 2
            delay(180)
            stage = 3
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "glass_pulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    SystemBackground(penaltyTint = isPenalty) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.46f)
            val baseR = size.minDimension * 0.34f
            drawCircle(
                color = accent.copy(alpha = 0.14f),
                radius = baseR * ringScale,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = palette.borderLight.copy(alpha = 0.28f),
                radius = baseR * 1.28f * (2f - ringScale),
                center = center,
                style = Stroke(width = 0.9.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.95f)
            ) {
                HoloPanel(
                    accentColor = accent,
                    contentPadding = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top System Notification header bar (anime/novel dialog motif in OS glass)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                    shape = CircleShape,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "!",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = accent
                                        )
                                    }
                                }
                                Text(
                                    text = if (isFirstTime) "NOTIFICATION" else "SYSTEM LOGIN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent
                                )
                            }
                            Surface(
                                color = palette.innerTileBg,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(
                                                (if (isPenalty) palette.danger else palette.success).copy(alpha = dotAlpha),
                                                CircleShape
                                            )
                                    )
                                    Text(
                                        text = if (isPenalty) "ALERT" else "ONLINE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            accent.copy(alpha = 0.55f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Spacer(Modifier.height(22.dp))

                        if (isFirstTime) {
                            Text(
                                text = "SYSTEM",
                                style = MaterialTheme.typography.displayLarge,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(12.dp))

                            AnimatedVisibility(visible = stage >= 1, enter = fadeIn(tween(300))) {
                                Text(
                                    text = "You have been selected as a Player.",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            AnimatedVisibility(visible = stage >= 2, enter = fadeIn(tween(300))) {
                                Text(
                                    text = "Complete daily quests, raise your attributes, and climb from E-Rank to Monarch. Do you accept?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                            AnimatedVisibility(visible = stage >= 2, enter = fadeIn(tween(300))) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WelcomeMiniTile(
                                        label = "RANK",
                                        value = player.rank.code,
                                        accent = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WelcomeMiniTile(
                                        label = "LEVEL",
                                        value = "${player.level}",
                                        accent = palette.secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WelcomeMiniTile(
                                        label = "POINTS",
                                        value = "+${player.availableStatPoints}",
                                        accent = palette.tertiary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            // Returning Player — Anime/Game Welcome Back frosted window
                            PlayerAvatar(
                                player = player,
                                size = 72.dp,
                                ringColor = auraColor,
                                showEditBadge = false
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Welcome back,",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.displayMedium,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RankBadge(rank = player.rank)
                                Surface(
                                    color = Color(hunterClass.colorHex).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color(hunterClass.colorHex).copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = hunterClass.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(hunterClass.colorHex),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(18.dp))

                            AnimatedVisibility(visible = stage >= 1, enter = fadeIn(tween(240))) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WelcomeMiniTile(
                                        label = "LEVEL",
                                        value = "${player.level}",
                                        accent = palette.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WelcomeMiniTile(
                                        label = "POWER",
                                        value = "$powerScore",
                                        accent = palette.secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WelcomeMiniTile(
                                        label = "STREAK",
                                        value = "${player.streakDays}d",
                                        accent = palette.tertiary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            AnimatedVisibility(visible = stage >= 2, enter = fadeIn(tween(240))) {
                                Surface(
                                    color = palette.innerTileBg,
                                    border = BorderStroke(1.dp, if (isPenalty) palette.danger.copy(alpha = 0.45f) else palette.borderSubtle),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = when {
                                            isPenalty -> "Penalty Zone active — $recoveryRemaining recovery step(s) waiting."
                                            dailiesRemaining > 0 -> "$dailiesRemaining of $dailiesTotal daily quests ready. Shall we begin?"
                                            dailiesTotal > 0 -> "All daily quests cleared today. Ready for focus or bonus quests."
                                            else -> "System synchronized. Your status window is ready."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isPenalty) palette.danger else palette.textSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        AnimatedVisibility(
                            visible = stage >= 3 || !isFirstTime,
                            enter = fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.96f)
                        ) {
                            Button(
                                onClick = onEnterSystem,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onPrimary
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("awakening_enter_button")
                            ) {
                                Text(
                                    text = if (isFirstTime) "Accept & Enter" else "Enter System",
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
}

@Composable
private fun WelcomeMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    Surface(
        color = palette.innerTileBg,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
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

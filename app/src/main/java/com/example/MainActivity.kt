package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notifications.NotificationHelper
import com.example.ui.components.AvatarPickerDialog
import com.example.ui.components.AwakeningSplashOverlay
import com.example.ui.components.LevelUpOverlay
import com.example.ui.components.QuestToastBanner
import com.example.ui.components.SystemBackground
import com.example.ui.components.ThemePickerDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.LockInScreen
import com.example.ui.screens.QuestsScreen
import com.example.ui.screens.StatusScreen
import com.example.ui.screens.SystemAiScreen
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.SoloColors
import com.example.ui.theme.SoloSystemTheme
import com.example.ui.theme.SoloThemeStyle
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SystemAiViewModel
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            SoloSystemApp(
                onSystemBarDarkModeChange = { isDark ->
                    val barStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                }
            )
        }
    }
}

private fun tabIcons(tab: AppTab): Pair<ImageVector, ImageVector> = when (tab) {
    AppTab.STATUS -> Icons.Rounded.Shield to Icons.Outlined.Shield
    AppTab.QUESTS -> Icons.Rounded.CheckCircle to Icons.Outlined.CheckCircle
    AppTab.LOCK_IN -> Icons.Rounded.Timer to Icons.Outlined.Timer
    AppTab.AI -> Icons.Rounded.AutoAwesome to Icons.Outlined.AutoAwesome
    AppTab.STATS -> Icons.Rounded.BarChart to Icons.Outlined.BarChart
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoloSystemApp(
    onSystemBarDarkModeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val mainVm: MainViewModel = viewModel()
    val aiVm: SystemAiViewModel = viewModel(
        factory = remember(mainVm) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SystemAiViewModel(mainVm.repository) as T
                }
            }
        }
    )

    val player by mainVm.player.collectAsStateWithLifecycle()
    val quests by mainVm.quests.collectAsStateWithLifecycle()
    val sessions by mainVm.focusSessions.collectAsStateWithLifecycle()
    val expHistory by mainVm.expHistory.collectAsStateWithLifecycle()
    val achievements by mainVm.achievements.collectAsStateWithLifecycle()
    val rewards by mainVm.rewards.collectAsStateWithLifecycle()
    val selectedTab by mainVm.selectedTab.collectAsStateWithLifecycle()
    val timerState by mainVm.timerState.collectAsStateWithLifecycle()
    val levelUpEvent by mainVm.levelUpEvent.collectAsStateWithLifecycle()
    val toastMessage by mainVm.toastMessage.collectAsStateWithLifecycle()
    val aiMessages by aiVm.messages.collectAsStateWithLifecycle()
    val aiState by aiVm.aiState.collectAsStateWithLifecycle()

    val themeStyle = SoloThemeStyle.fromName(player?.themeStyle ?: SoloThemeStyle.MIDNIGHT_GLASS.name)
    val glassStyle = GlassSurfaceStyle.fromName(player?.glassStyle ?: GlassSurfaceStyle.FROSTED.name)
    val equippedAuraId = remember(rewards) {
        rewards.firstOrNull { it.rewardType == "AURA" && it.isEquipped }?.id
    }

    LaunchedEffect(themeStyle.isDark) {
        onSystemBarDarkModeChange(themeStyle.isDark)
    }

    var hasNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            mainVm.saveCustomAvatar(uri)
            showAvatarPicker = false
        }
    }

    // Back gesture returns to Status tab before exiting app
    BackHandler(enabled = selectedTab != AppTab.STATUS) {
        mainVm.selectTab(AppTab.STATUS)
    }

    SoloSystemTheme(themeStyle = themeStyle, glassStyle = glassStyle) {
        val palette = SoloColors
        val currentPlayer = player

        if (currentPlayer == null) {
            SystemBackground {
                CircularProgressIndicator(
                    color = palette.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            return@SoloSystemTheme
        }

        if (!currentPlayer.hasSeenAwakening) {
            AwakeningSplashOverlay(
                onEnterSystem = {
                    mainVm.markAwakeningSeen()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
            return@SoloSystemTheme
        }

        // Keep notification permission status accurate after returning to app
        LaunchedEffect(selectedTab) {
            hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
        }

        val imeVisible = WindowInsets.isImeVisible

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            SystemBackground(penaltyTint = currentPlayer.penaltyActive) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        // Hide floating dock while software keyboard is open so inputs stay clean and unobstructed
                        if (!useRail && !imeVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = palette.dockBg,
                                    shape = RoundedCornerShape(28.dp),
                                    border = BorderStroke(1.dp, palette.borderLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppTab.entries.forEach { tab ->
                                            val (activeIcon, inactiveIcon) = tabIcons(tab)
                                            val selected = selectedTab == tab
                                            val shortLabel = when (tab) {
                                                AppTab.STATUS -> "Home"
                                                AppTab.QUESTS -> "Quests"
                                                AppTab.LOCK_IN -> "Focus"
                                                AppTab.AI -> "AI"
                                                AppTab.STATS -> "Stats"
                                            }
                                            Surface(
                                                onClick = { mainVm.selectTab(tab) },
                                                color = if (selected) palette.primarySoft else Color.Transparent,
                                                shape = RoundedCornerShape(22.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("nav_${tab.name.lowercase()}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) activeIcon else inactiveIcon,
                                                        contentDescription = shortLabel,
                                                        tint = if (selected) palette.primary else palette.textMuted,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = shortLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (selected) palette.primary else palette.textMuted,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = palette.dockBg,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val (activeIcon, inactiveIcon) = tabIcons(tab)
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { mainVm.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) activeIcon else inactiveIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = palette.primary,
                                            selectedTextColor = palette.primary,
                                            unselectedIconColor = palette.textMuted,
                                            unselectedTextColor = palette.textMuted,
                                            indicatorColor = palette.primarySoft
                                        )
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color.Transparent),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxSize()
                            ) {
                                Crossfade(
                                    targetState = selectedTab,
                                    animationSpec = tween(durationMillis = 180),
                                    label = "tab_crossfade"
                                ) { tab ->
                                    when (tab) {
                                        AppTab.STATUS -> StatusScreen(
                                            player = currentPlayer,
                                            quests = quests,
                                            equippedAuraId = equippedAuraId,
                                            onAllocateStat = mainVm::allocateStatPoint,
                                            onCompleteQuest = mainVm::completeQuest,
                                            onOpenAvatarPicker = { showAvatarPicker = true },
                                            onOpenThemePicker = { showThemePicker = true },
                                            onOpenQuests = { mainVm.selectTab(AppTab.QUESTS) },
                                            onOpenAi = { mainVm.selectTab(AppTab.AI) },
                                            onOpenStats = { mainVm.selectTab(AppTab.STATS) }
                                        )
                                        AppTab.QUESTS -> QuestsScreen(
                                            player = currentPlayer,
                                            quests = quests,
                                            onCompleteQuest = mainVm::completeQuest,
                                            onIncrementQuest = mainVm::incrementQuest,
                                            onDeleteQuest = mainVm::deleteQuest,
                                            onCreateQuest = mainVm::createQuest,
                                            onTriggerPenaltyRecovery = mainVm::enterPenaltyRecoveryDemo
                                        )
                                        AppTab.LOCK_IN -> LockInScreen(
                                            player = currentPlayer,
                                            timerState = timerState,
                                            sessions = sessions,
                                            onSelectMode = mainVm::selectFocusMode,
                                            onCustomMinutesChange = mainVm::setCustomMinutes,
                                            onLabelChange = mainVm::setFocusLabel,
                                            onSelectAttribute = mainVm::setFocusAttribute,
                                            onToggleTimer = mainVm::toggleTimer,
                                            onResetTimer = mainVm::resetTimer,
                                            onFinishEarly = mainVm::finishSessionEarly
                                        )
                                        AppTab.AI -> SystemAiScreen(
                                            player = currentPlayer,
                                            quests = quests,
                                            messages = aiMessages,
                                            aiState = aiState,
                                            onSendPrompt = { prompt ->
                                                aiVm.sendPrompt(prompt, currentPlayer, quests)
                                            },
                                            onGenerateQuests = {
                                                aiVm.generateQuests(currentPlayer, quests)
                                            },
                                            onAcceptQuest = mainVm::acceptAiQuest,
                                            onClearHistory = aiVm::clearHistory,
                                            onDismissError = aiVm::clearError
                                        )
                                        AppTab.STATS -> AnalyticsScreen(
                                            player = currentPlayer,
                                            quests = quests,
                                            focusSessions = sessions,
                                            expHistory = expHistory,
                                            achievements = achievements,
                                            rewards = rewards,
                                            hasNotifPermission = hasNotifPermission,
                                            selectedTheme = themeStyle,
                                            selectedGlass = glassStyle,
                                            equippedAuraId = equippedAuraId,
                                            onSelectTheme = mainVm::updateThemeStyle,
                                            onSelectGlassStyle = mainVm::updateGlassStyle,
                                            onRequestNotifPermission = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                            },
                                            onOpenAvatarPicker = { showAvatarPicker = true },
                                            onUpdatePlayerName = mainVm::updatePlayerName,
                                            onUpdateDailyTarget = mainVm::updateDailyFocusTarget,
                                            onEquipReward = mainVm::equipReward,
                                            onSaveNotifPrefs = mainVm::updateNotificationPrefs,
                                            onSendTestNotif = mainVm::sendTestNotification,
                                            onTriggerDailyReset = mainVm::triggerDailyResetDemo,
                                            onTriggerPenaltyDemo = mainVm::enterPenaltyRecoveryDemo
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Toast Banner
                QuestToastBanner(
                    message = toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                )

                // Level-Up / Rank Promotion Overlay
                val lvlEvent = levelUpEvent
                if (lvlEvent != null) {
                    LevelUpOverlay(
                        event = lvlEvent,
                        onDismiss = mainVm::dismissLevelUp
                    )
                }

                // Profile Picture Picker Dialog
                if (showAvatarPicker) {
                    AvatarPickerDialog(
                        player = currentPlayer,
                        equippedAuraId = equippedAuraId,
                        onDismiss = { showAvatarPicker = false },
                        onPickFromGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onSelectPreset = { idx -> mainVm.selectAvatarPreset(idx) },
                        onRemoveCustomPhoto = { mainVm.resetAvatar() }
                    )
                }

                // Quick Theme Style Picker Dialog
                if (showThemePicker) {
                    ThemePickerDialog(
                        selectedTheme = themeStyle,
                        selectedGlass = glassStyle,
                        onSelectTheme = mainVm::updateThemeStyle,
                        onSelectGlass = mainVm::updateGlassStyle,
                        onDismiss = { showThemePicker = false }
                    )
                }
            }
        }
    }
}

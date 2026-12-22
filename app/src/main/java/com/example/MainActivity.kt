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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notifications.NotificationHelper
import com.example.ui.components.AvatarPickerDialog
import com.example.ui.components.AwakeningSplashOverlay
import com.example.ui.components.LevelUpOverlay
import com.example.ui.components.QuestToastBanner
import com.example.ui.components.SystemBackground
import com.example.ui.components.ThemePickerDialog
import com.example.ui.components.VictoryOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryHubScreen
import com.example.ui.screens.ProfileHubScreen
import com.example.ui.screens.QuestsHubScreen
import com.example.ui.screens.TrainingHubScreen
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.SoloColors
import com.example.ui.theme.SoloSystemTheme
import com.example.ui.theme.SoloThemeStyle
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.RpgViewModel
import com.example.util.SoundManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

    override fun onPause() {
        super.onPause()
        SoundManager.onPause()
    }
}

private fun tabIcons(tab: AppTab): Pair<ImageVector, ImageVector> = when (tab) {
    AppTab.HOME -> Icons.Rounded.Home to Icons.Outlined.Home
    AppTab.QUESTS -> Icons.Rounded.CheckCircle to Icons.Outlined.CheckCircle
    AppTab.TRAINING -> Icons.Rounded.FitnessCenter to Icons.Outlined.FitnessCenter
    AppTab.INVENTORY -> Icons.Rounded.Inventory2 to Icons.Outlined.Inventory2
    AppTab.PROFILE -> Icons.Rounded.Person to Icons.Outlined.Person
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoloSystemApp(
    onSystemBarDarkModeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val mainVm: MainViewModel = viewModel()
    val rpgVm: RpgViewModel = viewModel()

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

    val habits by rpgVm.habits.collectAsStateWithLifecycle()
    val habitLogs by rpgVm.habitLogs.collectAsStateWithLifecycle()
    val tasks by rpgVm.tasks.collectAsStateWithLifecycle()
    val routines by rpgVm.trainingRoutines.collectAsStateWithLifecycle()
    val trainingLogs by rpgVm.trainingLogs.collectAsStateWithLifecycle()
    val skills by rpgVm.skills.collectAsStateWithLifecycle()
    val dungeons by rpgVm.dungeons.collectAsStateWithLifecycle()
    val bosses by rpgVm.bosses.collectAsStateWithLifecycle()
    val inventory by rpgVm.inventory.collectAsStateWithLifecycle()
    val shadows by rpgVm.shadows.collectAsStateWithLifecycle()
    val alarms by rpgVm.alarms.collectAsStateWithLifecycle()
    val notifications by rpgVm.notifications.collectAsStateWithLifecycle()
    val victoryEvent by rpgVm.victoryEvent.collectAsStateWithLifecycle()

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
    var hasDismissedWelcome by rememberSaveable { mutableStateOf(false) }
    var questsSubTab by remember { mutableIntStateOf(0) }
    var triggerCreateHabit by remember { mutableStateOf(false) }
    var triggerCreateTask by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotifPermission = granted }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            mainVm.saveCustomAvatar(uri)
            showAvatarPicker = false
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) rpgVm.exportBackup(uri, mainVm::showToast)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) rpgVm.importBackup(uri, mainVm::showToast)
    }

    BackHandler(enabled = selectedTab != AppTab.HOME) {
        mainVm.selectTab(AppTab.HOME)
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

        if (!currentPlayer.hasSeenAwakening || !hasDismissedWelcome) {
            val dailyQuests = quests.filter {
                it.categoryEnum == com.example.data.model.QuestCategory.DAILY && !it.isRecoveryQuest
            }
            val dailiesRemaining = dailyQuests.count { !it.isCompleted }
            val recoveryRemaining = quests.count { it.isRecoveryQuest && !it.isCompleted }
            AwakeningSplashOverlay(
                player = currentPlayer,
                equippedAuraId = equippedAuraId,
                dailiesRemaining = dailiesRemaining,
                dailiesTotal = dailyQuests.size,
                recoveryRemaining = recoveryRemaining,
                isFirstTime = !currentPlayer.hasSeenAwakening,
                onEnterSystem = {
                    val firstTime = !currentPlayer.hasSeenAwakening
                    hasDismissedWelcome = true
                    if (firstTime) {
                        mainVm.markAwakeningSeen()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
            )
            return@SoloSystemTheme
        }

        LaunchedEffect(selectedTab) {
            hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
        }

        val imeVisible = WindowInsets.isImeVisible
        val gearBonuses = remember(
            currentPlayer.equippedWeaponId,
            currentPlayer.equippedArmorId,
            currentPlayer.equippedAccessoryId
        ) { rpgVm.repo.calculateEquipmentBonuses(currentPlayer) }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            SystemBackground(penaltyTint = currentPlayer.penaltyActive) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useRail && !imeVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = palette.dockBg,
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppTab.entries.forEach { tab ->
                                            val (activeIcon, inactiveIcon) = tabIcons(tab)
                                            val selected = selectedTab == tab
                                            Surface(
                                                onClick = { mainVm.selectTab(tab) },
                                                color = if (selected) palette.primarySoft else Color.Transparent,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(54.dp)
                                                    .testTag("nav_${tab.name.lowercase()}")
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.Center,
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) activeIcon else inactiveIcon,
                                                        contentDescription = tab.label,
                                                        tint = if (selected) palette.primary else palette.textMuted,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = tab.label,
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
                                            Text(text = tab.label, style = MaterialTheme.typography.labelSmall)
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
                                    animationSpec = tween(durationMillis = 160),
                                    label = "tab_crossfade"
                                ) { tab ->
                                    when (tab) {
                                        AppTab.HOME -> HomeScreen(
                                            player = currentPlayer,
                                            habits = habits,
                                            quests = quests,
                                            trainingLogs = trainingLogs,
                                            achievements = achievements,
                                            equippedAuraId = equippedAuraId,
                                            onQuickCreateHabit = {
                                                questsSubTab = 1
                                                triggerCreateHabit = true
                                                mainVm.selectTab(AppTab.QUESTS)
                                            },
                                            onQuickCreateTask = {
                                                questsSubTab = 2
                                                triggerCreateTask = true
                                                mainVm.selectTab(AppTab.QUESTS)
                                            },
                                            onQuickCreateQuest = {
                                                questsSubTab = 0
                                                mainVm.selectTab(AppTab.QUESTS)
                                            },
                                            onQuickStartTraining = { mainVm.selectTab(AppTab.TRAINING) },
                                            onCompleteHabit = { rpgVm.completeHabit(it, mainVm::showToast) },
                                            onCompleteQuest = mainVm::completeQuest,
                                            onOpenQuestsTab = {
                                                questsSubTab = 0
                                                mainVm.selectTab(AppTab.QUESTS)
                                            },
                                            onOpenProfileTab = { mainVm.selectTab(AppTab.PROFILE) },
                                            onOpenAvatarPicker = { showAvatarPicker = true }
                                        )
                                        AppTab.QUESTS -> QuestsHubScreen(
                                            player = currentPlayer,
                                            quests = quests,
                                            habits = habits,
                                            habitLogs = habitLogs,
                                            tasks = tasks,
                                            initialSubTab = questsSubTab,
                                            triggerCreateHabit = triggerCreateHabit,
                                            triggerCreateTask = triggerCreateTask,
                                            onConsumeQuickTriggers = {
                                                triggerCreateHabit = false
                                                triggerCreateTask = false
                                            },
                                            onCompleteQuest = mainVm::completeQuest,
                                            onIncrementQuest = mainVm::incrementQuest,
                                            onDeleteQuest = mainVm::deleteQuest,
                                            onCreateQuest = mainVm::createQuest,
                                            onEditQuest = mainVm::editQuest,
                                            onAddTemplate = mainVm::addQuestFromTemplate,
                                            onTriggerPenaltyRecovery = mainVm::enterPenaltyRecoveryDemo,
                                            onSaveHabit = { rpgVm.saveHabit(it, mainVm::showToast) },
                                            onCompleteHabit = { rpgVm.completeHabit(it, mainVm::showToast) },
                                            onToggleHabitPause = rpgVm::toggleHabitPause,
                                            onDeleteHabit = { rpgVm.deleteHabit(it, mainVm::showToast) },
                                            onSaveTask = { rpgVm.saveTask(it, mainVm::showToast) },
                                            onCompleteTask = { rpgVm.completeTask(it, mainVm::showToast) },
                                            onArchiveTask = rpgVm::archiveTask,
                                            onDeleteTask = { rpgVm.deleteTask(it, mainVm::showToast) }
                                        )
                                        AppTab.TRAINING -> TrainingHubScreen(
                                            player = currentPlayer,
                                            routines = routines,
                                            trainingLogs = trainingLogs,
                                            dungeons = dungeons,
                                            bosses = bosses,
                                            timerState = timerState,
                                            focusSessions = sessions,
                                            onSaveRoutine = { rpgVm.saveRoutine(it, mainVm::showToast) },
                                            onDeleteRoutine = { rpgVm.deleteRoutine(it, mainVm::showToast) },
                                            onLogTrainingSession = { r, mins -> rpgVm.logTrainingSession(r, mins, mainVm::showToast) },
                                            onSelectMode = mainVm::selectFocusMode,
                                            onCustomMinutesChange = mainVm::setCustomMinutes,
                                            onLabelChange = mainVm::setFocusLabel,
                                            onSelectAttribute = mainVm::setFocusAttribute,
                                            onToggleTimer = mainVm::toggleTimer,
                                            onResetTimer = mainVm::resetTimer,
                                            onStartBreak = mainVm::startBreakTimer,
                                            onFinishEarly = mainVm::finishSessionEarly
                                        )
                                        AppTab.INVENTORY -> InventoryHubScreen(
                                            player = currentPlayer,
                                            inventory = inventory,
                                            shadows = shadows,
                                            onEquipItem = { rpgVm.equipItem(it, mainVm::showToast) },
                                            onUseConsumable = { rpgVm.useConsumable(it, mainVm::showToast) },
                                            onBuyItem = { rpgVm.buyShopItem(it, mainVm::showToast) },
                                            onCraftRecipe = { rpgVm.craftRecipe(it, mainVm::showToast) }
                                        )
                                        AppTab.PROFILE -> ProfileHubScreen(
                                            player = currentPlayer,
                                            quests = quests,
                                            focusSessions = sessions,
                                            expHistory = expHistory,
                                            achievements = achievements,
                                            rewards = rewards,
                                            dungeons = dungeons,
                                            skills = skills,
                                            alarms = alarms,
                                            notifications = notifications,
                                            gearBonuses = gearBonuses,
                                            hasNotifPermission = hasNotifPermission,
                                            selectedTheme = themeStyle,
                                            selectedGlass = glassStyle,
                                            equippedAuraId = equippedAuraId,
                                            onAllocateStat = mainVm::allocateStatPoint,
                                            onUpgradeSkill = { rpgVm.upgradeSkill(it, mainVm::showToast) },
                                            onSaveAlarm = { rpgVm.saveAlarm(it, mainVm::showToast) },
                                            onToggleAlarm = rpgVm::toggleAlarm,
                                            onDeleteAlarm = { rpgVm.deleteAlarm(it, mainVm::showToast) },
                                            onSaveAudio = rpgVm::updateAudio,
                                            onMarkAllNotificationsRead = rpgVm::markAllNotificationsRead,
                                            onClearNotifications = rpgVm::clearNotifications,
                                            onExportBackup = { exportBackupLauncher.launch("system_backup.json") },
                                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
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
                                            onTriggerPenaltyDemo = mainVm::enterPenaltyRecoveryDemo,
                                            onResetAllProgress = mainVm::resetAllProgress
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                QuestToastBanner(
                    message = toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                )

                levelUpEvent?.let { evt ->
                    LevelUpOverlay(event = evt, onDismiss = mainVm::dismissLevelUp)
                }

                victoryEvent?.let { v ->
                    VictoryOverlay(event = v, onDismiss = rpgVm::dismissVictory)
                }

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

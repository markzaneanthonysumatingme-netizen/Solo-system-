package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AttributeType
import com.example.data.model.FocusMode
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.repository.SystemRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: SoloSystemDatabase
    private lateinit var repo: SystemRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SystemRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches System`() {
        assertEquals("System", context.getString(R.string.app_name))
    }

    @Test
    fun `seed initializes player, quests, achievements, and rewards`() = runTest {
        val player = repo.ensureInitialized()
        assertEquals(1, player.level)
        assertEquals(5, player.availableStatPoints)
        assertTrue(repo.questsFlow.first().isNotEmpty())
        assertTrue(repo.achievementsFlow.first().isNotEmpty())
        assertTrue(repo.rewardsFlow.first().isNotEmpty())
    }

    @Test
    fun `completing quest awards EXP and unlocks First Blood achievement`() = runTest {
        repo.ensureInitialized()
        val firstQuest = repo.questsFlow.first().first()
        repo.completeQuest(firstQuest)

        val updated = repo.playerFlow.first()
        assertEquals(1, updated.totalQuestsCompleted)
        assertTrue(updated.totalExp > 0L)
        assertEquals(1, updated.streakDays)

        val firstBlood = repo.achievementsFlow.first().first { it.id == "first_quest" }
        assertTrue(firstBlood.isUnlocked)
    }

    @Test
    fun `allocating stat point increments attribute and decrements pool`() = runTest {
        repo.ensureInitialized()
        val success = repo.allocateStatPoint(AttributeType.INT)
        assertTrue(success)
        val player = repo.playerFlow.first()
        assertEquals(11, player.intStat)
        assertEquals(4, player.availableStatPoints)
    }

    @Test
    fun `logging focus session persists history and adds EXP`() = runTest {
        repo.ensureInitialized()
        repo.logFocusSession(
            label = "Algorithm Study",
            mode = FocusMode.POMODORO,
            plannedMinutes = 25,
            completedMinutes = 25,
            attribute = AttributeType.FOC,
            startedAt = System.currentTimeMillis() - 1_500_000L
        )
        val sessions = repo.focusSessionsFlow.first()
        assertEquals(1, sessions.size)
        val player = repo.playerFlow.first()
        assertEquals(25, player.totalFocusMinutes)
        assertEquals(11, player.foc)
    }

    @Test
    fun `penalty zone recovery clears when recovery quests completed`() = runTest {
        repo.ensureInitialized()
        repo.activatePenaltyZoneManually("Missed daily training")
        assertTrue(repo.playerFlow.first().penaltyActive)

        val recoveryQuests = repo.questsFlow.first().filter { it.isRecoveryQuest }
        assertTrue(recoveryQuests.isNotEmpty())
        recoveryQuests.forEach { repo.completeQuest(it) }

        assertFalse(repo.playerFlow.first().penaltyActive)
    }

    @Test
    fun `custom quest creation persists properly`() = runTest {
        repo.ensureInitialized()
        val id = repo.addCustomQuest(
            title = "Evening Mobility",
            description = "Stretch for 10 minutes",
            category = QuestCategory.CUSTOM,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.VIT,
            targetCount = 1
        )
        assertTrue(id > 0L)
        assertTrue(repo.questsFlow.first().any { it.title == "Evening Mobility" })
    }

    @Test
    fun `updating custom avatar path persists and selecting preset clears it`() = runTest {
        repo.ensureInitialized()
        val fakePath = "/data/user/0/com.example/files/avatars/player_avatar_123.jpg"
        repo.updateCustomAvatarPath(fakePath)
        assertEquals(fakePath, repo.playerFlow.first().customAvatarPath)

        repo.updateAvatarIndex(2)
        val updated = repo.playerFlow.first()
        assertEquals(2, updated.avatarIndex)
        assertEquals("", updated.customAvatarPath)
    }

    @Test
    fun `updating theme style and glass style persists in database`() = runTest {
        repo.ensureInitialized()
        repo.updateThemeStyle("FROST_LIGHT")
        repo.updateGlassStyle("CLEAR")

        val updated = repo.playerFlow.first()
        assertEquals("FROST_LIGHT", updated.themeStyle)
        assertEquals("CLEAR", updated.glassStyle)
    }

    @Test
    fun `hunter class and power score derive from attributes`() = runTest {
        val base = repo.ensureInitialized()
        assertEquals("All-Rounder", com.example.data.model.ProgressionCalculator.deriveHunterClass(base).name)

        val strBuild = base.copy(str = 20)
        assertEquals("Vanguard", com.example.data.model.ProgressionCalculator.deriveHunterClass(strBuild).name)
        assertTrue(
            com.example.data.model.ProgressionCalculator.calculatePowerScore(strBuild) >
                com.example.data.model.ProgressionCalculator.calculatePowerScore(base)
        )
    }

    @Test
    fun `editing a quest updates fields and keeps id`() = runTest {
        repo.ensureInitialized()
        val quest = repo.questsFlow.first().first { !it.isRecoveryQuest }
        repo.updateQuestDetails(
            quest = quest,
            title = "Updated Sprint",
            description = "Run 2 km steadily",
            category = QuestCategory.WEEKLY,
            difficulty = QuestDifficulty.HARD,
            attribute = AttributeType.VIT,
            targetCount = 2
        )
        val reloaded = repo.questsFlow.first().first { it.id == quest.id }
        assertEquals("Updated Sprint", reloaded.title)
        assertEquals(QuestCategory.WEEKLY.name, reloaded.category)
        assertEquals(AttributeType.VIT.code, reloaded.primaryAttribute)
        assertEquals(2, reloaded.targetCount)
    }

    @Test
    fun `completing all daily quests grants Daily Sweep Bonus once`() = runTest {
        repo.ensureInitialized()
        val dailies = repo.questsFlow.first().filter { it.categoryEnum == QuestCategory.DAILY && !it.isRecoveryQuest }
        assertTrue(dailies.isNotEmpty())
        dailies.forEach { repo.completeQuest(it) }

        val bonuses = repo.expHistoryFlow.first().filter { it.sourceTitle == "Daily Sweep Bonus" }
        assertEquals(1, bonuses.size)
        assertEquals(100, bonuses.first().amount)
    }

    @Test
    fun `resetAllProgress clears stats and preserves player identity and theme`() = runTest {
        repo.ensureInitialized()
        repo.updatePlayerName("Sung Jinwoo")
        repo.updateThemeStyle("SHADOW_VIOLET")
        val firstQuest = repo.questsFlow.first().first()
        repo.completeQuest(firstQuest)
        assertTrue(repo.playerFlow.first().totalExp > 0L)

        repo.resetAllProgress()
        val after = repo.playerFlow.first()
        assertEquals(1, after.level)
        assertEquals(0L, after.totalExp)
        assertEquals(0, after.totalQuestsCompleted)
        assertEquals("Sung Jinwoo", after.name)
        assertEquals("SHADOW_VIOLET", after.themeStyle)
    }

    @Test
    fun `habit completion grants EXP and prevents duplicate farming on same day`() = runTest {
        repo.ensureInitialized()
        val id = repo.rpg.saveHabit(com.example.data.model.HabitEntity(name = "Morning Walk", expReward = 45, goldReward = 15))
        val saved = repo.rpg.habitsFlow.first().first { it.id == id }

        repo.rpg.completeHabit(saved)
        val afterFirst = repo.rpg.habitsFlow.first().first { it.id == id }
        val expAfterFirst = repo.playerFlow.first().totalExp
        assertEquals(1, afterFirst.totalCompletions)
        assertEquals(1, afterFirst.currentStreak)

        // Attempt duplicate completion same day
        repo.rpg.completeHabit(afterFirst)
        assertEquals(1, repo.rpg.habitsFlow.first().first { it.id == id }.totalCompletions)
        assertEquals(expAfterFirst, repo.playerFlow.first().totalExp)
    }

    @Test
    fun `task create complete and archive work end to end`() = runTest {
        repo.ensureInitialized()
        val id = repo.rpg.saveTask(com.example.data.model.TaskEntity(title = "Clean Desk", expReward = 40, goldReward = 15))
        val task = repo.rpg.tasksFlow.first().first { it.id == id }
        repo.rpg.completeTask(task)
        assertTrue(repo.rpg.tasksFlow.first().first { it.id == id }.isCompleted)

        repo.rpg.archiveTask(task.copy(isCompleted = true), true)
        assertTrue(repo.rpg.tasksFlow.first().first { it.id == id }.isArchived)
    }

    @Test
    fun `shop purchase deducts gold and adds item to inventory`() = runTest {
        repo.ensureInitialized()
        val dagger = com.example.data.local.RpgCatalogs.itemById["wpn_iron_dagger"]!!
        val startGold = repo.playerFlow.first().gold
        assertTrue(repo.rpg.buyShopItem(dagger))
        assertEquals(startGold - dagger.shopPrice, repo.playerFlow.first().gold)
        assertEquals(1, repo.rpg.inventoryFlow.first().first { it.itemId == dagger.id }.quantity)
    }

    @Test
    fun `crafting deducts materials and gold and produces crafted item`() = runTest {
        repo.ensureInitialized()
        repo.rpg.addItem("mat_essence_shard", 3)
        repo.rpg.addItem("mat_mana_crystal", 1)
        val beforeGold = repo.playerFlow.first().gold

        assertTrue(repo.rpg.craftRecipe("rcp_cobalt_edge"))
        assertEquals(beforeGold - 60, repo.playerFlow.first().gold)
        assertEquals(1, repo.rpg.inventoryFlow.first().first { it.itemId == "wpn_cobalt_edge" }.quantity)
        assertEquals(0, repo.rpg.inventoryFlow.first().first { it.itemId == "mat_essence_shard" }.quantity)
    }

    @Test
    fun `equipping weapon contributes to attribute bonus map`() = runTest {
        repo.ensureInitialized()
        val edge = com.example.data.local.RpgCatalogs.itemById["wpn_cobalt_edge"]!!
        repo.rpg.addItem(edge.id, 1)
        assertTrue(repo.rpg.equipItem(edge))

        val bonuses = repo.rpg.calculateEquipmentBonuses(repo.playerFlow.first())
        assertEquals(3, bonuses[AttributeType.STR])
        assertEquals(2, bonuses[AttributeType.FOC])
    }

    @Test
    fun `skill tree unlock deducts stat points and records level`() = runTest {
        repo.ensureInitialized()
        val startPts = repo.playerFlow.first().availableStatPoints
        assertTrue(repo.rpg.unlockOrUpgradeSkill("sk_iron_frame"))
        assertEquals(startPts - 1, repo.playerFlow.first().availableStatPoints)
        assertEquals(1, repo.rpg.skillsFlow.first().first { it.skillId == "sk_iron_frame" }.level)
    }

    @Test
    fun `dungeon and boss progress advance on real completions and unlock shadow`() = runTest {
        repo.ensureInitialized()
        repeat(5) {
            repo.rpg.advanceChallenges("ANY")
        }
        val warden = repo.rpg.bossesFlow.first().first { it.bossId == "boss_procrastination" }
        assertEquals(1, warden.defeatedCount)
        assertTrue(repo.rpg.shadowsFlow.first().any { it.shadowId == "shd_scout" && it.isUnlocked })
        val gate = repo.rpg.dungeonsFlow.first().first { it.dungeonId == "dng_subway_gate" }
        assertTrue(gate.completedCount >= 1)
    }

    @Test
    fun `backup export and import round-trip preserves player and habits`() = runTest {
        repo.ensureInitialized()
        repo.updatePlayerName("Backup Hunter")
        repo.rpg.saveHabit(com.example.data.model.HabitEntity(name = "Hydrate"))
        val json = com.example.util.BackupManager.exportToJson(db)

        repo.resetAllProgress()
        repo.updatePlayerName("Temp")
        assertTrue(repo.rpg.habitsFlow.first().isEmpty())

        assertTrue(com.example.util.BackupManager.importFromJson(db, json))
        assertEquals("Backup Hunter", repo.playerFlow.first().name)
        assertEquals(1, repo.rpg.habitsFlow.first().size)
        assertEquals("Hydrate", repo.rpg.habitsFlow.first().first().name)
    }
}

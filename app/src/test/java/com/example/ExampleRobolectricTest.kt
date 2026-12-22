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
    fun `app name matches Solo System`() {
        assertEquals("Solo System", context.getString(R.string.app_name))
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
}

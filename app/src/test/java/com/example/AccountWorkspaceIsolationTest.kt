package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AccountWorkspaceStore
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.TaskEntity
import com.example.data.repository.ListOrderStore
import com.example.data.repository.System4Repository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountWorkspaceIsolationTest {

    private lateinit var context: Context
    private lateinit var db: SoloSystemDatabase
    private lateinit var repository: System4Repository
    private lateinit var workspaceDir: File
    private lateinit var workspaceStore: AccountWorkspaceStore
    private lateinit var listOrderStore: ListOrderStore

    private var fakeSettings = JSONObject().put("theme", "default")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TEST_WORKSPACE_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("system_list_order_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        workspaceDir = File(context.filesDir, "test_account_workspaces_${System.nanoTime()}")
        workspaceDir.mkdirs()

        db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = System4Repository(db)
        workspaceStore = AccountWorkspaceStore(
            context = context,
            workspaceDir = workspaceDir,
            prefsName = TEST_WORKSPACE_PREFS
        )
        listOrderStore = ListOrderStore(context)
        fakeSettings = JSONObject().put("theme", "default")
    }

    @After
    fun tearDown() {
        db.close()
        workspaceDir.deleteRecursively()
    }

    private suspend fun switchTo(targetUid: String?) = workspaceStore.switchWorkspace(
        db = db,
        repository = repository,
        targetUid = targetUid,
        exportPortableSettings = { JSONObject(fakeSettings.toString()) },
        applyPortableSettings = { incoming -> fakeSettings = JSONObject(incoming.toString()) },
        resetPortableSettings = { fakeSettings = JSONObject().put("theme", "default") }
    ).also {
        listOrderStore.activateScopeForAccount(targetUid)
    }

    @Test
    fun googleA_toGuest_toGoogleA_isolatesHabitsTasksGoalsStatsProfileAndPrefs() = runTest {
        repository.ensureInitialized()
        workspaceStore.inferAndPersistInitialScopeIfNeeded(
            signedInUid = "uid_google_a",
            syncLocalOwnerUid = "uid_google_a"
        )
        listOrderStore.activateScopeForAccount("uid_google_a")

        // Seed Google A data across habits, habit logs, tasks, goals, milestones, notifications, rates, stats, prefs & order.
        val h1 = db.habitDao().insert(HabitEntity(name = "Alice Morning Run", currentStreak = 7, totalCompletions = 21))
        val h2 = db.habitDao().insert(HabitEntity(name = "Alice Read 30m", currentStreak = 3, totalCompletions = 9))
        db.habitLogDao().insert(HabitLogEntity(habitId = h1, epochDay = 20500L))
        val t1 = db.taskDao().insert(TaskEntity(title = "Alice Tax Filing", priority = "HIGH"))
        val t2 = db.taskDao().insert(TaskEntity(title = "Alice Flight Check-in", priority = "NORMAL"))
        val g1 = db.personalGoalDao().insert(PersonalGoalEntity(title = "Alice Marathon", currentValue = 40f, targetValue = 100f))
        db.goalMilestoneDao().insert(GoalMilestoneEntity(goalId = g1, title = "Run 10K", isCompleted = true, sortOrder = 0))
        db.notificationLogDao().insert(NotificationLogEntity(title = "Alice Reminder", message = "Drink water", timestamp = 1_000L))
        db.exchangeRateDao().upsert(ExchangeRateEntryEntity(pairKey = "USD_PHP", fromCode = "USD", toCode = "PHP", rateText = "56.5"))
        repository.updateProfile {
            it.copy(
                name = "Alice Smith",
                username = "alice",
                email = "alice@gmail.com",
                streakDays = 14,
                bestStreakDays = 30,
                totalFocusMinutes = 420,
                lastActiveEpochDay = 20500L,
                preferredCurrencyCode = "USD",
                notifDailyEnabled = false
            )
        }
        fakeSettings = JSONObject().put("theme", "alice_midnight").put("opacity", 0.85)
        listOrderStore.saveHabitsOrder(listOf(h2, h1))
        listOrderStore.saveTasksOrder(listOf(t2, t1))

        // Sign out and enter Guest/Local Mode.
        val toGuest = switchTo(null)
        assertTrue(toGuest.switched)
        assertFalse(toGuest.restoredExistingSnapshot)

        assertTrue(db.habitDao().getAllOnce().isEmpty())
        assertTrue(db.habitLogDao().getAllOnce().isEmpty())
        assertTrue(db.taskDao().getAllOnce().isEmpty())
        assertTrue(db.personalGoalDao().getAllOnce().isEmpty())
        assertTrue(db.goalMilestoneDao().getAllOnce().isEmpty())
        assertTrue(db.notificationLogDao().observeAll().first().isEmpty())
        assertTrue(db.exchangeRateDao().observeAll().first().isEmpty())
        val guestProfile = db.userProfileDao().getProfileOnce()!!
        assertEquals("User", guestProfile.name)
        assertEquals("", guestProfile.email)
        assertEquals("", guestProfile.username)
        assertEquals(0, guestProfile.streakDays)
        assertEquals(0, guestProfile.bestStreakDays)
        assertEquals(0, guestProfile.totalFocusMinutes)
        assertEquals("PHP", guestProfile.preferredCurrencyCode)
        assertTrue(guestProfile.notifDailyEnabled)
        assertEquals("default", fakeSettings.getString("theme"))
        assertTrue(listOrderStore.habitsOrder.value.isEmpty())
        assertTrue(listOrderStore.tasksOrder.value.isEmpty())

        // Create Guest-only data.
        val guestHabit = db.habitDao().insert(HabitEntity(name = "Guest Stretch"))
        val guestTask = db.taskDao().insert(TaskEntity(title = "Guest Groceries"))
        listOrderStore.saveHabitsOrder(listOf(guestHabit))
        listOrderStore.saveTasksOrder(listOf(guestTask))
        fakeSettings = JSONObject().put("theme", "guest_slate")

        // Switch back to Google A -> verify all Alice data restores intact with zero Guest leakage.
        val backToAlice = switchTo("uid_google_a")
        assertTrue(backToAlice.switched)
        assertTrue(backToAlice.restoredExistingSnapshot)

        assertEquals(listOf("Alice Morning Run", "Alice Read 30m"), db.habitDao().getAllOnce().map { it.name }.sorted())
        assertEquals(1, db.habitLogDao().getAllOnce().size)
        assertEquals(listOf("Alice Flight Check-in", "Alice Tax Filing"), db.taskDao().getAllOnce().map { it.title }.sorted())
        assertEquals(listOf("Alice Marathon"), db.personalGoalDao().getAllOnce().map { it.title })
        assertEquals(listOf("Run 10K"), db.goalMilestoneDao().getAllOnce().map { it.title })
        assertEquals(listOf("Alice Reminder"), db.notificationLogDao().observeAll().first().map { it.title })
        assertEquals("56.5", db.exchangeRateDao().getByPair("USD_PHP")?.rateText)
        val restoredAlice = db.userProfileDao().getProfileOnce()!!
        assertEquals("Alice Smith", restoredAlice.name)
        assertEquals("alice@gmail.com", restoredAlice.email)
        assertEquals(14, restoredAlice.streakDays)
        assertEquals(30, restoredAlice.bestStreakDays)
        assertEquals(420, restoredAlice.totalFocusMinutes)
        assertEquals(20500L, restoredAlice.lastActiveEpochDay)
        assertEquals("USD", restoredAlice.preferredCurrencyCode)
        assertFalse(restoredAlice.notifDailyEnabled)
        assertEquals("alice_midnight", fakeSettings.getString("theme"))
        assertEquals(listOf(h2, h1), listOrderStore.habitsOrder.value)
        assertEquals(listOf(t2, t1), listOrderStore.tasksOrder.value)
    }

    @Test
    fun guestDataPreserved_whenSigningInToGoogleA_andReturningToGuest() = runTest {
        repository.ensureInitialized()
        workspaceStore.inferAndPersistInitialScopeIfNeeded(
            signedInUid = null,
            syncLocalOwnerUid = ""
        )
        listOrderStore.activateScopeForAccount(null)

        val gH = db.habitDao().insert(HabitEntity(name = "Guest Journal", currentStreak = 4))
        val gT = db.taskDao().insert(TaskEntity(title = "Guest Call Mom"))
        repository.updateProfile { it.copy(name = "Local User", totalFocusMinutes = 90) }
        listOrderStore.saveHabitsOrder(listOf(gH))
        listOrderStore.saveTasksOrder(listOf(gT))

        // Sign in to Google A -> Guest data must not leak into Google A.
        switchTo("uid_google_a")
        assertTrue(db.habitDao().getAllOnce().isEmpty())
        assertTrue(db.taskDao().getAllOnce().isEmpty())
        assertEquals(0, db.userProfileDao().getProfileOnce()!!.totalFocusMinutes)

        db.habitDao().insert(HabitEntity(name = "Alice Deep Work"))
        db.taskDao().insert(TaskEntity(title = "Alice Sprint Review"))

        // Switch back to Guest -> original Guest data is 100% preserved, no Alice data leaked.
        switchTo(null)
        assertEquals(listOf("Guest Journal"), db.habitDao().getAllOnce().map { it.name })
        assertEquals(listOf("Guest Call Mom"), db.taskDao().getAllOnce().map { it.title })
        assertEquals("Local User", db.userProfileDao().getProfileOnce()!!.name)
        assertEquals(90, db.userProfileDao().getProfileOnce()!!.totalFocusMinutes)
        assertEquals(listOf(gH), listOrderStore.habitsOrder.value)
        assertEquals(listOf(gT), listOrderStore.tasksOrder.value)
    }

    @Test
    fun multipleGoogleAccounts_andGuest_remainStrictlyIsolated() = runTest {
        repository.ensureInitialized()
        workspaceStore.inferAndPersistInitialScopeIfNeeded("uid_alice", "uid_alice")
        listOrderStore.activateScopeForAccount("uid_alice")

        db.habitDao().insert(HabitEntity(name = "Alice Habit"))
        repository.updateProfile { it.copy(name = "Alice", streakDays = 10) }

        switchTo("uid_bob")
        assertTrue(db.habitDao().getAllOnce().isEmpty())
        assertEquals(0, db.userProfileDao().getProfileOnce()!!.streakDays)
        db.habitDao().insert(HabitEntity(name = "Bob Habit"))
        repository.updateProfile { it.copy(name = "Bob", streakDays = 25) }

        switchTo(null)
        assertTrue(db.habitDao().getAllOnce().isEmpty())
        assertEquals(0, db.userProfileDao().getProfileOnce()!!.streakDays)
        db.habitDao().insert(HabitEntity(name = "Guest Habit"))
        repository.updateProfile { it.copy(name = "Guest", streakDays = 2) }

        // Cycle through all three scopes repeatedly.
        switchTo("uid_alice")
        assertEquals(listOf("Alice Habit"), db.habitDao().getAllOnce().map { it.name })
        assertEquals("Alice", db.userProfileDao().getProfileOnce()!!.name)
        assertEquals(10, db.userProfileDao().getProfileOnce()!!.streakDays)

        switchTo("uid_bob")
        assertEquals(listOf("Bob Habit"), db.habitDao().getAllOnce().map { it.name })
        assertEquals("Bob", db.userProfileDao().getProfileOnce()!!.name)
        assertEquals(25, db.userProfileDao().getProfileOnce()!!.streakDays)

        switchTo(null)
        assertEquals(listOf("Guest Habit"), db.habitDao().getAllOnce().map { it.name })
        assertEquals("Guest", db.userProfileDao().getProfileOnce()!!.name)
        assertEquals(2, db.userProfileDao().getProfileOnce()!!.streakDays)
    }

    @Test
    fun appRestart_persistsActiveScopeAndSavedWorkspaces() = runTest {
        repository.ensureInitialized()
        workspaceStore.inferAndPersistInitialScopeIfNeeded("uid_alice", "uid_alice")
        listOrderStore.activateScopeForAccount("uid_alice")
        val aHabit = db.habitDao().insert(HabitEntity(name = "Alice Persist Habit"))
        listOrderStore.saveHabitsOrder(listOf(aHabit))

        // Switch to Guest and create a Guest habit.
        switchTo(null)
        val gHabit = db.habitDao().insert(HabitEntity(name = "Guest Persist Habit"))
        listOrderStore.saveHabitsOrder(listOf(gHabit))

        // Simulate app restart with brand new store instances while staying in Guest.
        val restartedWorkspaceStore = AccountWorkspaceStore(
            context = context,
            workspaceDir = workspaceDir,
            prefsName = TEST_WORKSPACE_PREFS
        )
        val restartedOrderStore = ListOrderStore(context)

        assertEquals(AccountWorkspaceStore.SCOPE_GUEST, restartedWorkspaceStore.getActiveScopeOrNull())
        assertTrue(restartedWorkspaceStore.hasSnapshotForUid("uid_alice"))
        assertEquals(listOf("Guest Persist Habit"), db.habitDao().getAllOnce().map { it.name })
        assertEquals(listOf(gHabit), restartedOrderStore.habitsOrder.value)

        // Sign back into Alice after restart -> Alice's snapshot restores cleanly.
        restartedWorkspaceStore.switchWorkspace(
            db = db,
            repository = repository,
            targetUid = "uid_alice",
            exportPortableSettings = { JSONObject() },
            applyPortableSettings = {},
            resetPortableSettings = {}
        )
        restartedOrderStore.activateScopeForAccount("uid_alice")

        assertEquals(listOf("Alice Persist Habit"), db.habitDao().getAllOnce().map { it.name })
        assertEquals(listOf(aHabit), restartedOrderStore.habitsOrder.value)
    }

    @Test
    fun firstRunUpgradeMigration_preservesExistingDataUnderInferredOwner() = runTest {
        repository.ensureInitialized()

        // Simulate pre-fix bug state: user signed into Google A, signed out, habits stayed in DB,
        // active_workspace_scope preference does not exist yet, syncLocalOwnerUid is still uid_alice.
        db.habitDao().insert(HabitEntity(name = "Pre-fix Alice Habit", currentStreak = 12))
        repository.updateProfile { it.copy(name = "Alice Legacy", email = "alice@gmail.com") }

        val inferred = workspaceStore.inferAndPersistInitialScopeIfNeeded(
            signedInUid = null,
            syncLocalOwnerUid = "uid_alice"
        )
        assertEquals(AccountWorkspaceStore.scopeForUid("uid_alice"), inferred)

        // Now app initializes into signed-out / Guest Mode -> Alice's data moves to Alice's snapshot safely.
        switchTo(null)
        assertTrue(db.habitDao().getAllOnce().isEmpty())
        assertEquals("User", db.userProfileDao().getProfileOnce()!!.name)

        // Later Alice signs back in -> all her pre-fix data is preserved without any loss.
        switchTo("uid_alice")
        val aliceHabits = db.habitDao().getAllOnce()
        assertEquals(1, aliceHabits.size)
        assertEquals("Pre-fix Alice Habit", aliceHabits[0].name)
        assertEquals(12, aliceHabits[0].currentStreak)
        assertEquals("Alice Legacy", db.userProfileDao().getProfileOnce()!!.name)
    }

    @Test
    fun avatarFileOnDisk_isNotDeletedWhenSwitchingAwayAndRestoresOnReturn() = runTest {
        repository.ensureInitialized()
        workspaceStore.inferAndPersistInitialScopeIfNeeded("uid_alice", "uid_alice")

        val avatarFile = File(workspaceDir, "alice_avatar.jpg")
        avatarFile.writeBytes(byteArrayOf(1, 2, 3, 4))
        repository.updateProfile { it.copy(name = "Alice", customAvatarPath = avatarFile.absolutePath) }

        switchTo(null)
        assertTrue("Avatar file must remain on disk for Alice", avatarFile.exists())
        assertEquals("", db.userProfileDao().getProfileOnce()!!.customAvatarPath)

        switchTo("uid_alice")
        assertTrue(avatarFile.exists())
        assertEquals(avatarFile.absolutePath, db.userProfileDao().getProfileOnce()!!.customAvatarPath)
    }

    @Test
    fun switchWorkspace_abortsWithoutDataLoss_whenSnapshotWriteFails() = runTest {
        repository.ensureInitialized()
        workspaceStore.inferAndPersistInitialScopeIfNeeded("uid_alice", "uid_alice")
        val aliceScope = AccountWorkspaceStore.scopeForUid("uid_alice")
        listOrderStore.activateScopeForAccount("uid_alice")

        val h1 = db.habitDao().insert(HabitEntity(name = "Alice Critical Habit", currentStreak = 9))
        val t1 = db.taskDao().insert(TaskEntity(title = "Alice Critical Task"))
        repository.updateProfile { it.copy(name = "Alice", email = "alice@gmail.com", streakDays = 9) }
        fakeSettings = JSONObject().put("theme", "alice_custom")
        listOrderStore.saveHabitsOrder(listOf(h1))

        // Block atomic temp file with a non-empty directory so FileOutputStream fails even as root.
        val tempBlocker = File(workspaceDir, "workspace_$aliceScope.json.tmp")
        tempBlocker.mkdirs()
        File(tempBlocker, "blocker").writeText("locked")

        var resetSettingsCalled = false
        val result = workspaceStore.switchWorkspace(
            db = db,
            repository = repository,
            targetUid = "uid_bob",
            exportPortableSettings = { JSONObject(fakeSettings.toString()) },
            applyPortableSettings = { incoming -> fakeSettings = JSONObject(incoming.toString()) },
            resetPortableSettings = {
                resetSettingsCalled = true
                fakeSettings = JSONObject().put("theme", "default")
            }
        )

        assertFalse("Switch must abort when outgoing snapshot save fails", result.switched)
        assertFalse(result.restoredExistingSnapshot)
        assertTrue("Recoverable error message must be returned", !result.errorMessage.isNullOrBlank())
        assertEquals(aliceScope, result.previousScope)
        assertEquals(aliceScope, result.activeScope)
        assertEquals(aliceScope, workspaceStore.getActiveScopeOrNull())
        assertFalse("Portable settings must NOT be reset on failed save", resetSettingsCalled)
        assertEquals("alice_custom", fakeSettings.getString("theme"))
        assertEquals(listOf("Alice Critical Habit"), db.habitDao().getAllOnce().map { it.name })
        assertEquals(listOf("Alice Critical Task"), db.taskDao().getAllOnce().map { it.title })
        assertEquals("Alice", db.userProfileDao().getProfileOnce()!!.name)
        assertEquals(9, db.userProfileDao().getProfileOnce()!!.streakDays)
        assertEquals(listOf(h1), listOrderStore.habitsOrder.value)
        assertEquals(t1, db.taskDao().getAllOnce().first().id)

        tempBlocker.deleteRecursively()
    }

    @Test
    fun saveCurrentWorkspace_preservesPreviousValidSnapshot_whenSubsequentWriteFails() = runTest {
        repository.ensureInitialized()
        val aliceScope = AccountWorkspaceStore.scopeForUid("uid_alice")
        workspaceStore.setActiveScope(aliceScope)

        db.habitDao().insert(HabitEntity(name = "Original Alice Habit"))
        assertTrue(
            workspaceStore.saveCurrentWorkspace(
                scope = aliceScope,
                db = db,
                exportPortableSettings = { JSONObject().put("theme", "v1") }
            )
        )
        val snapshotFile = File(workspaceDir, "workspace_$aliceScope.json")
        assertTrue(snapshotFile.exists())
        val originalRaw = snapshotFile.readText(Charsets.UTF_8)
        assertTrue(originalRaw.contains("Original Alice Habit"))

        // Now block the temp file so the next write fails.
        val tempBlocker = File(workspaceDir, "workspace_$aliceScope.json.tmp")
        tempBlocker.mkdirs()
        File(tempBlocker, "blocker").writeText("locked")

        db.habitDao().insert(HabitEntity(name = "New Unsaved Habit"))
        val saved = workspaceStore.saveCurrentWorkspace(
            scope = aliceScope,
            db = db,
            exportPortableSettings = { JSONObject().put("theme", "v2") }
        )

        assertFalse(saved)
        assertTrue("Previous valid snapshot must never be deleted on failed save", snapshotFile.exists())
        assertEquals(originalRaw, snapshotFile.readText(Charsets.UTF_8))

        tempBlocker.deleteRecursively()
    }

    companion object {
        private const val TEST_WORKSPACE_PREFS = "test_system_account_workspace_prefs"
    }
}

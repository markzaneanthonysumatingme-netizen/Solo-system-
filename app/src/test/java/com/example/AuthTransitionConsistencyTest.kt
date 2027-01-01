package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AccountWorkspaceStore
import com.example.data.auth.AuthTransitionCoordinator
import com.example.data.auth.GoogleAccountInfo
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.HabitEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.System4Repository
import com.example.data.sync.AccountSyncManager
import com.example.data.sync.InitialSyncDecision
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthTransitionConsistencyTest {

    private lateinit var context: Context
    private lateinit var db: SoloSystemDatabase
    private lateinit var repository: System4Repository
    private lateinit var tempWorkspaceDir: File

    private val accountA = GoogleAccountInfo(
        uid = "uid_account_a",
        displayName = "Account A",
        email = "a@example.com"
    )
    private val accountB = GoogleAccountInfo(
        uid = "uid_account_b",
        displayName = "Account B",
        email = "b@example.com"
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("test_auth_transition_ws_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        tempWorkspaceDir = File(context.cacheDir, "auth_transition_ws_${System.nanoTime()}").apply {
            mkdirs()
        }
        db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = System4Repository(db)
    }

    @After
    fun tearDown() {
        db.close()
        tempWorkspaceDir.deleteRecursively()
    }

    @Test
    fun successfulGuestToAccountA_switchesBeforePublishingAndStartingSync() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = null, guestSession = true)

        val events = mutableListOf<String>()
        var observedPublishedUidChanged: Boolean? = null
        var observedSyncUid: String? = null

        val outcome = coordinator.activateAccount(
            incoming = accountA,
            needsWorkspaceSwitch = { true },
            switchWorkspace = { targetUid, _ ->
                events.add("switch:start:$targetUid")
                events.add("switch:end:$targetUid")
                true
            },
            onTransitionStarted = { events.add("ui:switching_on") },
            onPublishAccount = { account, uidChanged ->
                events.add("publish:${account.uid}")
                observedPublishedUidChanged = uidChanged
            },
            onStartSync = { account ->
                events.add("sync:${account.uid}")
                observedSyncUid = account.uid
            },
            onTransitionFinished = { events.add("ui:switching_off") }
        )

        assertTrue(outcome.succeeded)
        assertFalse(outcome.deduplicated)
        assertEquals(accountA, outcome.publishedAccount)
        assertFalse(outcome.isGuestSession)
        assertEquals(accountA, coordinator.publishedAccount)
        assertFalse(coordinator.isGuestSession)
        assertEquals(true, observedPublishedUidChanged)
        assertEquals(accountA.uid, observedSyncUid)
        assertEquals(
            listOf(
                "ui:switching_on",
                "switch:start:uid_account_a",
                "switch:end:uid_account_a",
                "publish:uid_account_a",
                "sync:uid_account_a",
                "ui:switching_off"
            ),
            events
        )
    }

    @Test
    fun successfulAccountAToAccountB_updatesPublishedAccountAndUidChanged() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = accountA, guestSession = false)

        val events = mutableListOf<String>()
        var uidChangedResult: Boolean? = null

        val outcome = coordinator.activateAccount(
            incoming = accountB,
            needsWorkspaceSwitch = { true },
            switchWorkspace = { targetUid, _ ->
                // During the switch, the incoming account MUST NOT be published yet.
                assertEquals(accountA, coordinator.publishedAccount)
                events.add("switch:$targetUid")
                true
            },
            onPublishAccount = { account, uidChanged ->
                uidChangedResult = uidChanged
                events.add("publish:${account.uid}")
            },
            onStartSync = { account ->
                events.add("sync:${account.uid}")
            }
        )

        assertTrue(outcome.succeeded)
        assertEquals(accountB, outcome.publishedAccount)
        assertEquals(accountB, coordinator.publishedAccount)
        assertEquals(true, uidChangedResult)
        assertEquals(
            listOf("switch:uid_account_b", "publish:uid_account_b", "sync:uid_account_b"),
            events
        )
    }

    @Test
    fun failedSwitchFromAccountA_preservesOutgoingAccountAndNeverPublishesOrStartsSync() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = accountA, guestSession = false)

        var publishCalled = false
        var syncCalled = false
        var failedPrevious: GoogleAccountInfo? = null
        var failedPreservedGuest: Boolean? = null
        var finishedCalled = false

        val outcome = coordinator.activateAccount(
            incoming = accountB,
            needsWorkspaceSwitch = { true },
            switchWorkspace = { _, _ -> false },
            onPublishAccount = { _, _ -> publishCalled = true },
            onStartSync = { syncCalled = true },
            onSwitchFailed = { previous, preservedGuest ->
                failedPrevious = previous
                failedPreservedGuest = preservedGuest
            },
            onTransitionFinished = { finishedCalled = true }
        )

        assertFalse(outcome.succeeded)
        assertFalse(outcome.deduplicated)
        assertNotNull(outcome.errorMessage)
        assertEquals(accountA, outcome.publishedAccount)
        assertFalse(outcome.isGuestSession)
        assertEquals(accountA, coordinator.publishedAccount)
        assertFalse(coordinator.isGuestSession)
        assertFalse("Incoming account must not be published on failed switch", publishCalled)
        assertFalse("Cloud sync must not start on failed switch", syncCalled)
        assertEquals(accountA, failedPrevious)
        assertEquals(false, failedPreservedGuest)
        assertTrue(finishedCalled)
    }

    @Test
    fun failedSwitchFromGuest_preservesGuestSessionAndNeverPublishesOrStartsSync() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = null, guestSession = true)

        var publishCalled = false
        var syncCalled = false
        var failedPrevious: GoogleAccountInfo? = accountA
        var failedPreservedGuest: Boolean? = null

        val outcome = coordinator.activateAccount(
            incoming = accountA,
            needsWorkspaceSwitch = { true },
            switchWorkspace = { _, _ -> false },
            onPublishAccount = { _, _ -> publishCalled = true },
            onStartSync = { syncCalled = true },
            onSwitchFailed = { previous, preservedGuest ->
                failedPrevious = previous
                failedPreservedGuest = preservedGuest
            }
        )

        assertFalse(outcome.succeeded)
        assertNull(outcome.publishedAccount)
        assertTrue(outcome.isGuestSession)
        assertNull(coordinator.publishedAccount)
        assertTrue(coordinator.isGuestSession)
        assertFalse(publishCalled)
        assertFalse(syncCalled)
        assertNull(failedPrevious)
        assertEquals(true, failedPreservedGuest)
    }

    @Test
    fun concurrentDuplicateCallbacks_forSameUid_executeSwitchOnce() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = null, guestSession = true)

        val switchStarted = CompletableDeferred<Unit>()
        val allowSwitchFinish = CompletableDeferred<Unit>()
        var switchCount = 0
        var publishCount = 0
        var syncCount = 0

        val first = async {
            coordinator.activateAccount(
                incoming = accountA,
                needsWorkspaceSwitch = { true },
                switchWorkspace = { _, _ ->
                    switchCount++
                    switchStarted.complete(Unit)
                    allowSwitchFinish.await()
                    true
                },
                onPublishAccount = { _, _ -> publishCount++ },
                onStartSync = { syncCount++ }
            )
        }

        switchStarted.await()

        val second = coordinator.activateAccount(
            incoming = accountA,
            needsWorkspaceSwitch = { true },
            switchWorkspace = { _, _ ->
                switchCount++
                true
            },
            onPublishAccount = { _, _ -> publishCount++ },
            onStartSync = { syncCount++ }
        )

        assertFalse(second.succeeded)
        assertTrue("Overlapping callback for same UID must be deduplicated", second.deduplicated)

        allowSwitchFinish.complete(Unit)
        val firstOutcome = first.await()

        assertTrue(firstOutcome.succeeded)
        assertFalse(firstOutcome.deduplicated)
        assertEquals(1, switchCount)
        assertEquals(1, publishCount)
        assertEquals(1, syncCount)
        assertEquals(accountA, coordinator.publishedAccount)
    }

    @Test
    fun alreadyPublishedAccount_whenWorkspaceMatches_skipsRedundantSwitch() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = accountA, guestSession = false)

        var switchCount = 0
        var publishCount = 0
        var syncCount = 0

        val outcome = coordinator.activateAccount(
            incoming = accountA,
            needsWorkspaceSwitch = { false },
            switchWorkspace = { _, _ ->
                switchCount++
                true
            },
            onPublishAccount = { _, _ -> publishCount++ },
            onStartSync = { syncCount++ }
        )

        assertTrue(outcome.succeeded)
        assertTrue(outcome.deduplicated)
        assertEquals(accountA, outcome.publishedAccount)
        assertEquals(0, switchCount)
        assertEquals(0, publishCount)
        assertEquals(0, syncCount)
    }

    @Test
    fun blankUid_failsClosedWithoutTouchingState() = runTest {
        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = accountA, guestSession = false)

        var switchCalled = false
        var publishCalled = false
        var syncCalled = false

        val outcome = coordinator.activateAccount(
            incoming = GoogleAccountInfo(uid = "   ", displayName = "Bad", email = "bad@example.com"),
            needsWorkspaceSwitch = { true },
            switchWorkspace = { _, _ ->
                switchCalled = true
                true
            },
            onPublishAccount = { _, _ -> publishCalled = true },
            onStartSync = { syncCalled = true }
        )

        assertFalse(outcome.succeeded)
        assertNotNull(outcome.errorMessage)
        assertEquals(accountA, coordinator.publishedAccount)
        assertFalse(switchCalled)
        assertFalse(publishCalled)
        assertFalse(syncCalled)
    }

    @Test
    fun integrationWithAccountWorkspaceStore_failedDiskSave_keepsDbScopeAndPublishedAccountConsistent() = runTest {
        val workspaceStore = AccountWorkspaceStore(
            context = context,
            workspaceDir = tempWorkspaceDir,
            prefsName = "test_auth_transition_ws_prefs"
        )
        val scopeA = AccountWorkspaceStore.scopeForUid(accountA.uid)
        workspaceStore.setActiveScope(scopeA)

        // Populate Account A's live Room DB.
        db.userProfileDao().upsert(UserProfileEntity(id = 1, name = "Alice"))
        db.habitDao().insert(HabitEntity(name = "Account A Habit"))

        // Block atomic temp write for Account A's outgoing snapshot with a non-empty directory.
        val blockerTempDir = File(tempWorkspaceDir, "workspace_$scopeA.json.tmp")
        assertTrue(blockerTempDir.mkdirs())
        File(blockerTempDir, "lock").writeText("blocked")

        val coordinator = AuthTransitionCoordinator()
        coordinator.seedInitialState(account = accountA, guestSession = false)

        var publishCalled = false
        var syncCalled = false

        val outcome = coordinator.activateAccount(
            incoming = accountB,
            needsWorkspaceSwitch = workspaceStore::needsSwitch,
            switchWorkspace = { targetUid, _ ->
                val result = workspaceStore.switchWorkspace(
                    db = db,
                    repository = repository,
                    targetUid = targetUid,
                    fallbackCurrentScope = scopeA,
                    exportPortableSettings = { JSONObject() },
                    applyPortableSettings = {},
                    resetPortableSettings = {}
                )
                result.switched
            },
            onPublishAccount = { _, _ -> publishCalled = true },
            onStartSync = { syncCalled = true }
        )

        assertFalse(outcome.succeeded)
        assertEquals(accountA, outcome.publishedAccount)
        assertEquals(accountA, coordinator.publishedAccount)
        assertEquals(scopeA, workspaceStore.getActiveScopeOrNull())
        assertEquals(listOf("Account A Habit"), db.habitDao().observeAll().first().map { it.name })
        assertEquals("Alice", db.userProfileDao().getProfileOnce()?.name)
        assertFalse(publishCalled)
        assertFalse(syncCalled)
    }

    // ---- Issue #2 Read-Only Characterization Tests (Current Behavior Pending User Decision) ----

    @Test
    fun currentSyncDecision_afterLocalResetWithNoPendingChanges_isNoOp() {
        assertEquals(
            InitialSyncDecision.NO_OP,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 5L,
                localRevision = 5L,
                hasPendingLocalChanges = false
            )
        )
    }

    @Test
    fun currentSyncDecision_afterLocalResetWithPendingUpload_returnsPushLocal() {
        // Characterizes current risk: if pending_upload_<uid> remained true across resetAllData(),
        // reconnecting pushes the empty local workspace over the preserved cloud backup.
        assertEquals(
            InitialSyncDecision.PUSH_LOCAL,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 5L,
                localRevision = 5L,
                hasPendingLocalChanges = true
            )
        )
    }

    @Test
    fun currentSyncDecision_afterLocalResetWhenRemoteAdvanced_returnsPullRemote() {
        // Characterizes current behavior: if another device increments revision after a local reset,
        // future sync pulls the remote backup and restores it over the empty local workspace.
        assertEquals(
            InitialSyncDecision.PULL_REMOTE,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 6L,
                localRevision = 5L,
                hasPendingLocalChanges = false
            )
        )
    }
}

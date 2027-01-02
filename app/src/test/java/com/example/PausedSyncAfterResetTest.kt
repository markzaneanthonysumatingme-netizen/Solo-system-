package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.GoogleAccountInfo
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.HabitEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.ClockPreferencesStore
import com.example.data.repository.ListOrderStore
import com.example.data.repository.SoundPreferencesStore
import com.example.data.repository.System4Repository
import com.example.data.repository.TrainingStore
import com.example.data.sync.AccountSyncManager
import com.example.data.sync.RemoteReplaceTxResult
import com.example.data.sync.RemoteSyncClient
import com.example.data.sync.RemoteSyncSnapshot
import com.example.data.sync.ResumeSyncResult
import com.example.data.sync.ResumeUploadDecision
import com.example.data.sync.SyncPhase
import com.example.util.BackupManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PausedSyncAfterResetTest {

    private lateinit var context: Context
    private lateinit var db: SoloSystemDatabase
    private lateinit var repository: System4Repository
    private lateinit var clockStore: ClockPreferencesStore
    private lateinit var soundStore: SoundPreferencesStore
    private lateinit var trainingStore: TrainingStore
    private lateinit var listOrderStore: ListOrderStore
    private lateinit var syncPrefs: android.content.SharedPreferences

    private val accountA = GoogleAccountInfo(
        uid = "uid_alpha",
        displayName = "Alpha",
        email = "alpha@example.com"
    )
    private val accountB = GoogleAccountInfo(
        uid = "uid_beta",
        displayName = "Beta",
        email = "beta@example.com"
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        syncPrefs = context.getSharedPreferences("system_cloud_sync_prefs", Context.MODE_PRIVATE)
        syncPrefs.edit().clear().commit()
        context.getSharedPreferences("system_list_order_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = System4Repository(db)
        clockStore = ClockPreferencesStore(context)
        soundStore = SoundPreferencesStore(context)
        trainingStore = TrainingStore(context)
        listOrderStore = ListOrderStore(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createSyncManager(
        testScope: TestScope,
        remoteClient: RemoteSyncClient,
        isOnline: () -> Boolean = { true }
    ): AccountSyncManager {
        return AccountSyncManager(
            context = context,
            db = db,
            repository = repository,
            clockStore = clockStore,
            soundStore = soundStore,
            trainingStore = trainingStore,
            listOrderStore = listOrderStore,
            scope = testScope,
            onExportGlassSettings = { JSONObject() },
            onApplyGlassSettings = {},
            onResetGlassSettings = {},
            onRemoteDataApplied = {}
        ).apply {
            remoteSyncClientOverride = remoteClient
            networkCheckOverride = isOnline
        }
    }

    private class FakeRemoteClient(
        var snapshot: RemoteSyncSnapshot = RemoteSyncSnapshot(
            exists = false,
            data = null,
            revision = 0L,
            updatedAtMs = 0L
        ),
        var throwOnReplace: Exception? = null
    ) : RemoteSyncClient {
        @Volatile var fetchCount = 0
        @Volatile var replaceAttemptCount = 0
        @Volatile var committedWriteCount = 0
        val fetchedUids: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

        override suspend fun fetchLatest(uid: String): RemoteSyncSnapshot {
            fetchCount++
            fetchedUids.add(uid)
            return snapshot
        }

        override suspend fun replaceIfNotNewer(
            uid: String,
            expectedLocalRevision: Long,
            nowMs: Long,
            buildJson: (committedRevision: Long) -> String
        ): RemoteReplaceTxResult {
            replaceAttemptCount++
            throwOnReplace?.let { throw it }
            if (AccountSyncManager.decideResumeUploadRevisionCheck(
                    remoteExists = snapshot.exists,
                    remoteRevision = snapshot.revision,
                    expectedLocalRevision = expectedLocalRevision
                ) == ResumeUploadDecision.CONFLICT_REMOTE_NEWER
            ) {
                return RemoteReplaceTxResult.Conflict(
                    remoteRevision = snapshot.revision,
                    remoteUpdatedAtMs = snapshot.updatedAtMs
                )
            }
            val nextRev = snapshot.revision + 1L
            val json = buildJson(nextRev)
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = json,
                revision = nextRev,
                updatedAtMs = nowMs
            )
            committedWriteCount++
            return RemoteReplaceTxResult.Committed(nextRev)
        }
    }

    private suspend fun buildCloudBackupJson(habitName: String, revision: Long, ownerUid: String): String {
        val tempDb = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return try {
            tempDb.userProfileDao().upsert(UserProfileEntity(id = 1, name = "Cloud User"))
            tempDb.habitDao().insert(HabitEntity(name = habitName))
            val base = BackupManager.exportToJson(tempDb, pretty = false)
            BackupManager.enrichWithSyncEnvelope(
                baseCompactJson = base,
                meta = BackupManager.SyncEnvelopeMeta(
                    revision = revision,
                    updatedAtMs = 1_700_000_000_000L,
                    originSession = "other-device",
                    ownerUid = ownerUid
                ),
                avatarBase64 = null,
                hasCustomAvatar = false
            )
        } finally {
            tempDb.close()
        }
    }

    @Test
    fun decideResumeUploadRevisionCheck_enforcesStrictRevisionSafety() {
        assertEquals(
            ResumeUploadDecision.PROCEED_UPLOAD,
            AccountSyncManager.decideResumeUploadRevisionCheck(
                remoteExists = false,
                remoteRevision = 0L,
                expectedLocalRevision = 0L
            )
        )
        assertEquals(
            ResumeUploadDecision.PROCEED_UPLOAD,
            AccountSyncManager.decideResumeUploadRevisionCheck(
                remoteExists = true,
                remoteRevision = 5L,
                expectedLocalRevision = 5L
            )
        )
        assertEquals(
            ResumeUploadDecision.PROCEED_UPLOAD,
            AccountSyncManager.decideResumeUploadRevisionCheck(
                remoteExists = true,
                remoteRevision = 3L,
                expectedLocalRevision = 5L
            )
        )
        assertEquals(
            ResumeUploadDecision.CONFLICT_REMOTE_NEWER,
            AccountSyncManager.decideResumeUploadRevisionCheck(
                remoteExists = true,
                remoteRevision = 6L,
                expectedLocalRevision = 5L
            )
        )
    }

    @Test
    fun scenario1And3_pauseAfterResetClearsPendingAndPersistsAcrossRestart() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = buildCloudBackupJson("Original Cloud Habit", 5L, accountA.uid),
                revision = 5L,
                updatedAtMs = 1_700_000_000_000L
            )
        )

        // Simulate unsynced pending edits before reset (Scenario 3).
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .putBoolean("pending_upload_${accountA.uid}", true)
            .putLong("last_synced_at_${accountA.uid}", 1_700_000_000_000L)
            .commit()

        val managerBeforeRestart = createSyncManager(scope, remote)
        managerBeforeRestart.pauseAfterLocalReset(accountA.uid)

        assertTrue(managerBeforeRestart.isSyncPausedForUid(accountA.uid))
        assertFalse(syncPrefs.getBoolean("pending_upload_${accountA.uid}", true))
        assertEquals(5L, syncPrefs.getLong("last_revision_${accountA.uid}", 0L))
        assertEquals(0, remote.fetchCount)
        assertEquals(0, remote.committedWriteCount)

        // Simulate complete app restart / reboot by creating a brand-new AccountSyncManager instance.
        val managerAfterRestart = createSyncManager(scope, remote)
        assertTrue(managerAfterRestart.isSyncPausedForUid(accountA.uid))

        managerAfterRestart.startForAccount(accountA)
        managerAfterRestart.syncNow("manual")
        managerAfterRestart.flushBeforeSignOut()

        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, managerAfterRestart.syncState.value.phase)
        assertTrue(managerAfterRestart.syncState.value.isPausedAfterLocalReset)
        assertEquals(5L, managerAfterRestart.syncState.value.lastRevision)
        assertEquals(0, remote.fetchCount)
        assertEquals(0, remote.replaceAttemptCount)
        assertEquals(0, remote.committedWriteCount)
    }

    @Test
    fun scenario2_localEditsWhilePaused_neverSetPendingUploadOrTriggerPush() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = buildCloudBackupJson("Preserved Cloud Habit", 5L, accountA.uid),
                revision = 5L,
                updatedAtMs = 1_700_000_000_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        // User adds a new local habit after resetting.
        db.habitDao().insert(HabitEntity(name = "Single Post-Reset Habit"))
        manager.onLocalDataChanged()
        manager.syncNow("after_edit")

        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertFalse(syncPrefs.getBoolean("pending_upload_${accountA.uid}", true))
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertEquals(0, remote.fetchCount)
        assertEquals(0, remote.committedWriteCount)
        assertEquals(5L, remote.snapshot.revision)
    }

    @Test
    fun scenario4_remoteRevisionAdvancingWhilePaused_doesNotPullOrOverwriteLocalReset() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = buildCloudBackupJson("Newer Other Device Habit", 6L, accountA.uid),
                revision = 6L,
                updatedAtMs = 1_700_000_050_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)
        manager.syncNow("reconnect")

        assertTrue(db.habitDao().observeAll().first().isEmpty())
        assertEquals(0, remote.fetchCount)
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
    }

    @Test
    fun accountIsolation_guestModeAndSignOut_neverTransferOrBypassPausedState() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = buildCloudBackupJson("Beta Cloud Habit", 3L, accountB.uid),
                revision = 3L,
                updatedAtMs = 1_700_000_000_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .putLong("last_revision_${accountB.uid}", 3L)
            .commit()

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        // Sign out / Guest Mode must not flush or clear pause.
        manager.flushBeforeSignOut()
        manager.stop()
        assertEquals(SyncPhase.SIGNED_OUT, manager.syncState.value.phase)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(0, remote.fetchCount)

        // Switching to Account B must NOT inherit Account A's paused flag.
        assertFalse(manager.isSyncPausedForUid(accountB.uid))
        manager.setActiveWorkspaceOwner(accountB.uid)
        manager.startForAccount(accountB)
        // startForAccount dispatches performAccountStartupSync on Dispatchers.IO.
        val deadlineMs = System.currentTimeMillis() + 5_000L
        while (!remote.fetchedUids.contains(accountB.uid) && System.currentTimeMillis() < deadlineMs) {
            Thread.sleep(25L)
        }
        assertFalse(manager.syncState.value.isPausedAfterLocalReset)
        assertTrue("Account B should sync normally", remote.fetchedUids.contains(accountB.uid))
        assertFalse("Account A must never be fetched while paused", remote.fetchedUids.contains(accountA.uid))

        // Switching back to Account A keeps Account A paused.
        val fetchesBeforeReturnToA = remote.fetchCount
        manager.setActiveWorkspaceOwner(accountA.uid)
        manager.startForAccount(accountA)
        Thread.sleep(100L)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertEquals(fetchesBeforeReturnToA, remote.fetchCount)
        assertFalse("Account A must never be fetched while paused", remote.fetchedUids.contains(accountA.uid))
    }

    @Test
    fun applyManualCloudRestore_failurePreservesLocalDataAndPausedState() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient()
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()

        db.userProfileDao().upsert(UserProfileEntity(id = 1, name = "Fresh Local"))
        db.habitDao().insert(HabitEntity(name = "Kept Local Habit"))

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        val result = manager.applyManualCloudRestore(
            uid = accountA.uid,
            jsonText = "{corrupt-json",
            availableImportedSoundIds = emptySet(),
            remoteUpdatedAtMs = 1_700_000_000_000L
        )

        assertFalse(result.success)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertNotNull(manager.syncState.value.errorMessage)
        assertEquals(listOf("Kept Local Habit"), db.habitDao().observeAll().first().map { it.name })
    }

    @Test
    fun applyManualCloudRestore_successRestoresDataAndClearsPausedState() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val cloudJson = buildCloudBackupJson("Restored Cloud Habit", 5L, accountA.uid)
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = cloudJson,
                revision = 5L,
                updatedAtMs = 1_700_000_000_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        val result = manager.applyManualCloudRestore(
            uid = accountA.uid,
            jsonText = cloudJson,
            availableImportedSoundIds = emptySet(),
            remoteUpdatedAtMs = 1_700_000_000_000L
        )

        assertTrue(result.success)
        assertFalse(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.SYNCED, manager.syncState.value.phase)
        assertFalse(manager.syncState.value.isPausedAfterLocalReset)
        assertEquals(5L, syncPrefs.getLong("last_revision_${accountA.uid}", 0L))
        assertEquals(listOf("Restored Cloud Habit"), db.habitDao().observeAll().first().map { it.name })
    }

    @Test
    fun resumeSyncReplacingCloudBackup_offlineAndFailure_preserveLocalCloudAndPausedState() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val originalJson = buildCloudBackupJson("Preserved Cloud Habit", 5L, accountA.uid)
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = originalJson,
                revision = 5L,
                updatedAtMs = 1_700_000_000_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()
        db.userProfileDao().upsert(UserProfileEntity(id = 1, name = "Local User"))
        db.habitDao().insert(HabitEntity(name = "New Local Habit"))

        var online = false
        val manager = createSyncManager(scope, remote, isOnline = { online })
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        // 1. Offline interruption
        val offlineResult = manager.resumeSyncReplacingCloudBackup(accountA.uid, expectedKnownRevision = 5L)
        assertTrue(offlineResult is ResumeSyncResult.Failure)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertEquals(originalJson, remote.snapshot.data)
        assertEquals(listOf("New Local Habit"), db.habitDao().observeAll().first().map { it.name })

        // 2. Remote upload error
        online = true
        remote.throwOnReplace = RuntimeException("Simulated network drop")
        val failResult = manager.resumeSyncReplacingCloudBackup(accountA.uid, expectedKnownRevision = 5L)
        assertTrue(failResult is ResumeSyncResult.Failure)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertEquals(originalJson, remote.snapshot.data)
        assertEquals(5L, remote.snapshot.revision)
        assertEquals(listOf("New Local Habit"), db.habitDao().observeAll().first().map { it.name })
    }

    @Test
    fun resumeSyncReplacingCloudBackup_newerRemoteRevision_conflictsWithoutOverwritingOrUnpausing() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val newerCloudJson = buildCloudBackupJson("Newer Remote Habit", 6L, accountA.uid)
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = newerCloudJson,
                revision = 6L,
                updatedAtMs = 1_700_000_050_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()
        db.userProfileDao().upsert(UserProfileEntity(id = 1, name = "Local User"))
        db.habitDao().insert(HabitEntity(name = "Local Replacement Attempt"))

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        val result = manager.resumeSyncReplacingCloudBackup(accountA.uid, expectedKnownRevision = 5L)
        assertTrue(result is ResumeSyncResult.Conflict)
        assertEquals(6L, (result as ResumeSyncResult.Conflict).remoteRevision)
        assertEquals(0, remote.committedWriteCount)
        assertEquals(newerCloudJson, remote.snapshot.data)
        assertEquals(6L, remote.snapshot.revision)
        assertTrue(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.PAUSED_LOCAL_RESET, manager.syncState.value.phase)
        assertEquals(listOf("Local Replacement Attempt"), db.habitDao().observeAll().first().map { it.name })
    }

    @Test
    fun resumeSyncReplacingCloudBackup_matchingRevision_commitsAndUnpausesAcrossRestart() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = buildCloudBackupJson("Old Cloud Habit", 5L, accountA.uid),
                revision = 5L,
                updatedAtMs = 1_700_000_000_000L
            )
        )
        syncPrefs.edit()
            .putString("local_owner_uid", accountA.uid)
            .putLong("last_revision_${accountA.uid}", 5L)
            .commit()
        db.userProfileDao().upsert(UserProfileEntity(id = 1, name = "Fresh User"))
        db.habitDao().insert(HabitEntity(name = "Fresh Start Habit"))

        val manager = createSyncManager(scope, remote)
        manager.pauseAfterLocalReset(accountA.uid)
        manager.startForAccount(accountA)

        val result = manager.resumeSyncReplacingCloudBackup(accountA.uid, expectedKnownRevision = 5L)
        assertTrue(result is ResumeSyncResult.Success)
        assertEquals(6L, (result as ResumeSyncResult.Success).newRevision)
        assertEquals(1, remote.committedWriteCount)
        assertEquals(6L, remote.snapshot.revision)
        assertTrue(remote.snapshot.data.orEmpty().contains("Fresh Start Habit"))
        assertFalse(manager.isSyncPausedForUid(accountA.uid))
        assertEquals(SyncPhase.SYNCED, manager.syncState.value.phase)
        assertFalse(manager.syncState.value.isPausedAfterLocalReset)

        // Verify unpaused state persists across a brand-new manager instance.
        val restarted = createSyncManager(scope, remote)
        assertFalse(restarted.isSyncPausedForUid(accountA.uid))
        assertEquals(6L, syncPrefs.getLong("last_revision_${accountA.uid}", 0L))
    }

    @Test
    fun inspectRemoteRevision_returnsServerInfoOnline_andFailsOffline() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val remote = FakeRemoteClient(
            snapshot = RemoteSyncSnapshot(
                exists = true,
                data = buildCloudBackupJson("Inspectable", 8L, accountA.uid),
                revision = 8L,
                updatedAtMs = 1_700_000_080_000L
            )
        )
        var online = true
        val manager = createSyncManager(scope, remote, isOnline = { online })

        val onlineInfo = manager.inspectRemoteRevision(accountA.uid)
        assertTrue(onlineInfo.isSuccess)
        assertEquals(true, onlineInfo.getOrNull()?.exists)
        assertEquals(8L, onlineInfo.getOrNull()?.revision)
        assertEquals(1_700_000_080_000L, onlineInfo.getOrNull()?.updatedAtMs)

        online = false
        val offlineInfo = manager.inspectRemoteRevision(accountA.uid)
        assertTrue(offlineInfo.isFailure)
    }
}

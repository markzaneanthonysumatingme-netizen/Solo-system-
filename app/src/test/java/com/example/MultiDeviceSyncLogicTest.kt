package com.example

import com.example.data.sync.AccountSwitchDecision
import com.example.data.sync.AccountSyncManager
import com.example.data.sync.InitialSyncDecision
import com.example.util.BackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MultiDeviceSyncLogicTest {

    @Test
    fun decideAccountSwitch_resetsOnlyWhenDifferentOwnerUidExists() {
        assertEquals(
            AccountSwitchDecision.SAME_OR_UNBOUND,
            AccountSyncManager.decideAccountSwitch("", "uid_a")
        )
        assertEquals(
            AccountSwitchDecision.SAME_OR_UNBOUND,
            AccountSyncManager.decideAccountSwitch("uid_a", "uid_a")
        )
        assertEquals(
            AccountSwitchDecision.RESET_BEFORE_SYNC,
            AccountSyncManager.decideAccountSwitch("uid_a", "uid_b")
        )
    }

    @Test
    fun decideInitialSyncAction_preventsStaleOverwriteAndHandlesFreshInstall() {
        assertEquals(
            InitialSyncDecision.FIRST_UPLOAD,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = false,
                remoteRevision = 0L,
                localRevision = 0L,
                hasPendingLocalChanges = false
            )
        )
        // Fresh reinstall / second phone pulls cloud state even with localRevision == 0.
        assertEquals(
            InitialSyncDecision.PULL_REMOTE,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 5L,
                localRevision = 0L,
                hasPendingLocalChanges = false
            )
        )
        // Remote ahead beats pending local upload to avoid losing newer changes from another phone.
        assertEquals(
            InitialSyncDecision.PULL_REMOTE,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 6L,
                localRevision = 4L,
                hasPendingLocalChanges = true
            )
        )
        // Same revision with pending local edits pushes safely.
        assertEquals(
            InitialSyncDecision.PUSH_LOCAL,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 4L,
                localRevision = 4L,
                hasPendingLocalChanges = true
            )
        )
        assertEquals(
            InitialSyncDecision.NO_OP,
            AccountSyncManager.decideInitialSyncAction(
                remoteExists = true,
                remoteRevision = 4L,
                localRevision = 4L,
                hasPendingLocalChanges = false
            )
        )
    }

    @Test
    fun syncEnvelope_roundTripsMetaAndAvatarFlagWhilePassingValidation() {
        val base = """{"backupVersion":3,"exportedAt":1700000000000,"profile":{"name":"Alex","avatarIndex":2}}"""
        val meta = BackupManager.SyncEnvelopeMeta(
            revision = 7L,
            updatedAtMs = 1700000001234L,
            originSession = "session-123",
            ownerUid = "uid_abc"
        )
        val enriched = BackupManager.enrichWithSyncEnvelope(
            baseCompactJson = base,
            meta = meta,
            avatarBase64 = "aGVsbG8=",
            hasCustomAvatar = true
        )
        val parsedMeta = BackupManager.extractSyncMeta(enriched)
        assertNotNull(parsedMeta)
        assertEquals(7L, parsedMeta?.revision)
        assertEquals("session-123", parsedMeta?.originSession)
        assertEquals("uid_abc", parsedMeta?.ownerUid)

        val validation = BackupManager.readBackupInfo(enriched)
        assertTrue(validation is BackupManager.BackupValidationResult.Valid)
        assertFalse(enriched.contains("passcodeHash"))
    }

    @Test
    fun syncEnvelope_distinguishesExplicitAvatarRemovalFromSizeFallback() {
        val base = """{"backupVersion":3,"exportedAt":1700000000000,"profile":{"name":"Alex","avatarIndex":0}}"""
        val meta = BackupManager.SyncEnvelopeMeta(
            revision = 8L,
            updatedAtMs = 1700000002000L,
            originSession = "session-xyz",
            ownerUid = "uid_abc"
        )
        val fallbackJson = BackupManager.enrichWithSyncEnvelope(
            baseCompactJson = base,
            meta = meta,
            avatarBase64 = null,
            hasCustomAvatar = false,
            avatarRemoved = false
        )
        assertFalse(fallbackJson.contains("syncAvatarRemoved"))

        val explicitRemovalJson = BackupManager.enrichWithSyncEnvelope(
            baseCompactJson = base,
            meta = meta,
            avatarBase64 = null,
            hasCustomAvatar = false,
            avatarRemoved = true
        )
        assertTrue(explicitRemovalJson.contains(""""syncAvatarRemoved":true"""))
    }
}

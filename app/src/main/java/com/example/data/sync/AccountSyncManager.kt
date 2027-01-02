package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.auth.GoogleAccountInfo
import com.example.data.backup.CloudBackupRepository
import com.example.data.local.SoloSystemDatabase
import com.example.data.repository.ClockPreferencesStore
import com.example.data.repository.ListOrderStore
import com.example.data.repository.SoundPreferencesStore
import com.example.data.repository.System4Repository
import com.example.data.repository.TrainingStore
import com.example.util.AvatarStorage
import com.example.util.BackupManager
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class SyncPhase {
    SIGNED_OUT,
    IDLE,
    CHECKING,
    SYNCING,
    SYNCED,
    OFFLINE_PENDING,
    PAUSED_LOCAL_RESET,
    ERROR
}

data class SyncUiState(
    val phase: SyncPhase = SyncPhase.SIGNED_OUT,
    val lastSyncedAtMs: Long = 0L,
    val lastRevision: Long = 0L,
    val hasPendingChanges: Boolean = false,
    val isPausedAfterLocalReset: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class RemoteRevisionInfo(
    val exists: Boolean,
    val revision: Long,
    val updatedAtMs: Long
)

sealed class ResumeSyncResult {
    data class Success(val newRevision: Long, val syncedAtMs: Long) : ResumeSyncResult()
    data class Conflict(
        val remoteRevision: Long,
        val remoteUpdatedAtMs: Long,
        val message: String
    ) : ResumeSyncResult()
    data class Failure(val message: String) : ResumeSyncResult()
}

internal enum class InitialSyncDecision {
    FIRST_UPLOAD,
    PULL_REMOTE,
    PUSH_LOCAL,
    NO_OP
}

internal enum class AccountSwitchDecision {
    SAME_OR_UNBOUND,
    RESET_BEFORE_SYNC
}

internal enum class ResumeUploadDecision {
    PROCEED_UPLOAD,
    CONFLICT_REMOTE_NEWER
}

internal data class RemoteSyncSnapshot(
    val exists: Boolean,
    val data: String?,
    val revision: Long,
    val updatedAtMs: Long
)

internal sealed class RemoteReplaceTxResult {
    data class Committed(val committedRevision: Long) : RemoteReplaceTxResult()
    data class Conflict(val remoteRevision: Long, val remoteUpdatedAtMs: Long) : RemoteReplaceTxResult()
}

internal interface RemoteSyncClient {
    suspend fun fetchLatest(uid: String): RemoteSyncSnapshot
    suspend fun replaceIfNotNewer(
        uid: String,
        expectedLocalRevision: Long,
        nowMs: Long,
        buildJson: (committedRevision: Long) -> String
    ): RemoteReplaceTxResult
}

/**
 * Real-time, conflict-safe, offline-first multi-device cloud synchronization engine.
 *
 * Uses Firebase Auth UID (`users/{uid}/backups/latest`) as the permanent universal account
 * identifier — never binds progress to a device ID or installation ID.
 * Fully compatible with the existing live Firestore security rules on `system-ddf86`
 * (`hasOnly(['data', 'createdAt', 'updatedAt', 'version'])`, `data` string <= 900,000 bytes).
 */
class AccountSyncManager(
    context: Context,
    private val db: SoloSystemDatabase,
    private val repository: System4Repository,
    private val clockStore: ClockPreferencesStore,
    private val soundStore: SoundPreferencesStore,
    private val trainingStore: TrainingStore,
    private val listOrderStore: ListOrderStore,
    private val scope: CoroutineScope,
    private val onExportGlassSettings: () -> JSONObject,
    private val onApplyGlassSettings: (JSONObject) -> Unit,
    private val onResetGlassSettings: () -> Unit,
    private val onRemoteDataApplied: () -> Unit
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    // Ephemeral per-process token solely to ignore echo snapshots from our own writes.
    // Never persisted and never used as an account identifier.
    private val sessionOriginId = UUID.randomUUID().toString()

    private val syncMutex = Mutex()
    private val isApplyingRemote = AtomicBoolean(false)

    @Volatile
    private var activeAccount: GoogleAccountInfo? = null
    private var snapshotListener: ListenerRegistration? = null
    private var debouncePushJob: Job? = null
    private var networkCallbackRegistered = false

    internal var remoteSyncClientOverride: RemoteSyncClient? = null
    internal var networkCheckOverride: (() -> Boolean)? = null

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (validated && activeAccount != null) {
                scope.launch(Dispatchers.IO) {
                    val uid = activeAccount?.uid ?: return@launch
                    if (isSyncPausedForUid(uid)) return@launch
                    if (isPendingUpload(uid)) {
                        syncNow(reason = "network_restored")
                    } else if (snapshotListener == null) {
                        attachSnapshotListener(uid)
                    }
                }
            }
        }

        override fun onLost(network: Network) {
            val uid = activeAccount?.uid ?: return
            if (isSyncPausedForUid(uid)) return
            if (!hasActiveNetwork() && isPendingUpload(uid)) {
                _syncState.update {
                    it.copy(
                        phase = SyncPhase.OFFLINE_PENDING,
                        hasPendingChanges = true,
                        statusMessage = "Offline · Changes will sync when internet returns",
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun startForAccount(account: GoogleAccountInfo?) {
        if (account == null || account.uid.isBlank()) {
            stop()
            return
        }
        val uid = account.uid
        if (isSyncPausedForUid(uid)) {
            detachListener()
            debouncePushJob?.cancel()
            unregisterNetworkCallbackIfNeeded()
            activeAccount = account
            _syncState.value = buildPausedState(uid)
            return
        }
        val previousUid = activeAccount?.uid
        if (previousUid == uid && snapshotListener != null) {
            return
        }
        detachListener()
        debouncePushJob?.cancel()
        activeAccount = account
        registerNetworkCallbackIfNeeded()

        scope.launch(Dispatchers.IO) {
            syncMutex.withLock {
                if (activeAccount?.uid != uid) return@withLock
                if (isSyncPausedForUid(uid)) {
                    detachListener()
                    unregisterNetworkCallbackIfNeeded()
                    _syncState.value = buildPausedState(uid)
                    return@withLock
                }
                performAccountStartupSync(account)
            }
        }
    }

    fun stop() {
        debouncePushJob?.cancel()
        detachListener()
        unregisterNetworkCallbackIfNeeded()
        activeAccount = null
        _syncState.value = SyncUiState(phase = SyncPhase.SIGNED_OUT)
    }

    /**
     * Persists a per-UID paused state after a local reset so no automatic uploads, downloads,
     * reconnect syncs, debounced pushes, or sign-out flushes can overwrite or restore over the
     * fresh local workspace until the user explicitly chooses Restore or Resume Sync.
     */
    fun pauseAfterLocalReset(uid: String) {
        if (uid.isBlank()) return
        debouncePushJob?.cancel()
        detachListener()
        if (activeAccount?.uid == uid) {
            unregisterNetworkCallbackIfNeeded()
        }
        prefs.edit()
            .putBoolean("$KEY_PAUSED_PREFIX$uid", true)
            .putBoolean("$KEY_PENDING_PREFIX$uid", false)
            .commit()
        if (activeAccount?.uid == uid) {
            _syncState.value = buildPausedState(uid)
        }
    }

    fun isPausedForCurrentAccount(): Boolean {
        val uid = activeAccount?.uid ?: return false
        return isSyncPausedForUid(uid)
    }

    internal fun isSyncPausedForUid(uid: String): Boolean {
        if (uid.isBlank()) return false
        return prefs.getBoolean("$KEY_PAUSED_PREFIX$uid", false)
    }

    fun onLocalDataChanged() {
        val uid = activeAccount?.uid ?: return
        if (isApplyingRemote.get()) return
        if (isSyncPausedForUid(uid)) return
        if (getLocalOwnerUid() != uid) return

        setPendingUpload(uid, true)
        if (!hasActiveNetwork()) {
            _syncState.update {
                it.copy(
                    phase = SyncPhase.OFFLINE_PENDING,
                    hasPendingChanges = true,
                    statusMessage = "Offline · Changes will sync when internet returns",
                    errorMessage = null
                )
            }
            return
        }

        _syncState.update {
            it.copy(
                phase = SyncPhase.SYNCING,
                hasPendingChanges = true,
                statusMessage = "Saving changes to cloud…",
                errorMessage = null
            )
        }
        debouncePushJob?.cancel()
        debouncePushJob = scope.launch(Dispatchers.IO) {
            delay(DEBOUNCE_PUSH_MS)
            syncMutex.withLock {
                if (activeAccount?.uid == uid && !isSyncPausedForUid(uid)) {
                    pushLocalStateToCloud(uid)
                }
            }
        }
    }

    fun syncNow(reason: String = "manual") {
        val account = activeAccount ?: return
        if (account.uid.isBlank()) return
        if (isSyncPausedForUid(account.uid)) {
            debouncePushJob?.cancel()
            detachListener()
            unregisterNetworkCallbackIfNeeded()
            _syncState.value = buildPausedState(account.uid)
            return
        }
        debouncePushJob?.cancel()
        scope.launch(Dispatchers.IO) {
            syncMutex.withLock {
                if (activeAccount?.uid != account.uid) return@withLock
                if (isSyncPausedForUid(account.uid)) {
                    _syncState.value = buildPausedState(account.uid)
                    return@withLock
                }
                if (!hasActiveNetwork()) {
                    val pending = isPendingUpload(account.uid)
                    _syncState.update {
                        it.copy(
                            phase = if (pending) SyncPhase.OFFLINE_PENDING else SyncPhase.IDLE,
                            hasPendingChanges = pending,
                            statusMessage = if (pending) {
                                "Offline · Changes will sync when internet returns"
                            } else {
                                "Offline · Using local copy"
                            },
                            errorMessage = null
                        )
                    }
                    return@withLock
                }
                performReconcileSync(account, reason)
            }
        }
    }

    /**
     * Attempts a short final upload before signing out so changes made just prior
     * to sign-out are persisted in the user's cloud account. Never deletes cloud data.
     */
    suspend fun flushBeforeSignOut() = withContext(Dispatchers.IO) {
        val uid = activeAccount?.uid ?: return@withContext
        debouncePushJob?.cancel()
        if (isSyncPausedForUid(uid)) return@withContext
        if (isPendingUpload(uid) && hasActiveNetwork() && getLocalOwnerUid() == uid) {
            syncMutex.withLock {
                if (isSyncPausedForUid(uid)) return@withLock
                try {
                    withTimeout(SIGNOUT_FLUSH_TIMEOUT_MS) {
                        pushLocalStateToCloud(uid)
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Flush before sign-out did not complete", e)
                }
            }
        }
    }

    /**
     * Runs a local account workspace switch with cloud synchronization paused so Room and
     * preference mutations caused by switching never enqueue uploads to the wrong account.
     */
    suspend fun runWithSyncPaused(block: suspend () -> Unit) {
        syncMutex.withLock {
            debouncePushJob?.cancel()
            isApplyingRemote.set(true)
            try {
                block()
            } finally {
                // Allow Room Flow emissions from workspace swap to settle before resuming uploads.
                delay(400L)
                isApplyingRemote.set(false)
            }
        }
    }

    /**
     * Records which Firebase Auth UID owns the currently active local Room workspace (`null` when
     * Guest/Local Mode is active). Must be called inside [runWithSyncPaused] after the workspace
     * swap completes.
     */
    fun setActiveWorkspaceOwner(uid: String?) {
        if (uid.isNullOrBlank()) {
            prefs.edit().remove(KEY_OWNER_UID).commit()
        } else {
            prefs.edit().putString(KEY_OWNER_UID, uid).commit()
        }
    }

    fun getCurrentLocalOwnerUid(): String = getLocalOwnerUid()

    fun onCloudBackupManuallyRestored(restoredJson: String) {
        val uid = activeAccount?.uid ?: return
        val remoteMeta = BackupManager.extractSyncMeta(restoredJson)
        val rev = remoteMeta?.revision ?: getLastSyncedRevision(uid)
        val syncedAt = System.currentTimeMillis()
        setLocalOwnerUid(uid)
        clearPausedAndCommitSyncState(uid = uid, revision = rev, syncedAtMs = syncedAt)
        _syncState.update {
            it.copy(
                phase = SyncPhase.SYNCED,
                lastRevision = rev,
                lastSyncedAtMs = syncedAt,
                hasPendingChanges = false,
                isPausedAfterLocalReset = false,
                statusMessage = "Synced across devices",
                errorMessage = null
            )
        }
        if (hasActiveNetwork()) {
            registerNetworkCallbackIfNeeded()
            attachSnapshotListener(uid)
        }
    }

    /**
     * Restores a manually confirmed cloud backup under the sync mutex & loop guard so
     * Room data, compressed profile photo, and portable settings all restore together
     * without triggering a redundant re-upload back to Firestore.
     *
     * Only clears a paused-after-reset state after the restore completes cleanly.
     */
    suspend fun applyManualCloudRestore(
        uid: String,
        jsonText: String,
        availableImportedSoundIds: Set<String>,
        remoteUpdatedAtMs: Long
    ): BackupManager.CloudRestoreResult = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            isApplyingRemote.set(true)
            val wasPaused = isSyncPausedForUid(uid)
            try {
                val restoreResult = BackupManager.importFromCloudJson(db, jsonText, availableImportedSoundIds)
                if (!restoreResult.success) {
                    if (wasPaused && activeAccount?.uid == uid) {
                        _syncState.value = buildPausedState(
                            uid = uid,
                            errorMessage = restoreResult.errorMessage ?: "Could not restore cloud backup. Sync remains paused."
                        )
                    }
                    return@withLock restoreResult
                }
                applySyncEnvelopeExtras(uid, jsonText)
                val remoteMeta = BackupManager.extractSyncMeta(jsonText)
                val rev = remoteMeta?.revision?.takeIf { it > 0L } ?: getLastSyncedRevision(uid)
                val syncedAt = remoteUpdatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                setLocalOwnerUid(uid)
                clearPausedAndCommitSyncState(uid = uid, revision = rev, syncedAtMs = syncedAt)
                if (activeAccount?.uid == uid) {
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.SYNCED,
                            lastRevision = rev,
                            lastSyncedAtMs = syncedAt,
                            hasPendingChanges = false,
                            isPausedAfterLocalReset = false,
                            statusMessage = "Synced across devices",
                            errorMessage = null
                        )
                    }
                    if (hasActiveNetwork()) {
                        registerNetworkCallbackIfNeeded()
                        attachSnapshotListener(uid)
                    }
                }
                restoreResult
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Manual cloud restore failed; preserving paused state=$wasPaused", e)
                if (wasPaused && activeAccount?.uid == uid) {
                    _syncState.value = buildPausedState(
                        uid = uid,
                        errorMessage = "Cloud restore failed. Local data and paused sync state were preserved."
                    )
                }
                BackupManager.CloudRestoreResult(
                    success = false,
                    errorMessage = "Cloud restore failed. Local data was kept unchanged."
                )
            } finally {
                delay(600L)
                isApplyingRemote.set(false)
            }
        }
    }

    /**
     * Fetches the current server revision and timestamp for [uid] without modifying local or
     * remote data, used before asking the user to confirm replacing their cloud backup.
     */
    suspend fun inspectRemoteRevision(uid: String): Result<RemoteRevisionInfo> = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Invalid account."))
        if (!hasActiveNetwork()) {
            return@withContext Result.failure(IllegalStateException("You are offline. Connect to the internet to check your cloud backup."))
        }
        try {
            val client = resolveRemoteClient()
                ?: return@withContext Result.failure(IllegalStateException("Cloud sync service unavailable right now."))
            val snapshot = withTimeout(REQUEST_TIMEOUT_MS) {
                client.fetchLatest(uid)
            }
            Result.success(
                RemoteRevisionInfo(
                    exists = snapshot.exists,
                    revision = snapshot.revision,
                    updatedAtMs = snapshot.updatedAtMs
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Timed out checking cloud backup. Sync remains paused."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to inspect remote revision for $uid", e)
            Result.failure(IllegalStateException("Could not check cloud backup right now. Sync remains paused."))
        }
    }

    /**
     * Explicitly resumes cloud sync after a local reset by replacing the preserved cloud backup
     * with the current local workspace. Checks the current server revision atomically inside a
     * transaction and refuses to overwrite a newer remote revision.
     *
     * On conflict or failure, keeps local data, cloud backup, and paused state intact.
     */
    suspend fun resumeSyncReplacingCloudBackup(
        uid: String,
        expectedKnownRevision: Long? = null
    ): ResumeSyncResult = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            if (uid.isBlank() || activeAccount?.uid != uid) {
                return@withLock ResumeSyncResult.Failure("Signed-in account changed. Sync remains paused.")
            }
            if (!hasActiveNetwork()) {
                val msg = "You are offline. Connect to the internet to replace your cloud backup and resume sync."
                _syncState.value = buildPausedState(uid, errorMessage = msg)
                return@withLock ResumeSyncResult.Failure(msg)
            }
            val client = resolveRemoteClient() ?: run {
                val msg = "Cloud sync service unavailable right now. Sync remains paused."
                _syncState.value = buildPausedState(uid, errorMessage = msg)
                return@withLock ResumeSyncResult.Failure(msg)
            }

            try {
                val baseJson = BackupManager.exportToJson(db, pretty = false)
                val profile = db.userProfileDao().getProfileOnce()
                val hasCustomAvatar = !profile?.customAvatarPath.isNullOrBlank()
                val avatarBase64 = if (hasCustomAvatar) {
                    AvatarStorage.encodeAvatarToBase64(profile?.customAvatarPath.orEmpty())
                } else {
                    null
                }
                val portableSettings = JSONObject().apply {
                    put("glass", onExportGlassSettings())
                    put("clock", clockStore.exportPortableJson())
                    put("sound", soundStore.exportPortableJson())
                    put("training", trainingStore.exportPortableJson())
                    put("listOrder", listOrderStore.exportPortableJson(uid))
                }
                val knownLocalRev = expectedKnownRevision ?: getLastSyncedRevision(uid)
                val nowMs = System.currentTimeMillis()
                val initialPayload = buildSizedSyncJson(
                    baseJson = baseJson,
                    revision = knownLocalRev + 1L,
                    updatedAtMs = nowMs,
                    ownerUid = uid,
                    avatarBase64 = avatarBase64,
                    hasCustomAvatar = hasCustomAvatar,
                    portableSettings = portableSettings
                ) ?: run {
                    val msg = "Data exceeds 900 KB cloud sync limit. Sync remains paused."
                    _syncState.value = buildPausedState(uid, errorMessage = msg)
                    return@withLock ResumeSyncResult.Failure(msg)
                }

                val txResult = withTimeout(REQUEST_TIMEOUT_MS) {
                    client.replaceIfNotNewer(
                        uid = uid,
                        expectedLocalRevision = knownLocalRev,
                        nowMs = nowMs
                    ) { committedRev ->
                        if (committedRev == knownLocalRev + 1L) {
                            initialPayload
                        } else {
                            buildSizedSyncJson(
                                baseJson = baseJson,
                                revision = committedRev,
                                updatedAtMs = nowMs,
                                ownerUid = uid,
                                avatarBase64 = avatarBase64,
                                hasCustomAvatar = hasCustomAvatar,
                                portableSettings = portableSettings
                            ) ?: initialPayload
                        }
                    }
                }

                when (txResult) {
                    is RemoteReplaceTxResult.Conflict -> {
                        val msg = "A newer cloud backup (revision ${txResult.remoteRevision}) exists. Nothing was overwritten and sync remains paused."
                        _syncState.value = buildPausedState(uid, errorMessage = msg)
                        ResumeSyncResult.Conflict(
                            remoteRevision = txResult.remoteRevision,
                            remoteUpdatedAtMs = txResult.remoteUpdatedAtMs,
                            message = msg
                        )
                    }
                    is RemoteReplaceTxResult.Committed -> {
                        setLocalOwnerUid(uid)
                        clearPausedAndCommitSyncState(
                            uid = uid,
                            revision = txResult.committedRevision,
                            syncedAtMs = nowMs
                        )
                        _syncState.value = SyncUiState(
                            phase = SyncPhase.SYNCED,
                            lastSyncedAtMs = nowMs,
                            lastRevision = txResult.committedRevision,
                            hasPendingChanges = false,
                            isPausedAfterLocalReset = false,
                            statusMessage = "Cloud backup replaced · Sync resumed",
                            errorMessage = null
                        )
                        if (activeAccount?.uid == uid && hasActiveNetwork()) {
                            registerNetworkCallbackIfNeeded()
                            attachSnapshotListener(uid)
                        }
                        ResumeSyncResult.Success(
                            newRevision = txResult.committedRevision,
                            syncedAtMs = nowMs
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                val msg = "Timed out replacing cloud backup. Cloud backup and paused state were preserved."
                _syncState.value = buildPausedState(uid, errorMessage = msg)
                ResumeSyncResult.Failure(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to replace cloud backup and resume sync for $uid", e)
                val msg = "Could not replace cloud backup. Local data, cloud backup, and paused state were preserved."
                _syncState.value = buildPausedState(uid, errorMessage = msg)
                ResumeSyncResult.Failure(msg)
            }
        }
    }

    /**
     * Enriches a manual backup JSON payload with the current sync metadata, compressed
     * custom avatar, and portable preferences so manual Cloud Backup never strips
     * multi-device sync fields from `users/{uid}/backups/latest`.
     */
    suspend fun enrichBackupForManualUpload(uid: String, baseJson: String): Pair<String, Long>? =
        withContext(Dispatchers.IO) {
            val profile = db.userProfileDao().getProfileOnce()
            val hasCustomAvatar = !profile?.customAvatarPath.isNullOrBlank()
            val avatarBase64 = if (hasCustomAvatar) {
                AvatarStorage.encodeAvatarToBase64(profile?.customAvatarPath.orEmpty())
            } else {
                null
            }
            val portableSettings = JSONObject().apply {
                put("glass", onExportGlassSettings())
                put("clock", clockStore.exportPortableJson())
                put("sound", soundStore.exportPortableJson())
                put("training", trainingStore.exportPortableJson())
                put("listOrder", listOrderStore.exportPortableJson(uid))
            }
            val nextRevision = getLastSyncedRevision(uid) + 1L
            val enriched = buildSizedSyncJson(
                baseJson = baseJson,
                revision = nextRevision,
                updatedAtMs = System.currentTimeMillis(),
                ownerUid = uid,
                avatarBase64 = avatarBase64,
                hasCustomAvatar = hasCustomAvatar,
                portableSettings = portableSettings
            ) ?: return@withContext null
            enriched to nextRevision
        }

    fun recordManualUpload(uid: String, revision: Long, updatedAtMs: Long) {
        if (activeAccount?.uid != uid) return
        if (isSyncPausedForUid(uid)) return
        setLocalOwnerUid(uid)
        setLastSyncedRevision(uid, maxOf(getLastSyncedRevision(uid), revision))
        setPendingUpload(uid, false)
        setLastSyncedAtMs(uid, updatedAtMs)
        _syncState.update {
            it.copy(
                phase = SyncPhase.SYNCED,
                lastSyncedAtMs = updatedAtMs,
                lastRevision = maxOf(it.lastRevision, revision),
                hasPendingChanges = false,
                isPausedAfterLocalReset = false,
                statusMessage = "Synced across devices",
                errorMessage = null
            )
        }
    }

    private suspend fun performAccountStartupSync(account: GoogleAccountInfo) {
        val uid = account.uid
        if (isSyncPausedForUid(uid)) {
            detachListener()
            unregisterNetworkCallbackIfNeeded()
            _syncState.value = buildPausedState(uid)
            return
        }
        val previousOwner = getLocalOwnerUid()
        val switchDecision = decideAccountSwitch(previousOwner, uid)

        _syncState.update {
            it.copy(
                phase = SyncPhase.CHECKING,
                hasPendingChanges = isPendingUpload(uid),
                isPausedAfterLocalReset = false,
                statusMessage = "Loading your cloud account…",
                errorMessage = null
            )
        }

        if (switchDecision == AccountSwitchDecision.RESET_BEFORE_SYNC) {
            Log.i(TAG, "Switching local data owner from another account to current UID")
            clearLocalAccountState()
            setLocalOwnerUid(uid)
            setLastSyncedRevision(uid, 0L)
            setPendingUpload(uid, false)
        }

        if (!hasActiveNetwork()) {
            // Even offline, bind fresh/unbound local state to this UID only when no other account owned it.
            if (getLocalOwnerUid().isBlank()) {
                setLocalOwnerUid(uid)
            }
            if (activeAccount?.uid != uid || isSyncPausedForUid(uid)) return
            val pending = isPendingUpload(uid)
            updateSyncStateIfActive(uid) {
                it.copy(
                    phase = if (pending) SyncPhase.OFFLINE_PENDING else SyncPhase.IDLE,
                    lastSyncedAtMs = getLastSyncedAtMs(uid),
                    lastRevision = getLastSyncedRevision(uid),
                    hasPendingChanges = pending,
                    isPausedAfterLocalReset = false,
                    statusMessage = "Offline · Using saved data on this device",
                    errorMessage = null
                )
            }
            return
        }

        performReconcileSync(account, reason = "startup")
        if (activeAccount?.uid == uid && !isSyncPausedForUid(uid)) {
            attachSnapshotListener(uid)
        }
    }

    private suspend fun performReconcileSync(account: GoogleAccountInfo, reason: String) {
        val uid = account.uid
        if (activeAccount?.uid != uid) return
        if (isSyncPausedForUid(uid)) {
            _syncState.value = buildPausedState(uid)
            return
        }
        val client = resolveRemoteClient() ?: run {
            updateSyncStateIfActive(uid) {
                it.copy(
                    phase = SyncPhase.ERROR,
                    errorMessage = "Cloud sync service unavailable right now."
                )
            }
            return
        }

        try {
            val snap = withTimeout(REQUEST_TIMEOUT_MS) {
                client.fetchLatest(uid)
            }
            // Account may have changed or been paused while fetching.
            if (activeAccount?.uid != uid || isSyncPausedForUid(uid)) return
            val remoteJson = snap.data
            val remoteUpdatedAtMs = snap.updatedAtMs
            val remoteRevision = snap.revision
            val localRevision = getLastSyncedRevision(uid)
            val pendingLocal = isPendingUpload(uid)

            val decision = decideInitialSyncAction(
                remoteExists = snap.exists && !remoteJson.isNullOrBlank(),
                remoteRevision = remoteRevision,
                localRevision = localRevision,
                hasPendingLocalChanges = pendingLocal
            )

            when (decision) {
                InitialSyncDecision.FIRST_UPLOAD -> {
                    ensureProfileDefaultsFromGoogle(account)
                    setLocalOwnerUid(uid)
                    pushLocalStateToCloud(uid)
                }
                InitialSyncDecision.PULL_REMOTE -> {
                    if (!remoteJson.isNullOrBlank()) {
                        val applied = applyRemoteSnapshot(uid, remoteJson, remoteRevision, remoteUpdatedAtMs)
                        if (applied) {
                            val msg = when {
                                pendingLocal -> "Updated with newer changes from another device"
                                reason == "manual" -> "Synced latest changes from cloud"
                                else -> null
                            }
                            if (msg != null) {
                                updateSyncStateIfActive(uid) { it.copy(statusMessage = msg) }
                            }
                        }
                    }
                }
                InitialSyncDecision.PUSH_LOCAL -> {
                    setLocalOwnerUid(uid)
                    pushLocalStateToCloud(uid)
                }
                InitialSyncDecision.NO_OP -> {
                    setLocalOwnerUid(uid)
                    val syncedAt = remoteUpdatedAtMs.takeIf { it > 0L } ?: getLastSyncedAtMs(uid)
                    setLastSyncedAtMs(uid, syncedAt)
                    updateSyncStateIfActive(uid) {
                        it.copy(
                            phase = SyncPhase.SYNCED,
                            lastSyncedAtMs = syncedAt,
                            lastRevision = localRevision,
                            hasPendingChanges = false,
                            isPausedAfterLocalReset = false,
                            statusMessage = "Synced across devices",
                            errorMessage = null
                        )
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            setPendingIfNeeded(uid, "Sync timed out · Will retry when connection stabilizes")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleSyncException(uid, e, "check cloud account")
        } finally {
            // Re-attach real-time listener after recovering from an offline startup.
            if (activeAccount?.uid == uid && !isSyncPausedForUid(uid) && snapshotListener == null && hasActiveNetwork()) {
                attachSnapshotListener(uid)
            }
        }
    }

    private suspend fun pushLocalStateToCloud(uid: String) {
        if (activeAccount?.uid != uid) return
        if (isSyncPausedForUid(uid)) return
        if (getLocalOwnerUid() != uid) return
        if (!hasActiveNetwork()) {
            setPendingUpload(uid, true)
            _syncState.update {
                it.copy(
                    phase = SyncPhase.OFFLINE_PENDING,
                    hasPendingChanges = true,
                    statusMessage = "Offline · Changes will sync when internet returns",
                    errorMessage = null
                )
            }
            return
        }
        val firestore = getFirestoreOrNull() ?: return
        val docRef = userSyncDoc(firestore, uid)

        _syncState.update {
            it.copy(
                phase = SyncPhase.SYNCING,
                statusMessage = "Syncing to cloud…",
                errorMessage = null
            )
        }

        try {
            val baseJson = BackupManager.exportToJson(db, pretty = false)
            val profile = db.userProfileDao().getProfileOnce()
            val hasCustomAvatar = !profile?.customAvatarPath.isNullOrBlank()
            val avatarBase64 = if (hasCustomAvatar) {
                AvatarStorage.encodeAvatarToBase64(profile?.customAvatarPath.orEmpty())
            } else {
                null
            }
            val portableSettings = JSONObject().apply {
                put("glass", onExportGlassSettings())
                put("clock", clockStore.exportPortableJson())
                put("sound", soundStore.exportPortableJson())
                put("training", trainingStore.exportPortableJson())
                put("listOrder", listOrderStore.exportPortableJson(uid))
            }

            val knownLocalRev = getLastSyncedRevision(uid)
            val nowMs = System.currentTimeMillis()
            val candidateJson = buildSizedSyncJson(
                baseJson = baseJson,
                revision = knownLocalRev + 1L,
                updatedAtMs = nowMs,
                ownerUid = uid,
                avatarBase64 = avatarBase64,
                hasCustomAvatar = hasCustomAvatar,
                portableSettings = portableSettings
            ) ?: run {
                _syncState.update {
                    it.copy(
                        phase = SyncPhase.ERROR,
                        hasPendingChanges = true,
                        errorMessage = "Data exceeds 900 KB cloud sync limit. Export a local JSON backup."
                    )
                }
                return
            }

            var pulledConflictJson: String? = null
            var pulledConflictRev = 0L
            var pulledConflictUpdatedMs = 0L
            var committedRevision = knownLocalRev + 1L

            withTimeout(REQUEST_TIMEOUT_MS) {
                firestore.runTransaction { tx ->
                    val existing = tx.get(docRef)
                    val existingData = if (existing.exists()) existing.getString(CloudBackupRepository.FIELD_DATA) else null
                    val existingMeta = existingData?.let { BackupManager.extractSyncMeta(it) }
                    val remoteRev = when {
                        existingMeta != null && existingMeta.revision > 0L -> existingMeta.revision
                        existing.exists() -> 1L
                        else -> 0L
                    }
                    // If another device wrote a newer revision before our push reached the server,
                    // do not clobber it — abort write and pull the newer remote snapshot first.
                    if (existing.exists() && remoteRev > knownLocalRev && !existingData.isNullOrBlank()) {
                        pulledConflictJson = existingData
                        pulledConflictRev = remoteRev
                        pulledConflictUpdatedMs = readTimestampMs(existing.get(CloudBackupRepository.FIELD_UPDATED_AT))
                        return@runTransaction null
                    }

                    committedRevision = remoteRev + 1L
                    val finalJson = if (committedRevision != knownLocalRev + 1L) {
                        buildSizedSyncJson(
                            baseJson = baseJson,
                            revision = committedRevision,
                            updatedAtMs = nowMs,
                            ownerUid = uid,
                            avatarBase64 = avatarBase64,
                            hasCustomAvatar = hasCustomAvatar,
                            portableSettings = portableSettings
                        ) ?: candidateJson
                    } else {
                        candidateJson
                    }

                    val createdAt = if (existing.exists()) {
                        existing.get(CloudBackupRepository.FIELD_CREATED_AT) ?: FieldValue.serverTimestamp()
                    } else {
                        FieldValue.serverTimestamp()
                    }
                    tx.set(
                        docRef,
                        mapOf(
                            CloudBackupRepository.FIELD_DATA to finalJson,
                            CloudBackupRepository.FIELD_CREATED_AT to createdAt,
                            CloudBackupRepository.FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                            CloudBackupRepository.FIELD_VERSION to BackupManager.BACKUP_VERSION
                        )
                    )
                    null
                }.awaitResult()
            }

            if (pulledConflictJson != null) {
                applyRemoteSnapshot(uid, pulledConflictJson!!, pulledConflictRev, pulledConflictUpdatedMs)
                updateSyncStateIfActive(uid) {
                    it.copy(
                        phase = SyncPhase.SYNCED,
                        statusMessage = "Updated with newer changes from another device",
                        errorMessage = null
                    )
                }
                return
            }

            setLastSyncedRevision(uid, committedRevision)
            setPendingUpload(uid, false)
            setLastSyncedAtMs(uid, nowMs)
            updateSyncStateIfActive(uid) {
                it.copy(
                    phase = SyncPhase.SYNCED,
                    lastSyncedAtMs = nowMs,
                    lastRevision = committedRevision,
                    hasPendingChanges = false,
                    statusMessage = "Synced across devices",
                    errorMessage = null
                )
            }
        } catch (e: TimeoutCancellationException) {
            setPendingUpload(uid, true)
            setPendingIfNeeded(uid, "Upload timed out · Will retry automatically")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setPendingUpload(uid, true)
            handleSyncException(uid, e, "sync changes to cloud")
        }
    }

    private fun buildSizedSyncJson(
        baseJson: String,
        revision: Long,
        updatedAtMs: Long,
        ownerUid: String,
        avatarBase64: String?,
        hasCustomAvatar: Boolean,
        portableSettings: JSONObject
    ): String? {
        val meta = BackupManager.SyncEnvelopeMeta(
            revision = revision,
            updatedAtMs = updatedAtMs,
            originSession = sessionOriginId,
            ownerUid = ownerUid
        )
        val full = BackupManager.enrichWithSyncEnvelope(
            baseCompactJson = baseJson,
            meta = meta,
            avatarBase64 = avatarBase64,
            hasCustomAvatar = hasCustomAvatar,
            avatarRemoved = !hasCustomAvatar,
            portableSettings = portableSettings
        )
        if (CloudBackupRepository.validateCloudPayloadSize(full).isValid) return full

        // Fall back without bulky training history first, keeping avatar + core settings intact.
        val compactSettings = JSONObject(portableSettings.toString()).apply { remove("training") }
        val withoutTraining = BackupManager.enrichWithSyncEnvelope(
            baseCompactJson = baseJson,
            meta = meta,
            avatarBase64 = avatarBase64,
            hasCustomAvatar = hasCustomAvatar,
            avatarRemoved = !hasCustomAvatar,
            portableSettings = compactSettings
        )
        if (CloudBackupRepository.validateCloudPayloadSize(withoutTraining).isValid) return withoutTraining

        // Last resort: keep Room data + syncMeta only — never emit avatarRemoved here so other devices keep their photo.
        val coreOnly = BackupManager.enrichWithSyncEnvelope(
            baseCompactJson = baseJson,
            meta = meta,
            avatarBase64 = null,
            hasCustomAvatar = false,
            avatarRemoved = false,
            portableSettings = null
        )
        return coreOnly.takeIf { CloudBackupRepository.validateCloudPayloadSize(it).isValid }
    }

    private suspend fun applyRemoteSnapshot(
        uid: String,
        remoteJson: String,
        remoteRevision: Long,
        remoteUpdatedAtMs: Long
    ): Boolean {
        if (isSyncPausedForUid(uid)) return false
        isApplyingRemote.set(true)
        return try {
            val availableSounds = soundStore.preferences.value.importedSounds.map { it.id }.toSet()
            val restoreResult = BackupManager.importFromCloudJson(db, remoteJson, availableSounds)
            if (!restoreResult.success) {
                Log.w(TAG, "Remote sync snapshot rejected: ${restoreResult.errorMessage}")
                updateSyncStateIfActive(uid) {
                    it.copy(
                        phase = SyncPhase.ERROR,
                        errorMessage = restoreResult.errorMessage ?: "Could not apply cloud update."
                    )
                }
                return false
            }

            applySyncEnvelopeExtras(uid, remoteJson)

            val syncedAt = remoteUpdatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            setLocalOwnerUid(uid)
            setLastSyncedRevision(uid, remoteRevision)
            setPendingUpload(uid, false)
            setLastSyncedAtMs(uid, syncedAt)
            updateSyncStateIfActive(uid) {
                it.copy(
                    phase = SyncPhase.SYNCED,
                    lastSyncedAtMs = syncedAt,
                    lastRevision = remoteRevision,
                    hasPendingChanges = false,
                    statusMessage = "Synced across devices",
                    errorMessage = null
                )
            }
            onRemoteDataApplied()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply remote cloud state", e)
            updateSyncStateIfActive(uid) {
                it.copy(
                    phase = SyncPhase.ERROR,
                    errorMessage = "Could not apply synced update from cloud."
                )
            }
            false
        } finally {
            // Brief grace delay before re-enabling local change uploads so Room Flow emissions settle.
            delay(600L)
            isApplyingRemote.set(false)
        }
    }

    private suspend fun ensureProfileDefaultsFromGoogle(account: GoogleAccountInfo) {
        val current = db.userProfileDao().getProfileOnce() ?: return
        val shouldFillName = current.name.isBlank() || current.name == "User"
        val shouldFillEmail = current.email.isBlank() && account.email.isNotBlank()
        if (shouldFillName || shouldFillEmail) {
            isApplyingRemote.set(true)
            try {
                repository.updateProfile {
                    it.copy(
                        name = if (shouldFillName && account.displayName.isNotBlank()) account.displayName else it.name,
                        email = if (shouldFillEmail) account.email else it.email
                    )
                }
            } finally {
                isApplyingRemote.set(false)
            }
        }
    }

    private suspend fun applySyncEnvelopeExtras(uid: String, remoteJson: String) {
        val root = JSONObject(remoteJson)
        val currentProfile = db.userProfileDao().getProfileOnce()
        val oldAvatarPath = currentProfile?.customAvatarPath.orEmpty()
        val syncedAvatarBase64 = root.optString("syncAvatarBase64", "")
        val avatarRemoved = root.optBoolean("syncAvatarRemoved", false)
        if (syncedAvatarBase64.isNotBlank()) {
            val restoredPath = AvatarStorage.saveAvatarFromBase64(appContext, syncedAvatarBase64, oldAvatarPath)
            if (restoredPath != null) {
                repository.updateProfile { it.copy(customAvatarPath = restoredPath) }
            }
        } else if (avatarRemoved && oldAvatarPath.isNotBlank()) {
            AvatarStorage.deleteAvatarFile(oldAvatarPath)
            repository.updateProfile { it.copy(customAvatarPath = "") }
        }

        root.optJSONObject("portableSettings")?.let { settingsObj ->
            settingsObj.optJSONObject("glass")?.let { onApplyGlassSettings(it) }
            settingsObj.optJSONObject("clock")?.let { clockStore.applyPortableJson(it) }
            settingsObj.optJSONObject("sound")?.let { soundStore.applyPortableJson(it) }
            settingsObj.optJSONObject("training")?.let { trainingStore.applyPortableJson(it) }
            settingsObj.optJSONObject("listOrder")?.let { listOrderStore.applyPortableJson(uid, it) }
        }
    }

    private suspend fun clearLocalAccountState() {
        isApplyingRemote.set(true)
        try {
            // Do not delete custom avatar files here because saved per-account workspace snapshots
            // may still reference them when switching back to that account.
            repository.resetForAccountSwitch()
            clockStore.resetToDefaults()
            soundStore.restoreDefaults(keepImportedFiles = true)
            trainingStore.resetToDefaults()
            onResetGlassSettings()
            onRemoteDataApplied()
        } finally {
            delay(400L)
            isApplyingRemote.set(false)
        }
    }

    private fun attachSnapshotListener(uid: String) {
        detachListener()
        if (isSyncPausedForUid(uid)) return
        val firestore = getFirestoreOrNull() ?: return
        val docRef = userSyncDoc(firestore, uid)
        snapshotListener = docRef.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (isSyncPausedForUid(uid)) return@addSnapshotListener
            if (error != null) {
                if (activeAccount?.uid == uid) {
                    Log.w(TAG, "Real-time sync listener error: ${error.code}")
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        _syncState.update {
                            it.copy(
                                phase = SyncPhase.ERROR,
                                errorMessage = "Cloud sync permission denied. Check Firestore Rules."
                            )
                        }
                    }
                }
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
            if (activeAccount?.uid != uid) return@addSnapshotListener

            val remoteJson = snapshot.getString(CloudBackupRepository.FIELD_DATA) ?: return@addSnapshotListener
            val meta = BackupManager.extractSyncMeta(remoteJson)
            if (meta != null && meta.originSession == sessionOriginId) {
                return@addSnapshotListener
            }
            val remoteRevision = when {
                meta != null && meta.revision > 0L -> meta.revision
                else -> 1L
            }
            val localRevision = getLastSyncedRevision(uid)
            if (remoteRevision <= localRevision) return@addSnapshotListener

            val updatedAtMs = readTimestampMs(
                snapshot.get(
                    CloudBackupRepository.FIELD_UPDATED_AT,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )

            scope.launch(Dispatchers.IO) {
                syncMutex.withLock {
                    if (activeAccount?.uid == uid &&
                        !isSyncPausedForUid(uid) &&
                        remoteRevision > getLastSyncedRevision(uid)
                    ) {
                        applyRemoteSnapshot(uid, remoteJson, remoteRevision, updatedAtMs)
                    }
                }
            }
        }
    }

    private fun detachListener() {
        snapshotListener?.remove()
        snapshotListener = null
    }

    private fun registerNetworkCallbackIfNeeded() {
        if (networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Could not register network callback for sync", e)
        }
    }

    private fun unregisterNetworkCallbackIfNeeded() {
        if (!networkCallbackRegistered) return
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        } finally {
            networkCallbackRegistered = false
        }
    }

    private inline fun updateSyncStateIfActive(
        uid: String,
        crossinline transform: (SyncUiState) -> SyncUiState
    ) {
        if (activeAccount?.uid == uid && !isSyncPausedForUid(uid)) {
            _syncState.update { transform(it) }
        }
    }

    private fun setPendingIfNeeded(uid: String, msg: String) {
        val pending = isPendingUpload(uid)
        updateSyncStateIfActive(uid) {
            it.copy(
                phase = if (pending) SyncPhase.OFFLINE_PENDING else SyncPhase.ERROR,
                hasPendingChanges = pending,
                statusMessage = if (pending) msg else null,
                errorMessage = if (pending) null else msg
            )
        }
    }

    private fun handleSyncException(uid: String, e: Exception, action: String) {
        if (e is FirebaseFirestoreException) {
            Log.w(TAG, "Firestore sync error during $action: ${e.code}")
            when (e.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE -> setPendingIfNeeded(
                    uid,
                    "Offline · Changes will sync when internet returns"
                )
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> updateSyncStateIfActive(uid) {
                    it.copy(
                        phase = SyncPhase.ERROR,
                        errorMessage = "Cloud sync denied by Firestore Rules (PERMISSION_DENIED)."
                    )
                }
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> updateSyncStateIfActive(uid) {
                    it.copy(
                        phase = SyncPhase.ERROR,
                        errorMessage = "Google session expired. Sign in again to sync."
                    )
                }
                else -> updateSyncStateIfActive(uid) {
                    it.copy(
                        phase = SyncPhase.ERROR,
                        errorMessage = "Could not $action (${e.code})."
                    )
                }
            }
        } else {
            Log.e(TAG, "Unexpected sync error during $action", e)
            setPendingIfNeeded(uid, "Sync paused · Will retry when online")
        }
    }

    private fun hasActiveNetwork(): Boolean {
        networkCheckOverride?.let { return it() }
        return try {
            val cm = connectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveRemoteClient(): RemoteSyncClient? {
        remoteSyncClientOverride?.let { return it }
        val firestore = getFirestoreOrNull() ?: return null
        return object : RemoteSyncClient {
            override suspend fun fetchLatest(uid: String): RemoteSyncSnapshot {
                val snap = userSyncDoc(firestore, uid).get(Source.SERVER).awaitResult()
                val remoteJson = if (snap.exists()) snap.getString(CloudBackupRepository.FIELD_DATA) else null
                val remoteMeta = remoteJson?.let { BackupManager.extractSyncMeta(it) }
                val remoteUpdatedAtMs = readTimestampMs(snap.get(CloudBackupRepository.FIELD_UPDATED_AT))
                val remoteRevision = when {
                    remoteMeta != null && remoteMeta.revision > 0L -> remoteMeta.revision
                    snap.exists() -> 1L
                    else -> 0L
                }
                return RemoteSyncSnapshot(
                    exists = snap.exists() && !remoteJson.isNullOrBlank(),
                    data = remoteJson,
                    revision = remoteRevision,
                    updatedAtMs = remoteUpdatedAtMs
                )
            }

            override suspend fun replaceIfNotNewer(
                uid: String,
                expectedLocalRevision: Long,
                nowMs: Long,
                buildJson: (committedRevision: Long) -> String
            ): RemoteReplaceTxResult {
                val docRef = userSyncDoc(firestore, uid)
                var outcome: RemoteReplaceTxResult = RemoteReplaceTxResult.Committed(expectedLocalRevision + 1L)
                firestore.runTransaction { tx ->
                    val existing = tx.get(docRef)
                    val existingData = if (existing.exists()) existing.getString(CloudBackupRepository.FIELD_DATA) else null
                    val existingMeta = existingData?.let { BackupManager.extractSyncMeta(it) }
                    val remoteRev = when {
                        existingMeta != null && existingMeta.revision > 0L -> existingMeta.revision
                        existing.exists() -> 1L
                        else -> 0L
                    }
                    val remoteExists = existing.exists() && !existingData.isNullOrBlank()
                    if (decideResumeUploadRevisionCheck(
                            remoteExists = remoteExists,
                            remoteRevision = remoteRev,
                            expectedLocalRevision = expectedLocalRevision
                        ) == ResumeUploadDecision.CONFLICT_REMOTE_NEWER
                    ) {
                        outcome = RemoteReplaceTxResult.Conflict(
                            remoteRevision = remoteRev,
                            remoteUpdatedAtMs = readTimestampMs(existing.get(CloudBackupRepository.FIELD_UPDATED_AT))
                        )
                        return@runTransaction null
                    }
                    val committedRevision = remoteRev + 1L
                    val finalJson = buildJson(committedRevision)
                    val createdAt = if (existing.exists()) {
                        existing.get(CloudBackupRepository.FIELD_CREATED_AT) ?: FieldValue.serverTimestamp()
                    } else {
                        FieldValue.serverTimestamp()
                    }
                    tx.set(
                        docRef,
                        mapOf(
                            CloudBackupRepository.FIELD_DATA to finalJson,
                            CloudBackupRepository.FIELD_CREATED_AT to createdAt,
                            CloudBackupRepository.FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                            CloudBackupRepository.FIELD_VERSION to BackupManager.BACKUP_VERSION
                        )
                    )
                    outcome = RemoteReplaceTxResult.Committed(committedRevision)
                    null
                }.awaitResult()
                return outcome
            }
        }
    }

    private fun buildPausedState(uid: String, errorMessage: String? = null): SyncUiState =
        SyncUiState(
            phase = SyncPhase.PAUSED_LOCAL_RESET,
            lastSyncedAtMs = getLastSyncedAtMs(uid),
            lastRevision = getLastSyncedRevision(uid),
            hasPendingChanges = false,
            isPausedAfterLocalReset = true,
            statusMessage = "Cloud sync paused after local reset · Existing cloud backup is preserved",
            errorMessage = errorMessage
        )

    private fun clearPausedAndCommitSyncState(uid: String, revision: Long, syncedAtMs: Long) {
        prefs.edit()
            .putBoolean("$KEY_PAUSED_PREFIX$uid", false)
            .putBoolean("$KEY_PENDING_PREFIX$uid", false)
            .putLong("$KEY_REV_PREFIX$uid", revision.coerceAtLeast(0L))
            .putLong("$KEY_SYNCED_AT_PREFIX$uid", syncedAtMs.coerceAtLeast(0L))
            .commit()
    }

    private fun getFirestoreOrNull(): FirebaseFirestore? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            if (FirebaseApp.getApps(appContext).isNotEmpty()) Firebase.firestore else null
        } catch (e: Exception) {
            Log.w(TAG, "Firestore unavailable for sync", e)
            null
        }
    }

    private fun userSyncDoc(firestore: FirebaseFirestore, uid: String): DocumentReference =
        firestore.collection("users").document(uid).collection("backups").document("latest")

    private fun getLocalOwnerUid(): String = prefs.getString(KEY_OWNER_UID, "").orEmpty()
    private fun setLocalOwnerUid(uid: String) {
        prefs.edit().putString(KEY_OWNER_UID, uid).apply()
    }

    private fun getLastSyncedRevision(uid: String): Long =
        prefs.getLong("$KEY_REV_PREFIX$uid", 0L)

    private fun setLastSyncedRevision(uid: String, rev: Long) {
        prefs.edit().putLong("$KEY_REV_PREFIX$uid", rev.coerceAtLeast(0L)).apply()
    }

    private fun isPendingUpload(uid: String): Boolean =
        prefs.getBoolean("$KEY_PENDING_PREFIX$uid", false)

    private fun setPendingUpload(uid: String, pending: Boolean) {
        prefs.edit().putBoolean("$KEY_PENDING_PREFIX$uid", pending).apply()
    }

    private fun getLastSyncedAtMs(uid: String): Long =
        prefs.getLong("$KEY_SYNCED_AT_PREFIX$uid", 0L)

    private fun setLastSyncedAtMs(uid: String, ts: Long) {
        prefs.edit().putLong("$KEY_SYNCED_AT_PREFIX$uid", ts.coerceAtLeast(0L)).apply()
    }

    private fun readTimestampMs(raw: Any?): Long = when (raw) {
        is Timestamp -> raw.toDate().time
        is Long -> raw
        else -> 0L
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
        addOnFailureListener { exception -> if (cont.isActive) cont.resumeWithException(exception) }
        addOnCanceledListener { if (cont.isActive) cont.cancel() }
    }

    companion object {
        private const val TAG = "AccountSyncManager"
        private const val PREFS_NAME = "system_cloud_sync_prefs"
        private const val KEY_OWNER_UID = "local_owner_uid"
        private const val KEY_REV_PREFIX = "last_revision_"
        private const val KEY_PENDING_PREFIX = "pending_upload_"
        private const val KEY_SYNCED_AT_PREFIX = "last_synced_at_"
        private const val KEY_PAUSED_PREFIX = "sync_paused_local_reset_"
        private const val DEBOUNCE_PUSH_MS = 1_800L
        private const val REQUEST_TIMEOUT_MS = 20_000L
        private const val SIGNOUT_FLUSH_TIMEOUT_MS = 6_000L

        internal fun decideAccountSwitch(previousOwnerUid: String, incomingUid: String): AccountSwitchDecision =
            if (previousOwnerUid.isNotBlank() && previousOwnerUid != incomingUid) {
                AccountSwitchDecision.RESET_BEFORE_SYNC
            } else {
                AccountSwitchDecision.SAME_OR_UNBOUND
            }

        internal fun decideInitialSyncAction(
            remoteExists: Boolean,
            remoteRevision: Long,
            localRevision: Long,
            hasPendingLocalChanges: Boolean
        ): InitialSyncDecision = when {
            !remoteExists -> InitialSyncDecision.FIRST_UPLOAD
            remoteRevision > localRevision -> InitialSyncDecision.PULL_REMOTE
            hasPendingLocalChanges -> InitialSyncDecision.PUSH_LOCAL
            else -> InitialSyncDecision.NO_OP
        }

        internal fun decideResumeUploadRevisionCheck(
            remoteExists: Boolean,
            remoteRevision: Long,
            expectedLocalRevision: Long
        ): ResumeUploadDecision =
            if (remoteExists && remoteRevision > expectedLocalRevision) {
                ResumeUploadDecision.CONFLICT_REMOTE_NEWER
            } else {
                ResumeUploadDecision.PROCEED_UPLOAD
            }
    }
}

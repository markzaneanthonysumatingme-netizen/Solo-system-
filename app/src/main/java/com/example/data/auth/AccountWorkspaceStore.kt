package com.example.data.auth

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.System4Repository
import com.example.util.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Result of switching the live Room database and preference stores to a target account workspace.
 */
data class WorkspaceSwitchResult(
    val switched: Boolean,
    val restoredExistingSnapshot: Boolean,
    val previousScope: String,
    val activeScope: String,
    val errorMessage: String? = null
)

/**
 * Isolates all local account-specific data (Room database tables, profile extras, custom avatar
 * reference, notification logs, exchange rates, and portable preferences) per workspace scope:
 *
 * - Guest/Local Mode: `guest`
 * - Signed-in account (Google / Email): `uid_<sha256(firebaseUid)>`
 *
 * Snapshots are written atomically to private app storage (`files/account_workspaces/`) so:
 * - Switching Google A -> Guest -> Google A never leaks, merges, overwrites, or deletes data.
 * - Switching Google A -> Google B preserves both accounts independently.
 * - Upgrading from older builds preserves existing live data under its inferred owner without
 *   destructive Room schema migrations.
 * - Custom avatar files referenced by saved snapshots are never deleted during account switches.
 */
class AccountWorkspaceStore(
    context: Context,
    private val workspaceDir: File = File(context.applicationContext.filesDir, DIR_NAME),
    prefsName: String = PREFS_NAME
) {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun getActiveScopeOrNull(): String? =
        prefs.getString(KEY_ACTIVE_SCOPE, null)?.takeIf { it.isNotBlank() }

    fun setActiveScope(scope: String) {
        prefs.edit().putString(KEY_ACTIVE_SCOPE, scope).commit()
    }

    /**
     * Checks whether transitioning to [targetUid] (`null` = Guest/Local Mode) requires swapping
     * the live local database and preference stores.
     */
    fun needsSwitch(targetUid: String?): Boolean {
        val current = getActiveScopeOrNull() ?: return true
        return current != scopeForUid(targetUid)
    }

    /**
     * One-time upgrade-safe scope initialization.
     *
     * Never deletes or modifies live Room rows. Attributes existing pre-fix database contents to
     * [signedInUid] if signed in, otherwise to [syncLocalOwnerUid] if a Google/Email account
     * previously owned the local database before signing out, otherwise to [SCOPE_GUEST].
     */
    fun inferAndPersistInitialScopeIfNeeded(
        signedInUid: String?,
        syncLocalOwnerUid: String
    ): String {
        getActiveScopeOrNull()?.let { return it }
        val inferredScope = when {
            !signedInUid.isNullOrBlank() -> scopeForUid(signedInUid)
            syncLocalOwnerUid.isNotBlank() -> scopeForUid(syncLocalOwnerUid)
            else -> SCOPE_GUEST
        }
        setActiveScope(inferredScope)
        return inferredScope
    }

    fun hasSnapshot(scope: String): Boolean = snapshotFile(scope).exists()

    fun hasSnapshotForUid(uid: String?): Boolean = hasSnapshot(scopeForUid(uid))

    /**
     * Snapshots the current live Room database and preferences into [scope] atomically.
     */
    suspend fun saveCurrentWorkspace(
        scope: String,
        db: SoloSystemDatabase,
        exportPortableSettings: () -> JSONObject
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!workspaceDir.exists() && !workspaceDir.mkdirs()) {
                Log.w(TAG, "Could not create workspace directory: ${workspaceDir.absolutePath}")
                return@withContext false
            }

            val roomBackupJson = BackupManager.exportToJson(db, pretty = false)
            val profile = db.userProfileDao().getProfileOnce()
            val profileExtras = JSONObject().apply {
                if (profile != null) {
                    put("customAvatarPath", profile.customAvatarPath)
                    put("lastActiveEpochDay", profile.lastActiveEpochDay)
                    put("notifDailyEnabled", profile.notifDailyEnabled)
                    put("notifFocusEnabled", profile.notifFocusEnabled)
                    put("notifDeadlineEnabled", profile.notifDeadlineEnabled)
                    put("notifResetEnabled", profile.notifResetEnabled)
                    put("notifStreakEnabled", profile.notifStreakEnabled)
                    put("passcodeHash", profile.passcodeHash)
                    put("passcodeSalt", profile.passcodeSalt)
                    put("passcodeEnabled", profile.passcodeEnabled)
                    put("isSessionLocked", profile.isSessionLocked)
                }
            }

            val notificationLogs = JSONArray().apply {
                db.notificationLogDao().observeAll().first().forEach { entry ->
                    put(JSONObject().apply {
                        put("title", entry.title)
                        put("message", entry.message)
                        put("type", entry.type)
                        put("timestamp", entry.timestamp)
                        put("isRead", entry.isRead)
                    })
                }
            }

            val exchangeRates = JSONArray().apply {
                db.exchangeRateDao().observeAll().first().forEach { rate ->
                    put(JSONObject().apply {
                        put("pairKey", rate.pairKey)
                        put("fromCode", rate.fromCode)
                        put("toCode", rate.toCode)
                        put("rateText", rate.rateText)
                        put("isManual", rate.isManual)
                        put("updatedAt", rate.updatedAt)
                    })
                }
            }

            val envelope = JSONObject().apply {
                put("version", SNAPSHOT_VERSION)
                put("scope", scope)
                put("savedAtMs", System.currentTimeMillis())
                put("roomBackup", roomBackupJson)
                put("profileExtras", profileExtras)
                put("notificationLogs", notificationLogs)
                put("exchangeRates", exchangeRates)
                put("portableSettings", exportPortableSettings())
            }

            writeAtomic(snapshotFile(scope), envelope.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save workspace snapshot for $scope", e)
            false
        }
    }

    /**
     * Atomically swaps the live Room database and preference stores from the current active scope
     * to [targetUid] (`null` = Guest/Local Mode).
     *
     * Callers MUST invoke this under an account-transition mutex and with cloud sync paused so no
     * outgoing or incoming data is uploaded to the wrong account.
     */
    suspend fun switchWorkspace(
        db: SoloSystemDatabase,
        repository: System4Repository,
        targetUid: String?,
        fallbackCurrentScope: String = SCOPE_GUEST,
        exportPortableSettings: () -> JSONObject,
        applyPortableSettings: (JSONObject) -> Unit,
        resetPortableSettings: () -> Unit,
        avatarExists: (String) -> Boolean = ::defaultAvatarExists
    ): WorkspaceSwitchResult = withContext(Dispatchers.IO) {
        val currentScope = getActiveScopeOrNull() ?: fallbackCurrentScope.also { setActiveScope(it) }
        val targetScope = scopeForUid(targetUid)

        if (currentScope == targetScope) {
            return@withContext WorkspaceSwitchResult(
                switched = false,
                restoredExistingSnapshot = false,
                previousScope = currentScope,
                activeScope = targetScope
            )
        }

        // 1. Persist outgoing workspace snapshot before touching live tables.
        val savedOutgoing = saveCurrentWorkspace(
            scope = currentScope,
            db = db,
            exportPortableSettings = exportPortableSettings
        )
        if (!savedOutgoing) {
            Log.e(TAG, "Aborting workspace switch from $currentScope to $targetScope: outgoing snapshot could not be saved")
            return@withContext WorkspaceSwitchResult(
                switched = false,
                restoredExistingSnapshot = false,
                previousScope = currentScope,
                activeScope = currentScope,
                errorMessage = "Could not save your current account's local workspace before switching. Existing data was preserved—free up storage and try again."
            )
        }

        // 2. Clear live Room tables & preference stores (never deleting avatar files on disk).
        repository.resetForAccountSwitch()
        resetPortableSettings()

        // 3. Restore target workspace snapshot if one already exists on disk.
        val restored = restoreSnapshotIfPresent(
            scope = targetScope,
            db = db,
            applyPortableSettings = applyPortableSettings,
            avatarExists = avatarExists
        )

        // 4. Commit active scope synchronously so restarts immediately reflect the new owner.
        setActiveScope(targetScope)

        WorkspaceSwitchResult(
            switched = true,
            restoredExistingSnapshot = restored,
            previousScope = currentScope,
            activeScope = targetScope
        )
    }

    internal fun readSnapshotRaw(scope: String): String? {
        val file = snapshotFile(scope)
        if (!file.exists()) return null
        return try {
            file.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read workspace snapshot for $scope", e)
            null
        }
    }

    private suspend fun restoreSnapshotIfPresent(
        scope: String,
        db: SoloSystemDatabase,
        applyPortableSettings: (JSONObject) -> Unit,
        avatarExists: (String) -> Boolean
    ): Boolean {
        val raw = readSnapshotRaw(scope) ?: return false
        return try {
            val envelope = JSONObject(raw)
            val roomBackupJson = envelope.optString("roomBackup", "")
            if (roomBackupJson.isBlank()) return false

            val imported = BackupManager.importFromJson(db, roomBackupJson)
            if (!imported) {
                Log.w(TAG, "BackupManager rejected workspace snapshot for $scope; using clean defaults")
                return false
            }

            val profileExtras = envelope.optJSONObject("profileExtras")
            val notificationLogs = envelope.optJSONArray("notificationLogs")
            val exchangeRates = envelope.optJSONArray("exchangeRates")

            db.withTransaction {
                if (profileExtras != null) {
                    val base = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
                    val rawAvatarPath = profileExtras.optString("customAvatarPath", "")
                    val safeAvatarPath = if (rawAvatarPath.isNotBlank() && avatarExists(rawAvatarPath)) {
                        rawAvatarPath
                    } else {
                        ""
                    }
                    db.userProfileDao().upsert(
                        base.copy(
                            customAvatarPath = safeAvatarPath,
                            lastActiveEpochDay = profileExtras.optLong("lastActiveEpochDay", base.lastActiveEpochDay),
                            notifDailyEnabled = profileExtras.optBoolean("notifDailyEnabled", base.notifDailyEnabled),
                            notifFocusEnabled = profileExtras.optBoolean("notifFocusEnabled", base.notifFocusEnabled),
                            notifDeadlineEnabled = profileExtras.optBoolean("notifDeadlineEnabled", base.notifDeadlineEnabled),
                            notifResetEnabled = profileExtras.optBoolean("notifResetEnabled", base.notifResetEnabled),
                            notifStreakEnabled = profileExtras.optBoolean("notifStreakEnabled", base.notifStreakEnabled),
                            passcodeHash = profileExtras.optString("passcodeHash", base.passcodeHash),
                            passcodeSalt = profileExtras.optString("passcodeSalt", base.passcodeSalt),
                            passcodeEnabled = profileExtras.optBoolean("passcodeEnabled", base.passcodeEnabled),
                            isSessionLocked = profileExtras.optBoolean("isSessionLocked", false)
                        )
                    )
                }

                if (notificationLogs != null) {
                    db.notificationLogDao().clearAll()
                    for (i in 0 until notificationLogs.length()) {
                        val obj = notificationLogs.optJSONObject(i) ?: continue
                        db.notificationLogDao().insert(
                            NotificationLogEntity(
                                title = obj.optString("title", ""),
                                message = obj.optString("message", ""),
                                type = obj.optString("type", "INFO"),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                                isRead = obj.optBoolean("isRead", false)
                            )
                        )
                    }
                }

                if (exchangeRates != null) {
                    db.exchangeRateDao().deleteAll()
                    for (i in 0 until exchangeRates.length()) {
                        val obj = exchangeRates.optJSONObject(i) ?: continue
                        val pairKey = obj.optString("pairKey", "")
                        if (pairKey.isBlank()) continue
                        db.exchangeRateDao().upsert(
                            ExchangeRateEntryEntity(
                                pairKey = pairKey,
                                fromCode = obj.optString("fromCode", ""),
                                toCode = obj.optString("toCode", ""),
                                rateText = obj.optString("rateText", ""),
                                isManual = obj.optBoolean("isManual", true),
                                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            envelope.optJSONObject("portableSettings")?.let { settingsObj ->
                applyPortableSettings(settingsObj)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore workspace snapshot for $scope", e)
            false
        }
    }

    private fun snapshotFile(scope: String): File = File(workspaceDir, "workspace_$scope.json")

    private fun writeAtomic(target: File, content: String): Boolean {
        val parent = target.parentFile ?: return false
        val temp = File(parent, "${target.name}.tmp")
        return try {
            java.io.FileOutputStream(temp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            if (temp.renameTo(target)) {
                true
            } else {
                // Never delete the existing target before a successful replacement.
                temp.delete()
                Log.e(TAG, "Atomic rename failed for ${target.name}; existing snapshot preserved")
                false
            }
        } catch (e: Exception) {
            runCatching { temp.delete() }
            Log.e(TAG, "Atomic write failed for ${target.name}", e)
            false
        }
    }

    companion object {
        private const val TAG = "AccountWorkspaceStore"
        private const val PREFS_NAME = "system_account_workspace_prefs"
        private const val KEY_ACTIVE_SCOPE = "active_workspace_scope"
        private const val DIR_NAME = "account_workspaces"
        private const val SNAPSHOT_VERSION = 1
        const val SCOPE_GUEST = "guest"

        fun scopeForUid(uid: String?): String {
            if (uid.isNullOrBlank()) return SCOPE_GUEST
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(uid.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            return "uid_$digest"
        }

        private fun defaultAvatarExists(path: String): Boolean = try {
            File(path).exists()
        } catch (_: Exception) {
            false
        }
    }
}

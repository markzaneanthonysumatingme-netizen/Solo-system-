package com.example.data.backup

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.auth.GoogleAuthManager
import com.example.util.BackupManager
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class CloudErrorKind {
    UNAUTHENTICATED,
    OFFLINE,
    NETWORK,
    PERMISSION_DENIED,
    NOT_FOUND,
    TOO_LARGE,
    INVALID_DATA,
    UNKNOWN
}

data class CloudSizeCheck(
    val isValid: Boolean,
    val charLength: Int,
    val utf8Bytes: Int,
    val message: String? = null
)

data class CloudBackupMetadata(
    val exists: Boolean,
    val uid: String,
    val version: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val charLength: Int = 0,
    val utf8Bytes: Int = 0
)

data class CloudBackupSnapshot(
    val uid: String,
    val data: String,
    val version: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

sealed interface CloudBackupResult<out T> {
    data class Success<T>(val value: T) : CloudBackupResult<T>
    data class Error(val kind: CloudErrorKind, val message: String) : CloudBackupResult<Nothing>
}

/**
 * Firestore repository for Cloud Backup v1 at `users/{uid}/backups/latest`.
 *
 * Security & durability guarantees:
 * - Always scopes reads/writes/deletes to the active Firebase Auth UID (never hardcoded).
 * - Writes only the 4 permitted document fields: `data`, `createdAt`, `updatedAt`, `version`.
 * - Preserves `createdAt` on update and uses `FieldValue.serverTimestamp()` for `updatedAt`.
 * - Rejects payloads exceeding 900,000 chars or 900,000 UTF-8 bytes before upload.
 * - Rejects restricted passcode/lock fields before upload.
 * - Reads metadata and restore payloads from `Source.SERVER` (never stale cache).
 * - Uses connectivity pre-check + Firestore transactions so offline writes/deletes never silently queue.
 * - Never logs backup JSON, tokens, or sensitive user data.
 */
object CloudBackupRepository {

    private const val TAG = "CloudBackupRepository"
    private const val COLLECTION_USERS = "users"
    private const val COLLECTION_BACKUPS = "backups"
    private const val DOC_LATEST = "latest"

    const val FIELD_DATA = "data"
    const val FIELD_CREATED_AT = "createdAt"
    const val FIELD_UPDATED_AT = "updatedAt"
    const val FIELD_VERSION = "version"

    const val MAX_BACKUP_CHARS = 900_000
    const val MAX_BACKUP_UTF8_BYTES = 900_000
    private const val REQUEST_TIMEOUT_MS = 20_000L

    fun validateCloudPayloadSize(jsonData: String): CloudSizeCheck {
        val charLength = jsonData.length
        val utf8Bytes = jsonData.toByteArray(Charsets.UTF_8).size
        return when {
            charLength == 0 -> CloudSizeCheck(
                isValid = false,
                charLength = 0,
                utf8Bytes = 0,
                message = "Backup data is empty and cannot be uploaded."
            )
            charLength > MAX_BACKUP_CHARS || utf8Bytes > MAX_BACKUP_UTF8_BYTES -> CloudSizeCheck(
                isValid = false,
                charLength = charLength,
                utf8Bytes = utf8Bytes,
                message = "Backup is too large for cloud backup (limit: 900 KB / 900,000 characters). Please use Export Backup (JSON) to save it locally."
            )
            else -> CloudSizeCheck(
                isValid = true,
                charLength = charLength,
                utf8Bytes = utf8Bytes
            )
        }
    }

    suspend fun fetchMetadata(context: Context): CloudBackupResult<CloudBackupMetadata> {
        val uid = currentUidOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNAUTHENTICATED,
                "Sign in with Google first to check cloud backup status."
            )
        val firestore = getFirestoreOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNKNOWN,
                "Cloud backup service is unavailable right now."
            )
        if (!hasActiveNetwork(context)) {
            return CloudBackupResult.Error(
                CloudErrorKind.OFFLINE,
                "You appear to be offline. Connect to the internet to check cloud backup status."
            )
        }

        return try {
            val doc = withTimeout(REQUEST_TIMEOUT_MS) {
                backupDoc(firestore, uid).get(Source.SERVER).awaitResult()
            }
            if (!doc.exists()) {
                return CloudBackupResult.Success(CloudBackupMetadata(exists = false, uid = uid))
            }
            val rawData = doc.getString(FIELD_DATA).orEmpty()
            val version = readVersionInt(doc.get(FIELD_VERSION))
            val createdAtMs = readTimestampMs(doc.get(FIELD_CREATED_AT))
            val updatedAtMs = readTimestampMs(doc.get(FIELD_UPDATED_AT))
            CloudBackupResult.Success(
                CloudBackupMetadata(
                    exists = true,
                    uid = uid,
                    version = version,
                    createdAtMs = createdAtMs,
                    updatedAtMs = updatedAtMs,
                    charLength = rawData.length,
                    utf8Bytes = rawData.toByteArray(Charsets.UTF_8).size
                )
            )
        } catch (e: TimeoutCancellationException) {
            CloudBackupResult.Error(
                CloudErrorKind.NETWORK,
                "Timed out while checking cloud backup. Please check your connection and try again."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mapException(e, "check cloud backup status")
        }
    }

    suspend fun uploadBackup(
        context: Context,
        jsonData: String,
        version: Int = BackupManager.BACKUP_VERSION
    ): CloudBackupResult<CloudBackupMetadata> {
        val uid = currentUidOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNAUTHENTICATED,
                "Sign in with Google first to back up your data."
            )
        val sizeCheck = validateCloudPayloadSize(jsonData)
        if (!sizeCheck.isValid) {
            return CloudBackupResult.Error(
                CloudErrorKind.TOO_LARGE,
                sizeCheck.message ?: "Backup is too large for cloud backup. Please use local JSON export."
            )
        }
        when (val validation = BackupManager.readBackupInfo(jsonData)) {
            is BackupManager.BackupValidationResult.Invalid -> {
                return CloudBackupResult.Error(CloudErrorKind.INVALID_DATA, validation.reason)
            }
            is BackupManager.BackupValidationResult.Valid -> Unit
        }
        val firestore = getFirestoreOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNKNOWN,
                "Cloud backup service is unavailable right now."
            )
        if (!hasActiveNetwork(context)) {
            return CloudBackupResult.Error(
                CloudErrorKind.OFFLINE,
                "You are offline. Cloud upload was cancelled and not queued. Connect to the internet and try again."
            )
        }

        val docRef = backupDoc(firestore, uid)
        return try {
            // Firestore transactions fail immediately when offline and never silently queue writes.
            withTimeout(REQUEST_TIMEOUT_MS) {
                firestore.runTransaction { tx ->
                    val existing = tx.get(docRef)
                    val preservedCreatedAt = if (existing.exists()) {
                        existing.get(FIELD_CREATED_AT) ?: FieldValue.serverTimestamp()
                    } else {
                        FieldValue.serverTimestamp()
                    }
                    val payload = mapOf(
                        FIELD_DATA to jsonData,
                        FIELD_CREATED_AT to preservedCreatedAt,
                        FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                        FIELD_VERSION to version
                    )
                    tx.set(docRef, payload)
                    null
                }.awaitResult()
            }

            // Re-read authoritative server timestamps; fall back cleanly if post-read times out.
            val meta = try {
                val snap = withTimeout(REQUEST_TIMEOUT_MS) {
                    docRef.get(Source.SERVER).awaitResult()
                }
                CloudBackupMetadata(
                    exists = snap.exists(),
                    uid = uid,
                    version = readVersionInt(snap.get(FIELD_VERSION)).takeIf { it > 0 } ?: version,
                    createdAtMs = readTimestampMs(snap.get(FIELD_CREATED_AT)),
                    updatedAtMs = readTimestampMs(snap.get(FIELD_UPDATED_AT)).takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    charLength = sizeCheck.charLength,
                    utf8Bytes = sizeCheck.utf8Bytes
                )
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    CloudBackupMetadata(
                        exists = true,
                        uid = uid,
                        version = version,
                        createdAtMs = 0L,
                        updatedAtMs = System.currentTimeMillis(),
                        charLength = sizeCheck.charLength,
                        utf8Bytes = sizeCheck.utf8Bytes
                    )
                } else {
                    throw e
                }
            } catch (_: Exception) {
                CloudBackupMetadata(
                    exists = true,
                    uid = uid,
                    version = version,
                    createdAtMs = 0L,
                    updatedAtMs = System.currentTimeMillis(),
                    charLength = sizeCheck.charLength,
                    utf8Bytes = sizeCheck.utf8Bytes
                )
            }
            CloudBackupResult.Success(meta)
        } catch (e: TimeoutCancellationException) {
            CloudBackupResult.Error(
                CloudErrorKind.NETWORK,
                "Upload timed out before server confirmation. Please check your connection and refresh status."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mapException(e, "upload cloud backup")
        }
    }

    suspend fun downloadBackup(context: Context): CloudBackupResult<CloudBackupSnapshot> {
        val uid = currentUidOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNAUTHENTICATED,
                "Sign in with Google first to restore from cloud backup."
            )
        val firestore = getFirestoreOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNKNOWN,
                "Cloud backup service is unavailable right now."
            )
        if (!hasActiveNetwork(context)) {
            return CloudBackupResult.Error(
                CloudErrorKind.OFFLINE,
                "You are offline. Connect to the internet to download your cloud backup."
            )
        }

        return try {
            val doc = withTimeout(REQUEST_TIMEOUT_MS) {
                backupDoc(firestore, uid).get(Source.SERVER).awaitResult()
            }
            if (!doc.exists()) {
                return CloudBackupResult.Error(
                    CloudErrorKind.NOT_FOUND,
                    "No cloud backup found for this Google account."
                )
            }
            val rawData = doc.get(FIELD_DATA)
            if (rawData !is String || rawData.isBlank()) {
                return CloudBackupResult.Error(
                    CloudErrorKind.INVALID_DATA,
                    "Cloud backup document contains invalid or empty data."
                )
            }
            val version = readVersionInt(doc.get(FIELD_VERSION))
            if (version !in BackupManager.SUPPORTED_VERSIONS) {
                return CloudBackupResult.Error(
                    CloudErrorKind.INVALID_DATA,
                    "Cloud backup uses an unsupported version ($version)."
                )
            }
            CloudBackupResult.Success(
                CloudBackupSnapshot(
                    uid = uid,
                    data = rawData,
                    version = version,
                    createdAtMs = readTimestampMs(doc.get(FIELD_CREATED_AT)),
                    updatedAtMs = readTimestampMs(doc.get(FIELD_UPDATED_AT))
                )
            )
        } catch (e: TimeoutCancellationException) {
            CloudBackupResult.Error(
                CloudErrorKind.NETWORK,
                "Timed out while downloading cloud backup. Please check your connection and try again."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mapException(e, "download cloud backup")
        }
    }

    suspend fun deleteBackup(context: Context): CloudBackupResult<Unit> {
        val uid = currentUidOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNAUTHENTICATED,
                "Sign in with Google first to delete your cloud backup."
            )
        val firestore = getFirestoreOrNull(context)
            ?: return CloudBackupResult.Error(
                CloudErrorKind.UNKNOWN,
                "Cloud backup service is unavailable right now."
            )
        if (!hasActiveNetwork(context)) {
            return CloudBackupResult.Error(
                CloudErrorKind.OFFLINE,
                "You are offline. Delete was cancelled and not queued. Connect to the internet and try again."
            )
        }

        val docRef = backupDoc(firestore, uid)
        return try {
            val deleted = withTimeout(REQUEST_TIMEOUT_MS) {
                firestore.runTransaction { tx ->
                    val snap = tx.get(docRef)
                    if (!snap.exists()) return@runTransaction false
                    tx.delete(docRef)
                    true
                }.awaitResult()
            }
            if (!deleted) {
                CloudBackupResult.Error(
                    CloudErrorKind.NOT_FOUND,
                    "No cloud backup found to delete."
                )
            } else {
                CloudBackupResult.Success(Unit)
            }
        } catch (e: TimeoutCancellationException) {
            CloudBackupResult.Error(
                CloudErrorKind.NETWORK,
                "Timed out while deleting cloud backup. Please refresh status and verify."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mapException(e, "delete cloud backup")
        }
    }

    fun currentUidOrNull(context: Context): String? {
        return GoogleAuthManager.getFirebaseAuthOrNull(context)?.currentUser?.uid
            ?.takeIf { it.isNotBlank() }
    }

    private fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                Firebase.firestore
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firestore unavailable in current environment", e)
            null
        }
    }

    private fun backupDoc(firestore: FirebaseFirestore, uid: String): DocumentReference =
        firestore.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_BACKUPS)
            .document(DOC_LATEST)

    private fun hasActiveNetwork(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            Log.w(TAG, "Network state check failed", e)
            false
        }
    }

    private fun readVersionInt(raw: Any?): Int = when (raw) {
        is Int -> raw
        is Long -> if (raw in Int.MIN_VALUE..Int.MAX_VALUE) raw.toInt() else -1
        else -> -1
    }

    private fun readTimestampMs(raw: Any?): Long = when (raw) {
        is Timestamp -> raw.toDate().time
        is Long -> raw
        else -> 0L
    }

    private fun mapException(e: Exception, actionLabel: String): CloudBackupResult.Error {
        if (e is FirebaseFirestoreException) {
            Log.w(TAG, "Firestore error during $actionLabel: ${e.code}")
            return when (e.code) {
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    CloudBackupResult.Error(
                        CloudErrorKind.UNAUTHENTICATED,
                        "Your Google session expired. Please sign in again."
                    )
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    CloudBackupResult.Error(
                        CloudErrorKind.PERMISSION_DENIED,
                        "Permission denied by cloud backup rules. Make sure you are signed into the right Google account."
                    )
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    CloudBackupResult.Error(
                        CloudErrorKind.OFFLINE,
                        "Cloud backup server is currently unreachable. Check your internet connection and try again."
                    )
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    CloudBackupResult.Error(
                        CloudErrorKind.NETWORK,
                        "Request timed out while trying to $actionLabel. Please try again."
                    )
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    CloudBackupResult.Error(
                        CloudErrorKind.NOT_FOUND,
                        "No cloud backup found for this Google account."
                    )
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    CloudBackupResult.Error(
                        CloudErrorKind.INVALID_DATA,
                        "Cloud backup request was rejected as invalid."
                    )
                else ->
                    CloudBackupResult.Error(
                        CloudErrorKind.UNKNOWN,
                        "Could not $actionLabel right now. Please try again."
                    )
            }
        }
        if (e is IOException) {
            Log.w(TAG, "Network IO error during $actionLabel")
            return CloudBackupResult.Error(
                CloudErrorKind.NETWORK,
                "Connection interrupted while trying to $actionLabel. Check your internet connection and try again."
            )
        }
        Log.e(TAG, "Unexpected error during $actionLabel", e)
        return CloudBackupResult.Error(
            CloudErrorKind.UNKNOWN,
            "Could not $actionLabel. Please try again."
        )
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}

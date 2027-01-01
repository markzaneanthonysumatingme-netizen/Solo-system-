package com.example.data.auth

import android.content.Context
import com.example.data.model.UserProfileEntity
import org.json.JSONObject
import java.io.File

/**
 * Isolated identity fields that belong to either Guest/Local Mode or a specific signed-in
 * Firebase Auth UID. Kept separate so entering Guest/Local Mode clears Google/Email identity
 * (photo, name, username, email) without deleting habits, tasks, stats, or the other profile.
 */
data class ProfileIdentitySnapshot(
    val name: String = DEFAULT_NAME,
    val username: String = "",
    val email: String = "",
    val avatarIndex: Int = 0,
    val customAvatarPath: String = ""
) {
    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("username", username)
        put("email", email)
        put("avatarIndex", avatarIndex)
        put("customAvatarPath", customAvatarPath)
    }.toString()

    fun applyTo(profile: UserProfileEntity, avatarExists: (String) -> Boolean = ::defaultAvatarExists): UserProfileEntity {
        val safeAvatarPath = if (customAvatarPath.isNotBlank() && avatarExists(customAvatarPath)) {
            customAvatarPath
        } else {
            ""
        }
        return profile.copy(
            name = name.ifBlank { DEFAULT_NAME },
            username = username,
            email = email,
            avatarIndex = avatarIndex.coerceIn(0, 7),
            customAvatarPath = safeAvatarPath
        )
    }

    companion object {
        const val DEFAULT_NAME = "User"

        fun fromProfile(profile: UserProfileEntity): ProfileIdentitySnapshot = ProfileIdentitySnapshot(
            name = profile.name,
            username = profile.username,
            email = profile.email,
            avatarIndex = profile.avatarIndex,
            customAvatarPath = profile.customAvatarPath
        )

        fun fromJson(raw: String?): ProfileIdentitySnapshot? {
            if (raw.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(raw)
                ProfileIdentitySnapshot(
                    name = obj.optString("name", DEFAULT_NAME),
                    username = obj.optString("username", ""),
                    email = obj.optString("email", ""),
                    avatarIndex = obj.optInt("avatarIndex", 0).coerceIn(0, 7),
                    customAvatarPath = obj.optString("customAvatarPath", "")
                )
            } catch (_: Exception) {
                null
            }
        }

        private fun defaultAvatarExists(path: String): Boolean = try {
            File(path).exists()
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Pure persistence helper keeping Guest/Local profile identity separate from per-UID
 * signed-in account profile identities. Does not alter Room schema or delete user data.
 */
class AccountProfileSeparationStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isGuestModeActive(): Boolean = prefs.getBoolean(KEY_GUEST_ACTIVE, false)

    fun setGuestModeActive(active: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_ACTIVE, active).apply()
    }

    fun saveGuestIdentity(snapshot: ProfileIdentitySnapshot) {
        prefs.edit().putString(KEY_GUEST_IDENTITY, snapshot.toJson()).apply()
    }

    fun loadGuestIdentity(): ProfileIdentitySnapshot =
        ProfileIdentitySnapshot.fromJson(prefs.getString(KEY_GUEST_IDENTITY, null))
            ?: ProfileIdentitySnapshot()

    fun saveAccountIdentity(uid: String, snapshot: ProfileIdentitySnapshot) {
        if (uid.isBlank()) return
        prefs.edit().putString("$KEY_ACCOUNT_PREFIX$uid", snapshot.toJson()).apply()
    }

    fun loadAccountIdentity(uid: String): ProfileIdentitySnapshot? {
        if (uid.isBlank()) return null
        return ProfileIdentitySnapshot.fromJson(prefs.getString("$KEY_ACCOUNT_PREFIX$uid", null))
    }

    fun clearAccountIdentity(uid: String) {
        if (uid.isBlank()) return
        prefs.edit().remove("$KEY_ACCOUNT_PREFIX$uid").apply()
    }

    /**
     * Switches active Room identity into Guest/Local Mode.
     * Snapshots the outgoing signed-in account's identity under [outgoingOwnerUid] (without
     * deleting its avatar file) and returns the clean/saved Guest identity to apply.
     */
    fun transitionToGuestIdentity(
        currentProfile: UserProfileEntity,
        outgoingOwnerUid: String
    ): ProfileIdentitySnapshot {
        val currentIdentity = ProfileIdentitySnapshot.fromProfile(currentProfile)
        if (!isGuestModeActive() && outgoingOwnerUid.isNotBlank()) {
            saveAccountIdentity(outgoingOwnerUid, currentIdentity)
        } else if (isGuestModeActive()) {
            saveGuestIdentity(currentIdentity)
        }
        setGuestModeActive(true)
        return loadGuestIdentity()
    }

    /**
     * Switches active Room identity from Guest/Local Mode (or signed-out state) into [incomingUid].
     * Saves the Guest identity separately so returning to Guest later restores it, and returns
     * the incoming account's identity (saved snapshot if present, or a clean default/account name).
     */
    fun transitionToAccountIdentity(
        currentProfile: UserProfileEntity,
        incomingAccount: GoogleAccountInfo,
        previousOwnerUid: String
    ): ProfileIdentitySnapshot? {
        val wasGuest = isGuestModeActive()
        val currentIdentity = ProfileIdentitySnapshot.fromProfile(currentProfile)
        if (wasGuest) {
            saveGuestIdentity(currentIdentity)
            setGuestModeActive(false)
            val saved = loadAccountIdentity(incomingAccount.uid)
            return saved ?: ProfileIdentitySnapshot(
                name = incomingAccount.displayName.ifBlank { ProfileIdentitySnapshot.DEFAULT_NAME },
                username = "",
                email = incomingAccount.email,
                avatarIndex = 0,
                customAvatarPath = ""
            )
        }
        if (previousOwnerUid.isNotBlank() && previousOwnerUid != incomingAccount.uid) {
            saveAccountIdentity(previousOwnerUid, currentIdentity)
            return loadAccountIdentity(incomingAccount.uid) ?: ProfileIdentitySnapshot(
                name = incomingAccount.displayName.ifBlank { ProfileIdentitySnapshot.DEFAULT_NAME },
                username = "",
                email = incomingAccount.email,
                avatarIndex = 0,
                customAvatarPath = ""
            )
        }
        return null
    }

    companion object {
        private const val PREFS_NAME = "system_profile_separation_prefs"
        private const val KEY_GUEST_ACTIVE = "guest_mode_active"
        private const val KEY_GUEST_IDENTITY = "guest_identity_json"
        private const val KEY_ACCOUNT_PREFIX = "account_identity_"
    }
}

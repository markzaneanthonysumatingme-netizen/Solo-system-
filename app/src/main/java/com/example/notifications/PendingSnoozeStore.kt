package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import com.example.data.auth.AccountWorkspaceStore
import org.json.JSONObject

data class PendingSnooze(
    val ownerScope: String,
    val alarmId: Long,
    val kind: String,
    val triggerAtMs: Long,
    val label: String,
    val soundType: String,
    val vibrate: Boolean,
    val volume: Float,
    val snoozeMins: Int,
    val customSoundUri: String = "",
    val soundId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Persists active snoozed alarms in private SharedPreferences using synchronous commits
 * so snoozes survive process death and device reboots without requiring a Room schema change.
 *
 * Entries are keyed by `(ownerScope, kind, alarmId)` so different accounts and alarm types
 * (`CUSTOM` vs `SLEEP_WAKE`) never overwrite each other in storage.
 */
object PendingSnoozeStore {

    const val PREFS_NAME = "system_pending_snoozes_prefs"

    private val lock = Any()

    fun resolveActiveScope(context: Context): String =
        AccountWorkspaceStore(context.applicationContext).getActiveScopeOrNull()
            ?: AccountWorkspaceStore.SCOPE_GUEST

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun key(ownerScope: String, alarmId: Long, kind: String): String =
        "$ownerScope|$kind|$alarmId"

    fun save(context: Context, entry: PendingSnooze): Boolean = synchronized(lock) {
        val json = JSONObject().apply {
            put("ownerScope", entry.ownerScope)
            put("alarmId", entry.alarmId)
            put("kind", entry.kind)
            put("triggerAtMs", entry.triggerAtMs)
            put("label", entry.label)
            put("soundType", entry.soundType)
            put("vibrate", entry.vibrate)
            put("volume", entry.volume.toDouble())
            put("snoozeMins", entry.snoozeMins)
            put("customSoundUri", entry.customSoundUri)
            put("soundId", entry.soundId)
            put("createdAtMs", entry.createdAtMs)
        }
        prefs(context).edit()
            .putString(key(entry.ownerScope, entry.alarmId, entry.kind), json.toString())
            .commit()
    }

    fun get(context: Context, ownerScope: String, alarmId: Long, kind: String): PendingSnooze? =
        synchronized(lock) {
            val sp = prefs(context)
            val storageKey = key(ownerScope, alarmId, kind)
            val raw = sp.getString(storageKey, null) ?: return null
            val parsed = parseEntry(raw)
            if (parsed == null) {
                sp.edit().remove(storageKey).commit()
            }
            parsed
        }

    fun getAllForScope(context: Context, ownerScope: String): List<PendingSnooze> =
        synchronized(lock) {
            val sp = prefs(context)
            val corruptKeys = mutableListOf<String>()
            val result = mutableListOf<PendingSnooze>()
            val prefix = "$ownerScope|"
            sp.all.forEach { (k, v) ->
                if (!k.startsWith(prefix)) return@forEach
                val raw = v as? String
                val parsed = raw?.let(::parseEntry)
                if (parsed == null || parsed.ownerScope != ownerScope) {
                    corruptKeys += k
                } else {
                    result += parsed
                }
            }
            if (corruptKeys.isNotEmpty()) {
                val editor = sp.edit()
                corruptKeys.forEach { editor.remove(it) }
                editor.commit()
            }
            result
        }

    fun getAll(context: Context): List<PendingSnooze> = synchronized(lock) {
        val sp = prefs(context)
        val corruptKeys = mutableListOf<String>()
        val result = mutableListOf<PendingSnooze>()
        sp.all.forEach { (k, v) ->
            val raw = v as? String
            val parsed = raw?.let(::parseEntry)
            if (parsed == null) {
                corruptKeys += k
            } else {
                result += parsed
            }
        }
        if (corruptKeys.isNotEmpty()) {
            val editor = sp.edit()
            corruptKeys.forEach { editor.remove(it) }
            editor.commit()
        }
        result
    }

    fun remove(context: Context, ownerScope: String, alarmId: Long, kind: String): Boolean =
        synchronized(lock) {
            val sp = prefs(context)
            val storageKey = key(ownerScope, alarmId, kind)
            if (!sp.contains(storageKey)) return false
            sp.edit().remove(storageKey).commit()
        }

    /**
     * Atomically removes and returns the saved snooze for `(ownerScope, alarmId, kind)`.
     * Returns `null` if it was already consumed or never existed, preventing duplicate rings
     * and repeated missed-alarm notifications.
     */
    fun consume(context: Context, ownerScope: String, alarmId: Long, kind: String): PendingSnooze? =
        synchronized(lock) {
            val sp = prefs(context)
            val storageKey = key(ownerScope, alarmId, kind)
            val raw = sp.getString(storageKey, null) ?: return null
            val removed = sp.edit().remove(storageKey).commit()
            if (!removed) return null
            parseEntry(raw)
        }

    fun clearScope(context: Context, ownerScope: String): Boolean = synchronized(lock) {
        val sp = prefs(context)
        val prefix = "$ownerScope|"
        val keysToRemove = sp.all.keys.filter { it.startsWith(prefix) }
        if (keysToRemove.isEmpty()) return true
        val editor = sp.edit()
        keysToRemove.forEach { editor.remove(it) }
        editor.commit()
    }

    fun clearAll(context: Context): Boolean = synchronized(lock) {
        prefs(context).edit().clear().commit()
    }

    private fun parseEntry(raw: String): PendingSnooze? = try {
        val obj = JSONObject(raw)
        val ownerScope = obj.optString("ownerScope", "").trim()
        val kind = obj.optString("kind", "").trim()
        val triggerAtMs = obj.optLong("triggerAtMs", 0L)
        if (ownerScope.isEmpty() || kind.isEmpty() || triggerAtMs <= 0L) {
            null
        } else {
            PendingSnooze(
                ownerScope = ownerScope,
                alarmId = obj.optLong("alarmId", 0L),
                kind = kind,
                triggerAtMs = triggerAtMs,
                label = obj.optString("label", "SYSTEM Alarm"),
                soundType = obj.optString("soundType", "SYSTEM_CHIME"),
                vibrate = obj.optBoolean("vibrate", true),
                volume = obj.optDouble("volume", 0.85).toFloat(),
                snoozeMins = obj.optInt("snoozeMins", 10).coerceIn(1, 60),
                customSoundUri = obj.optString("customSoundUri", ""),
                soundId = obj.optString("soundId", ""),
                createdAtMs = obj.optLong("createdAtMs", 0L)
            )
        }
    } catch (_: Throwable) {
        null
    }
}

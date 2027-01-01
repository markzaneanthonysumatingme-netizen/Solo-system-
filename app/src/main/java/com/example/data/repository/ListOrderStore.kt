package com.example.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent, account-scoped custom display order store for Habits and Tasks.
 *
 * Design guarantees:
 * - Habits and Tasks orders are stored under completely separate keys and never mixed.
 * - Each signed-in Firebase Auth UID (`uid_<uid>`) has its own independent order, completely
 *   separate from Guest/Local Mode (`guest`) and from any other account.
 * - Switching accounts or entering Guest/Local Mode never deletes or overwrites another scope's order.
 * - Survives app restarts and device reboots via MODE_PRIVATE SharedPreferences (no Room schema migration).
 * - Exports/imports compact JSON arrays so signed-in accounts sync ordering cleanly via existing
 *   Firestore `portableSettings` envelope without changing security rules or deleting existing data.
 */
class ListOrderStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var activeScopeKey: String = SCOPE_GUEST

    private val _habitsOrder = MutableStateFlow<List<Long>>(emptyList())
    val habitsOrder: StateFlow<List<Long>> = _habitsOrder.asStateFlow()

    private val _tasksOrder = MutableStateFlow<List<Long>>(emptyList())
    val tasksOrder: StateFlow<List<Long>> = _tasksOrder.asStateFlow()

    init {
        // Default initial scope is Guest until ViewModel activates a signed-in UID.
        reloadActiveScope()
    }

    fun currentScopeKey(): String = activeScopeKey

    /**
     * Switches the active ordering scope to the signed-in [uid], or to Guest/Local Mode if null/blank.
     * Never deletes or overwrites any other account's saved order.
     */
    fun activateScopeForAccount(uid: String?) {
        val nextScope = scopeKeyFor(uid)
        if (nextScope == activeScopeKey) return
        activeScopeKey = nextScope
        reloadActiveScope()
    }

    fun saveHabitsOrder(orderedIds: List<Long>) {
        val clean = orderedIds.filter { it > 0L }.distinct()
        saveOrderForScope(KEY_HABITS_PREFIX, activeScopeKey, clean)
        _habitsOrder.value = clean
    }

    fun saveTasksOrder(orderedIds: List<Long>) {
        val clean = orderedIds.filter { it > 0L }.distinct()
        saveOrderForScope(KEY_TASKS_PREFIX, activeScopeKey, clean)
        _tasksOrder.value = clean
    }

    fun loadHabitsOrderForUid(uid: String?): List<Long> =
        readOrderForScope(KEY_HABITS_PREFIX, scopeKeyFor(uid))

    fun loadTasksOrderForUid(uid: String?): List<Long> =
        readOrderForScope(KEY_TASKS_PREFIX, scopeKeyFor(uid))

    /**
     * Clears habit and task display ordering strictly for the currently active scope.
     * Never deletes or modifies any other account's saved order.
     */
    fun clearActiveScope() {
        prefs.edit()
            .remove("$KEY_HABITS_PREFIX$activeScopeKey")
            .remove("$KEY_TASKS_PREFIX$activeScopeKey")
            .apply()
        _habitsOrder.value = emptyList()
        _tasksOrder.value = emptyList()
    }

    /**
     * Reorders a single habit ID move inside the active scope's full order list,
     * preserving newly created items and ignoring deleted IDs.
     */
    fun moveHabit(currentHabitIds: List<Long>, draggedId: Long, targetId: Long) {
        if (draggedId == targetId) return
        val merged = mergeVisibleAndSaved(currentHabitIds, _habitsOrder.value)
        val updated = moveId(merged, draggedId, targetId)
        if (updated != _habitsOrder.value) {
            saveHabitsOrder(updated)
        }
    }

    /**
     * Reorders a single task ID move inside the active scope's full order list.
     * Tasks not currently visible (e.g., filtered out by Today/Upcoming/Completed) retain their
     * exact relative positions.
     */
    fun moveTask(allTaskIds: List<Long>, draggedId: Long, targetId: Long) {
        if (draggedId == targetId) return
        val merged = mergeVisibleAndSaved(allTaskIds, _tasksOrder.value)
        val updated = moveId(merged, draggedId, targetId)
        if (updated != _tasksOrder.value) {
            saveTasksOrder(updated)
        }
    }

    /**
     * Commits a final ordered list of visible IDs while preserving the relative order of any
     * non-visible IDs belonging to the same list type.
     */
    fun commitVisibleHabitsOrder(allHabitIds: List<Long>, visibleOrderedIds: List<Long>) {
        val currentFull = mergeVisibleAndSaved(allHabitIds, _habitsOrder.value)
        val updated = applyVisibleOrderSubset(currentFull, visibleOrderedIds)
        saveHabitsOrder(updated)
    }

    fun commitVisibleTasksOrder(allTaskIds: List<Long>, visibleOrderedIds: List<Long>) {
        val currentFull = mergeVisibleAndSaved(allTaskIds, _tasksOrder.value)
        val updated = applyVisibleOrderSubset(currentFull, visibleOrderedIds)
        saveTasksOrder(updated)
    }

    /**
     * Exports the ordering strictly for the requested signed-in account [uid] (or active scope).
     */
    fun exportPortableJson(uid: String?): JSONObject {
        val scope = scopeKeyFor(uid)
        val habits = readOrderForScope(KEY_HABITS_PREFIX, scope)
        val tasks = readOrderForScope(KEY_TASKS_PREFIX, scope)
        return JSONObject().apply {
            put(JSON_KEY_HABITS, JSONArray().apply { habits.forEach { put(it) } })
            put(JSON_KEY_TASKS, JSONArray().apply { tasks.forEach { put(it) } })
        }
    }

    /**
     * Applies remote ordering JSON strictly to the signed-in account [uid] scope.
     * Never modifies Guest/Local Mode or any other account's saved order.
     */
    fun applyPortableJson(uid: String?, obj: JSONObject) {
        val scope = scopeKeyFor(uid)
        val hasHabits = obj.has(JSON_KEY_HABITS)
        val hasTasks = obj.has(JSON_KEY_TASKS)
        if (hasHabits) {
            val habits = parseJsonLongArray(obj.optJSONArray(JSON_KEY_HABITS))
            saveOrderForScope(KEY_HABITS_PREFIX, scope, habits)
            if (scope == activeScopeKey) {
                _habitsOrder.value = habits
            }
        }
        if (hasTasks) {
            val tasks = parseJsonLongArray(obj.optJSONArray(JSON_KEY_TASKS))
            saveOrderForScope(KEY_TASKS_PREFIX, scope, tasks)
            if (scope == activeScopeKey) {
                _tasksOrder.value = tasks
            }
        }
    }

    private fun reloadActiveScope() {
        _habitsOrder.value = readOrderForScope(KEY_HABITS_PREFIX, activeScopeKey)
        _tasksOrder.value = readOrderForScope(KEY_TASKS_PREFIX, activeScopeKey)
    }

    private fun saveOrderForScope(prefix: String, scopeKey: String, ids: List<Long>) {
        val csv = ids.joinToString(",")
        prefs.edit().putString("$prefix$scopeKey", csv).apply()
    }

    private fun readOrderForScope(prefix: String, scopeKey: String): List<Long> {
        val raw = prefs.getString("$prefix$scopeKey", "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0L }
            .distinct()
    }

    companion object {
        private const val PREFS_NAME = "system_list_order_prefs"
        private const val KEY_HABITS_PREFIX = "habits_order_"
        private const val KEY_TASKS_PREFIX = "tasks_order_"
        const val SCOPE_GUEST = "guest"
        private const val JSON_KEY_HABITS = "habitOrder"
        private const val JSON_KEY_TASKS = "taskOrder"

        fun scopeKeyFor(uid: String?): String {
            val clean = uid?.trim().orEmpty()
            return if (clean.isBlank()) SCOPE_GUEST else "uid_$clean"
        }

        /**
         * Sorts [items] using [savedOrder] as primary order.
         * - Items present in [savedOrder] come first in that exact saved order.
         * - Newly created items not yet in [savedOrder] preserve their original relative order after them.
         * - Deleted IDs lingering in [savedOrder] are safely ignored.
         */
        fun <T> applyOrder(
            items: List<T>,
            savedOrder: List<Long>,
            idSelector: (T) -> Long
        ): List<T> {
            if (items.size <= 1 || savedOrder.isEmpty()) return items
            val rankMap = HashMap<Long, Int>(savedOrder.size)
            savedOrder.forEachIndexed { index, id ->
                if (id > 0L && !rankMap.containsKey(id)) {
                    rankMap[id] = index
                }
            }
            if (rankMap.isEmpty()) return items
            // List.sortedBy is guaranteed stable in Kotlin/JVM, so new items keep their original order.
            return items.sortedBy { item ->
                rankMap[idSelector(item)] ?: Int.MAX_VALUE
            }
        }

        /**
         * Builds a pruned full order containing only existing [currentIds], keeping saved positions
         * first and appending newly added IDs in their natural order.
         */
        fun mergeVisibleAndSaved(currentIds: List<Long>, savedOrder: List<Long>): List<Long> {
            val existing = currentIds.filter { it > 0L }.distinct()
            val existingSet = existing.toHashSet()
            val result = ArrayList<Long>(existing.size)
            val seen = HashSet<Long>(existing.size)
            for (id in savedOrder) {
                if (id in existingSet && seen.add(id)) {
                    result.add(id)
                }
            }
            for (id in existing) {
                if (seen.add(id)) {
                    result.add(id)
                }
            }
            return result
        }

        /**
         * Moves [draggedId] into the slot currently occupied by [targetId] inside [order].
         */
        fun moveId(order: List<Long>, draggedId: Long, targetId: Long): List<Long> {
            val fromIndex = order.indexOf(draggedId)
            val toIndex = order.indexOf(targetId)
            if (fromIndex == -1 || toIndex == -1 || fromIndex == toIndex) return order
            val mutable = order.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            return mutable
        }

        /**
         * Replaces only the positions of [visibleOrderedIds] inside [fullOrder],
         * leaving any hidden/filtered-out IDs anchored in their original relative slots.
         */
        fun applyVisibleOrderSubset(
            fullOrder: List<Long>,
            visibleOrderedIds: List<Long>
        ): List<Long> {
            val cleanVisible = visibleOrderedIds.filter { it > 0L }.distinct()
            if (cleanVisible.isEmpty()) return fullOrder
            val visibleSet = cleanVisible.toHashSet()
            val merged = mergeVisibleAndSaved(fullOrder + cleanVisible, fullOrder)
            val result = merged.toMutableList()
            var nextIdx = 0
            for (i in result.indices) {
                if (result[i] in visibleSet && nextIdx < cleanVisible.size) {
                    result[i] = cleanVisible[nextIdx++]
                }
            }
            return result
        }

        private fun parseJsonLongArray(arr: JSONArray?): List<Long> {
            if (arr == null) return emptyList()
            val list = ArrayList<Long>(arr.length())
            for (i in 0 until arr.length()) {
                val id = arr.optLong(i, 0L)
                if (id > 0L && !list.contains(id)) {
                    list.add(id)
                }
            }
            return list
        }
    }
}

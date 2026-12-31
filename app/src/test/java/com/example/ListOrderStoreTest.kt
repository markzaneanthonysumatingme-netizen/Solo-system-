package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.HabitEntity
import com.example.data.model.TaskEntity
import com.example.data.repository.ListOrderStore
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListOrderStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("system_list_order_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun habitsAndTasksOrders_persistAcrossRestartAndNeverMix() {
        val store = ListOrderStore(context)
        store.activateScopeForAccount(null)

        store.saveHabitsOrder(listOf(3L, 1L, 2L))
        store.saveTasksOrder(listOf(20L, 10L, 30L))

        // Simulate cold app restart / phone reboot with fresh store instance
        val reloaded = ListOrderStore(context)
        assertEquals(listOf(3L, 1L, 2L), reloaded.habitsOrder.value)
        assertEquals(listOf(20L, 10L, 30L), reloaded.tasksOrder.value)
    }

    @Test
    fun applyOrder_preservesDataAndHandlesNewAndDeletedItems() {
        val habits = listOf(
            HabitEntity(id = 1L, name = "Read", currentStreak = 5, longestStreak = 10, totalCompletions = 12),
            HabitEntity(id = 2L, name = "Run", currentStreak = 2, longestStreak = 7, totalCompletions = 8),
            HabitEntity(id = 3L, name = "Meditate", currentStreak = 9, longestStreak = 9, totalCompletions = 9),
            HabitEntity(id = 4L, name = "New Habit A"),
            HabitEntity(id = 5L, name = "New Habit B")
        )
        // Includes deleted ID 99L which should be ignored cleanly
        val savedOrder = listOf(3L, 99L, 1L, 2L)

        val ordered = ListOrderStore.applyOrder(habits, savedOrder) { it.id }
        assertEquals(listOf(3L, 1L, 2L, 4L, 5L), ordered.map { it.id })

        // Verify all fields remain completely intact
        val read = ordered.first { it.id == 1L }
        assertEquals("Read", read.name)
        assertEquals(5, read.currentStreak)
        assertEquals(10, read.longestStreak)
        assertEquals(12, read.totalCompletions)
    }

    @Test
    fun filteredTasksReorder_preservesHiddenTaskPositions() {
        val store = ListOrderStore(context)
        val allIds = listOf(10L, 20L, 30L, 40L, 50L)
        store.saveTasksOrder(allIds)

        // Only tasks 10, 30, 50 are visible under active filter (e.g., Today)
        // User drags 50 to the top among visible items -> [50, 10, 30]
        store.commitVisibleTasksOrder(allIds, listOf(50L, 10L, 30L))

        // Hidden tasks 20 and 40 stay anchored in their exact original relative slots
        assertEquals(listOf(50L, 20L, 10L, 40L, 30L), store.tasksOrder.value)

        // Confirm TaskEntity completion/priority fields stay preserved
        val tasks = listOf(
            TaskEntity(id = 10L, title = "A", isCompleted = true, priority = "HIGH"),
            TaskEntity(id = 20L, title = "B", isCompleted = false, priority = "LOW"),
            TaskEntity(id = 30L, title = "C", isCompleted = false, priority = "NORMAL"),
            TaskEntity(id = 40L, title = "D", isCompleted = false, priority = "HIGH"),
            TaskEntity(id = 50L, title = "E", isCompleted = true, priority = "NORMAL")
        )
        val orderedTasks = ListOrderStore.applyOrder(tasks, store.tasksOrder.value) { it.id }
        assertEquals(listOf(50L, 20L, 10L, 40L, 30L), orderedTasks.map { it.id })
        assertEquals(true, orderedTasks.first { it.id == 10L }.isCompleted)
        assertEquals("HIGH", orderedTasks.first { it.id == 10L }.priority)
    }

    @Test
    fun repeatedRearrangements_andDeletedIdPruning() {
        val store = ListOrderStore(context)
        store.saveHabitsOrder(listOf(1L, 2L, 3L, 4L))

        store.moveHabit(listOf(1L, 2L, 3L, 4L), draggedId = 4L, targetId = 1L)
        assertEquals(listOf(4L, 1L, 2L, 3L), store.habitsOrder.value)

        store.moveHabit(listOf(4L, 1L, 2L, 3L), draggedId = 1L, targetId = 3L)
        assertEquals(listOf(4L, 2L, 3L, 1L), store.habitsOrder.value)

        // Item 2 was deleted; commit remaining visible items -> 2 is pruned
        store.commitVisibleHabitsOrder(listOf(4L, 3L, 1L), listOf(3L, 1L, 4L))
        assertEquals(listOf(3L, 1L, 4L), store.habitsOrder.value)
    }

    @Test
    fun googleAccountsAndGuestMode_keepStrictlyIndependentOrdering() {
        val store = ListOrderStore(context)

        // Guest order
        store.activateScopeForAccount(null)
        store.saveHabitsOrder(listOf(1L, 2L, 3L))
        store.saveTasksOrder(listOf(100L, 200L))

        // Google Account A order
        store.activateScopeForAccount("uid_alice")
        assertEquals(emptyList<Long>(), store.habitsOrder.value)
        store.saveHabitsOrder(listOf(3L, 2L, 1L))
        store.saveTasksOrder(listOf(200L, 100L))

        // Google Account B order
        store.activateScopeForAccount("uid_bob")
        assertEquals(emptyList<Long>(), store.habitsOrder.value)
        store.saveHabitsOrder(listOf(2L, 3L, 1L))

        // Switch back to Guest -> untouched
        store.activateScopeForAccount(null)
        assertEquals(listOf(1L, 2L, 3L), store.habitsOrder.value)
        assertEquals(listOf(100L, 200L), store.tasksOrder.value)

        // Switch back to Alice -> untouched
        store.activateScopeForAccount("uid_alice")
        assertEquals(listOf(3L, 2L, 1L), store.habitsOrder.value)
        assertEquals(listOf(200L, 100L), store.tasksOrder.value)

        // Switch back to Bob -> untouched
        store.activateScopeForAccount("uid_bob")
        assertEquals(listOf(2L, 3L, 1L), store.habitsOrder.value)
        assertEquals(emptyList<Long>(), store.tasksOrder.value)
    }

    @Test
    fun portableJsonSync_roundTripsPerAccountWithoutOverwritingGuestOrOtherAccount() {
        val store = ListOrderStore(context)

        // Configure Guest and Bob locally
        store.activateScopeForAccount(null)
        store.saveHabitsOrder(listOf(1L, 2L))
        store.saveTasksOrder(listOf(10L, 20L))

        store.activateScopeForAccount("uid_bob")
        store.saveHabitsOrder(listOf(9L, 8L))

        // Alice syncs her order from cloud
        store.activateScopeForAccount("uid_alice")
        store.saveHabitsOrder(listOf(5L, 4L, 3L))
        store.saveTasksOrder(listOf(30L, 20L, 10L))
        val exported = store.exportPortableJson("uid_alice")

        // Apply exported JSON onto a fresh store instance simulating another device signed into Alice
        context.getSharedPreferences("system_list_order_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        val device2 = ListOrderStore(context)
        device2.activateScopeForAccount(null)
        device2.saveHabitsOrder(listOf(1L, 2L))
        device2.activateScopeForAccount("uid_alice")
        device2.applyPortableJson("uid_alice", exported)

        assertEquals(listOf(5L, 4L, 3L), device2.habitsOrder.value)
        assertEquals(listOf(30L, 20L, 10L), device2.tasksOrder.value)

        // Guest order on device 2 remains completely untouched
        device2.activateScopeForAccount(null)
        assertEquals(listOf(1L, 2L), device2.habitsOrder.value)

        // Applying Alice's JSON while Bob is active only writes to Alice's scope
        device2.activateScopeForAccount("uid_bob")
        device2.saveHabitsOrder(listOf(9L, 8L))
        device2.applyPortableJson("uid_alice", exported)
        assertEquals(listOf(9L, 8L), device2.habitsOrder.value)
    }
}

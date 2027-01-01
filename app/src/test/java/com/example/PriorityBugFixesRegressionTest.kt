package com.example

import android.app.AlarmManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.XmlResourceParser
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AccountProfileSeparationStore
import com.example.data.auth.ProfileIdentitySnapshot
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.SleepScheduleEntity
import com.example.data.model.TaskEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.ListOrderStore
import com.example.data.repository.System4Repository
import com.example.notifications.AlarmActionReceiver
import com.example.notifications.AlarmForegroundService
import com.example.notifications.SleepActionReceiver
import com.example.notifications.SystemAlarmScheduler
import com.example.widget.SystemWidgetUpdater
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PriorityBugFixesRegressionTest {

    private lateinit var context: Context
    private lateinit var db: SoloSystemDatabase
    private lateinit var repository: System4Repository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("system_list_order_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("system_profile_separation_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = System4Repository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ---- Priority 2: Android Auto Backup & Device Transfer Rules ----

    @Test
    fun backupRules_andDataExtractionRules_excludeAllSensitiveStores() {
        val expectedExclusions = setOf(
            "file" to "account_workspaces",
            "file" to "imported_sounds",
            "file" to "avatars",
            "database" to "solo_system_db",
            "database" to "solo_system_db-wal",
            "database" to "solo_system_db-shm",
            "sharedpref" to "system_account_workspace_prefs.xml",
            "sharedpref" to "system_profile_separation_prefs.xml",
            "sharedpref" to "system_cloud_sync_prefs.xml",
            "sharedpref" to "system_list_order_prefs.xml",
            "sharedpref" to "system_sleep_dnd_prefs.xml",
            "sharedpref" to "system_widget_snapshot.xml"
        )

        val legacyExclusions = parseExcludesForSection(R.xml.backup_rules, sectionTag = "full-backup-content")
        assertTrue(
            "Legacy backup_rules.xml missing exclusions: ${expectedExclusions - legacyExclusions}",
            legacyExclusions.containsAll(expectedExclusions)
        )

        val cloudExclusions = parseExcludesForSection(R.xml.data_extraction_rules, sectionTag = "cloud-backup")
        assertTrue(
            "Android 12+ cloud-backup missing exclusions: ${expectedExclusions - cloudExclusions}",
            cloudExclusions.containsAll(expectedExclusions)
        )

        val transferExclusions = parseExcludesForSection(R.xml.data_extraction_rules, sectionTag = "device-transfer")
        assertTrue(
            "Android 12+ device-transfer missing exclusions: ${expectedExclusions - transferExclusions}",
            transferExclusions.containsAll(expectedExclusions)
        )
    }

    private fun parseExcludesForSection(xmlResId: Int, sectionTag: String): Set<Pair<String, String>> {
        val found = mutableSetOf<Pair<String, String>>()
        val parser: XmlResourceParser = context.resources.getXml(xmlResId)
        parser.use {
            var inside = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == sectionTag) {
                            inside = true
                        } else if (inside && parser.name == "exclude") {
                            val domain = parser.getAttributeValue(null, "domain").orEmpty()
                            val path = parser.getAttributeValue(null, "path").orEmpty()
                            if (domain.isNotBlank() && path.isNotBlank()) {
                                found.add(domain to path)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == sectionTag) inside = false
                    }
                }
                event = parser.next()
            }
        }
        return found
    }

    // ---- Priority 3: Alarm Service Reliability & Snooze Sound Preservation ----

    @Test
    fun alarmForegroundService_nullIntent_returnsStartNotSticky_andStopsWithoutNotification() {
        val service = Robolectric.buildService(AlarmForegroundService::class.java).create().get()
        val result = service.onStartCommand(null, 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        assertTrue("Null-intent restart must stop service cleanly", Shadows.shadowOf(service).isStoppedBySelf)
        assertNull("Null-intent restart must not start foreground alarm", Shadows.shadowOf(service).lastForegroundNotification)
    }

    @Test
    fun alarmForegroundService_startAction_returnsStartNotSticky() {
        val service = Robolectric.buildService(AlarmForegroundService::class.java).create().get()
        val startIntent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START
            putExtra(AlarmForegroundService.EXTRA_ALARM_ID, 42L)
            putExtra(AlarmForegroundService.EXTRA_LABEL, "Morning Alarm")
            putExtra(AlarmForegroundService.EXTRA_VIBRATE, false)
        }

        val result = service.onStartCommand(startIntent, 0, 7)

        assertEquals(Service.START_NOT_STICKY, result)
        assertNotNull(Shadows.shadowOf(service).lastForegroundNotification)
        service.onDestroy()
    }

    @Test
    fun alarmForegroundService_sleepWakeStop_awaitsCleanupBeforeStopping() {
        val originalCleanup = AlarmForegroundService.sleepWakeCleanup
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        var cleanupCompleted = false
        AlarmForegroundService.sleepWakeCleanup = {
            started.complete(Unit)
            gate.await()
            cleanupCompleted = true
        }
        try {
            val service = Robolectric.buildService(AlarmForegroundService::class.java).create().get()
            val stopIntent = Intent(context, AlarmForegroundService::class.java).apply {
                action = AlarmForegroundService.ACTION_STOP
                putExtra(AlarmForegroundService.EXTRA_KIND, AlarmForegroundService.KIND_SLEEP_WAKE)
                putExtra(AlarmForegroundService.EXTRA_SCHEDULE_ID, 3L)
            }

            val result = service.onStartCommand(stopIntent, 0, 9)
            assertEquals(Service.START_NOT_STICKY, result)

            // Wait for background IO coroutine to enter cleanup.
            val startDeadline = System.currentTimeMillis() + 2_000L
            while (!started.isCompleted && System.currentTimeMillis() < startDeadline) {
                Thread.sleep(10L)
            }
            assertTrue("Cleanup coroutine must start on serviceScope", started.isCompleted)
            assertFalse("Service must NOT stop before sleep-wake cleanup completes", Shadows.shadowOf(service).isStoppedBySelf)

            // Release cleanup and verify service stops afterward.
            gate.complete(Unit)
            val stopDeadline = System.currentTimeMillis() + 2_000L
            while (!Shadows.shadowOf(service).isStoppedBySelf && System.currentTimeMillis() < stopDeadline) {
                ShadowLooper.idleMainLooper()
                Thread.sleep(10L)
            }
            assertTrue("Sleep-wake cleanup must finish before stop", cleanupCompleted)
            assertTrue("Service must stop after cleanup completes", Shadows.shadowOf(service).isStoppedBySelf)
            service.onDestroy()
        } finally {
            AlarmForegroundService.sleepWakeCleanup = originalCleanup
        }
    }

    @Test
    fun scheduleSnoozeAlarm_preservesCustomSoundUriAndSoundId_forCustomAndSleepWake() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = Shadows.shadowOf(am)

        SystemAlarmScheduler.scheduleSnoozeAlarm(
            context = context,
            alarmId = 15L,
            label = "Custom Tone Alarm",
            soundType = "SYSTEM_CHIME",
            vibrate = true,
            volume = 0.7f,
            snoozeMins = 5,
            kind = AlarmForegroundService.KIND_CUSTOM,
            customSoundUri = "content://media/audio/123",
            soundId = "imported:custom_1"
        )
        val customScheduled = shadowAm.scheduledAlarms.last()
        val customIntent = Shadows.shadowOf(customScheduled.operation).savedIntent
        assertEquals("content://media/audio/123", customIntent.getStringExtra(AlarmActionReceiver.EXTRA_CUSTOM_SOUND_URI))
        assertEquals("imported:custom_1", customIntent.getStringExtra(AlarmActionReceiver.EXTRA_SOUND_ID))

        SystemAlarmScheduler.scheduleSnoozeAlarm(
            context = context,
            alarmId = 22L,
            label = "Sleep Wake Alarm",
            soundType = "RISE_TONE",
            vibrate = false,
            volume = 0.8f,
            snoozeMins = 10,
            kind = AlarmForegroundService.KIND_SLEEP_WAKE,
            customSoundUri = "content://media/audio/999",
            soundId = "imported:sleep_2"
        )
        val sleepScheduled = shadowAm.scheduledAlarms.last()
        val sleepIntent = Shadows.shadowOf(sleepScheduled.operation).savedIntent
        assertEquals("content://media/audio/999", sleepIntent.getStringExtra(SleepActionReceiver.EXTRA_CUSTOM_SOUND_URI))
        assertEquals("imported:sleep_2", sleepIntent.getStringExtra(SleepActionReceiver.EXTRA_SOUND_ID))
    }

    // ---- Priority 4: Reset All Local Data ----

    @Test
    fun resetAllPersonalData_clearsProfilePasscodeAndDisablesNotificationReminders() = runTest {
        repository.ensureInitialized()
        db.habitDao().insert(HabitEntity(name = "Morning Run"))
        db.taskDao().insert(TaskEntity(title = "Buy Milk"))
        db.alarmDao().insert(AlarmEntity(hour = 7, minute = 0, label = "Wake"))
        db.userProfileDao().upsert(
            UserProfileEntity(
                name = "Alice",
                username = "alice",
                email = "alice@example.com",
                passcodeHash = "hash123",
                passcodeSalt = "salt123",
                passcodeEnabled = true,
                isSessionLocked = true,
                customAvatarPath = "/fake/avatar.jpg",
                streakDays = 14,
                bestStreakDays = 30,
                totalFocusMinutes = 240,
                preferredCurrencyCode = "USD",
                notifDailyEnabled = true,
                notifFocusEnabled = true,
                notifDeadlineEnabled = true,
                notifResetEnabled = true,
                notifStreakEnabled = true
            )
        )

        repository.resetAllPersonalData()

        assertTrue(db.habitDao().getAllOnce().isEmpty())
        assertTrue(db.taskDao().getAllOnce().isEmpty())
        assertTrue(db.alarmDao().getAllOnce().isEmpty())
        val profile = db.userProfileDao().getProfileOnce()!!
        assertEquals("User", profile.name)
        assertEquals("", profile.username)
        assertEquals("", profile.email)
        assertEquals("", profile.passcodeHash)
        assertEquals("", profile.passcodeSalt)
        assertFalse(profile.passcodeEnabled)
        assertFalse(profile.isSessionLocked)
        assertEquals("", profile.customAvatarPath)
        assertEquals(0, profile.streakDays)
        assertEquals(0, profile.bestStreakDays)
        assertEquals(0, profile.totalFocusMinutes)
        assertEquals("PHP", profile.preferredCurrencyCode)
        assertFalse(profile.notifDailyEnabled)
        assertFalse(profile.notifFocusEnabled)
        assertFalse(profile.notifDeadlineEnabled)
        assertFalse(profile.notifResetEnabled)
        assertFalse(profile.notifStreakEnabled)
        assertTrue("Default wallet should be re-seeded", db.walletDao().getAllOnce().isNotEmpty())
        assertTrue("Default wallet categories should be re-seeded", db.walletCategoryDao().getAllOnce().isNotEmpty())
    }

    @Test
    fun scopedResetHelpers_doNotEraseOtherAccountsOrderOrIdentity() {
        val orderStore = ListOrderStore(context)
        orderStore.activateScopeForAccount(null)
        orderStore.saveHabitsOrder(listOf(100L))
        orderStore.activateScopeForAccount("uid_bob")
        orderStore.saveHabitsOrder(listOf(200L))
        orderStore.activateScopeForAccount("uid_alice")
        orderStore.saveHabitsOrder(listOf(300L, 301L))
        orderStore.saveTasksOrder(listOf(400L))

        orderStore.clearActiveScope()

        assertTrue(orderStore.habitsOrder.value.isEmpty())
        assertTrue(orderStore.tasksOrder.value.isEmpty())
        assertEquals(listOf(200L), orderStore.loadHabitsOrderForUid("uid_bob"))
        assertEquals(listOf(100L), orderStore.loadHabitsOrderForUid(null))

        val separationStore = AccountProfileSeparationStore(context)
        separationStore.saveAccountIdentity("uid_alice", ProfileIdentitySnapshot(name = "Alice"))
        separationStore.saveAccountIdentity("uid_bob", ProfileIdentitySnapshot(name = "Bob"))
        separationStore.saveGuestIdentity(ProfileIdentitySnapshot(name = "Local Guest"))

        separationStore.clearAccountIdentity("uid_alice")

        assertNull(separationStore.loadAccountIdentity("uid_alice"))
        assertEquals("Bob", separationStore.loadAccountIdentity("uid_bob")?.name)
        assertEquals("Local Guest", separationStore.loadGuestIdentity().name)
    }

    @Test
    fun cancelAllAlarmsAndReminders_cancelsCustomSleepSnoozeAndSystemAlarms() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = Shadows.shadowOf(am)
        val futureMs = System.currentTimeMillis() + 3_600_000L

        val alarm = AlarmEntity(id = 7L, hour = 7, minute = 30, label = "Alarm", isEnabled = true, oneTimeEpochMs = futureMs)
        val schedule = SleepScheduleEntity(id = 3L, label = "Night", isEnabled = true)

        SystemAlarmScheduler.scheduleAll(context, UserProfileEntity(notifDailyEnabled = true, notifFocusEnabled = true))
        SystemAlarmScheduler.scheduleCustomAlarm(context, alarm)
        SystemAlarmScheduler.scheduleSleepSchedule(context, schedule)
        SystemAlarmScheduler.scheduleSnoozeAlarm(context, alarm.id, alarm.label, alarm.soundType, true, 0.8f, 10, AlarmForegroundService.KIND_CUSTOM)
        assertTrue(shadowAm.scheduledAlarms.isNotEmpty())

        SystemAlarmScheduler.cancelAllAlarmsAndReminders(context, listOf(alarm), listOf(schedule))
        assertTrue("All scheduled alarms and reminders must be cancelled", shadowAm.scheduledAlarms.isEmpty())
    }

    // ---- Priority 5: Widget Data Accuracy ----

    @Test
    fun computeWidgetSnapshot_readsAuthoritativeRoomDataWithoutActiveFlowSubscribers() = runTest {
        val today = 20_500L
        db.userProfileDao().upsert(UserProfileEntity(name = "Alex", streakDays = 5))
        db.taskDao().insert(TaskEntity(title = "Today Done", dueEpochDay = today, isCompleted = true))
        db.taskDao().insert(TaskEntity(title = "Today Open", dueEpochDay = 0L, isCompleted = false))
        db.taskDao().insert(TaskEntity(title = "Archived", dueEpochDay = today, isArchived = true, isCompleted = true))
        val h1 = db.habitDao().insert(HabitEntity(name = "Hydrate", isPaused = false))
        db.habitDao().insert(HabitEntity(name = "Stretch", isPaused = false))
        db.habitDao().insert(HabitEntity(name = "Paused", isPaused = true))
        db.habitLogDao().insert(HabitLogEntity(habitId = h1, epochDay = today))

        val snapshot = SystemWidgetUpdater.computeSnapshot(repository, todayEpochDay = today)

        assertNotNull(snapshot)
        assertEquals("Alex", snapshot!!.displayName)
        assertEquals("1/2 tasks", snapshot.tasksSummary)
        assertEquals("1/2 habits", snapshot.habitsSummary)
        assertEquals(50, snapshot.completionPercent)
        assertEquals(5, snapshot.streakDays)
    }

    @Test
    fun computeWidgetSnapshot_returnsNullWhenProfileMissing() = runTest {
        val snapshot = SystemWidgetUpdater.computeSnapshot(repository, todayEpochDay = 20_500L)
        assertNull(snapshot)
    }
}

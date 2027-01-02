package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.SoloSystemDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = SoloSystemDatabase.getInstance(context)
                db.userProfileDao().getProfileOnce()?.let { profile ->
                    SystemAlarmScheduler.scheduleAll(context, profile)
                }
                db.alarmDao().getAllOnce().filter { it.isEnabled }.forEach { alarm ->
                    SystemAlarmScheduler.scheduleCustomAlarm(context, alarm)
                }
                db.sleepScheduleDao().getAllOnce().filter { it.isEnabled }.forEach { schedule ->
                    SystemAlarmScheduler.scheduleSleepSchedule(context, schedule)
                }
                SystemAlarmScheduler.restorePendingSnoozes(context, db)
            } catch (_: Throwable) {
            } finally {
                pendingResult?.finish()
            }
        }
    }
}

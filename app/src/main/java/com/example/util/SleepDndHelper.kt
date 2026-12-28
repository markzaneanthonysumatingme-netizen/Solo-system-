package com.example.util

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.example.notifications.NotificationHelper
import com.example.notifications.SystemAlarmScheduler

/**
 * Handles Android-compliant Sleep Mode distraction reduction:
 * - Real Do Not Disturb (DND) toggling when user grants Notification Policy Access
 * - Restoring previous interruption filter when Sleep Mode ends
 * - Readiness checks for Notifications, Exact Alarms, Full-Screen Intents, and Battery Optimization
 * - Safe Settings intents (including Digital Wellbeing / Bedtime Mode shortcut)
 */
object SleepDndHelper {

    private const val PREFS_NAME = "system_sleep_dnd_prefs"
    private const val KEY_PREV_FILTER = "prev_interruption_filter"
    private const val KEY_APPLIED_BY_SYSTEM = "applied_by_system"

    fun hasDndPermission(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent()
        } else {
            true
        }
    }

    data class ReadinessStatus(
        val notificationsGranted: Boolean,
        val exactAlarmsAllowed: Boolean,
        val batteryUnrestricted: Boolean,
        val fullScreenIntentAllowed: Boolean,
        val dndAccessGranted: Boolean
    )

    fun checkReadiness(context: Context): ReadinessStatus = ReadinessStatus(
        notificationsGranted = NotificationHelper.hasNotificationPermission(context),
        exactAlarmsAllowed = SystemAlarmScheduler.canScheduleExactAlarms(context),
        batteryUnrestricted = isIgnoringBatteryOptimizations(context),
        fullScreenIntentAllowed = canUseFullScreenIntent(context),
        dndAccessGranted = hasDndPermission(context)
    )

    /**
     * Enables Alarms-Only Do Not Disturb while keeping alarms audible.
     * Saves the previous filter so it can be cleanly restored on wake-up or exit.
     */
    fun enableSleepDnd(context: Context): Boolean {
        if (!hasDndPermission(context)) return false
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KEY_APPLIED_BY_SYSTEM, false)) {
                prefs.edit()
                    .putInt(KEY_PREV_FILTER, nm.currentInterruptionFilter)
                    .putBoolean(KEY_APPLIED_BY_SYSTEM, true)
                    .apply()
            }
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun restorePreviousDnd(context: Context) {
        if (!hasDndPermission(context)) return
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KEY_APPLIED_BY_SYSTEM, false)) return
            val prev = prefs.getInt(KEY_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.setInterruptionFilter(prev)
            prefs.edit().putBoolean(KEY_APPLIED_BY_SYSTEM, false).apply()
        } catch (_: SecurityException) {}
    }

    fun isDndAppliedBySystem(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_APPLIED_BY_SYSTEM, false)
    }

    fun openDndSettings(context: Context) {
        safeStart(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            safeStart(
                context,
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        } else {
            openAppSettings(context)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        safeStart(
            context,
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        )
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            safeStart(
                context,
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        } else {
            openAppSettings(context)
        }
    }

    fun openNotificationSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            safeStart(context, intent)
        } else {
            openAppSettings(context)
        }
    }

    fun openDigitalWellbeing(context: Context) {
        val pm = context.packageManager
        val candidates = listOf(
            "com.google.android.apps.wellbeing",
            "com.transsion.phonemaster"
        )
        for (pkg in candidates) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                safeStart(context, launch)
                return
            }
        }
        safeStart(context, Intent(Settings.ACTION_SETTINGS))
    }

    fun openAppSettings(context: Context) {
        safeStart(
            context,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }

    private fun safeStart(context: Context, intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {}
        }
    }
}

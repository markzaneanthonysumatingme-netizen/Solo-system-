package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

import com.example.data.repository.System4Repository
import com.example.util.DateTimeUtils

data class WidgetSnapshotData(
    val displayName: String,
    val tasksSummary: String,
    val habitsSummary: String,
    val completionPercent: Int,
    val streakDays: Int
)

object SystemWidgetUpdater {
    private const val PREFS = "system_widget_snapshot"

    /**
     * Reads authoritative current data directly from Room one-shot queries so background
     * widget refreshes never overwrite valid snapshots with empty defaults from inactive
     * WhileSubscribed StateFlows.
     */
    suspend fun computeSnapshot(
        repository: System4Repository,
        todayEpochDay: Long = DateTimeUtils.localEpochDay()
    ): WidgetSnapshotData? {
        val profile = repository.getProfileOnce() ?: return null
        val allTasks = repository.db.taskDao().getAllOnce()
        val allHabits = repository.db.habitDao().getAllOnce()
        val allHabitLogs = repository.db.habitLogDao().getAllOnce()

        val todayTasks = allTasks.filter { !it.isArchived && (it.dueEpochDay == todayEpochDay || it.dueEpochDay == 0L) }
        val tasksDone = todayTasks.count { it.isCompleted }
        val activeHabits = allHabits.filter { !it.isPaused }
        val logToday = allHabitLogs.filter { it.epochDay == todayEpochDay }.map { it.habitId }.toSet()
        val habitsDone = activeHabits.count { logToday.contains(it.id) }
        val total = todayTasks.size + activeHabits.size
        val done = tasksDone + habitsDone
        val pct = if (total > 0) ((done.toFloat() / total) * 100f).toInt().coerceIn(0, 100) else 0

        return WidgetSnapshotData(
            displayName = profile.name,
            tasksSummary = "$tasksDone/${todayTasks.size} tasks",
            habitsSummary = "$habitsDone/${activeHabits.size} habits",
            completionPercent = pct,
            streakDays = profile.streakDays
        )
    }

    fun saveAndRefresh(
        context: Context,
        displayName: String,
        tasksSummary: String,
        habitsSummary: String,
        completionPercent: Int,
        streakDays: Int
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("display_name", displayName)
            .putString("tasks_summary", tasksSummary)
            .putString("habits_summary", habitsSummary)
            .putInt("completion_pct", completionPercent.coerceIn(0, 100))
            .putInt("streak", streakDays)
            .apply()

        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, SystemWidgetProvider::class.java))
        if (ids.isNotEmpty()) {
            val intent = Intent(context, SystemWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }

    internal fun buildViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val views = RemoteViews(context.packageName, R.layout.widget_system_status)
        val name = prefs.getString("display_name", "User") ?: "User"
        val pct = prefs.getInt("completion_pct", 0)
        val streak = prefs.getInt("streak", 0)
        val tasksSummary = prefs.getString("tasks_summary", "0 tasks today") ?: "0 tasks today"
        val habitsSummary = prefs.getString("habits_summary", "0 habits today") ?: "0 habits today"

        views.setTextViewText(R.id.widget_title, "SYSTEM")
        views.setTextViewText(R.id.widget_user, name)
        views.setTextViewText(R.id.widget_progress_text, "$pct% completed today")
        views.setProgressBar(R.id.widget_progress_bar, 100, pct, false)
        views.setTextViewText(R.id.widget_streak, "${streak}d streak")
        views.setTextViewText(R.id.widget_tasks, tasksSummary)
        views.setTextViewText(R.id.widget_habits, habitsSummary)

        val openIntent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        return views
    }
}

class SystemWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = SystemWidgetUpdater.buildViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }
}

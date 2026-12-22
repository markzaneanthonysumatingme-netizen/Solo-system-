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

object SystemWidgetUpdater {
    private const val PREFS = "system_widget_snapshot"

    fun saveAndRefresh(
        context: Context,
        playerName: String,
        level: Int,
        rankText: String,
        expText: String,
        expPercent: Int,
        streakDays: Int,
        questsText: String,
        habitsText: String
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("player_name", playerName)
            .putInt("level", level)
            .putString("rank_text", rankText)
            .putString("exp_text", expText)
            .putInt("exp_percent", expPercent.coerceIn(0, 100))
            .putInt("streak", streakDays)
            .putString("quests_text", questsText)
            .putString("habits_text", habitsText)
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
        val name = prefs.getString("player_name", "Player One") ?: "Player One"
        val level = prefs.getInt("level", 1)
        val rank = prefs.getString("rank_text", "E-Rank") ?: "E-Rank"
        val expText = prefs.getString("exp_text", "0 / 150 EXP") ?: "0 / 150 EXP"
        val expPct = prefs.getInt("exp_percent", 0)
        val streak = prefs.getInt("streak", 0)
        val questsText = prefs.getString("quests_text", "0 active quests") ?: "0 active quests"
        val habitsText = prefs.getString("habits_text", "0 habits today") ?: "0 habits today"

        views.setTextViewText(R.id.widget_title, "SYSTEM · $rank")
        views.setTextViewText(R.id.widget_player, "$name · LV $level")
        views.setTextViewText(R.id.widget_exp, expText)
        views.setProgressBar(R.id.widget_exp_bar, 100, expPct, false)
        views.setTextViewText(R.id.widget_streak, "${streak}d streak")
        views.setTextViewText(R.id.widget_quests, questsText)
        views.setTextViewText(R.id.widget_habits, habitsText)

        val openIntent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        return views
    }
}

class SystemWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = SystemWidgetUpdater.buildViews(context)
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

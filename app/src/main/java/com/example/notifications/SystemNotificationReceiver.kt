package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SystemNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(EXTRA_TYPE) ?: return
        NotificationHelper.sendByType(context, type)
    }

    companion object {
        const val EXTRA_TYPE = "extra_notification_type"
    }
}

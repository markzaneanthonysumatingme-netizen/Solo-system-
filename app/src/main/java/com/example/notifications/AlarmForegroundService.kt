package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmTone
import com.example.data.repository.System4Repository
import com.example.ui.AlarmRingingActivity
import com.example.util.SleepDndHelper
import com.example.util.SoundManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reliable foreground service for looping alarm playback, vibration, wake lock,
 * and full-screen lock-screen alarm UI.
 */
class AlarmForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private var autoStopJob: Job? = null
    private var sleepCleanupJob: Job? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Guard against null-intent OS restarts or blank actions so phantom alarms never fire.
        val action = intent?.action?.takeIf { it.isNotBlank() } ?: run {
            stopAlarmMedia()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, 0L)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "SYSTEM Alarm"
        val soundType = intent.getStringExtra(EXTRA_SOUND_TYPE) ?: AlarmTone.SYSTEM_CHIME.id
        val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
        val volume = intent.getFloatExtra(EXTRA_VOLUME, 0.85f)
        val snoozeMins = intent.getIntExtra(EXTRA_SNOOZE_MINS, 10).coerceIn(1, 60)
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_CUSTOM
        val customSoundUri = intent.getStringExtra(EXTRA_CUSTOM_SOUND_URI).orEmpty()
        val soundId = intent.getStringExtra(EXTRA_SOUND_ID).orEmpty()

        when (action) {
            ACTION_STOP -> {
                stopAlarmMedia()
                SystemAlarmScheduler.cancelSnoozeAlarm(
                    context = applicationContext,
                    alarmId = if (kind == KIND_SLEEP_WAKE) scheduleId else alarmId,
                    kind = kind
                )
                sendBroadcast(Intent(ACTION_RINGING_DISMISSED).setPackage(packageName))
                if (kind == KIND_SLEEP_WAKE) {
                    sleepCleanupJob?.cancel()
                    sleepCleanupJob = serviceScope.launch {
                        try {
                            withTimeoutOrNull(SLEEP_CLEANUP_TIMEOUT_MS) {
                                sleepWakeCleanup(applicationContext)
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            // Ensure service still terminates cleanly even if DND/DB cleanup fails.
                        } finally {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf(startId)
                        }
                    }
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                stopAlarmMedia()
                SystemAlarmScheduler.scheduleSnoozeAlarm(
                    context = applicationContext,
                    alarmId = if (kind == KIND_SLEEP_WAKE) scheduleId else alarmId,
                    label = label,
                    soundType = soundType,
                    vibrate = vibrate,
                    volume = volume,
                    snoozeMins = snoozeMins,
                    kind = kind,
                    customSoundUri = customSoundUri,
                    soundId = soundId
                )
                sendBroadcast(Intent(ACTION_RINGING_DISMISSED).setPackage(packageName))
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                ensureRingingChannel(this)
                val notif = buildRingingNotification(
                    alarmId = alarmId,
                    scheduleId = scheduleId,
                    label = label,
                    soundType = soundType,
                    vibrate = vibrate,
                    volume = volume,
                    snoozeMins = snoozeMins,
                    kind = kind,
                    customSoundUri = customSoundUri,
                    soundId = soundId
                )
                startForeground(RINGING_NOTIF_ID, notif)
                acquireWakeLock()
                startAlarmMedia(AlarmTone.fromId(soundType), volume, vibrate, customSoundUri, soundId)

                // Safety auto-stop after 10 minutes so alarm never loops forever
                autoStopJob?.cancel()
                autoStopJob = serviceScope.launch {
                    delay(10 * 60 * 1000L)
                    stopAlarmMedia()
                    sendBroadcast(Intent(ACTION_RINGING_DISMISSED).setPackage(packageName))
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
                return START_NOT_STICKY
            }
            else -> {
                stopAlarmMedia()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
    }

    private fun startAlarmMedia(tone: AlarmTone, volume: Float, vibrate: Boolean, customSoundUri: String = "", soundId: String = "") {
        SoundManager.playLoopingAlarm(applicationContext, tone, volume, customSoundUri, soundIdOverride = soundId)
        if (vibrate) startVibration()
    }

    private fun stopAlarmMedia() {
        autoStopJob?.cancel()
        SoundManager.stopLoopingAlarm()
        try {
            vibrator?.cancel()
        } catch (_: Throwable) {}
        releaseWakeLock()
    }

    private fun startVibration() {
        try {
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = v
            val pattern = longArrayOf(0, 420, 320, 420, 900)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, 0)
            }
        } catch (_: Throwable) {}
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SYSTEM:AlarmWakeLock").apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L)
            }
        } catch (_: Throwable) {}
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Throwable) {}
        wakeLock = null
    }

    private fun buildRingingNotification(
        alarmId: Long,
        scheduleId: Long,
        label: String,
        soundType: String,
        vibrate: Boolean,
        volume: Float,
        snoozeMins: Int,
        kind: String,
        customSoundUri: String = "",
        soundId: String = ""
    ) = NotificationCompat.Builder(this, CHANNEL_RINGING)
        .setSmallIcon(R.drawable.ic_notif_system)
        .setContentTitle(label)
        .setContentText(if (kind == KIND_SLEEP_WAKE) "Time to wake up — tap to snooze or stop" else "Alarm ringing — tap to snooze or stop")
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setAutoCancel(false)
        .setFullScreenIntent(
            fullScreenPendingIntent(alarmId, scheduleId, label, soundType, vibrate, volume, snoozeMins, kind, customSoundUri, soundId),
            true
        )
        .setContentIntent(
            fullScreenPendingIntent(alarmId, scheduleId, label, soundType, vibrate, volume, snoozeMins, kind, customSoundUri, soundId)
        )
        .addAction(
            0,
            "Snooze ${snoozeMins}m",
            serviceActionPi(ACTION_SNOOZE, 9101, alarmId, scheduleId, label, soundType, vibrate, volume, snoozeMins, kind, customSoundUri, soundId)
        )
        .addAction(
            0,
            "Stop",
            serviceActionPi(ACTION_STOP, 9102, alarmId, scheduleId, label, soundType, vibrate, volume, snoozeMins, kind, customSoundUri, soundId)
        )
        .build()

    private fun fullScreenPendingIntent(
        alarmId: Long,
        scheduleId: Long,
        label: String,
        soundType: String,
        vibrate: Boolean,
        volume: Float,
        snoozeMins: Int,
        kind: String,
        customSoundUri: String = "",
        soundId: String = ""
    ): PendingIntent {
        val intent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_SOUND_TYPE, soundType)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_VOLUME, volume)
            putExtra(EXTRA_SNOOZE_MINS, snoozeMins)
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_CUSTOM_SOUND_URI, customSoundUri)
            putExtra(EXTRA_SOUND_ID, soundId)
        }
        return PendingIntent.getActivity(
            this,
            9100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun serviceActionPi(
        action: String,
        reqCode: Int,
        alarmId: Long,
        scheduleId: Long,
        label: String,
        soundType: String,
        vibrate: Boolean,
        volume: Float,
        snoozeMins: Int,
        kind: String,
        customSoundUri: String = "",
        soundId: String = ""
    ): PendingIntent {
        val intent = Intent(this, AlarmForegroundService::class.java).apply {
            this.action = action
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_SOUND_TYPE, soundType)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_VOLUME, volume)
            putExtra(EXTRA_SNOOZE_MINS, snoozeMins)
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_CUSTOM_SOUND_URI, customSoundUri)
            putExtra(EXTRA_SOUND_ID, soundId)
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        stopAlarmMedia()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_RINGING = "system_alarm_ringing_v1"
        const val RINGING_NOTIF_ID = 9100

        const val ACTION_START = "com.example.ALARM_SERVICE_START"
        const val ACTION_STOP = "com.example.ALARM_SERVICE_STOP"
        const val ACTION_SNOOZE = "com.example.ALARM_SERVICE_SNOOZE"
        const val ACTION_RINGING_DISMISSED = "com.example.ALARM_RINGING_DISMISSED"

        const val KIND_CUSTOM = "CUSTOM"
        const val KIND_SLEEP_WAKE = "SLEEP_WAKE"

        const val EXTRA_ALARM_ID = "extra_service_alarm_id"
        const val EXTRA_SCHEDULE_ID = "extra_service_schedule_id"
        const val EXTRA_LABEL = "extra_service_label"
        const val EXTRA_SOUND_TYPE = "extra_service_sound_type"
        const val EXTRA_VIBRATE = "extra_service_vibrate"
        const val EXTRA_VOLUME = "extra_service_volume"
        const val EXTRA_SNOOZE_MINS = "extra_service_snooze_mins"
        const val EXTRA_KIND = "extra_service_kind"
        const val EXTRA_CUSTOM_SOUND_URI = "extra_service_custom_sound_uri"
        const val EXTRA_SOUND_ID = "extra_service_sound_id"

        private const val SLEEP_CLEANUP_TIMEOUT_MS = 5_000L

        internal var sleepWakeCleanup: suspend (Context) -> Unit = { ctx ->
            SleepDndHelper.restorePreviousDnd(ctx)
            val db = SoloSystemDatabase.getInstance(ctx)
            System4Repository(db).completeSleepMode()
        }

        fun startRinging(
            context: Context,
            alarmId: Long = 0L,
            scheduleId: Long = 0L,
            label: String,
            soundType: String,
            vibrate: Boolean,
            volume: Float = -1f,
            snoozeMins: Int = 10,
            kind: String = KIND_CUSTOM,
            customSoundUri: String = "",
            soundId: String = ""
        ) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(EXTRA_LABEL, label)
                putExtra(EXTRA_SOUND_TYPE, soundType)
                putExtra(EXTRA_VIBRATE, vibrate)
                putExtra(EXTRA_VOLUME, volume)
                putExtra(EXTRA_SNOOZE_MINS, snoozeMins)
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_CUSTOM_SOUND_URI, customSoundUri)
                putExtra(EXTRA_SOUND_ID, soundId)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
                // Fallback if Android restricts background FGS start
                val effectiveId = soundId.ifBlank { com.example.data.repository.SoundCatalog.mapLegacyAlarmToneId(soundType) }
                SoundManager.playPreview(context, effectiveId, volumeOverride = if (volume > 0f) volume else null, customUriString = customSoundUri)
            }
        }

        fun sendAction(
            context: Context,
            action: String,
            alarmId: Long = 0L,
            scheduleId: Long = 0L,
            label: String = "SYSTEM Alarm",
            soundType: String = AlarmTone.SYSTEM_CHIME.id,
            vibrate: Boolean = true,
            volume: Float = -1f,
            snoozeMins: Int = 10,
            kind: String = KIND_CUSTOM,
            customSoundUri: String = "",
            soundId: String = ""
        ) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                this.action = action
                putExtra(EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(EXTRA_LABEL, label)
                putExtra(EXTRA_SOUND_TYPE, soundType)
                putExtra(EXTRA_VIBRATE, vibrate)
                putExtra(EXTRA_VOLUME, volume)
                putExtra(EXTRA_SNOOZE_MINS, snoozeMins)
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_CUSTOM_SOUND_URI, customSoundUri)
                putExtra(EXTRA_SOUND_ID, soundId)
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {}
        }

        fun ensureRingingChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_RINGING,
                "Active Alarm Ringing",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen ringing alarms with Snooze and Stop controls"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setSound(null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                enableVibration(false) // Service manages clean looping vibration itself
            }
            nm.createNotificationChannel(ch)
        }
    }
}

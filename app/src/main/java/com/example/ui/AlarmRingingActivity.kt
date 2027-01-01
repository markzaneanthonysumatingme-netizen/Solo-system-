package com.example.ui

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BedtimeOff
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.notifications.AlarmForegroundService
import com.example.ui.theme.InterFamily
import com.example.ui.theme.ManropeFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {

    private val dismissReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenDisplay()

        ContextCompat.registerReceiver(
            this,
            dismissReceiver,
            IntentFilter(AlarmForegroundService.ACTION_RINGING_DISMISSED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val alarmId = intent.getLongExtra(AlarmForegroundService.EXTRA_ALARM_ID, 0L)
        val scheduleId = intent.getLongExtra(AlarmForegroundService.EXTRA_SCHEDULE_ID, 0L)
        val label = intent.getStringExtra(AlarmForegroundService.EXTRA_LABEL) ?: "SYSTEM Alarm"
        val soundType = intent.getStringExtra(AlarmForegroundService.EXTRA_SOUND_TYPE) ?: "SYSTEM_CHIME"
        val vibrate = intent.getBooleanExtra(AlarmForegroundService.EXTRA_VIBRATE, true)
        val volume = intent.getFloatExtra(AlarmForegroundService.EXTRA_VOLUME, 0.85f)
        val snoozeMins = intent.getIntExtra(AlarmForegroundService.EXTRA_SNOOZE_MINS, 10)
        val kind = intent.getStringExtra(AlarmForegroundService.EXTRA_KIND) ?: AlarmForegroundService.KIND_CUSTOM
        val customSoundUri = intent.getStringExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI).orEmpty()
        val soundId = intent.getStringExtra(AlarmForegroundService.EXTRA_SOUND_ID).orEmpty()

        setContent {
            AlarmRingingScreen(
                label = label,
                kind = kind,
                snoozeMins = snoozeMins,
                onSnooze = {
                    AlarmForegroundService.sendAction(
                        context = this,
                        action = AlarmForegroundService.ACTION_SNOOZE,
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
                    finish()
                },
                onStop = {
                    AlarmForegroundService.sendAction(
                        context = this,
                        action = AlarmForegroundService.ACTION_STOP,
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
                    finish()
                }
            )
        }
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(dismissReceiver)
        } catch (_: Throwable) {}
        super.onDestroy()
    }
}

@Composable
private fun AlarmRingingScreen(
    label: String,
    kind: String,
    snoozeMins: Int,
    onSnooze: () -> Unit,
    onStop: () -> Unit
) {
    val isWake = kind == AlarmForegroundService.KIND_SLEEP_WAKE
    val accent = if (isWake) Color(0xFF38BDF8) else Color(0xFF2DD4BF)
    var currentTime by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }

    val ctx = androidx.compose.ui.platform.LocalContext.current
    val use24Hour = remember(ctx) {
        val s = com.example.data.repository.ClockPreferencesStore.loadSettings(ctx)
        com.example.data.repository.ClockPreferencesStore.resolveUse24Hour(ctx, s.timeFormatMode)
    }

    LaunchedEffect(use24Hour) {
        val timeFmt = SimpleDateFormat(if (use24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        while (true) {
            val now = Date()
            currentTime = timeFmt.format(now)
            currentDate = dateFmt.format(now)
            delay(1000L)
        }
    }

    val pulse by rememberInfiniteTransition(label = "alarm_pulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF06090F), Color(0xFF0C141E), Color(0xFF06090F))
                )
            )
            .systemBarsPadding()
            .padding(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 24.dp)
            ) {
                Text(
                    text = if (isWake) "WAKE-UP ALARM" else "ALARM",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.5.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = currentTime,
                    color = Color.White,
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = ManropeFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = if (use24Hour) 72.sp else 54.sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = currentDate,
                    color = Color(0xFF9AA3B2),
                    fontFamily = InterFamily,
                    fontSize = 15.sp
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .graphicsLayer {
                            scaleX = pulse
                            scaleY = pulse
                        }
                        .background(accent.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .background(accent.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isWake) Icons.Rounded.BedtimeOff else Icons.Rounded.Alarm,
                            contentDescription = "Ringing alarm",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isWake) "Stop to complete your sleep log and restore DND." else "Choose snooze or stop alarm.",
                    color = Color(0xFF9AA4B2),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06090F)),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("alarm_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isWake) "Stop & Wake Up" else "Stop Alarm",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.06f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("alarm_snooze_button")
                ) {
                    Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Snooze $snoozeMins min",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

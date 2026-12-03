package com.namazalarm.ui.ringing

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namazalarm.alarm.AlarmScheduler
import com.namazalarm.alarm.RingingService
import com.namazalarm.ui.common.EqualizerBars
import com.namazalarm.ui.theme.NamazAlarmTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class RingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager)
                .requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm"
        val isPrayer = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_PRAYER, false)
        val prayer = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER)
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val vibration = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION, true)

        setContent {
            NamazAlarmTheme {
                RingingScreen(
                    title = title,
                    isPrayer = isPrayer,
                    prayer = prayer,
                    onSnooze = {
                        RingingService.stopRinging(this)
                        AlarmScheduler.scheduleSnooze(
                            this, alarmId, title, snoozeMinutes, 0, soundUri, vibration, isPrayer, prayer
                        )
                        finish()
                    },
                    onStop = {
                        RingingService.stopRinging(this)
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.cancel(alarmId.hashCode())
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun RingingScreen(
    title: String, isPrayer: Boolean, prayer: String?,
    onSnooze: () -> Unit, onStop: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(1f, 1.08f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "scale")
    val alpha by pulse.animateFloat(0.6f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF062B1F), Color(0xFF0B1220))))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a")),
                style = MaterialTheme.typography.displayLarge, color = Color.White
            )
            Spacer(Modifier.height(16.dp))
            EqualizerBars(playing = true, modifier = Modifier.size(72.dp, 36.dp))
            Spacer(Modifier.height(16.dp))
            Text(
                if (isPrayer) "IT'S TIME FOR ${prayer ?: "PRAYER"}" else title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.scale(scale).alpha(alpha)
            )
            if (isPrayer) {
                Text(
                    "Pause for prayer and take a moment for Salah.",
                    color = Color(0xFFD4AF37), modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Text(title, color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(48.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(onClick = onSnooze, modifier = Modifier.weight(1f)) {
                    Text("Snooze")
                }
                Button(onClick = onStop, modifier = Modifier.weight(1f)) {
                    Text("Stop")
                }
            }
            Text(
                "Snooze and Stop work even on the lock screen.",
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text("Alarm", modifier = Modifier.fillMaxWidth(), color = Color.Transparent)
        }
    }
}

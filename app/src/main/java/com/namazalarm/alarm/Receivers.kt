package com.namazalarm.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.namazalarm.R
import com.namazalarm.ui.ringing.RingingActivity

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm"
        val isPrayer = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_PRAYER, false)
        val prayer = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER)
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val vibration = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION, true)
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
        val durationMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_DURATION_MINUTES, 5)
        val snoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)

        // Start the ringing foreground service (plays sound + vibration).
        val svc = Intent(context, RingingService::class.java).apply {
            putExtras(intent)
            putExtra(RingingService.EXTRA_NOTIFICATION_ID, alarmId.hashCode())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(svc)
        } else {
            context.startService(svc)
        }

        // Full-screen alarm UI (falls back to a high-priority notification).
        val ringIntent = Intent(context, RingingActivity::class.java).apply {
            putExtras(intent)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, alarmId.hashCode(), ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_mosque)
            .setContentTitle(title)
            .setContentText(if (isPrayer) "Pause for prayer and take a moment for Salah." else "Tap to open")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(fullScreenPi, true)
            .setAutoCancel(true)
            .setOngoing(true)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(alarmId.hashCode(), notification)

        // Re-schedule repeating custom alarms and tomorrow's prayer alarms.
        RingingService.rescheduleAfterFire(context, alarmId, isPrayer, prayer)
    }
}

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm"
        val isPrayer = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_PRAYER, false)
        val prayer = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER)
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val vibration = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION, true)
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
        val count = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)
        RingingService.stopRinging(context)
        AlarmScheduler.scheduleSnooze(
            context, alarmId, title, snoozeMinutes, count + 1, soundUri, vibration, isPrayer, prayer
        )
    }
}

class DismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        RingingService.stopRinging(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(alarmId.hashCode())
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_DATE_CHANGED
            )
        ) {
            RingingService.rescheduleAll(context)
        }
    }
}

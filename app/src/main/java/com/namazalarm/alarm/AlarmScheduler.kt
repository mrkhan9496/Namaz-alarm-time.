package com.namazalarm.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.namazalarm.data.AlarmEntity
import com.namazalarm.prayer.Prayer
import com.namazalarm.prayer.PrayerConfig
import com.namazalarm.prayer.PrayerTimes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

object AlarmScheduler {
    const val CHANNEL_ALARM = "namaz_alarm_channel"
    const val CHANNEL_PRAYER = "namaz_prayer_channel"
    const val CHANNEL_GENERAL = "namaz_general_channel"

    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_TITLE = "alarm_title"
    const val EXTRA_IS_PRAYER = "is_prayer"
    const val EXTRA_PRAYER = "prayer"
    const val EXTRA_SOUND_URI = "sound_uri"
    const val EXTRA_VIBRATION = "vibration"
    const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
    const val EXTRA_DURATION_MINUTES = "duration_minutes"
    const val EXTRA_SNOOZE_COUNT = "snooze_count"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            NotificationChannel(CHANNEL_ALARM, "Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alarm alerts"; setSound(null, null); enableVibration(true)
            },
            NotificationChannel(CHANNEL_PRAYER, "Prayer reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Prayer time reminders"; enableVibration(true)
            },
            NotificationChannel(CHANNEL_GENERAL, "General", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "General notifications"
            }
        ).forEach { nm.createNotificationChannel(it) }
    }

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }

    /** Next trigger for a custom alarm, honouring repeat days. Null if one-time and already passed today. */
    fun nextTrigger(alarm: AlarmEntity, now: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        val today = now.toLocalDate()
        fun candidate(date: LocalDate) = LocalDateTime.of(date, java.time.LocalTime.of(alarm.hour, alarm.minute))
        if (alarm.isOneTime) {
            val c = candidate(today)
            return if (c.isAfter(now)) c else null
        }
        for (i in 0..7) {
            val date = today.plusDays(i.toLong())
            val c = candidate(date)
            if (c.isAfter(now) && alarm.repeatDaySet.contains(date.dayOfWeek.value)) return c
        }
        return null
    }

    fun scheduleAlarm(context: Context, alarm: AlarmEntity) {
        val trigger = nextTrigger(alarm) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_TITLE, alarm.title)
            putExtra(EXTRA_IS_PRAYER, alarm.isPrayerAlarm)
            putExtra(EXTRA_PRAYER, alarm.prayerName)
            putExtra(EXTRA_SOUND_URI, alarm.soundUri)
            putExtra(EXTRA_VIBRATION, alarm.vibration)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_DURATION_MINUTES, alarm.durationMinutes)
        }
        val pi = PendingIntent.getBroadcast(
            context, alarmRequestCode(alarm.id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val millis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    fun cancelAlarm(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context, alarmRequestCode(alarmId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        pi.cancel()
    }

    fun scheduleSnooze(context: Context, alarmId: Long, title: String, minutes: Int, snoozeCount: Int,
                       soundUri: String?, vibration: Boolean, isPrayer: Boolean, prayer: String?) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val trigger = System.currentTimeMillis() + minutes * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_IS_PRAYER, isPrayer)
            putExtra(EXTRA_PRAYER, prayer)
            putExtra(EXTRA_SOUND_URI, soundUri)
            putExtra(EXTRA_VIBRATION, vibration)
            putExtra(EXTRA_SNOOZE_MINUTES, minutes)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
        }
        val pi = PendingIntent.getBroadcast(
            context, snoozeRequestCode(alarmId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
    }

    fun cancelSnooze(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, snoozeRequestCode(alarmId), Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi); pi.cancel()
    }

    /** Schedule today's (and tomorrow's) prayer alarms from current settings. */
    suspend fun reschedulePrayerAlarms(context: Context, cfg: PrayerConfig,
                                       settings: Map<String, com.namazalarm.data.PrayerSettingEntity>) {
        val zone = cfg.timezone
        val today = LocalDate.now(zone)
        val days = listOf(PrayerTimes.compute(today, cfg), PrayerTimes.compute(today.plusDays(1), cfg))
        for (day in days) {
            for ((prayer, time) in day.times) {
                if (prayer == Prayer.SUNRISE) continue
                val setting = settings[prayer.name] ?: continue
                if (!setting.enabled) continue
                val triggerTime = LocalDateTime.of(day.date, time).minusMinutes(setting.reminderBeforeMinutes.toLong())
                if (triggerTime.atZone(zone).toInstant().toEpochMilli() <= System.currentTimeMillis()) continue
                val id = prayerAlarmId(prayer)
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(context, AlarmReceiver::class.java).apply {
                    putExtra(EXTRA_ALARM_ID, id)
                    putExtra(EXTRA_TITLE, "It's time for ${prayer.display}")
                    putExtra(EXTRA_IS_PRAYER, true)
                    putExtra(EXTRA_PRAYER, prayer.name)
                    putExtra(EXTRA_SOUND_URI, setting.soundUri)
                    putExtra(EXTRA_VIBRATION, setting.vibration)
                    putExtra(EXTRA_SNOOZE_MINUTES, 10)
                    putExtra(EXTRA_DURATION_MINUTES, 5)
                }
                val pi = PendingIntent.getBroadcast(
                    context, prayerRequestCode(prayer), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val millis = triggerTime.atZone(zone).toInstant().toEpochMilli()
                if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        }
    }

    fun cancelPrayerAlarms(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (p in Prayer.values()) {
            if (p == Prayer.SUNRISE) continue
            val pi = PendingIntent.getBroadcast(
                context, prayerRequestCode(p), Intent(context, AlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi); pi.cancel()
        }
    }

    fun prayerAlarmId(prayer: Prayer): Long = -(prayer.ordinal + 1).toLong()
    private fun alarmRequestCode(id: Long) = (100_000 + (id % 90_000)).toInt()
    private fun snoozeRequestCode(id: Long) = (200_000 + (id % 90_000)).toInt()
    private fun prayerRequestCode(p: Prayer) = 300_000 + p.ordinal

    /** Next occurrence of a prayer, used by the home countdown. */
    fun nextPrayer(cfg: PrayerConfig, now: ZonedDateTime = ZonedDateTime.now(cfg.timezone)): Pair<Prayer, ZonedDateTime>? {
        val today = PrayerTimes.compute(now.toLocalDate(), cfg)
        val nowLocal = now.toLocalDateTime()
        today.nextPrayer(nowLocal)?.let { (p, t) -> return p to t.atZone(cfg.timezone) }
        val tomorrow = PrayerTimes.compute(now.toLocalDate().plusDays(1), cfg)
        val t = LocalDateTime.of(tomorrow.date, tomorrow.times.getValue(Prayer.FAJR))
        return Prayer.FAJR to t.atZone(cfg.timezone)
    }
}

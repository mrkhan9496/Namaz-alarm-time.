package com.namazalarm.data

import android.content.Context
import com.namazalarm.alarm.AlarmScheduler
import com.namazalarm.alarm.AppDatabaseHolder
import com.namazalarm.alarm.RingingService
import com.namazalarm.alarm.toPrayerConfig
import com.namazalarm.prayer.Prayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class AlarmRepository(private val context: Context) {
    private val db get() = AppDatabaseHolder.get(context)
    val store = SettingsStore(context)

    val alarms: Flow<List<AlarmEntity>> = db.alarmDao().observeAll()
    val prayerSettings: Flow<List<PrayerSettingEntity>> = db.prayerSettingDao().observeAll()

    suspend fun addAlarm(alarm: AlarmEntity): Long {
        val id = db.alarmDao().insert(alarm)
        val saved = alarm.copy(id = id)
        if (saved.enabled && store.settings.first().appEnabled) {
            AlarmScheduler.scheduleAlarm(context, saved)
        }
        return id
    }

    suspend fun updateAlarm(alarm: AlarmEntity) {
        db.alarmDao().update(alarm)
        AlarmScheduler.cancelAlarm(context, alarm.id)
        if (alarm.enabled && store.settings.first().appEnabled) {
            AlarmScheduler.scheduleAlarm(context, alarm)
        }
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) {
        AlarmScheduler.cancelAlarm(context, alarm.id)
        AlarmScheduler.cancelSnooze(context, alarm.id)
        db.alarmDao().delete(alarm)
    }

    suspend fun duplicateAlarm(alarm: AlarmEntity): Long {
        return addAlarm(alarm.copy(id = 0, title = "${alarm.title} (copy)"))
    }

    suspend fun setEnabled(alarm: AlarmEntity, enabled: Boolean) {
        updateAlarm(alarm.copy(enabled = enabled))
    }

    suspend fun setAppEnabled(enabled: Boolean, current: AppSettings) {
        store.update({ it.copy(appEnabled = enabled) }, current)
        if (enabled) {
            rescheduleAll()
        } else {
            RingingService.stopRinging(context)
            db.alarmDao().getAll().forEach { AlarmScheduler.cancelAlarm(context, it.id) }
            AlarmScheduler.cancelPrayerAlarms(context)
        }
    }

    suspend fun rescheduleAll() {
        val settings = store.settings.first()
        if (!settings.appEnabled) return
        db.alarmDao().getAll().filter { it.enabled }.forEach {
            AlarmScheduler.scheduleAlarm(context, it)
        }
        val cfg = settings.toPrayerConfig()
        val map = db.prayerSettingDao().getAll().associateBy { it.prayer }
        AlarmScheduler.reschedulePrayerAlarms(context, cfg, map)
    }

    suspend fun ensureDefaultPrayerSettings() {
        val existing = db.prayerSettingDao().getAll().map { it.prayer }.toSet()
        for (p in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
            if (p.name !in existing) {
                db.prayerSettingDao().upsert(PrayerSettingEntity(prayer = p.name))
            }
        }
    }

    suspend fun updatePrayerSetting(setting: PrayerSettingEntity) {
        db.prayerSettingDao().upsert(setting)
        rescheduleAll()
    }
}

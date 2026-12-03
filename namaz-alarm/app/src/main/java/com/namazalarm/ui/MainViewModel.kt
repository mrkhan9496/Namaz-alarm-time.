package com.namazalarm.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namazalarm.data.AlarmEntity
import com.namazalarm.data.AlarmRepository
import com.namazalarm.data.AppSettings
import com.namazalarm.data.PrayerSettingEntity
import com.namazalarm.prayer.PrayerConfig
import com.namazalarm.prayer.PrayerTimes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AlarmRepository(app)
    val settings: StateFlow<AppSettings> = repo.store.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val alarms: StateFlow<List<AlarmEntity>> = repo.alarms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val prayerSettings: StateFlow<List<PrayerSettingEntity>> = repo.prayerSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Ticks every second for the live clock / countdown. */
    val now: StateFlow<ZonedDateTime> = MutableStateFlow(ZonedDateTime.now(java.time.ZoneId.of("Asia/Karachi")))

    init {
        viewModelScope.launch {
            repo.ensureDefaultPrayerSettings()
            while (true) {
                (now as MutableStateFlow).value = ZonedDateTime.now(java.time.ZoneId.of("Asia/Karachi"))
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    fun prayerConfig(): PrayerConfig {
        val s = settings.value
        return PrayerConfig(
            method = s.calcMethod, asrMethod = s.asrMethod,
            fajrAdjustmentMin = s.fajrAdjustment, ishaAdjustmentMin = s.ishaAdjustment,
            dhuhrAdjustmentMin = s.dhuhrAdjustment, asrAdjustmentMin = s.asrAdjustment,
            maghribAdjustmentMin = s.maghribAdjustment,
            latitude = s.latitude, longitude = s.longitude,
            timezone = java.time.ZoneId.of("Asia/Karachi")
        )
    }

    fun todayPrayers() = PrayerTimes.compute(LocalDate.now(java.time.ZoneId.of("Asia/Karachi")), prayerConfig())
    fun tomorrowPrayers() = PrayerTimes.compute(LocalDate.now(java.time.ZoneId.of("Asia/Karachi")).plusDays(1), prayerConfig())

    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        repo.store.update(transform, settings.value)
        if (transform(settings.value).appEnabled != settings.value.appEnabled) {
            // handled by repository below
        }
    }

    fun setAppEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.setAppEnabled(enabled, settings.value)
    }

    fun addAlarm(a: AlarmEntity) = viewModelScope.launch { repo.addAlarm(a) }
    fun updateAlarm(a: AlarmEntity) = viewModelScope.launch { repo.updateAlarm(a) }
    fun deleteAlarm(a: AlarmEntity) = viewModelScope.launch { repo.deleteAlarm(a) }
    fun duplicateAlarm(a: AlarmEntity) = viewModelScope.launch { repo.duplicateAlarm(a) }
    fun setAlarmEnabled(a: AlarmEntity, enabled: Boolean) = viewModelScope.launch { repo.setEnabled(a, enabled) }
    fun updatePrayerSetting(s: PrayerSettingEntity) = viewModelScope.launch { repo.updatePrayerSetting(s) }

    /** Test alarm: rings in a few seconds using the default sound. */
    fun testAlarm() = viewModelScope.launch {
        val s = settings.value
        com.namazalarm.alarm.AlarmScheduler.scheduleSnooze(
            getApplication(), -999, "Test Alarm", 0, 0,
            s.defaultSoundUri, s.defaultVibration, false, null
        )
    }
}

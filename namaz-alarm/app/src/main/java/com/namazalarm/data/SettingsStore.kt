package com.namazalarm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.namazalarm.prayer.AsrMethod
import com.namazalarm.prayer.CalcMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "namaz_settings")

data class AppSettings(
    val appEnabled: Boolean = true,
    val theme: String = "DARK", // DARK, LIGHT, SYSTEM
    val timeFormat24h: Boolean = false,
    val language: String = "en",
    val defaultSoundUri: String? = null,
    val defaultSoundName: String? = null,
    val defaultVibration: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val defaultDurationMinutes: Int = 5,
    val alarmVolume: Float = 0.8f,
    val fadeInSeconds: Int = 0,
    val calcMethod: CalcMethod = CalcMethod.KARACHI,
    val asrMethod: AsrMethod = AsrMethod.HANAFI,
    val fajrAdjustment: Int = 0,
    val ishaAdjustment: Int = 0,
    val dhuhrAdjustment: Int = 0,
    val asrAdjustment: Int = 0,
    val maghribAdjustment: Int = 0,
    val city: String = "Lahore",
    val country: String = "Pakistan",
    val latitude: Double = 31.5204,
    val longitude: Double = 74.3587,
    val notificationsEnabled: Boolean = true,
    val prayerNotificationsEnabled: Boolean = true,
    val alarmNotificationsEnabled: Boolean = true
)

class SettingsStore(private val context: Context) {
    private val ds get() = context.settingsDataStore

    val settings: Flow<AppSettings> = ds.data.map { p ->
        AppSettings(
            appEnabled = p[Keys.APP_ENABLED] ?: true,
            theme = p[Keys.THEME] ?: "DARK",
            timeFormat24h = p[Keys.TIME_24H] ?: false,
            language = p[Keys.LANGUAGE] ?: "en",
            defaultSoundUri = p[Keys.SOUND_URI],
            defaultSoundName = p[Keys.SOUND_NAME],
            defaultVibration = p[Keys.VIBRATION] ?: true,
            defaultSnoozeMinutes = p[Keys.SNOOZE] ?: 10,
            defaultDurationMinutes = p[Keys.DURATION] ?: 5,
            alarmVolume = (p[Keys.VOLUME] ?: 80) / 100f,
            fadeInSeconds = p[Keys.FADE_IN] ?: 0,
            calcMethod = runCatching { CalcMethod.valueOf(p[Keys.CALC_METHOD] ?: "KARACHI") }.getOrDefault(CalcMethod.KARACHI),
            asrMethod = runCatching { AsrMethod.valueOf(p[Keys.ASR_METHOD] ?: "HANAFI") }.getOrDefault(AsrMethod.HANAFI),
            fajrAdjustment = p[Keys.FAJR_ADJ] ?: 0,
            ishaAdjustment = p[Keys.ISHA_ADJ] ?: 0,
            dhuhrAdjustment = p[Keys.DHUHR_ADJ] ?: 0,
            asrAdjustment = p[Keys.ASR_ADJ] ?: 0,
            maghribAdjustment = p[Keys.MAGHRIB_ADJ] ?: 0,
            city = p[Keys.CITY] ?: "Lahore",
            country = p[Keys.COUNTRY] ?: "Pakistan",
            latitude = (p[Keys.LAT] ?: 315204) / 10000.0,
            longitude = (p[Keys.LON] ?: 743587) / 10000.0,
            notificationsEnabled = p[Keys.NOTIF] ?: true,
            prayerNotificationsEnabled = p[Keys.PRAYER_NOTIF] ?: true,
            alarmNotificationsEnabled = p[Keys.ALARM_NOTIF] ?: true
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings, current: AppSettings) {
        val next = transform(current)
        ds.edit { p ->
            p[Keys.APP_ENABLED] = next.appEnabled
            p[Keys.THEME] = next.theme
            p[Keys.TIME_24H] = next.timeFormat24h
            p[Keys.LANGUAGE] = next.language
            next.defaultSoundUri?.let { p[Keys.SOUND_URI] = it } ?: p.remove(Keys.SOUND_URI)
            next.defaultSoundName?.let { p[Keys.SOUND_NAME] = it } ?: p.remove(Keys.SOUND_NAME)
            p[Keys.VIBRATION] = next.defaultVibration
            p[Keys.SNOOZE] = next.defaultSnoozeMinutes
            p[Keys.DURATION] = next.defaultDurationMinutes
            p[Keys.VOLUME] = (next.alarmVolume * 100).toInt()
            p[Keys.FADE_IN] = next.fadeInSeconds
            p[Keys.CALC_METHOD] = next.calcMethod.name
            p[Keys.ASR_METHOD] = next.asrMethod.name
            p[Keys.FAJR_ADJ] = next.fajrAdjustment
            p[Keys.ISHA_ADJ] = next.ishaAdjustment
            p[Keys.DHUHR_ADJ] = next.dhuhrAdjustment
            p[Keys.ASR_ADJ] = next.asrAdjustment
            p[Keys.MAGHRIB_ADJ] = next.maghribAdjustment
            p[Keys.CITY] = next.city
            p[Keys.COUNTRY] = next.country
            p[Keys.LAT] = (next.latitude * 10000).toInt()
            p[Keys.LON] = (next.longitude * 10000).toInt()
            p[Keys.NOTIF] = next.notificationsEnabled
            p[Keys.PRAYER_NOTIF] = next.prayerNotificationsEnabled
            p[Keys.ALARM_NOTIF] = next.alarmNotificationsEnabled
        }
    }

    private object Keys {
        val APP_ENABLED = booleanPreferencesKey("app_enabled")
        val THEME = stringPreferencesKey("theme")
        val TIME_24H = booleanPreferencesKey("time_24h")
        val LANGUAGE = stringPreferencesKey("language")
        val SOUND_URI = stringPreferencesKey("default_sound_uri")
        val SOUND_NAME = stringPreferencesKey("default_sound_name")
        val VIBRATION = booleanPreferencesKey("default_vibration")
        val SNOOZE = intPreferencesKey("default_snooze")
        val DURATION = intPreferencesKey("default_duration")
        val VOLUME = intPreferencesKey("alarm_volume")
        val FADE_IN = intPreferencesKey("fade_in")
        val CALC_METHOD = stringPreferencesKey("calc_method")
        val ASR_METHOD = stringPreferencesKey("asr_method")
        val FAJR_ADJ = intPreferencesKey("fajr_adj")
        val ISHA_ADJ = intPreferencesKey("isha_adj")
        val DHUHR_ADJ = intPreferencesKey("dhuhr_adj")
        val ASR_ADJ = intPreferencesKey("asr_adj")
        val MAGHRIB_ADJ = intPreferencesKey("maghrib_adj")
        val CITY = stringPreferencesKey("city")
        val COUNTRY = stringPreferencesKey("country")
        val LAT = intPreferencesKey("lat")
        val LON = intPreferencesKey("lon")
        val NOTIF = booleanPreferencesKey("notifications")
        val PRAYER_NOTIF = booleanPreferencesKey("prayer_notif")
        val ALARM_NOTIF = booleanPreferencesKey("alarm_notif")
    }
}

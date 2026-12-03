package com.namazalarm.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.namazalarm.R
import com.namazalarm.audio.SoundManager
import com.namazalarm.data.AppDatabase
import com.namazalarm.data.SettingsStore
import com.namazalarm.prayer.Prayer
import com.namazalarm.prayer.PrayerConfig
import com.namazalarm.ui.ringing.RingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service that plays the alarm sound (custom file, system tone,
 * or built-in generated tone) and vibrates for the configured duration.
 * Stopped by the ringing screen (Stop / Snooze) or by its own duration timer.
 */
class RingingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AlarmScheduler.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val incoming = intent ?: return START_NOT_STICKY
        val title = incoming.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm"
        val soundUri = incoming.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val vibration = incoming.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION, true)
        val durationMinutes = incoming.getIntExtra(AlarmScheduler.EXTRA_DURATION_MINUTES, 5)
        val alarmId = incoming.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)

        val ringIntent = Intent(this, RingingActivity::class.java).apply {
            putExtras(incoming)
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, alarmId.hashCode(), ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, AlarmScheduler.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_mosque)
            .setContentTitle(title)
            .setContentText("Tap to stop or snooze")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(pi, true)
            .setOngoing(true)
            .build()
        startForeground(alarmId.hashCode().let { if (it == 0) 1 else it }, notification)

        startSound(soundUri)
        if (vibration) startVibration()

        // Auto-stop after the configured alarm duration.
        scope.launch {
            delay(durationMinutes.coerceIn(1, 60) * 60_000L)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startSound(soundUri: String?) {
        runCatching {
            val uri: Uri? = when {
                soundUri.isNullOrBlank() -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                soundUri.startsWith("custom:") -> Uri.parse(soundUri.removePrefix("custom:"))
                soundUri.startsWith("system:") -> Uri.parse(soundUri.removePrefix("system:"))
                soundUri.startsWith("tone:") -> null // generated tone handled below
                else -> Uri.parse(soundUri)
            }
            if (uri == null) {
                // Generated tone fallback (built-in library entry).
                SoundManager.playGeneratedTone(this, soundUri?.removePrefix("tone:") ?: "gentle")
                return
            }
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(this@RingingService, uri)
                isLooping = true
                setVolume(0.8f, 0.8f)
                prepare()
                start()
            }
        }.onFailure {
            // Graceful fallback: system default alarm tone.
            runCatching {
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                    )
                    setDataSource(this@RingingService, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                    isLooping = true
                    prepare(); start()
                }
            }
        }
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 600, 400, 600, 400, 1200)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    override fun onDestroy() {
        player?.runCatching { stop(); release() }
        player = null
        vibrator?.cancel()
        SoundManager.stopGeneratedTone()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NOTIFICATION_ID = "notification_id"

        fun stopRinging(context: Context) {
            context.stopService(Intent(context, RingingService::class.java))
        }

        /** After an alarm fires, re-schedule its next occurrence (repeaters / prayer days). */
        fun rescheduleAfterFire(context: Context, alarmId: Long, isPrayer: Boolean, prayer: String?) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val db = AppDatabaseHolder.get(context)
                    if (isPrayer) {
                        val store = SettingsStore(context)
                        val settings = store.settings.first()
                        val cfg = settings.toPrayerConfig()
                        val map = db.prayerSettingDao().getAll().associateBy { it.prayer }
                        AlarmScheduler.reschedulePrayerAlarms(context, cfg, map)
                    } else if (alarmId >= 0) {
                        val alarm = db.alarmDao().getById(alarmId)
                        if (alarm != null && alarm.enabled && !alarm.isOneTime) {
                            AlarmScheduler.scheduleAlarm(context, alarm)
                        }
                        if (alarm != null && alarm.isOneTime) {
                            db.alarmDao().update(alarm.copy(enabled = false))
                        }
                    }
                }
            }
        }

        /** Re-schedule everything after reboot / timezone / date change / app update. */
        fun rescheduleAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val db = AppDatabaseHolder.get(context)
                    val store = SettingsStore(context)
                    val settings = store.settings.first()
                    if (!settings.appEnabled) return@launch
                    db.alarmDao().getAll().filter { it.enabled }.forEach {
                        AlarmScheduler.scheduleAlarm(context, it)
                    }
                    val cfg = settings.toPrayerConfig()
                    val map = db.prayerSettingDao().getAll().associateBy { it.prayer }
                    AlarmScheduler.reschedulePrayerAlarms(context, cfg, map)
                }
            }
        }
    }
}

/** Simple Room singleton holder. */
object AppDatabaseHolder {
    @Volatile private var instance: AppDatabase? = null
    fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
        instance ?: androidx.room.Room.databaseBuilder(
            context.applicationContext, AppDatabase::class.java, "namaz_alarm.db"
        ).fallbackToDestructiveMigration().build().also { instance = it }
    }
}

fun com.namazalarm.data.AppSettings.toPrayerConfig(): PrayerConfig = PrayerConfig(
    method = calcMethod,
    asrMethod = asrMethod,
    fajrAdjustmentMin = fajrAdjustment,
    ishaAdjustmentMin = ishaAdjustment,
    dhuhrAdjustmentMin = dhuhrAdjustment,
    asrAdjustmentMin = asrAdjustment,
    maghribAdjustmentMin = maghribAdjustment,
    latitude = latitude,
    longitude = longitude,
    timezone = java.time.ZoneId.of("Asia/Karachi")
)

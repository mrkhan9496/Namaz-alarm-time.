package com.namazalarm.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One user alarm. Repeat days are stored as a comma list of ISO day numbers (1=Mon..7=Sun); empty = one-time. */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val hour: Int,          // 0-23
    val minute: Int,        // 0-59
    val enabled: Boolean = true,
    val repeatDays: String = "", // "" one-time, "1,2,3,4,5,6,7" daily
    val soundUri: String? = null,      // null = default; "system:<uri>" or "custom:<uri>"
    val soundName: String? = null,
    val vibration: Boolean = true,
    val snoozeEnabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val durationMinutes: Int = 5,
    val label: String = "",
    val isPrayerAlarm: Boolean = false,
    val prayerName: String? = null,    // FAJR/DHUHR/ASR/MAGHRIB/ISHA when isPrayerAlarm
    val reminderBeforeMinutes: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val repeatDaySet: Set<Int>
        get() = repeatDays.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    val isDaily: Boolean get() = repeatDaySet.size == 7
    val isOneTime: Boolean get() = repeatDays.isEmpty()
}

@Entity(tableName = "prayer_settings")
data class PrayerSettingEntity(
    @PrimaryKey val prayer: String, // FAJR, DHUHR, ASR, MAGHRIB, ISHA
    val enabled: Boolean = true,
    val soundUri: String? = null,
    val soundName: String? = null,
    val vibration: Boolean = true,
    val reminderBeforeMinutes: Int = 0, // 0 = at time only
    val mode: String = "ALARM" // ALARM, NOTIFICATION, VIBRATION_ONLY, SILENT
)

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour, minute")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY hour, minute")
    suspend fun getAll(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun getById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms WHERE isPrayerAlarm = 0")
    suspend fun getCustomAlarms(): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alarm: AlarmEntity): Long

    @Update
    suspend fun update(alarm: AlarmEntity)

    @Delete
    suspend fun delete(alarm: AlarmEntity)

    @Query("DELETE FROM alarms WHERE isPrayerAlarm = 1")
    suspend fun deletePrayerAlarms()
}

@Dao
interface PrayerSettingDao {
    @Query("SELECT * FROM prayer_settings")
    fun observeAll(): Flow<List<PrayerSettingEntity>>

    @Query("SELECT * FROM prayer_settings")
    suspend fun getAll(): List<PrayerSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: PrayerSettingEntity)
}

@Database(
    entities = [AlarmEntity::class, PrayerSettingEntity::class],
    version = 1, exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun prayerSettingDao(): PrayerSettingDao
}

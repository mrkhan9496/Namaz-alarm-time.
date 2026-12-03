package com.namazalarm.prayer

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.*

/**
 * Prayer-time calculation based on the widely used PrayTimes algorithm
 * (astronomical sun-position method). Times are computed dynamically for
 * any date / latitude / longitude — never hardcoded.
 *
 * Calculation methods (Fajr angle, Isha angle):
 * - MWL (Muslim World League): 18°, 17°
 * - ISNA: 15°, 15°
 * - Egypt: 19.5°, 17.5°
 * - Makkah (Umm al-Qura): 18.5°, 90 min after Maghrib
 * - Karachi (Univ. of Islamic Sciences): 18°, 18°
 * - Tehran: 17.7°, 14°
 * - Jafari: 16°, 14°
 */
enum class CalcMethod(val fajrAngle: Double, val ishaAngle: Double, val ishaMinutes: Int = 0) {
    MWL(18.0, 17.0),
    ISNA(15.0, 15.0),
    EGYPT(19.5, 17.5),
    MAKKAH(18.5, 0.0, 90),
    KARACHI(18.0, 18.0),
    TEHRAN(17.7, 14.0),
    JAFARI(16.0, 14.0)
}

enum class AsrMethod(val factor: Double) { STANDARD(1.0), HANAFI(2.0) }

enum class Prayer(val display: String) {
    FAJR("Fajr"), SUNRISE("Sunrise"), DHUHR("Dhuhr"),
    ASR("Asr"), MAGHRIB("Maghrib"), ISHA("Isha")
}

data class PrayerDay(
    val date: LocalDate,
    val times: Map<Prayer, LocalTime>,
    val timezone: ZoneId
) {
    fun nextPrayer(now: LocalDateTime): Pair<Prayer, LocalDateTime>? {
        val ordered = listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        for (p in ordered) {
            val t = LocalDateTime.of(date, times.getValue(p))
            if (t.isAfter(now)) return p to t
        }
        return null // tomorrow's Fajr handled by caller
    }
}

data class PrayerConfig(
    val method: CalcMethod = CalcMethod.KARACHI,
    val asrMethod: AsrMethod = AsrMethod.HANAFI,
    val fajrAdjustmentMin: Int = 0,
    val ishaAdjustmentMin: Int = 0,
    val dhuhrAdjustmentMin: Int = 0,
    val asrAdjustmentMin: Int = 0,
    val maghribAdjustmentMin: Int = 0,
    val latitude: Double = 31.5204,   // Lahore
    val longitude: Double = 74.3587,  // Lahore
    val timezone: ZoneId = ZoneId.of("Asia/Karachi")
)

object PrayerTimes {

    fun compute(date: LocalDate, cfg: PrayerConfig): PrayerDay {
        val tzHours = cfg.timezone.rules.getOffset(
            LocalDateTime.of(date, LocalTime.NOON)
        ).totalSeconds / 3600.0
        val julian = julianDay(date)
        val d = julian - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val decl = asinDeg(sinDeg(e) * sinDeg(l))
        val eqt = q / 15.0 - fixHour(ra)

        // Solar noon in local time:
        val solarNoon = fixHour(12.0 - eqt - cfg.longitude / 15.0 + tzHours)
        val declRad = Math.toRadians(decl)

        fun sunAngleTime(angleDeg: Double, afterNoon: Boolean): Double {
            val latRad = Math.toRadians(cfg.latitude)
            val cosH = (sinDeg(angleDeg) - sin(latRad) * sin(declRad)) /
                (cos(latRad) * cos(declRad))
            val h = acosDeg(cosH.coerceIn(-1.0, 1.0)) / 15.0
            return if (afterNoon) solarNoon + h else solarNoon - h
        }

        fun asrTime(factor: Double): Double {
            val latRad = Math.toRadians(cfg.latitude)
            // Sun altitude at Asr: arccot(factor + tan(|latitude - declination|)).
            // sunAngleTime takes the sun's altitude angle directly.
            val altitude = atanDeg(1.0 / (factor + tan(abs(latRad - declRad))))
            return sunAngleTime(altitude, true)
        }

        val fajr = sunAngleTime(-cfg.method.fajrAngle, false)
        val sunrise = sunAngleTime(-0.833, false)
        val dhuhr = solarNoon + 2.0 / 60.0 // +2 min convention
        val asr = asrTime(cfg.asrMethod.factor)
        val sunset = sunAngleTime(-0.833, true)
        val maghrib = sunset + 2.0 / 60.0
        val isha = if (cfg.method.ishaMinutes > 0) {
            maghrib + cfg.method.ishaMinutes / 60.0
        } else {
            sunAngleTime(-cfg.method.ishaAngle, true)
        }

        fun toTime(hours: Double, adjustMin: Int): LocalTime {
            val totalMin = (fixHour(hours) * 60 + adjustMin).roundToInt()
            val m = ((totalMin % 1440) + 1440) % 1440
            return LocalTime.of(m / 60, m % 60)
        }

        val times = mapOf(
            Prayer.FAJR to toTime(fajr, cfg.fajrAdjustmentMin),
            Prayer.SUNRISE to toTime(sunrise, 0),
            Prayer.DHUHR to toTime(dhuhr, cfg.dhuhrAdjustmentMin),
            Prayer.ASR to toTime(asr, cfg.asrAdjustmentMin),
            Prayer.MAGHRIB to toTime(maghrib, cfg.maghribAdjustmentMin),
            Prayer.ISHA to toTime(isha, cfg.ishaAdjustmentMin)
        )
        return PrayerDay(date, times, cfg.timezone)
    }

    private fun julianDay(date: LocalDate): Double {
        val y = date.year; val m = date.monthValue; val day = date.dayOfMonth
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return day + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045.0
    }

    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double) = h - 24.0 * floor(h / 24.0)
    private fun sinDeg(d: Double) = sin(Math.toRadians(d))
    private fun cosDeg(d: Double) = cos(Math.toRadians(d))
    private fun tanDeg(d: Double) = tan(Math.toRadians(d))
    private fun asinDeg(x: Double) = Math.toDegrees(asin(x))
    private fun acosDeg(x: Double) = Math.toDegrees(acos(x))
    private fun atanDeg(x: Double) = Math.toDegrees(atan(x))
    private fun atan2Deg(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
}

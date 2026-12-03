package com.namazalarm.ui.prayer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namazalarm.alarm.AlarmScheduler
import com.namazalarm.data.PrayerSettingEntity
import com.namazalarm.prayer.CalcMethod
import com.namazalarm.prayer.Prayer
import com.namazalarm.ui.MainViewModel
import com.namazalarm.ui.common.formatCountdown
import com.namazalarm.ui.common.formatTime
import java.time.Duration
import java.time.format.DateTimeFormatter

@Composable
fun PrayerScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val prayerSettings by vm.prayerSettings.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val prayers = vm.todayPrayers()
    val tomorrow = vm.tomorrowPrayers()
    val next = AlarmScheduler.nextPrayer(vm.prayerConfig(), now)
    val (nextPrayer, nextTime) = next ?: (Prayer.FAJR to now.plusDays(1))

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Prayer Times", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "${settings.city}, ${settings.country} · ${now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy"))}",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(16.dp)) {
                Text("Next prayer: ${nextPrayer.display} at ${nextTime.format(DateTimeFormatter.ofPattern("hh:mm a"))}", fontWeight = FontWeight.Bold)
                Text("Countdown: ${formatCountdown(Duration.between(now, nextTime).seconds)}")
            }
        }

        listOf(Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).forEach { p ->
            val t = prayers.times.getValue(p)
            val isNext = p == nextPrayer
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(p.display, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(formatTime(t.hour, t.minute, settings.timeFormat24h), style = MaterialTheme.typography.titleMedium)
                    }
                    if (p != Prayer.SUNRISE) {
                        val setting = prayerSettings.firstOrNull { it.prayer == p.name }
                            ?: PrayerSettingEntity(prayer = p.name)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Reminder")
                            Switch(
                                checked = setting.enabled,
                                onCheckedChange = { vm.updatePrayerSetting(setting.copy(enabled = it)) }
                            )
                        }
                        if (setting.enabled) {
                            Text("Remind before prayer", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0, 5, 10, 15, 20).forEach { m ->
                                    FilterChip(
                                        selected = setting.reminderBeforeMinutes == m,
                                        onClick = { vm.updatePrayerSetting(setting.copy(reminderBeforeMinutes = m)) },
                                        label = { Text(if (m == 0) "At time" else "$m min") }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALARM" to "Alarm sound", "NOTIFICATION" to "Notification", "VIBRATION_ONLY" to "Vibration", "SILENT" to "Silent").forEach { (mode, label) ->
                                    FilterChip(
                                        selected = setting.mode == mode,
                                        onClick = { vm.updatePrayerSetting(setting.copy(mode = mode)) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text("Calculation method", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalcMethod.values().forEach { m ->
                FilterChip(
                    selected = settings.calcMethod == m,
                    onClick = { vm.updateSettings { it.copy(calcMethod = m) } },
                    label = { Text(m.name) }
                )
            }
        }
        Text(
            "Tomorrow — Fajr ${formatTime(tomorrow.times.getValue(Prayer.FAJR).hour, tomorrow.times.getValue(Prayer.FAJR).minute, settings.timeFormat24h)} · " +
                "Maghrib ${formatTime(tomorrow.times.getValue(Prayer.MAGHRIB).hour, tomorrow.times.getValue(Prayer.MAGHRIB).minute, settings.timeFormat24h)} · " +
                "Isha ${formatTime(tomorrow.times.getValue(Prayer.ISHA).hour, tomorrow.times.getValue(Prayer.ISHA).minute, settings.timeFormat24h)}",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(24.dp))
    }
}

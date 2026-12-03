package com.namazalarm.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namazalarm.alarm.AlarmScheduler
import com.namazalarm.prayer.AsrMethod
import com.namazalarm.prayer.CalcMethod
import com.namazalarm.ui.MainViewModel

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Section("General") {
            SettingRow("App ON/OFF", "Pause or resume all alarms and reminders") {
                Switch(checked = settings.appEnabled, onCheckedChange = { vm.setAppEnabled(it) })
            }
            Text("Theme", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("DARK" to "Dark", "LIGHT" to "Light", "SYSTEM" to "System").forEach { (v, l) ->
                    FilterChip(selected = settings.theme == v, onClick = { vm.updateSettings { it.copy(theme = v) } }, label = { Text(l) })
                }
            }
            Text("Time format", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = !settings.timeFormat24h, onClick = { vm.updateSettings { it.copy(timeFormat24h = false) } }, label = { Text("12-hour") })
                FilterChip(selected = settings.timeFormat24h, onClick = { vm.updateSettings { it.copy(timeFormat24h = true) } }, label = { Text("24-hour") })
            }
        }

        Section("Alarm defaults") {
            SettingRow("Vibration", "Vibrate when alarms ring") {
                Switch(checked = settings.defaultVibration, onCheckedChange = { checked -> vm.updateSettings { it.copy(defaultVibration = checked) } })
            }
            Text("Default snooze: ${settings.defaultSnoozeMinutes} min", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 15, 20).forEach { m ->
                    FilterChip(selected = settings.defaultSnoozeMinutes == m, onClick = { vm.updateSettings { it.copy(defaultSnoozeMinutes = m) } }, label = { Text("$m") })
                }
            }
            Text("Alarm volume: ${(settings.alarmVolume * 100).toInt()}%", fontWeight = FontWeight.Medium)
            Slider(
                value = settings.alarmVolume,
                onValueChange = { v -> vm.updateSettings { it.copy(alarmVolume = v) } },
                valueRange = 0.1f..1f
            )
            Text("Fade-in: ${settings.fadeInSeconds}s", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 5, 10, 30).forEach { s ->
                    FilterChip(selected = settings.fadeInSeconds == s, onClick = { vm.updateSettings { it.copy(fadeInSeconds = s) } }, label = { Text("${s}s") })
                }
            }
            Button(onClick = { vm.testAlarm() }, modifier = Modifier.fillMaxWidth()) {
                Text("Test Alarm (rings in a few seconds)")
            }
        }

        Section("Prayer settings") {
            Text("Location: ${settings.city}, ${settings.country}", fontWeight = FontWeight.Medium)
            Text("Calculation method", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CalcMethod.values().forEach { m ->
                    FilterChip(selected = settings.calcMethod == m, onClick = { vm.updateSettings { it.copy(calcMethod = m) } }, label = { Text(m.name) })
                }
            }
            Text("Asr method", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AsrMethod.values().forEach { m ->
                    FilterChip(selected = settings.asrMethod == m, onClick = { vm.updateSettings { it.copy(asrMethod = m) } }, label = { Text(m.name) })
                }
            }
            Text("Minute adjustments", fontWeight = FontWeight.Medium)
            AdjustmentRow("Fajr", settings.fajrAdjustment) { newValue -> vm.updateSettings { it.copy(fajrAdjustment = newValue) } }
            AdjustmentRow("Dhuhr", settings.dhuhrAdjustment) { newValue -> vm.updateSettings { it.copy(dhuhrAdjustment = newValue) } }
            AdjustmentRow("Asr", settings.asrAdjustment) { newValue -> vm.updateSettings { it.copy(asrAdjustment = newValue) } }
            AdjustmentRow("Maghrib", settings.maghribAdjustment) { newValue -> vm.updateSettings { it.copy(maghribAdjustment = newValue) } }
            AdjustmentRow("Isha", settings.ishaAdjustment) { newValue -> vm.updateSettings { it.copy(ishaAdjustment = newValue) } }
        }

        Section("Notifications") {
            SettingRow("Notifications", "Allow prayer and alarm notifications") {
                Switch(checked = settings.notificationsEnabled, onCheckedChange = { checked -> vm.updateSettings { it.copy(notificationsEnabled = checked) } })
            }
            SettingRow("Prayer notifications", null) {
                Switch(checked = settings.prayerNotificationsEnabled, onCheckedChange = { checked -> vm.updateSettings { it.copy(prayerNotificationsEnabled = checked) } })
            }
            SettingRow("Alarm notifications", null) {
                Switch(checked = settings.alarmNotificationsEnabled, onCheckedChange = { checked -> vm.updateSettings { it.copy(alarmNotificationsEnabled = checked) } })
            }
        }

        Section("Permissions") {
            PermissionRow(context, "Notifications", "Required to show alarm and prayer alerts.",
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                else true)
            PermissionRow(context, "Exact alarms", "Lets alarms ring at the exact scheduled time, even in Doze mode.",
                AlarmScheduler.canScheduleExact(context))
            PermissionRow(context, "Full-screen alarm", "Shows the alarm screen over the lock screen.",
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                    (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).canUseFullScreenIntent()
                else true)
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    })
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Open Android app settings") }
        }

        Text(
            "Namaz Alarm 1.0.0 · Prayer times are calculated on-device (no internet needed) · Lahore, Asia/Karachi",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String?, control: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        control()
    }
}

@Composable
private fun AdjustmentRow(name: String, value: Int, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("$name: ${if (value >= 0) "+" else ""}$value min")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onChange((value - 1).coerceAtLeast(-30)) }) { Text("−1") }
            OutlinedButton(onClick = { onChange((value + 1).coerceAtMost(30)) }) { Text("+1") }
        }
    }
}

@Composable
private fun PermissionRow(context: Context, name: String, why: String, granted: Boolean) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.Medium)
            Text(why, style = MaterialTheme.typography.bodySmall)
        }
        Text(if (granted) "Granted" else "Not granted", color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
    }
}

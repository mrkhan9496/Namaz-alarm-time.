package com.namazalarm.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.namazalarm.alarm.AlarmScheduler
import com.namazalarm.prayer.Prayer
import com.namazalarm.ui.MainViewModel
import com.namazalarm.ui.Routes
import com.namazalarm.ui.common.GeometricPattern
import com.namazalarm.ui.common.formatCountdown
import com.namazalarm.ui.common.formatTime
import com.namazalarm.ui.theme.Gold
import java.time.Duration
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, nav: NavController) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val alarms by vm.alarms.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var showOffConfirm by remember { mutableStateOf(false) }

    val prayers = vm.todayPrayers()
    val next = AlarmScheduler.nextPrayer(vm.prayerConfig(), now)
    val (nextPrayer, nextTime) = next ?: (Prayer.FAJR to now.plusDays(1))
    val remaining = Duration.between(now, nextTime).seconds
    val activeAlarms = alarms.filter { it.enabled }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Namaz Alarm", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                }
            }
        }

        item {
            // Next prayer card with geometric pattern + live countdown
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    GeometricPattern(modifier = Modifier.size(180.dp).align(Alignment.CenterEnd))
                    Column {
                        Text("NEXT PRAYER", letterSpacing = 2.sp, style = MaterialTheme.typography.labelLarge, color = Gold)
                        Text(nextPrayer.display.uppercase(), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text(
                            nextTime.format(DateTimeFormatter.ofPattern("hh:mm a")),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text("Time remaining: ${formatCountdown(remaining)}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${settings.city.uppercase()}, ${settings.country.uppercase()}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            "Now: ${now.format(DateTimeFormatter.ofPattern("hh:mm:ss a"))}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item {
            // Global ON/OFF
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(if (settings.appEnabled) "App ACTIVE" else "App PAUSED", fontWeight = FontWeight.Bold)
                        Text(
                            if (settings.appEnabled) "All alarms & prayer reminders are on"
                            else "All alarms & reminders are paused",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = settings.appEnabled,
                        onCheckedChange = { on ->
                            if (on) vm.setAppEnabled(true) else showOffConfirm = true
                        }
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Today's Prayers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { nav.navigate(Routes.PRAYER) }) { Text("View all") }
            }
        }

        items(listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) { p ->
            val t = prayers.times.getValue(p)
            val isNext = p == nextPrayer
            Card(
                modifier = Modifier.fillMaxWidth().alpha(if (isNext) 1f else 0.85f),
                colors = CardDefaults.cardColors(
                    containerColor = if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(p.display, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal)
                    Text(formatTime(t.hour, t.minute, settings.timeFormat24h))
                }
            }
        }

        item {
            Text("Active alarms (${activeAlarms.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (activeAlarms.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, contentDescription = null)
                        Text(" No active alarms — tap + to add one", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        } else {
            items(activeAlarms.take(5)) { a ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(a.title, fontWeight = FontWeight.Medium)
                        Text(formatTime(a.hour, a.minute, settings.timeFormat24h))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        FloatingActionButton(
            onClick = { nav.navigate(Routes.ADD_ALARM) },
            modifier = Modifier.padding(16.dp)
        ) { Icon(Icons.Filled.Add, contentDescription = "Quick Add Alarm") }
    }

    if (showOffConfirm) {
        AlertDialog(
            onDismissRequest = { showOffConfirm = false },
            title = { Text("Pause all alarms?") },
            text = { Text("This will pause every alarm and prayer reminder until you turn the app back on.") },
            confirmButton = {
                Button(onClick = { vm.setAppEnabled(false); showOffConfirm = false }) { Text("Pause all") }
            },
            dismissButton = {
                TextButton(onClick = { showOffConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

package com.namazalarm.ui.alarms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.namazalarm.data.AlarmEntity
import com.namazalarm.ui.MainViewModel
import com.namazalarm.ui.Routes
import com.namazalarm.ui.common.dayNames
import com.namazalarm.ui.common.formatTime

@Composable
fun AlarmsScreen(vm: MainViewModel, nav: NavController) {
    val alarms by vm.alarms.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<AlarmEntity?>(null) }
    val custom = alarms.filter { !it.isPrayerAlarm }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Alarms", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (custom.isEmpty()) {
            Text("No alarms yet. Tap + to create your first alarm.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(custom, key = { it.id }) { alarm ->
                Card(
                    modifier = Modifier.fillMaxWidth().alpha(if (alarm.enabled) 1f else 0.55f),
                    colors = CardDefaults.cardColors(
                        containerColor = if (alarm.enabled) MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(alarm.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                formatTime(alarm.hour, alarm.minute, settings.timeFormat24h),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                when {
                                    alarm.isOneTime -> "One-time"
                                    alarm.isDaily -> "Every day"
                                    else -> alarm.repeatDaySet.sorted().joinToString(" ") { dayNames[it - 1] }
                                } + (alarm.label.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall
                            )
                            alarm.soundName?.let { Text("Sound: $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Switch(
                                checked = alarm.enabled,
                                onCheckedChange = { vm.setAlarmEnabled(alarm, it) }
                            )
                            Row {
                                IconButton(onClick = { nav.navigate(Routes.editAlarm(alarm.id)) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit")
                                }
                                IconButton(onClick = { vm.duplicateAlarm(alarm) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate")
                                }
                                IconButton(onClick = { toDelete = alarm }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            FloatingActionButton(onClick = { nav.navigate(Routes.ADD_ALARM) }) {
                Icon(Icons.Filled.Add, contentDescription = "Add alarm")
            }
        }
    }

    toDelete?.let { alarm ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete alarm?") },
            text = { Text("Delete \"${alarm.title}\"? This cannot be undone.") },
            confirmButton = {
                Button(onClick = { vm.deleteAlarm(alarm); toDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}

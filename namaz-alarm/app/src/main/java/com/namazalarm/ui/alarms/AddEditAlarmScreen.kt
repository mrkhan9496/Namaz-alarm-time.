package com.namazalarm.ui.alarms

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.namazalarm.audio.SoundManager
import com.namazalarm.data.AlarmEntity
import com.namazalarm.ui.MainViewModel
import com.namazalarm.ui.Routes
import com.namazalarm.ui.common.dayNames
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditAlarmScreen(vm: MainViewModel, nav: NavController, alarmId: Long?) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val alarms by vm.alarms.collectAsStateWithLifecycle()
    val existing = alarms.firstOrNull { it.id == alarmId }

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var days by remember { mutableStateOf(existing?.repeatDaySet ?: emptySet()) }
    var oneTime by remember { mutableStateOf(existing?.isOneTime ?: true) }
    var vibration by remember { mutableStateOf(existing?.vibration ?: settings.defaultVibration) }
    var snoozeEnabled by remember { mutableStateOf(existing?.snoozeEnabled ?: true) }
    var snoozeMinutes by remember { mutableStateOf(existing?.snoozeMinutes ?: settings.defaultSnoozeMinutes) }
    var durationMinutes by remember { mutableStateOf(existing?.durationMinutes ?: settings.defaultDurationMinutes) }
    var soundUri by remember { mutableStateOf(existing?.soundUri ?: settings.defaultSoundUri) }
    var soundName by remember { mutableStateOf(existing?.soundName ?: settings.defaultSoundName ?: "Default alarm") }
    var customFileInfo by remember { mutableStateOf<String?>(null) }
    var previewPlaying by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // A sound picked in the Sound Library screen is returned here via
    // SavedStateHandle; apply it to this form.
    val backStackEntry by nav.currentBackStackEntryAsState()
    val pickedUri by backStackEntry?.savedStateHandle
        ?.getStateFlow<String?>("picked_sound_uri", null)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf<String?>(null) }
    val pickedName by backStackEntry?.savedStateHandle
        ?.getStateFlow<String?>("picked_sound_name", null)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pickedUri) {
        val uri = pickedUri ?: return@LaunchedEffect
        soundUri = uri
        soundName = pickedName ?: soundName
        customFileInfo = null
        backStackEntry?.savedStateHandle?.remove<String>("picked_sound_uri")
        backStackEntry?.savedStateHandle?.remove<String>("picked_sound_name")
    }

    val cal = Calendar.getInstance()
    val pickerState: TimePickerState = rememberTimePickerState(
        initialHour = existing?.hour ?: cal.get(Calendar.HOUR_OF_DAY),
        initialMinute = existing?.minute ?: cal.get(Calendar.MINUTE),
        is24Hour = settings.timeFormat24h
    )

    // Document picker for custom audio (MP3/WAV/M4A/AAC/OGG).
    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!SoundManager.isAudioMimeType(context.contentResolver, uri)) {
            error = "Please choose an audio file (MP3, WAV, M4A, AAC, OGG)."
            return@rememberLauncherForActivityResult
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val name = SoundManager.fileName(context, uri)
        val dur = SoundManager.durationMs(context, uri)
        soundUri = "custom:$uri"
        soundName = name
        customFileInfo = "File: $name" + (dur?.let { " · ${it / 1000}s" } ?: "")
        error = null
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (existing == null) "Add Alarm" else "Edit Alarm", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        TimePicker(state = pickerState)

        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("Alarm title") }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("e.g. Fajr Reminder") }
        )
        OutlinedTextField(
            value = label, onValueChange = { label = it },
            label = { Text("Label / description (optional)") }, modifier = Modifier.fillMaxWidth()
        )

        Text("Repeat", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = oneTime, onClick = { oneTime = true; days = emptySet() }, label = { Text("One-time") })
            FilterChip(selected = !oneTime && days.size == 7, onClick = { oneTime = false; days = (1..7).toSet() }, label = { Text("Daily") })
            FilterChip(selected = !oneTime && days.isNotEmpty() && days.size < 7, onClick = { oneTime = false; if (days.isEmpty()) days = setOf(1) }, label = { Text("Custom days") })
        }
        if (!oneTime) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d ->
                    FilterChip(
                        selected = days.contains(d),
                        onClick = { days = if (days.contains(d)) days - d else days + d },
                        label = { Text(dayNames[d - 1]) }
                    )
                }
            }
        }

        Text("Sound: $soundName", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { nav.navigate(Routes.SOUNDS) }) { Text("Choose sound") }
            OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) { Text("Use my own audio") }
            IconButton(onClick = {
                if (previewPlaying) {
                    SoundManager.stopPreview(); previewPlaying = false
                } else {
                    previewPlaying = SoundManager.preview(context, com.namazalarm.audio.SoundOption(soundUri ?: "tone:gentle", soundName, ""))
                    if (!previewPlaying) error = "Audio file is unavailable (moved or deleted)."
                }
            }) {
                Icon(if (previewPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = "Preview")
            }
        }
        customFileInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (soundUri?.startsWith("custom:") == true &&
            !SoundManager.customAudioAvailable(context, soundUri!!)
        ) {
            Text("Warning: this audio file can no longer be opened. Pick another sound.", color = MaterialTheme.colorScheme.error)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Vibration")
            Switch(checked = vibration, onCheckedChange = { vibration = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Snooze")
            Switch(checked = snoozeEnabled, onCheckedChange = { snoozeEnabled = it })
        }
        if (snoozeEnabled) {
            Text("Snooze duration")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 20).forEach { m ->
                    FilterChip(selected = snoozeMinutes == m, onClick = { snoozeMinutes = m }, label = { Text("$m min") })
                }
            }
        }
        Text("Alarm duration")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5, 10, 15).forEach { m ->
                FilterChip(selected = durationMinutes == m, onClick = { durationMinutes = m }, label = { Text("$m min") })
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    val finalTitle = title.trim().ifBlank { "Alarm" }
                    val repeat = when {
                        oneTime -> ""
                        else -> days.sorted().joinToString(",")
                    }
                    val alarm = AlarmEntity(
                        id = existing?.id ?: 0,
                        title = finalTitle,
                        hour = pickerState.hour, minute = pickerState.minute,
                        enabled = existing?.enabled ?: true,
                        repeatDays = repeat,
                        soundUri = soundUri, soundName = soundName,
                        vibration = vibration, snoozeEnabled = snoozeEnabled,
                        snoozeMinutes = snoozeMinutes, durationMinutes = durationMinutes,
                        label = label.trim()
                    )
                    if (existing == null) vm.addAlarm(alarm) else vm.updateAlarm(alarm)
                    SoundManager.stopPreview()
                    nav.popBackStack()
                },
                modifier = Modifier.weight(1f)
            ) { Text("Save Alarm") }
            OutlinedButton(onClick = { SoundManager.stopPreview(); nav.popBackStack() }) { Text("Cancel") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

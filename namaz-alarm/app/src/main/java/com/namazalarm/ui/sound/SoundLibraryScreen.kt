package com.namazalarm.ui.sound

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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namazalarm.audio.SoundManager
import com.namazalarm.ui.MainViewModel
import com.namazalarm.ui.common.EqualizerBars

/**
 * Built-in sound library. Sounds come only from (a) generated tones made at
 * runtime and (b) the device's own system alarm tones — no copyrighted audio
 * is bundled. Tapping "Use" applies the sound to the alarm being added/edited
 * (returned via the previous screen's SavedStateHandle) and goes back.
 */
@Composable
fun SoundLibraryScreen(vm: MainViewModel, nav: NavController) {
    val context = LocalContext.current
    val sounds = remember { SoundManager.allSounds(context) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) { onDispose { SoundManager.stopPreview() } }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Sound Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Built-in tones are generated on your device or taken from your phone's system alarm tones — no copyrighted audio is included.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SoundManager.categories.forEach { category ->
                val inCategory = sounds.filter { it.category == category }
                if (inCategory.isNotEmpty()) {
                    item {
                        Text(category, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    items(inCategory, key = { it.id }) { sound ->
                        val playing = playingId == sound.id
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sound.name, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (sound.id.startsWith("tone:")) "Generated tone" else "System tone",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (playing) EqualizerBars(playing = true)
                                TextButton(onClick = {
                                    SoundManager.stopPreview()
                                    nav.previousBackStackEntry?.savedStateHandle?.set(
                                        "picked_sound_uri", sound.id
                                    )
                                    nav.previousBackStackEntry?.savedStateHandle?.set(
                                        "picked_sound_name", sound.name
                                    )
                                    nav.popBackStack()
                                }) { Text("Use") }
                                IconButton(onClick = {
                                    if (playing) {
                                        SoundManager.stopPreview(); playingId = null
                                    } else {
                                        val ok = SoundManager.preview(context, sound)
                                        playingId = if (ok) sound.id else null
                                        if (!ok) notice = "Could not play this sound on this device."
                                    }
                                }) {
                                    Icon(
                                        if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = if (playing) "Stop" else "Play"
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Tap “Use” on any sound to set it for the alarm you are adding or editing.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

package com.namazalarm.audio

import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.provider.OpenableColumns
import java.util.concurrent.Executors

/**
 * Sound library + custom audio handling.
 *
 * Built-in sounds use ONLY freely available sources:
 *  - Android system alarm/notification tones (RingtoneManager, TYPE_ALARM)
 *  - Generated tones produced at runtime with ToneGenerator (no bundled audio,
 *    so no copyrighted material is included in the app).
 * Custom audio is picked with the Android document picker (ACTION_OPEN_DOCUMENT),
 * the URI permission is persisted, and missing files are handled gracefully.
 */
data class SoundOption(
    val id: String,          // stored in AlarmEntity.soundUri, e.g. "system:<uri>", "tone:gentle", "custom:<uri>"
    val name: String,
    val category: String,
    val durationMs: Long? = null
)

object SoundManager {

    private var previewPlayer: MediaPlayer? = null
    private var toneGen: ToneGenerator? = null
    private val toneExecutor = Executors.newSingleThreadExecutor()

    val categories = listOf(
        "Gentle", "Classic", "Digital", "Soft Chime",
        "Islamic Reminder", "Fajr Reminder", "Nature"
    )

    /** System alarm tones available on this device. */
    fun systemTones(context: Context): List<SoundOption> {
        val out = mutableListOf<SoundOption>()
        runCatching {
            val rm = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
            val cursor = rm.cursor
            while (cursor.moveToNext()) {
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)
                val uri = rm.getRingtoneUri(cursor.position)
                out += SoundOption("system:$uri", title, "Classic")
            }
            cursor.close()
        }
        if (out.isEmpty()) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let {
                out += SoundOption("system:$it", "Default alarm", "Classic")
            }
        }
        return out
    }

    /** Generated (synthesised) tones — no audio files bundled. */
    fun generatedTones(): List<SoundOption> = listOf(
        SoundOption("tone:gentle", "Gentle Wake", "Gentle"),
        SoundOption("tone:soft_chime", "Soft Chime", "Soft Chime"),
        SoundOption("tone:digital", "Digital Beep", "Digital"),
        SoundOption("tone:fajr", "Fajr Reminder Tone", "Fajr Reminder"),
        SoundOption("tone:islamic", "Islamic Reminder Tone", "Islamic Reminder"),
        SoundOption("tone:nature", "Nature Birds (tone)", "Nature")
    )

    fun allSounds(context: Context): List<SoundOption> =
        generatedTones() + systemTones(context)

    fun fileName(context: Context, uri: Uri): String {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx)
            }
        }
        return name ?: (uri.lastPathSegment ?: "Custom audio")
    }

    fun durationMs(context: Context, uri: Uri): Long? = runCatching {
        MediaMetadataRetriever().use { r ->
            r.setDataSource(context, uri)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        }
    }.getOrNull()

    /** Preview any sound option. Returns false when the file is missing/unplayable. */
    fun preview(context: Context, option: SoundOption): Boolean {
        stopPreview()
        return when {
            option.id.startsWith("tone:") -> {
                playGeneratedTone(context, option.id.removePrefix("tone:"))
                true
            }
            option.id.startsWith("system:") || option.id.startsWith("custom:") -> {
                runCatching {
                    val uri = Uri.parse(option.id.substringAfter(":"))
                    previewPlayer = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                        )
                        setDataSource(context, uri)
                        prepare()
                        start()
                    }
                    true
                }.getOrDefault(false)
            }
            else -> false
        }
    }

    fun stopPreview() {
        previewPlayer?.runCatching { stop(); release() }
        previewPlayer = null
        stopGeneratedTone()
    }

    /** Plays a short generated melody with ToneGenerator (no bundled audio). */
    fun playGeneratedTone(context: Context, tone: String) {
        toneExecutor.execute {
            runCatching {
                val gen = ToneGenerator(AudioManager.STREAM_ALARM, 80)
                toneGen = gen
                val seq = when (tone) {
                    "soft_chime" -> listOf(880 to 250, 1175 to 250, 1568 to 400)
                    "digital" -> listOf(1200 to 120, 1200 to 120, 1200 to 120)
                    "fajr", "islamic" -> listOf(523 to 400, 659 to 400, 784 to 600, 1047 to 800)
                    "nature" -> listOf(1568 to 150, 2093 to 150, 1568 to 150, 2093 to 300)
                    else -> listOf(660 to 400, 880 to 600)
                }
                for ((freq, ms) in seq) {
                    gen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, ms)
                    Thread.sleep(ms.toLong() + 80)
                }
                gen.release()
                toneGen = null
            }
        }
    }

    fun stopGeneratedTone() {
        runCatching { toneGen?.release() }
        toneGen = null
    }

    /** True when a stored custom-audio URI can still be opened. */
    fun customAudioAvailable(context: Context, uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString.removePrefix("custom:")) }.getOrNull() ?: return false
        return runCatching {
            context.contentResolver.openInputStream(uri)?.close()
            true
        }.getOrDefault(false)
    }

    fun isAudioMimeType(resolver: ContentResolver, uri: Uri): Boolean {
        val type = resolver.getType(uri) ?: return false
        return type.startsWith("audio/")
    }
}

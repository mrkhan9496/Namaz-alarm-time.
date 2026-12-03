# Namaz Alarm — Android App

A professional, premium prayer reminder and customizable alarm app for Android,
built with Kotlin + Jetpack Compose (Material 3).

## Features

- **Home dashboard** — live clock, date, Lahore (Asia/Karachi), today's prayer
  times, next prayer + live countdown, active alarms, global app ON/OFF switch.
- **Prayer times** — computed dynamically on-device with a validated
  PrayTimes-style astronomical algorithm (never hardcoded). Calculation methods:
  MWL, ISNA, Egypt, Makkah, Karachi, Tehran, Jafari; Standard/Hanafi Asr;
  per-prayer minute adjustments; offline.
- **Alarms** — full CRUD, 12/24h time picker, one-time/daily/custom weekdays,
  duplicate/edit/delete, per-alarm sound, vibration, snooze (5/10/15/20 min),
  duration, labels.
- **Custom audio** — Android document picker (MP3/WAV/M4A/AAC/OGG), filename +
  duration shown, preview Play/Stop, per-alarm custom sound, graceful handling
  of missing files.
- **Built-in sound library** — generated tones (runtime synthesis) + the
  device's own system alarm tones. No copyrighted audio is bundled.
- **Prayer reminders** — per-prayer on/off, sound, vibration, remind-before
  (0/5/10/15/20 min), mode (alarm / notification / vibration / silent).
- **Real alarms** — AlarmManager exact alarms (with `SCHEDULE_EXACT_ALARM`
  handling), notification channels, full-screen intent ringing screen with
  Snooze/Stop, vibration, animated equalizer; Boot receiver reschedules after
  reboot, timezone and date changes.
- **Settings** — theme (dark/light/system), time format, default sound /
  vibration / snooze / volume / fade-in, calculation settings, notification
  toggles, permission status with open-settings buttons, Test Alarm.
- **Persistence** — Room database for alarms + prayer settings, DataStore for
  app settings. Fully offline for core alarms and prayer times.

## Build — easiest way (no Android Studio needed)

GitHub builds the APK for free in the cloud:

1. Go to https://github.com/new — create a new **public** repository named
   `namaz-alarm` (no README, no .gitignore).
2. Upload this whole project folder to that repository (GitHub web:
   "uploading an existing file" — drag the folder's contents in).
3. Open the **Actions** tab, click **Build Namaz Alarm APK**, then
   **Run workflow**. Wait about 5 minutes for the green tick.
4. Click that run, download **Namaz-Alarm-APK**, unzip it, and install
   `app-debug.apk` on your phone (allow "Install unknown apps" for your
   browser/files app when asked).

The workflow file is already in this project at
`.github/workflows/build-apk.yml` — nothing else needs adding.

## Build — on your own laptop (Android Studio)

```bash
export ANDROID_HOME=/opt/android-sdk   # or wherever the SDK lives
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Requirements: JDK 17, Android SDK 34 (platform + build-tools 34.0.0).
On a normal machine (Windows / macOS / Linux with Android Studio) this
builds with the standard Gradle wrapper — no special setup is needed beyond
the JDK and the Android SDK.

> Note: in this sandboxed Linux VM the Gradle build cannot run, because the
> sandbox intercepts all loopback TCP connections (Gradle's client↔daemon
> protocol needs `127.0.0.1` TCP; the interceptor answers with
> "Other TCP connections is turned off for this assistant", which Gradle
> reports as `DaemonConnectionException: Could not receive a message from
> the daemon` / `Unexpected type tag 109`). The JDK, Android SDK
> (platform 34, build-tools 34.0.0, platform-tools), Gradle 8.7 and the
> Kotlin compiler were all installed and verified in the VM, but the APK
> itself must be built on a normal machine.

## Verification done in this environment

- `PrayerTimes.kt` compiles cleanly with kotlinc 2.0.21.
- Prayer calculation verified by running it for Lahore on 2026-11-28/29
  (Karachi method, Hanafi Asr): Fajr 05:16, Dhuhr 11:53, Asr 15:22,
  Maghrib 17:01, Isha 18:25 — correct ordering and plausible for Lahore
  in late November. (This run caught and fixed an Asr formula bug where
  Asr was computed before Dhuhr.)

## Architecture

```
com.namazalarm
├── prayer/     PrayerTimes.kt  (astronomical calculation)
├── data/       Room DB + DAOs, DataStore settings, repository
├── alarm/      AlarmScheduler, receivers, RingingService
├── audio/      SoundManager (system tones, generated tones, custom audio)
└── ui/         Compose screens: home, alarms, prayer, settings, sound, ringing
```

## Notes

- Default location is Lahore, Pakistan (31.5204° N, 74.3587° E), timezone
  Asia/Karachi. Prayer times use the Karachi method + Hanafi Asr by default.
- The built-in "Azan" is intentionally NOT bundled: no freely licensed Azan
  recording is included in this project. Users can upload their own legally
  obtained Azan audio as a custom alarm sound.

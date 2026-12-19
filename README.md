# Vibe Player — v0.2.0

An original offline music and video player for Android. Vibe Player plays
files already on the device — no streaming, no downloads, no account.

Inspired by the feature set found by Reverse Engineer Anything on Lark
Player (see `../rea-lark-player.md`), but **not a copy**: all code, UI,
name, package and icon are original to this project.

## Features (v0.2)

- Scan local audio/video with MediaStore; browse by Song, Artist, Album, Genre, Folder, Videos
- Play audio (MP3, FLAC, AAC, WAV, M4A) and video (MP4, MKV, WEBM, 3GP) with Media3 / ExoPlayer
- Play/pause, next/previous, seek, shuffle, repeat (off / all / one)
- Background playback with a foreground MediaSession service and notification controls
- Playlists: create, add songs, remove songs, delete, play all — stored in Room
- Equalizer: Android AudioEffect equalizer, 6 presets (Normal, Pop, Rock, Jazz, Classical, Dance) + bass boost, persisted in DataStore
- **Per-band equalizer sliders (v0.2):** 5 sliders, one per band (−15..+15 dB, 0.5 dB steps). Moving any slider switches to a Custom preset whose levels are persisted in DataStore; choosing a built-in preset resets the bands to it, and "Reset bands to Normal" restores flat. Slider labels use typical 5-band centre frequencies (60 Hz, 230 Hz, 910 Hz, 3.6 kHz, 14 kHz); a device's equalizer may use slightly different centres.
- **Floating window player (v0.2):** a small draggable overlay (title, play/pause, next, close) that appears over other apps while music plays. Turn it on in Settings → it asks for the system "Display over other apps" permission first, and only shows the overlay once that is granted. Tap the overlay to return to the full player; ✕ hides it until the next track or play toggle. It talks to the same ExoPlayer in the foreground PlaybackService, so playback is never duplicated.
- **Video-to-audio extraction (v0.2):** from a video's menu, "Extract audio" copies the video's audio track into Music/Vibe Player, with progress and a saved-file confirmation. Honest note: this is **extraction, not re-encoding** — the audio bytes are copied untouched (no quality loss, no FFmpeg needed). AAC audio is re-wrapped as .m4a, MP3 audio is copied as .mp3; other audio formats (Opus, Vorbis, AC3, …) cannot be saved without re-encoding, so the app says so instead of producing a broken file. The new file appears under Songs after a rescan.
- Sleep timer: off / 15 / 30 / 45 / 60 minutes
- Lyrics: embedded ID3v2 USLT (MP3) and FLAC Vorbis-comment lyrics, shown when present
- Day/night theme (Material 3, violet + teal)

## TODO (v0.3, not faked)

- Set a song as ringtone

## Tech

- Kotlin, Jetpack Compose (Material 3), Navigation Compose
- Media3 1.4.1 (ExoPlayer + MediaSession), Room 2.6.1, DataStore Preferences, Coil
- minSdk 26, targetSdk 34, compileSdk 34
- Package: `com.justab17.vibeplayer`

## Build in Android Studio

1. Open Android Studio (Hedgehog or newer, with JDK 17).
2. Open this folder: `vibe-player`.
3. Let Gradle sync. Android Studio downloads the Android SDK, Gradle 8.7 and all dependencies on first sync — an internet connection is needed for that first download.
4. Connect a phone with USB debugging, or start an emulator (API 26+).
5. Run the `app` configuration. Grant the media permission when asked, and the library will scan.

No API key, no account and no server are needed.

## Build a signed AAB for Play Store

1. In Android Studio: **Build → Generate Signed App Bundle / APK → Android App Bundle**.
2. Create a new upload keystore (keep the `.jks` file and its passwords safe — losing it means you cannot update the app later).
3. Choose `release`, build, and find the `.aab` under `app/release/`.
4. In Google Play Console (a $25 one-time developer account): create the app, fill in the store listing, privacy policy, content rating and screenshots, then upload the `.aab` to a testing track first.
5. The version in `app/build.gradle.kts` (`versionCode` / `versionName`) must go up for every new release.

## Change the app name / package

- App name: `app/src/main/res/values/strings.xml`, `app_name`. Also update `rootProject.name` in `settings.gradle.kts` if you want the project name to match.
- Package: Android Studio → right-click the package in the Project view → **Refactor → Rename**, then update `namespace` and `applicationId` in `app/build.gradle.kts` to the same value. The Play Store package name cannot change after the first upload, so pick it before publishing.

## Permissions

- `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO` (Android 13+), `READ_EXTERNAL_STORAGE` (Android 12 and below), `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `MODIFY_AUDIO_SETTINGS`.
- `SYSTEM_ALERT_WINDOW` (v0.2): only used for the floating window player, and only after the user enables it in Settings and grants "Display over other apps" in system settings.
- No `INTERNET` permission — the player is offline by design.

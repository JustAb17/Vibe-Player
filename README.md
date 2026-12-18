# Vibe Player — v0.1.0

An original offline music and video player for Android. Vibe Player plays
files already on the device — no streaming, no downloads, no account.

Inspired by the feature set found by Reverse Engineer Anything on Lark
Player (see `../rea-lark-player.md`), but **not a copy**: all code, UI,
name, package and icon are original to this project.

## Features (v0.1)

- Scan local audio/video with MediaStore; browse by Song, Artist, Album, Genre, Folder, Videos
- Play audio (MP3, FLAC, AAC, WAV, M4A) and video (MP4, MKV, WEBM, 3GP) with Media3 / ExoPlayer
- Play/pause, next/previous, seek, shuffle, repeat (off / all / one)
- Background playback with a foreground MediaSession service and notification controls
- Playlists: create, add songs, remove songs, delete, play all — stored in Room
- Equalizer: Android AudioEffect equalizer, 6 presets (Normal, Pop, Rock, Jazz, Classical, Dance) + bass boost, persisted in DataStore
- Sleep timer: off / 15 / 30 / 45 / 60 minutes
- Lyrics: embedded ID3v2 USLT (MP3) and FLAC Vorbis-comment lyrics, shown when present
- Day/night theme (Material 3, violet + teal)

## TODO (v0.2, not faked)

- Floating window player
- Video-to-MP3 conversion (needs FFmpeg)
- Per-band equalizer sliders (presets only in v0.1)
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
- No `INTERNET` permission in v0.1 — the player is offline by design.

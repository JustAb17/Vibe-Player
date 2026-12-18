# Vibe Player — BUILD_NOTES.md (v0.1.0)

## Implemented

- Project scaffold: Gradle 8.7, AGP 8.5.2, Kotlin 2.0.20, version catalog (`gradle/libs.versions.toml`), minSdk 26 / targetSdk 34.
- MediaStore scanning: audio + video, grouped by song, artist, album, genre, folder (`data/media/MediaStoreScanner.kt`).
- Playback: Media3 ExoPlayer in a foreground `MediaSessionService` with notification controls (`playback/PlaybackService.kt`); UI connects via `MediaController` (`viewmodel/ViewModels.kt`, `PlayerViewModel`).
- Controls: play/pause, next/previous, seek, shuffle, repeat off/all/one; video shown in a Media3 `PlayerView` inside Compose.
- Playlists in Room: create, add, remove, delete, play all (`data/db/AppDatabase.kt`, `data/repo/Repositories.kt`).
- Equalizer: Android `Equalizer` + `BassBoost`, 6 presets, persisted in DataStore, applied live to the player session (`playback/EqualizerManager.kt`).
- Sleep timer: 15/30/45/60/off, stops playback from the service (`playback/SleepTimer.kt`).
- Lyrics: embedded ID3v2 USLT and FLAC Vorbis-comment lyrics, read locally, never fetched (`playback/LyricsReader.kt`).
- Theme: Material 3, violet + teal, dark/light toggle persisted in DataStore.
- Icon: original vector adaptive icon (violet circle, white play triangle, teal sound bars), no Lark branding.
- Permissions: only media, notifications, foreground service and audio settings. No INTERNET.

## TODO (v0.2, clearly marked in code and README)

- Floating window player (`PlaybackService.kt` TODO).
- Video-to-MP3 conversion with FFmpeg.
- Per-band equalizer sliders (presets only in v0.1).
- Set a song as ringtone.

## What was verified on this VM (no Android SDK here)

- All Kotlin files: balanced delimiters (braces/parens/brackets, ignoring strings and comments), no unresolved project-internal references, no references to resources that do not exist.
- All Gradle files: version catalog entries match every `libs.*` reference in `app/build.gradle.kts`; AGP/Kotlin/Media3/Room versions are consistent (Kotlin 2.0.20, Compose compiler extension 1.7.0).
- AndroidManifest: service, activity, permissions and intent filters are present and consistent with the code.
- No "Atlas" / Lark Player branding remains: package is `com.justab17.vibeplayer`, app name is Vibe Player.

## What was NOT verified here

- No Android SDK, JDK or Gradle is installed on this VM, so the project was **not compiled and no APK/AAB was produced**. The first compile must happen in Android Studio, which downloads the SDK and dependencies. See README.md for the exact steps.

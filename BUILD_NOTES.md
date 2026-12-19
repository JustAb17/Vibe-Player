# Vibe Player — BUILD_NOTES.md (v0.2.0)

## Implemented in v0.2

- **Floating window player** (`playback/FloatingWindowManager.kt`, wired into
  `playback/PlaybackService.kt`, toggle in `ui/settings/SettingsScreen.kt`):
  a small draggable overlay (title, play/pause, next, close) built with
  plain Views over `WindowManager.TYPE_APPLICATION_OVERLAY`, styled with the
  violet/teal theme (`res/drawable/floating_window_bg.xml`). It appears
  only while music is playing, only after the user enables it in Settings,
  and only when the system "Display over other apps" permission is granted
  — the Settings toggle opens the system permission screen when it is not.
  Tap the overlay to re-open the app; ✕ hides it until the next track or
  play toggle. It forwards controls to the same ExoPlayer in the
  foreground PlaybackService, so playback is never duplicated and the
  service is untouched apart from the new intent action and listener hooks.
  Manifest gains `SYSTEM_ALERT_WINDOW` (v0.2 only).
- **Video-to-audio extraction** (`playback/AudioExtractor.kt`,
  `viewmodel/ViewModels.kt` `ExtractionViewModel`, menu item + dialogs in
  `ui/library/LibraryScreen.kt`): per-video "Extract audio" copies the
  audio track to Music/Vibe Player with progress, then rescans so the file
  appears under Songs. This is extraction, not re-encoding: AAC audio is
  re-wrapped as .m4a via MediaMuxer, MP3 audio is copied frame-by-frame
  as .mp3; other codecs fail with an honest message instead of a broken
  file. No FFmpeg dependency was added — the maintained FFmpeg Android
  builds are archived or heavy native libraries, and extraction covers
  the common cases (camera MP4s are AAC) without them. No INTERNET.
- **Per-band equalizer sliders** (`playback/EqualizerManager.kt`,
  `data/prefs/UserPrefs.kt`, `viewmodel/ViewModels.kt`
  `EqualizerViewModel`, `ui/equalizer/EqualizerScreen.kt`): a CUSTOM
  preset joins the 6 built-in ones; 5 sliders (−15..+15 dB, 0.5 dB steps,
  typical centres 60 Hz / 230 Hz / 910 Hz / 3.6 kHz / 14 kHz). Moving a
  slider switches to Custom, starting from the active preset's levels,
  and persists the levels in DataStore; choosing a built-in preset or
  "Reset bands to Normal" restores that preset's levels. Custom levels
  are sent to the service as a float-array intent extra and re-applied on
  service start.

## Implemented in v0.1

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

## TODO (v0.3, clearly marked in code and README)

- Set a song as ringtone.

## What was verified on this VM (no Android SDK here)

- All Kotlin files: balanced delimiters (braces/parens/brackets, ignoring strings and comments), no unresolved project-internal references, no references to resources that do not exist.
- All Gradle files: version catalog entries match every `libs.*` reference in `app/build.gradle.kts`; AGP/Kotlin/Media3/Room versions are consistent (Kotlin 2.0.20, Compose compiler extension 1.7.0).
- AndroidManifest: service, activity, permissions and intent filters are present and consistent with the code.
- v0.2 checks: every new intent action/extra referenced by a ViewModel is defined in `PlaybackService`; every `R.drawable` / `R.string` reference resolves; the CUSTOM preset round-trips through DataStore (`UserPrefs.setEqPreset` writes the preset name and band levels, `eqPreset` reads it back); the floating-window permission flow only opens the system settings screen and never shows the overlay without `Settings.canDrawOverlays`.
- No "Atlas" / Lark Player branding remains: package is `com.justab17.vibeplayer`, app name is Vibe Player.

## What was NOT verified here

- No Android SDK, JDK or Gradle is installed on this VM, so the project was **not compiled and no APK/AAB was produced**. The first compile must happen in Android Studio, which downloads the SDK and dependencies. See README.md for the exact steps. In particular, the v0.2 additions (floating overlay on a real device, MediaMuxer extraction of a real video, equalizer sliders driving the hardware equalizer) have only been statically checked, not run.

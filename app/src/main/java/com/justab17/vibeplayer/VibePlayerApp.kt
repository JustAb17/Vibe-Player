package com.justab17.vibeplayer

import android.app.Application
import com.justab17.vibeplayer.data.db.AppDatabase
import com.justab17.vibeplayer.data.media.MediaStoreScanner
import com.justab17.vibeplayer.data.prefs.UserPrefs
import com.justab17.vibeplayer.data.repo.LibraryRepository
import com.justab17.vibeplayer.data.repo.PlaylistRepository
import com.justab17.vibeplayer.playback.LyricsReader

/**
 * Manual dependency holder. No DI framework in v0.1, on purpose: one
 * Application subclass wires the scanner, database, repositories and
 * preferences, and ViewModels receive them through factories.
 */
class VibePlayerApp : Application() {
    lateinit var scanner: MediaStoreScanner
        private set
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var playlistRepository: PlaylistRepository
        private set
    lateinit var userPrefs: UserPrefs
        private set
    lateinit var lyricsReader: LyricsReader
        private set

    override fun onCreate() {
        super.onCreate()
        scanner = MediaStoreScanner(this)
        libraryRepository = LibraryRepository(scanner)
        playlistRepository = PlaylistRepository(AppDatabase.get(this))
        userPrefs = UserPrefs(this)
        lyricsReader = LyricsReader(this)
    }
}

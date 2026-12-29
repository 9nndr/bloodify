package app.bloodify.android

import android.app.Application
import app.bloodify.android.core.audio.AudioEngine
import app.bloodify.android.core.data.AudioSourceResolver
import app.bloodify.android.core.data.CacheManager
import app.bloodify.android.core.data.LibraryStore
import app.bloodify.android.core.data.LocalMediaScanner
import app.bloodify.android.core.data.LyricsRepository
import app.bloodify.android.core.data.SpotifyAuthManager

class BloodifyApp : Application() {
    lateinit var controller: BloodifyController
        private set

    override fun onCreate() {
        super.onCreate()
        controller = BloodifyController(
            audio = AudioEngine(this),
            store = LibraryStore(this),
            scanner = LocalMediaScanner(this),
            spotify = SpotifyAuthManager(this),
            resolver = AudioSourceResolver(),
            lyricsRepo = LyricsRepository(),
            cacheManager = CacheManager(this)
        )
    }
}

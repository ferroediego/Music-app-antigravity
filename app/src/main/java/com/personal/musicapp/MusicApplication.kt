package com.personal.musicapp

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.personal.musicapp.audio.AudioLabEngine
import com.personal.musicapp.audio.PlayerController
import com.personal.musicapp.data.local.AppDatabase
import com.personal.musicapp.data.prefs.UserPreferencesRepository
import com.personal.musicapp.data.scanner.MediaStoreScanner

class MusicApplication : Application(), ImageLoaderFactory {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val mediaStoreScanner: MediaStoreScanner by lazy { MediaStoreScanner(this) }
    val audioLabEngine: AudioLabEngine by lazy { AudioLabEngine(this) }
    val playerController: PlayerController by lazy {
        PlayerController(this, database.musicDao(), audioLabEngine)
    }

    override fun onCreate() {
        super.onCreate()
        playerController.connect()
    }

    /**
     * Lightweight Coil ImageLoader tailored for 4 GB RAM devices (Galaxy A23 4G):
     * - Caps memory cache to 12% of app heap
     * - Caps disk cache to 32 MB
     * - Uses RGB_565 to halve bitmap RAM usage for album covers
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("artwork_cache"))
                    .maxSizeBytes(32L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}

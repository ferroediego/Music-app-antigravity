package com.personal.musicapp

import android.app.Application
import com.personal.musicapp.audio.PlayerController
import com.personal.musicapp.data.local.AppDatabase
import com.personal.musicapp.data.prefs.UserPreferencesRepository
import com.personal.musicapp.data.scanner.MediaStoreScanner

class MusicApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val mediaStoreScanner: MediaStoreScanner by lazy { MediaStoreScanner(this) }
    val playerController: PlayerController by lazy { PlayerController(this, database.musicDao()) }

    override fun onCreate() {
        super.onCreate()
        playerController.connect()
    }
}

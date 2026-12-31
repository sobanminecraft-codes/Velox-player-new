package com.example

import android.app.Application
import com.example.data.local.PreferencesRepository
import com.example.data.local.VeloxDatabase
import com.example.data.media.LocalMediaImporter
import com.example.data.repository.VideoRepository

class AppContainer(application: Application) {
    private val database: VeloxDatabase = VeloxDatabase.getInstance(application)
    val importer: LocalMediaImporter = LocalMediaImporter(application)
    val videoRepository: VideoRepository = VideoRepository(database.veloxDao(), importer)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(application)
}

class VeloxApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

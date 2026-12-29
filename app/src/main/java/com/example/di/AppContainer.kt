package com.example.di

import android.content.Context
import com.example.data.LibraryRepository
import com.example.data.local.SettingsRepository
import com.example.data.local.YanDatabase
import com.example.data.remote.YanScraperRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = YanDatabase.getInstance(appContext)

    val settingsRepository = SettingsRepository(appContext)
    val libraryRepository = LibraryRepository(database.yanDao())
    val scraperRepository = YanScraperRepository()
}

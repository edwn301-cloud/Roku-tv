package com.personaltv.home

import android.app.Application
import android.content.Context
import com.personaltv.home.data.AppArtworkLoader
import com.personaltv.home.data.AppsRepository
import com.personaltv.home.data.LibraryRepository
import com.personaltv.home.data.ProgramsRepository
import com.personaltv.home.data.SettingsRepository
import com.personaltv.home.data.WallpaperRepository
import com.personaltv.home.data.WeatherRepository
import com.personaltv.home.media.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PersonalTvApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** The launcher's long-lived pieces, created once per process. */
class AppContainer(val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsRepository(context)
    val artwork = AppArtworkLoader(context)
    val apps = AppsRepository(context, scope).also { repo ->
        repo.onPackageChanged = { pkg -> artwork.invalidate(pkg) }
    }
    val wallpapers = WallpaperRepository(context)
    val weather = WeatherRepository()
    val library = LibraryRepository(context, scope)
    val programs = ProgramsRepository(context)
    val media = MediaRepository(context, scope)
}

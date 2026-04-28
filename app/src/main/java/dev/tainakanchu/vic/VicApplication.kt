package dev.tainakanchu.vic

import android.app.Application
import dev.tainakanchu.vic.data.AppContainer
import dev.tainakanchu.vic.data.DefaultAppContainer

class VicApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}

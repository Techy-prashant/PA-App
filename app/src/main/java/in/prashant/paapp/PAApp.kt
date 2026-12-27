package `in`.prashant.paapp

import android.app.Application
import `in`.prashant.paapp.core.di.AppContainer
import `in`.prashant.paapp.core.di.DefaultAppContainer

class PAApp : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = DefaultAppContainer(this)
    }
}

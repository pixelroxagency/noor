package io.pixelrox.noor

import android.app.Application
import io.pixelrox.noor.data.NoorDeps

/**
 * Application class. Holds the [NoorDeps] singleton graph (Retrofit services,
 * repositories, DataStore) so feature ViewModels can access shared
 * dependencies without a DI framework.
 */
class NoorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NoorDeps.init(this)
    }
}

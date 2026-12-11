package com.mpora.app

import android.app.Application
import com.mapbox.common.MapboxOptions

class MporaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Public token (pk.*) from local.properties via BuildConfig.
        MapboxOptions.accessToken = BuildConfig.MAPBOX_PUBLIC_TOKEN
    }
}

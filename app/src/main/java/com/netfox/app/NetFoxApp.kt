package com.netfox.app

import android.app.Application
import com.netfox.app.data.ultimate.ApiConfigManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class NetFoxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApiConfigManager.ensureUltimateEnabledByDefault(this)
    }
}

package com.vanvault.android

import android.app.Application
import com.vanvault.android.ui.util.NotificationHelper
import dagger.hilt.android.HiltAndroidApp

/**
 * Application class — punto de entrada de Hilt y configuracion inicial de canales.
 */
@HiltAndroidApp
class VanVaultApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
    }
}

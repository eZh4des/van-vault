package com.vanvault.android

import android.app.Application
import com.vanvault.android.data.sync.ClientServiceNotificationObserver
import com.vanvault.android.ui.util.NotificationHelper
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application class — punto de entrada de Hilt y configuracion inicial de canales.
 */
@HiltAndroidApp
class VanVaultApp : Application() {

    @Inject
    lateinit var clientServiceNotificationObserver: ClientServiceNotificationObserver

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        clientServiceNotificationObserver.start()
    }
}

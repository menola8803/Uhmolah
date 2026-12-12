package se.snc.uhmolah

import android.app.Application
import se.snc.uhmolah.service.Notifications

class UhmolahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}

package se.snc.uhmolah

import android.app.Application
import se.snc.uhmolah.service.Notifications

class UhmolahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        // Vald valuta och språk till alla belopp (även i tjänster som skapar dokument i bakgrunden)
        runCatching { AppSettings(this).applyMoney() }
    }
}

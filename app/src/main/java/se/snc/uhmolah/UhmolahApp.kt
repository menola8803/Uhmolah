package se.snc.uhmolah

import android.app.Application
import se.snc.uhmolah.service.Notifications

class UhmolahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        // Vald valuta och språk till alla belopp (även i tjänster som skapar dokument i bakgrunden)
        runCatching { AppSettings(this).applyMoney() }
        // Demobokningar (bakåt i tiden, olika valutor) med dokument, första gången appen startar
        val app = this
        kotlin.concurrent.thread {
            runCatching {
                se.snc.uhmolah.storage.BookingStore(app).createDemos().forEach { b ->
                    runCatching { se.snc.uhmolah.contract.BookingDocs(app).writeConfirmation(b) }
                    runCatching { se.snc.uhmolah.contract.BookingDocs(app).writeFinal(b) }
                }
            }
            // Larm vid bokade starttider; notis för bokningar som redan är igång eller pausade
            runCatching {
                se.snc.uhmolah.service.BookingAlarms.scheduleAll(app)
                se.snc.uhmolah.storage.BookingStore(app).all().filter { it.active }.forEach { se.snc.uhmolah.service.BookingAlarms.notify(app, it) }
            }
        }
    }
}

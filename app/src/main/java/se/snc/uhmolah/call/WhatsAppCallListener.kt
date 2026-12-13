package se.snc.uhmolah.call

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import se.snc.uhmolah.R
import se.snc.uhmolah.domain.Source
import se.snc.uhmolah.service.Notifications
import se.snc.uhmolah.service.RecorderService
import se.snc.uhmolah.service.RecordingSession

/**
 * Känner igen WhatsApp-samtal (röst och video) via WhatsApps samtalsnotis. När ett samtal pågår frågar
 * appen "Starta timer?" som vid telefonsamtal. När samtalsnotisen försvinner (någon lade på) stoppas
 * och slutförs ärendet automatiskt. Kräver notisåtkomst (Inställningar › Behörigheter).
 */
class WhatsAppCallListener : NotificationListenerService() {

    private fun isWhatsAppCall(sbn: StatusBarNotification): Boolean =
        sbn.packageName in WHATSAPP && sbn.notification.category == Notification.CATEGORY_CALL

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isWhatsAppCall(sbn) || RecordingSession.isRecording) return
        val ctx: Context = this
        Notifications.createChannels(ctx)
        val title = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val start = PendingIntent.getForegroundService(
            ctx, 20, RecorderService.startIntent(ctx, Source.APP_CALL, null),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        getSystemService(NotificationManager::class.java).notify(
            Notifications.ID_CALL,
            Notifications.base(ctx, Notifications.CHANNEL_CALLS)
                .setContentTitle(getString(R.string.wa_call_prompt_title))
                .setContentText(title ?: "WhatsApp")
                .addAction(0, getString(R.string.start_timer), start)
                .setAutoCancel(true).build(),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isWhatsAppCall(sbn)) return
        getSystemService(NotificationManager::class.java).cancel(Notifications.ID_CALL)
        // Samtalet är slut: stoppa om det är ett pågående appsamtal.
        if (RecordingSession.current.value?.source == Source.APP_CALL) RecorderService.stop(this)
    }

    companion object {
        private val WHATSAPP = setOf("com.whatsapp", "com.whatsapp.w4b")

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            val me = ComponentName(context, WhatsAppCallListener::class.java).flattenToString()
            return flat.split(':').any { it == me }
        }
    }
}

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
import se.snc.uhmolah.domain.Channel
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

    /**
     * Samtalet är kopplat (inte inkommande och ringande). WhatsApp använder Androids samtalsnotis (CallStyle):
     * typen "pågående" (2) gäller när ett inkommande samtal har besvarats och när man själv ringer upp.
     * Äldre WhatsApp: kronometer i notisen. Ett inkommande samtal som ringer har typen 1 och knappen Svara.
     */
    private fun isConnected(sbn: StatusBarNotification): Boolean {
        val x = sbn.notification.extras
        val type = x.getInt("android.callType", 0)
        if (type == 2) return true
        if (type == 1) return false
        if (x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)) return true
        // Ingen typ: inkommande samtal har en fullskärmsavisering (ringer); annars är det pågående/uppringt.
        return sbn.notification.fullScreenIntent == null
    }

    /** Videosamtal: Androids samtalsnotis säger det, annars texten ("video" på alla språk WhatsApp använder här). */
    private fun isVideo(sbn: StatusBarNotification): Boolean {
        val x = sbn.notification.extras
        if (x.getBoolean("android.callIsVideo", false)) return true
        val text = listOf(Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_TITLE)
            .joinToString(" ") { x.getCharSequence(it)?.toString().orEmpty() }
        return text.contains("video", ignoreCase = true)
    }

    /** WhatsApp-notisen säger att det ringer upp / ringer (svenska, engelska och några fler språk). */
    private fun isRingingText(sbn: StatusBarNotification): Boolean {
        val x = sbn.notification.extras
        val t = listOf(Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_BIG_TEXT)
            .joinToString(" ") { x.getCharSequence(it)?.toString().orEmpty() }.lowercase()
        return RINGING_WORDS.any { t.contains(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isWhatsAppCall(sbn)) return
        val current = RecordingSession.current.value
        // Första samtalsnotisen avgör riktningen: ringer (inkommande) eller pågående direkt (uppringt).
        if (CallInfo.whatsAppIncoming == null) CallInfo.whatsAppIncoming = !isConnected(sbn)
        val ringingText = isRingingText(sbn)
        if (ringingText) CallInfo.whatsAppRingingSeen = true
        // Samtalsmenyn ovanpå WhatsApp (Starta timer, Info, Stoppa), som vid telefonsamtal.
        run {
            val t = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            val isNum = t != null && Regex("""^\+?[0-9 ()\-]{6,}$""").matches(t)
            CallMenu.show(this, if (isNum) t else null, ringingIncoming = !isConnected(sbn), callSource = Source.APP_CALL,
                contactName = if (!isNum) t else null)
        }
        if (current != null) {
            // Röst- eller videosamtal skrivs in som kanal i avtalet och fakturan.
            if (current.source == Source.APP_CALL && current.channel in setOf(Channel.WHATSAPP, Channel.WHATSAPP_VIDEO)) {
                val ch = if (isVideo(sbn)) Channel.WHATSAPP_VIDEO else Channel.WHATSAPP
                if (current.channel != ch) RecordingSession.update { it.copy(channel = ch) }
            }
            // Ärendet startades medan det ringde: samtalet är nu besvarat.
            if (current.source == Source.APP_CALL && current.waitingForAnswer) {
                val answered = if (current.incoming == false)
                    // Uppringt: besvarat när notisen inte längre säger "ringer upp" (eller visar tid).
                    !ringingText && (CallInfo.whatsAppRingingSeen || sbn.notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false))
                else isConnected(sbn)
                if (answered) RecorderService.answered(this)
            }
            return
        }
        if (!se.snc.uhmolah.AppSettings(this).askOnCalls) return
        val ctx: Context = this
        Notifications.createChannels(ctx)
        val title = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        // Ringer det fortfarande startar ärendet först när samtalet besvaras.
        // WhatsApp visar kontaktens namn, eller numret om kontakten inte är sparad.
        val looksLikeNumber = title != null && Regex("""^\+?[0-9 ()\-]{6,}$""").matches(title.trim())
        val phone = if (looksLikeNumber) title!!.trim() else null
        val name = if (!looksLikeNumber) title?.trim() else null
        val intent = if (isConnected(sbn)) RecorderService.startIntent(ctx, Source.APP_CALL, phone, name)
            else RecorderService.armIntent(ctx, Source.APP_CALL, phone, name)
        val start = PendingIntent.getForegroundService(ctx, 20, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        getSystemService(NotificationManager::class.java).notify(
            Notifications.ID_CALL,
            Notifications.base(ctx, Notifications.CHANNEL_CALLS)
                .setContentTitle(getString(R.string.wa_call_prompt_title))
                .setContentText(title ?: "WhatsApp")
                .setCategory(Notification.CATEGORY_CALL)
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
                .addAction(0, getString(R.string.start_recording), start)
                .addAction(0, getString(R.string.not_now), CallStateReceiver.dismiss(ctx))
                .setAutoCancel(true).build(),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isWhatsAppCall(sbn)) return
        // WhatsApp byter ofta notis när samtalet kopplas (ringer → pågår): vänta ett ögonblick och kontrollera.
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            val stillCall = runCatching { activeNotifications.any { isWhatsAppCall(it) } }.getOrDefault(false)
            if (stillCall) {
                activeNotifications.firstOrNull { isWhatsAppCall(it) && isConnected(it) }?.let {
                    val cur = RecordingSession.current.value
                    if (cur?.source == Source.APP_CALL && cur.waitingForAnswer) RecorderService.answered(this)
                }
                return@postDelayed
            }
            getSystemService(NotificationManager::class.java).cancel(Notifications.ID_CALL)
            CallMenu.hide(this)
            CallInfo.whatsAppIncoming = null
            CallInfo.whatsAppRingingSeen = false
            val cur = RecordingSession.current.value
            if (cur?.source == Source.APP_CALL) {
                if (cur.waitingForAnswer) RecorderService.cancelUnanswered(this) else RecorderService.stop(this)
            }
        }, 800)
    }

    companion object {
        private val WHATSAPP = setOf("com.whatsapp", "com.whatsapp.w4b")

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            val me = ComponentName(context, WhatsAppCallListener::class.java).flattenToString()
            return flat.split(':').any { it == me }
        }

        private val RINGING_WORDS = listOf(
            "calling", "ringing", "connecting", "ringer", "ringer upp", "ansluter", "rings",
            "llamando", "sonando", "appel en cours", "sonnerie", "anrufen", "klingelt", "chiamata",
            "يتصل", "جارٍ الاتصال", "يرن", "звоним", "вызов",
        )
    }
}

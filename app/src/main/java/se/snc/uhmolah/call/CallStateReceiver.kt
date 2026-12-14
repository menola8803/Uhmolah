package se.snc.uhmolah.call

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.domain.Source
import se.snc.uhmolah.service.Notifications
import se.snc.uhmolah.service.RecorderService
import se.snc.uhmolah.service.RecordingSession

/**
 * Telefonsamtal:
 *  - Ringer det visas notisen "Starta timer" direkt, ovanpå samtalsskärmen. Trycker man innan man svarar
 *    är ärendet redo (serienummer och telefonnummer), och timern, informationstiden och inspelningen
 *    startar när samtalet besvaras.
 *  - Besvaras samtalet inte tas ärendet bort, utan filer och dokument.
 *  - Utgående samtal: notisen visas när man ringer upp och ligger kvar under samtalet. Starta timer öppnar
 *    appen med menyn (informationsmeddelande och stopp).
 *  - När samtalet avslutas stoppas och slutförs ärendet.
 */
class CallStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val nm = context.getSystemService(NotificationManager::class.java)
        val current = RecordingSession.current.value
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                ringing = true
                CallInfo.phoneIncoming = true
                // Samtalsmenyn ovanpå telefonappen (Starta timer, informationsmeddelande, stopp).
                CallMenu.show(context, number, ringingIncoming = current == null || current.waitingForAnswer)
                // Android skickar beskedet två gånger; numret finns bara i det ena. Uppdatera notisen eller ärendet.
                if (current == null && AppSettings(context).askOnCalls) prompt(context, number, armed = true)
                else if (current?.source == Source.PHONE_CALL && !number.isNullOrBlank()) RecorderService.setPhone(context, number)
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (!ringing && CallInfo.phoneIncoming == null) CallInfo.phoneIncoming = false
                CallMenu.show(context, number ?: current?.phoneNumber, ringingIncoming = false)
                if (current?.source == Source.PHONE_CALL && !number.isNullOrBlank()) RecorderService.setPhone(context, number)
                if (current?.source == Source.PHONE_CALL && current.waitingForAnswer) RecorderService.answered(context)
                else if (current == null && !ringing && AppSettings(context).askOnCalls) prompt(context, number, armed = false)
                ringing = false
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                ringing = false
                CallInfo.phoneIncoming = null
                nm.cancel(Notifications.ID_CALL)
                CallMenu.hide(context)
                if (current?.source == Source.PHONE_CALL) {
                    if (current.waitingForAnswer) RecorderService.cancelUnanswered(context) else RecorderService.stop(context)
                }
            }
        }
    }

    private fun prompt(context: Context, number: String?, armed: Boolean) {
        Notifications.createChannels(context)
        // Inkommande: timern förbereds utan att samtalsskärmen döljs. Utgående: appen öppnas med menyn
        // (informationsmeddelande, stopp), och man går tillbaka till samtalet med bakåt.
        val start = if (armed) PendingIntent.getForegroundService(
            context, 10, RecorderService.armIntent(context, Source.PHONE_CALL, number),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ) else se.snc.uhmolah.MainActivity.startFromCall(context, Source.PHONE_CALL, number, armed = false)
        context.getSystemService(NotificationManager::class.java).notify(
            Notifications.ID_CALL,
            Notifications.base(context, Notifications.CHANNEL_CALLS)
                .setContentTitle(context.getString(if (armed) R.string.call_incoming_title else R.string.call_prompt_title))
                .setContentText(number ?: context.getString(R.string.call_unknown_number))
                .setCategory(android.app.Notification.CATEGORY_CALL)
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
                .setContentIntent(se.snc.uhmolah.MainActivity.startFromCall(context, Source.PHONE_CALL, number, armed))
                .setOngoing(!armed)
                .addAction(0, context.getString(R.string.start_timer), start)
                .addAction(0, context.getString(R.string.not_now), dismiss(context))
                .setAutoCancel(true).build(),
        )
    }

    companion object {
        /** Det ringde (inkommande) före OFFHOOK, annars är det ett utgående samtal. */
        @Volatile private var ringing = false

        fun dismiss(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 12, Intent(context, DismissCallPromptReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** "Inte nu" i samtalsnotisen. */
class DismissCallPromptReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.getSystemService(NotificationManager::class.java).cancel(Notifications.ID_CALL)
    }
}

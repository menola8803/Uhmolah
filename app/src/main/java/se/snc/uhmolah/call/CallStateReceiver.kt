package se.snc.uhmolah.call

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import se.snc.uhmolah.R
import se.snc.uhmolah.domain.Source
import se.snc.uhmolah.service.CaptureActivity
import se.snc.uhmolah.service.Notifications
import se.snc.uhmolah.service.RecorderService
import se.snc.uhmolah.service.RecordingSession

/**
 * Vid samtal in eller ut visas frågan "Starta timer?". Telefonnumret följer med direkt
 * (kräver READ_CALL_LOG; vid dolt nummer saknas det). Svarar man ja startar inspelningen
 * och en skärmbild tas av telefonskärmen.
 */
class CallStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val nm = context.getSystemService(NotificationManager::class.java)
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING, TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (RecordingSession.isRecording) return
                Notifications.createChannels(context)
                val start = PendingIntent.getForegroundService(
                    context, 10, RecorderService.startIntent(context, Source.PHONE_CALL, number),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val shot = PendingIntent.getActivity(
                    context, 11, Intent(context, CaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                nm.notify(
                    Notifications.ID_CALL,
                    Notifications.base(context, Notifications.CHANNEL_CALLS)
                        .setContentTitle(context.getString(R.string.call_prompt_title))
                        .setContentText(number ?: context.getString(R.string.call_unknown_number))
                        .addAction(0, context.getString(R.string.start_timer), start)
                        .addAction(0, context.getString(R.string.take_screenshot), shot)
                        .setAutoCancel(true).build(),
                )
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                nm.cancel(Notifications.ID_CALL)
                // Samtalet är slut (motparten eller du lade på): stoppa och slutför ärendet.
                if (RecordingSession.current.value?.source == Source.PHONE_CALL) RecorderService.stop(context)
            }
        }
    }
}

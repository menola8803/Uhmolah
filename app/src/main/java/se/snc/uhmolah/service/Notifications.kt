package se.snc.uhmolah.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import se.snc.uhmolah.R

object Notifications {
    const val CHANNEL_RECORDING = "recording"
    const val CHANNEL_CALLS = "calls"
    const val ID_RECORDING = 1
    const val ID_WIDGET = 2
    const val ID_CALL = 3
    const val ID_FINISHED = 4
    const val ID_AUDIO_PROBLEM = 6
    const val ID_CALL_MENU = 7

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RECORDING, context.getString(R.string.channel_recording), NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_CALLS, context.getString(R.string.channel_calls), NotificationManager.IMPORTANCE_HIGH)
        )
    }

    fun base(context: Context, channel: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_wave)
}

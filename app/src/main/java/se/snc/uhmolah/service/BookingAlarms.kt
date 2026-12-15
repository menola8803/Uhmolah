package se.snc.uhmolah.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.MainActivity
import se.snc.uhmolah.contract.BookingDocs
import se.snc.uhmolah.domain.Booking
import se.snc.uhmolah.storage.BookingStore
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Bokad tid startar automatiskt. Ett larm vid bokningens starttid visar en notis "▶ Uppdraget har startat" med
 * knapparna Pausa/Fortsätt och Stoppa, även om appen är stängd. Själva starten (startedAt = bokad tid) görs av
 * [BookingStore.all], så tiden blir rätt även om larmet kommer sent.
 */
object BookingAlarms {
    const val ACTION_START = "se.snc.uhmolah.booking.START"
    const val ACTION_TOGGLE = "se.snc.uhmolah.booking.TOGGLE"
    const val ACTION_STOP = "se.snc.uhmolah.booking.STOP"
    const val ACTION_END = "se.snc.uhmolah.booking.END"
    const val EXTRA_ID = "id"

    private fun pi(ctx: Context, action: String, id: String, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent =
        PendingIntent.getBroadcast(ctx, (action + id).hashCode(),
            Intent(ctx, BookingAlarmReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id), flags or PendingIntent.FLAG_IMMUTABLE)

    /** Larm vid starttiden för alla bokningar som inte har börjat (anropas när appen startar och när en bokning sparas). */
    fun scheduleAll(ctx: Context) {
        runCatching { BookingStore(ctx).all().filter { it.status != Booking.Status.DONE }.forEach { schedule(ctx, it) } }
    }

    fun schedule(ctx: Context, b: Booking) {
        if (b.status == Booking.Status.DONE) return
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        fun ms(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Inte exakta (kräver ingen extra behörighet); kan komma någon minut sent, tiderna räknas ändå från bokad start och slut
        if (b.status == Booking.Status.BOOKED) runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms(b.scheduledStart), pi(ctx, ACTION_START, b.id)) }
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms(b.scheduledEnd), pi(ctx, ACTION_END, b.id)) }
    }

    fun cancel(ctx: Context, id: String) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(pi(ctx, ACTION_START, id)) }
        runCatching { am.cancel(pi(ctx, ACTION_END, id)) }
        NotificationManagerCompat.from(ctx).cancel(id.hashCode())
    }

    /** Notisen för en pågående eller pausad bokning (tas bort när den stoppas). */
    fun notify(ctx: Context, b: Booking) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!b.active) { nm.cancel(b.id.hashCode()); return }
        val en = AppSettings(ctx).language == "en"
        val running = b.status == Booking.Status.RUNNING
        val open = PendingIntent.getActivity(ctx, b.id.hashCode(), Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val start = b.startedAt?.plusSeconds(b.pauseSeconds())?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
        val n = Notifications.base(ctx, Notifications.CHANNEL_RECORDING)
            .setContentTitle((if (running) "▶ " else "⏸ ") + listOf(b.company, b.name).firstOrNull { it.isNotBlank() }.orEmpty().ifBlank { b.id })
            .setContentText(b.id + " · " + (if (running) (if (en) "running" else "igång") else (if (en) "paused" else "pausad")) + " · " +
                b.money(b.ratePerHour, en) + "/" + b.unitShort())
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open)
            .apply { if (running && start != null) { setWhen(start); setUsesChronometer(true); setShowWhen(true) } else setShowWhen(false) }
            .addAction(0, if (running) (if (en) "⏸ Pause" else "⏸ Pausa") else (if (en) "▶ Resume" else "▶ Fortsätt"), pi(ctx, ACTION_TOGGLE, b.id))
            .addAction(0, if (en) "■ Stop" else "■ Stoppa", pi(ctx, ACTION_STOP, b.id))
            .build()
        runCatching { nm.notify(b.id.hashCode(), n) }
    }
}

/** Tar emot starttiden och notisens knappar. */
class BookingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(BookingAlarms.EXTRA_ID) ?: return
        val store = BookingStore(ctx)
        val b = store.get(id) ?: return   // all() startar bokningen om starttiden har passerats
        when (intent.action) {
            BookingAlarms.ACTION_START -> BookingAlarms.notify(ctx, b)
            // Sluttiden: store.get har redan stoppat bokningen (och skapar dokumenten); notisen tas bort
            BookingAlarms.ACTION_END -> BookingAlarms.notify(ctx, b)
            BookingAlarms.ACTION_TOGGLE -> if (b.active) { val n = b.toggled(); store.save(n); BookingAlarms.notify(ctx, n) }
            BookingAlarms.ACTION_STOP -> if (b.active) {
                val done = b.stopped(LocalDateTime.now()); store.save(done); BookingAlarms.notify(ctx, done)
                val pending = goAsync()
                kotlin.concurrent.thread { runCatching { BookingDocs(ctx.applicationContext).writeFinal(done) }; pending.finish() }
            }
        }
    }
}

/** Efter omstart av telefonen: larm vid bokade starttider läggs in igen, och notisen för pågående uppdrag visas. */
class BookingBootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        kotlin.concurrent.thread {
            runCatching {
                AppSettings(ctx).applyMoney()
                BookingAlarms.scheduleAll(ctx)
                BookingStore(ctx).all().filter { it.active }.forEach { BookingAlarms.notify(ctx, it) }
            }
            pending.finish()
        }
    }
}

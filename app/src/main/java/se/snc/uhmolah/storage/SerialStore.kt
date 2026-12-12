package se.snc.uhmolah.storage

import android.content.Context
import se.snc.uhmolah.domain.SerialNumber
import java.time.LocalDate

/** Håller reda på senast använda serienummer så att varje ärende får ett unikt nummer. */
class SerialStore(context: Context) {
    private val prefs = context.getSharedPreferences("serial", Context.MODE_PRIVATE)

    fun peekNext(today: LocalDate = LocalDate.now()): SerialNumber {
        val year = prefs.getInt(KEY_YEAR, 0)
        val seq = prefs.getInt(KEY_SEQ, 0)
        return if (seq == 0 || year != today.year) SerialNumber(today.year, 1)
        else SerialNumber(year, seq).next(today.year)
    }

    @Synchronized
    fun takeNext(today: LocalDate = LocalDate.now()): SerialNumber {
        val next = peekNext(today)
        prefs.edit().putInt(KEY_YEAR, next.year).putInt(KEY_SEQ, next.sequence).apply()
        return next
    }

    private companion object {
        const val KEY_YEAR = "year"
        const val KEY_SEQ = "seq"
    }
}

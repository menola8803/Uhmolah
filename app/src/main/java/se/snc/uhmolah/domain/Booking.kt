package se.snc.uhmolah.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToLong

/**
 * En bokning: tid, kund, plats, uppdrag, utrustning och timpris. Egen nummerserie BKG-ÅÅÅÅ-NNNNNN och egen
 * mapp Download/Uhmolah/Booking/BKG-…/ med bokningsbekräftelse, foto, video, röst, anteckningar,
 * uppdragsrapport och faktura. Debiteras på exakt tid: timpris × tid (sekunder / 3600), plus 25 % moms.
 */
data class Booking(
    val id: String,
    val date: LocalDate,
    val from: LocalTime,
    val to: LocalTime,
    val name: String = "",
    val company: String = "",
    val orgNo: String = "",
    val place: String = "",
    val assignment: String = "",
    /** Utrustning: nycklar ur [EQUIPMENT] eller fri text. */
    val equipment: List<String> = emptyList(),
    /** Pris per timme i kronor, exklusive moms. */
    val ratePerHour: Long = 0,
    val notes: String = "",
    /** Anteckning per fil (filnamn → text), skrivs in i rapporten. */
    val fileNotes: Map<String, String> = emptyMap(),
    val startedAt: LocalDateTime? = null,
    val stoppedAt: LocalDateTime? = null,
    val status: Status = Status.BOOKED,
    /** Sista dagen (samma som [date] för en dag). Flera dagar: bokad med fingret i vecko- eller månadsvyn. */
    val endDate: LocalDate = date,
    /** Hela dagen/dagarna (ingen klocktid). */
    val allDay: Boolean = false,
) {
    /** Dagarna bokningen täcker. */
    fun covers(day: LocalDate) = !day.isBefore(date) && !day.isAfter(endDate)

    /** "2026-12-17 10:00–13:00", "2026-12-17 (hela dagen)" eller "2026-12-17 – 2026-12-19 (hela dagarna)". */
    fun whenText(en: Boolean): String = when {
        endDate != date -> "$date – $endDate" + if (allDay) (if (en) " (all days)" else " (hela dagarna)") else " $from–$to"
        allDay -> "$date " + if (en) "(all day)" else "(hela dagen)"
        else -> "$date $from–$to"
    }

    enum class Status { BOOKED, RUNNING, DONE }

    /** Tid i sekunder: från start till stopp (eller nu, om uppdraget pågår). */
    fun seconds(now: LocalDateTime = LocalDateTime.now()): Long {
        val s = startedAt ?: return 0
        return Duration.between(s, stoppedAt ?: now).seconds.coerceAtLeast(0)
    }

    /** Exakt tid: timpris × sekunder / 3600, avrundat till hela kronor. */
    fun amount(now: LocalDateTime = LocalDateTime.now()): Long = (ratePerHour * seconds(now) / 3600.0).roundToLong()
    fun vat(now: LocalDateTime = LocalDateTime.now()): Long = (amount(now) * Billing.VAT_PERCENT / 100.0).roundToLong()
    fun total(now: LocalDateTime = LocalDateTime.now()): Long = amount(now) + vat(now)

    /** Tid i timmar med två decimaler, t.ex. 1,48 h. */
    fun hoursText(en: Boolean, now: LocalDateTime = LocalDateTime.now()): String {
        val h = seconds(now) / 3600.0
        val s = "%.2f".format(java.util.Locale.ROOT, h)
        return if (en) "$s h" else s.replace('.', ',') + " h"
    }

    /** Filnamn i mappen: BKG-2026-000001-F01.jpg (foto), -V01.mp4 (video), -R01.ogg (röst). */
    fun fileName(letter: Char, index: Int, ext: String) = "$id-$letter${index.toString().padStart(2, '0')}.$ext"

    fun equipmentText(en: Boolean) = equipment.joinToString(", ") { k -> EQUIPMENT[k]?.let { if (en) it.second else it.first } ?: k }

    companion object {
        /** Utrustning att välja i bokningen: nyckel → (svenska, engelska). */
        val EQUIPMENT = linkedMapOf(
            "mobile" to ("Mobil" to "Mobile phone"),
            "photo" to ("Kamera bild" to "Camera (photo)"),
            "video" to ("Kamera video" to "Camera (video)"),
            "voice" to ("Röstinspelning" to "Voice recording"),
            "computer" to ("Dator" to "Computer"),
        )
        val PATTERN = Regex("""^BKG-(\d{4})-(\d{6})$""")
    }
}

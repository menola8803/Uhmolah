package se.snc.uhmolah.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToLong

/**
 * En bokning: tid, kund, plats, uppdrag, utrustning och timpris. Egen nummerserie BKG-ÅÅÅÅ-NNNNNN och egen
 * mapp Download/Uhmolah/Booking/BKG-…/ med avtalet (Agreement_BKG-….docx/.pdf), foto, video, röst, anteckningar,
 * uppdragsrapport och faktura. Pris per timme eller per minut ([unit]); varje påbörjad timme eller minut
 * debiteras: pris × påbörjade enheter, plus moms (bokningens momssats). Belopp i vald valuta (Billing.currency).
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
    /** Kundens kontaktuppgifter. */
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    /** Utrustning från äldre bokningar: nycklar ur [EQUIPMENT] eller fri text. Nya bokningar använder [equipmentNote]. */
    val equipment: List<String> = emptyList(),
    /** Pris per [unit] (timme eller minut) i vald valuta, exklusive moms. (Namnet är kvar från när det alltid var per timme.) */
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
    /** Utrustning, skriven fritt (t.ex. "Mobil, kamera, dator"). */
    val equipmentNote: String = "",
    /** Priset gäller per timme eller per minut. */
    val unit: RateUnit = RateUnit.HOUR,
    /** Pausad sedan (null = inte pausad). */
    val pausedAt: LocalDateTime? = null,
    /** Sammanlagd tid i pauser som redan är avslutade (sekunder); räknas inte och debiteras inte. */
    val pausedSeconds: Long = 0,
    /** Bokningens valuta (ISO 4217). Tom = valutan i Inställningar. */
    val currency: String = "",
    /** Demobokning (förifylld exempel bakåt i tiden, inte i nummerserien). */
    val demo: Boolean = false,
    /** Bokningens momssats i procent (låst när bokningen skapas). */
    val vatPercent: Long = Billing.vatPercent,
) {
    /** Valutan som gäller för bokningen. */
    val cur: String get() = currency.ifBlank { Billing.currency }

    /** Belopp i bokningens valuta. */
    fun money(amount: Long, en: Boolean = Billing.english): String = Billing.money(amount, en, cur)
    enum class RateUnit(val seconds: Long) { HOUR(3600), MINUTE(60) }

    /** Dagarna bokningen täcker. */
    fun covers(day: LocalDate) = !day.isBefore(date) && !day.isAfter(endDate)

    /** "2026-12-17 10:00–13:00", "2026-12-17 (hela dagen)" eller "2026-12-17 – 2026-12-19 (hela dagarna)". */
    fun whenText(en: Boolean): String = when {
        endDate != date -> "$date – $endDate" + if (allDay) (if (en) " (all days)" else " (hela dagarna)") else " $from–$to"
        allDay -> "$date " + if (en) "(all day)" else "(hela dagen)"
        else -> "$date $from–$to"
    }

    /** Bokad (ej startad) · igång · pausad · klar (stoppad). */
    enum class Status { BOOKED, RUNNING, PAUSED, DONE }

    /** Igång eller pausad: timern är startad men inte stoppad. */
    val active: Boolean get() = status == Status.RUNNING || status == Status.PAUSED

    /** Pauser i sekunder: avslutade pauser plus en pågående paus fram till [now]. */
    fun pauseSeconds(now: LocalDateTime = LocalDateTime.now()): Long =
        pausedSeconds + (pausedAt?.let { Duration.between(it, stoppedAt ?: now).seconds.coerceAtLeast(0) } ?: 0)

    /** Arbetad tid i sekunder: från start till stopp (eller nu), minus pauser. */
    fun seconds(now: LocalDateTime = LocalDateTime.now()): Long {
        val s = startedAt ?: return 0
        return (Duration.between(s, stoppedAt ?: now).seconds - pauseSeconds(now)).coerceAtLeast(0)
    }

    /** Bokad starttid: från-tiden första dagen (hela dagen: 00:00). */
    val scheduledStart: LocalDateTime get() = date.atTime(if (allDay) LocalTime.MIDNIGHT else from)

    /** Bokad sluttid: till-tiden sista dagen (hela dagen: 23:59). */
    val scheduledEnd: LocalDateTime get() = endDate.atTime(if (allDay) LocalTime.of(23, 59) else to)

    /**
     * Bokad tid startar automatiskt: när starttiden har passerats blir bokningen igång med starttiden som start
     * (även om appen var stängd). Före starttiden kan den inte startas.
     */
    fun autoStarted(now: LocalDateTime = LocalDateTime.now()): Booking =
        if (status == Status.BOOKED && !now.isBefore(scheduledStart)) copy(startedAt = scheduledStart, status = Status.RUNNING) else this

    /** Bokad sluttid har passerats: timern stannar på sluttiden (timmar, hela dagar och flera dagar). */
    fun autoStopped(now: LocalDateTime = LocalDateTime.now()): Booking =
        if (active && !now.isBefore(scheduledEnd)) stopped(maxOf(scheduledEnd, startedAt ?: scheduledEnd)) else this

    /** Ett tryck: igång → pausad, pausad → igång. Bokad (ej börjad) och klar ändras inte. */
    fun toggled(now: LocalDateTime = LocalDateTime.now()): Booking = when (status) {
        Status.BOOKED -> this
        Status.RUNNING -> copy(pausedAt = now, status = Status.PAUSED)
        Status.PAUSED -> copy(pausedSeconds = pauseSeconds(now), pausedAt = null, status = Status.RUNNING)
        Status.DONE -> this
    }

    /** Stoppa (även från paus): pausen räknas in och uppdraget blir klart. */
    fun stopped(now: LocalDateTime = LocalDateTime.now()): Booking =
        copy(pausedSeconds = pauseSeconds(now), pausedAt = null, stoppedAt = now, status = Status.DONE)

    /** Påbörjade enheter: per timme 1 h 29 min = 2, 2 h 00 min = 2; per minut 10 min 5 s = 11; 0 s = 0. */
    fun startedHours(now: LocalDateTime = LocalDateTime.now()): Long = (seconds(now) + unit.seconds - 1) / unit.seconds

    /** Varje påbörjad timme eller minut: pris × påbörjade enheter. */
    fun amount(now: LocalDateTime = LocalDateTime.now()): Long = ratePerHour * startedHours(now)

    /** "per påbörjad timme" / "per commenced minute" */
    fun perUnitText(en: Boolean): String = when (unit) {
        RateUnit.HOUR -> if (en) "per commenced hour" else "per påbörjad timme"
        RateUnit.MINUTE -> if (en) "per commenced minute" else "per påbörjad minut"
    }

    /** Kort enhet: "h" eller "min". */
    fun unitShort(): String = if (unit == RateUnit.HOUR) "h" else "min"
    fun vat(now: LocalDateTime = LocalDateTime.now()): Long = (amount(now) * vatPercent / 100.0).roundToLong()
    fun total(now: LocalDateTime = LocalDateTime.now()): Long = amount(now) + vat(now)

    /** Faktisk tid, t.ex. "1 h 29 min". */
    fun durationText(now: LocalDateTime = LocalDateTime.now()): String {
        val s = seconds(now); return "${s / 3600} h ${(s / 60) % 60} min"
    }

    /** Debiterad tid, t.ex. "2 commenced hours" / "2 påbörjade timmar" / "11 påbörjade minuter". */
    fun hoursText(en: Boolean, now: LocalDateTime = LocalDateTime.now()): String {
        val h = startedHours(now); val one = h == 1L
        return when (unit) {
            RateUnit.HOUR -> if (en) "$h commenced hour" + (if (one) "" else "s") else "$h påbörjad" + (if (one) " timme" else "e timmar")
            RateUnit.MINUTE -> if (en) "$h commenced minute" + (if (one) "" else "s") else "$h påbörjad" + (if (one) " minut" else "e minuter")
        }
    }

    /** Filnamn i mappen: BKG-2026-000001-F01.jpg (foto), -V01.mp4 (video), -R01.ogg (röst). */
    fun fileName(letter: Char, index: Int, ext: String) = "$id-$letter${index.toString().padStart(2, '0')}.$ext"

    fun equipmentText(en: Boolean) = (equipment.map { k -> EQUIPMENT[k]?.let { if (en) it.second else it.first } ?: k } +
        listOfNotNull(equipmentNote.trim().ifBlank { null })).joinToString(", ")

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

package se.snc.uhmolah.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class Source { MICROPHONE, MEDIA, PHONE_CALL, APP_CALL, DUAL_VIDEO }

/**
 * Vilken kanal interaktionen skedde i. Sätts automatiskt (telefonsamtal från samtalsläget,
 * WhatsApp från samtalsnotisen, röst/video när man spelar in manuellt) och skrivs in i avtalet
 * och fakturan. Zoom och Teams spelas in manuellt och väljs efter samtalet.
 */
enum class Channel(val sv: String, val en: String) {
    PHONE("Telefonsamtal", "Telephone call"),
    WHATSAPP("WhatsApp-samtal", "WhatsApp call"),
    ZOOM("Zoom", "Zoom"),
    TEAMS("Teams", "Teams"),
    VOICE_MANUAL("Röstinspelning (manuell)", "Voice recording (manual)"),
    VIDEO_MANUAL("Videoinspelning (manuell)", "Video recording (manual)"),
    MEDIA("Media i mobilen", "Media on the phone");

    fun label(lang: String) = if (lang == "en") en else sv

    companion object {
        /** Automatiskt val utifrån källan. Appsamtal antas vara WhatsApp tills man väljer Zoom/Teams. */
        fun fromSource(s: Source) = when (s) {
            Source.PHONE_CALL -> PHONE
            Source.APP_CALL -> WHATSAPP
            Source.MICROPHONE -> VOICE_MANUAL
            Source.DUAL_VIDEO -> VIDEO_MANUAL
            Source.MEDIA -> MEDIA
        }
    }
}

/** Allt som hör till ett ärende och som skrivs in i avtalet. */
data class CaseRecord(
    val serial: SerialNumber,
    val source: Source,
    val start: LocalDateTime,
    val stop: LocalDateTime? = null,
    val place: String = "",
    val phoneNumber: String? = null,
    val counterpartName: String = "",
    val organisation: String = "",
    val orgNumber: String = "",
    val files: List<String> = emptyList(),
    /** Färdigt (signerat) eller ofärdigt utkast. */
    val finished: Boolean = true,
    /** Informationstid i sekunder (0–60) innan inspelning och debitering startar. */
    val infoSeconds: Int = 60,
    /** Taxa, vald efter samtalet. */
    val rate: Rate = Rate.STANDARD,
    val rateChosen: Boolean = false,
    /** Kanal som skrivs i dokumentet; sätts automatiskt från källan. */
    val channel: Channel = Channel.fromSource(source),
) {
    val totalSeconds: Long
        get() = stop?.let { java.time.Duration.between(start, it).seconds.coerceAtLeast(0) } ?: 0

    val billing: Billing.Result get() = Billing.calculate(totalSeconds, infoSeconds.toLong(), rate.pricePerMinute)

    companion object {
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd 'kl.' HH:mm:ss")
        val FILE_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
    }
}

/** Exempelärende som används för standardavtalets förhandsvisning och demofilerna. */
fun demoRecord(): CaseRecord {
    val start = LocalDateTime.of(2026, 12, 12, 14, 5, 34)
    return CaseRecord(
        serial = SerialNumber(2026, 1), source = Source.PHONE_CALL,
        start = start, stop = start.plusMinutes(12).plusSeconds(30),
        place = "Stockholm", phoneNumber = "+46 70 000 00 00",
        counterpartName = "Exempel Exempelsson", organisation = "Exempelföretaget AB", orgNumber = "556000-0000",
        files = listOf("UHM-2026-000001-S01.png", "UHM-2026-000001-R01.m4a"),
        infoSeconds = 60, rate = Rate.CRITICAL, rateChosen = true,
    )
}

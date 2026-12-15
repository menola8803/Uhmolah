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
    WHATSAPP_VIDEO("WhatsApp-videosamtal", "WhatsApp video call"),
    ZOOM("Zoom", "Zoom"),
    TEAMS("Teams", "Teams"),
    VOICE_MANUAL("Röstinspelning (manuell)", "Voice recording (manual)"),
    VIDEO_MANUAL("Videoinspelning (manuell)", "Video recording (manual)"),
    MEDIA("Skärminspelning (bild och ljud från mobilen)", "Screen recording (picture and sound from the phone)");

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
    /** Startad medan det ringer: timern, informationstiden och inspelningen börjar när samtalet besvaras. */
    val waitingForAnswer: Boolean = false,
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
    /** Eget pris per minut när rate = MANUAL. */
    val manualPrice: Long = 0,
    /** Ärendets valuta, låst när ärendet skapas (byte i Inställningar ändrar inte gamla ärenden). */
    val currency: String = Billing.currency,
    /** Ärendets momssats i procent, låst när ärendet skapas. */
    val vatPercent: Long = Billing.vatPercent,
    /** Kanal som skrivs i dokumentet; sätts automatiskt från källan. */
    val channel: Channel = Channel.fromSource(source),
    /** Ljudkällan som användes (VOICE_CALL, VOICE_COMMUNICATION eller MIC), och fel om ingen kunde starta. */
    val audioSource: String? = null,
    val audioError: String? = null,
    /** Högsta ljudnivån under inspelningen (0 = tyst), null om okänd. */
    val audioPeak: Int? = null,
    /** Samtal: true = inkommande, false = utgående (uppringt), null = ej samtal/okänt. */
    val incoming: Boolean? = null,
) {
    /** Samtalstyp i avtal och faktura, t.ex. "Inkommande röstsamtal" / "Outgoing video call". Null om inget samtal. */
    fun callType(en: Boolean): String? {
        if (source != Source.PHONE_CALL && source != Source.APP_CALL) return null
        val video = channel == Channel.WHATSAPP_VIDEO
        val dir = when (incoming) { true -> if (en) "Incoming" else "Inkommande"; false -> if (en) "Outgoing" else "Utgående"; null -> null }
        val kind = if (en) (if (video) "video call" else "voice call") else (if (video) "videosamtal" else "röstsamtal")
        val via = when (channel) { Channel.PHONE -> if (en) " (mobile network)" else " (mobilnätet)"; Channel.WHATSAPP, Channel.WHATSAPP_VIDEO -> " (WhatsApp)"; else -> "" }
        return (if (dir != null) "$dir $kind" else kind.replaceFirstChar { it.uppercase() }) + via
    }

    val totalSeconds: Long
        get() = stop?.let { java.time.Duration.between(start, it).seconds.coerceAtLeast(0) } ?: 0

    /** Pris per minut som gäller: 9, 200 eller det manuella priset. */
    val pricePerMinute: Long get() = if (rate == Rate.MANUAL) manualPrice else rate.pricePerMinute

    val billing: Billing.Result get() = Billing.calculate(totalSeconds, infoSeconds.toLong(), pricePerMinute, vatPercent)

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

/** Typ av inspelad fil, avgjord av filnamnet (…-R01.ogg, …-V01_bak.mp4, …-S01.png, …-B01.jpg). */
enum class MediaKind(val sv: String, val en: String, val timed: Boolean) {
    VOICE("Röst", "Voice", true),
    VIDEO_BACK("Video, bakkamera", "Video, back camera", true),
    VIDEO_FRONT("Video, framkamera", "Video, front camera", true),
    VIDEO_DUAL("Video, båda kamerorna", "Video, both cameras", true),
    VIDEO_SCREEN("Skärminspelning med ljud", "Screen recording with audio", true),
    VIDEO("Video", "Video", true),
    SCREENSHOT("Skärmbild", "Screenshot", false),
    PHOTO("Foto", "Photo", false);

    fun label(lang: String) = if (lang == "en") en else sv

    companion object {
        private val ID = Regex("""-([RVSB])\d{2}(_[a-z]+)?\.[a-z0-9]+$""")
        fun of(fileName: String): MediaKind? {
            val m = ID.find(fileName) ?: return null
            return when (m.groupValues[1]) {
                "R" -> VOICE
                "V" -> when (m.groupValues[2]) { "_bak" -> VIDEO_BACK; "_fram" -> VIDEO_FRONT; "_dubbel" -> VIDEO_DUAL; "_skarm" -> VIDEO_SCREEN; else -> VIDEO }
                "S" -> SCREENSHOT
                else -> PHOTO
            }
        }
    }
}

/** En inspelad fil som listas i avtalet: namn, typ, storlek och (för ljud och video) längd. */
data class MediaFileInfo(val name: String, val kind: MediaKind, val sizeBytes: Long, val durationSeconds: Long? = null) {
    /** "3,2 MB" / "850 kB". */
    fun sizeText(lang: String): String {
        val dec = if (lang == "en") "." else ","
        return when {
            sizeBytes >= 1_000_000 -> String.format(java.util.Locale.ROOT, "%.1f", sizeBytes / 1_000_000.0).replace(".", dec) + " MB"
            sizeBytes >= 1_000 -> "${(sizeBytes + 500) / 1_000} kB"
            else -> "$sizeBytes B"
        }
    }

    fun durationText(): String? = durationSeconds?.let { Billing.formatDuration(it) }
}

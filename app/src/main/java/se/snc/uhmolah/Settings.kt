package se.snc.uhmolah

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import se.snc.uhmolah.domain.Source

enum class ThemeChoice { LIGHT, DARK, SYSTEM }

/** Enkla app-inställningar. Ljust tema är standard. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var theme: ThemeChoice
        get() = ThemeChoice.valueOf(prefs.getString("theme", ThemeChoice.LIGHT.name)!!)
        set(v) = prefs.edit().putString("theme", v.name).apply()

    var source: Source
        // Samtal startas från samtalsnotisen; på startsidan finns röst, video och media.
        get() = Source.valueOf(prefs.getString("source", Source.MICROPHONE.name)!!)
            .let { if (it == Source.PHONE_CALL || it == Source.APP_CALL) Source.MICROPHONE else it }
        set(v) = prefs.edit().putString("source", v.name).apply()

    /** Kamera för video och foto. Standard: båda samtidigt (fram + bak). */
    var cameraChoice: CameraChoice
        get() = runCatching { CameraChoice.valueOf(prefs.getString("cameraChoice", null)!!) }
            .getOrDefault(if (prefs.getBoolean("dualCamera", true)) CameraChoice.BOTH else CameraChoice.BACK)
        set(v) = prefs.edit().putString("cameraChoice", v.name).apply()

    val dualCamera: Boolean get() = cameraChoice == CameraChoice.BOTH

    var licenseKey: String
        get() = prefs.getString("license", "") ?: ""
        set(v) = prefs.edit().putString("license", v.trim()).apply()

    /** Första start: installationsguiden visas en gång. */
    var setupDone: Boolean
        get() = prefs.getBoolean("setupDone", false)
        set(v) = prefs.edit().putBoolean("setupDone", v).apply()

    var demoCreated: Boolean
        get() = prefs.getBoolean("demoCreated", false)
        set(v) = prefs.edit().putBoolean("demoCreated", v).apply()

    /** Företagsuppgifter som står i avtalet (SNC CEO-uppgifter). */
    var ceoName: String
        get() = prefs.getString("ceoName", "Claes Shakoor Sundman") ?: ""
        set(v) = prefs.edit().putString("ceoName", v.trim()).apply()

    var companyOrgNumber: String
        get() = prefs.getString("companyOrgNo", "559581-2412") ?: ""
        set(v) = prefs.edit().putString("companyOrgNo", v.trim()).apply()

    /** Informationstid före inspelning och debitering, 0–60 sekunder. */
    /** Ljudformat för röstinspelningar. Standard: Opus i .ogg (minst plats, bra ljud). */
    var audioFormat: AudioFormatChoice
        get() = runCatching { AudioFormatChoice.valueOf(prefs.getString("audioFormat", null)!!) }.getOrDefault(AudioFormatChoice.OGG_OPUS)
        set(v) = prefs.edit().putString("audioFormat", v.name).apply()

    /** Videokvalitet. Standard: effektiv 1080p. */
    var videoQuality: VideoQualityChoice
        get() = runCatching { VideoQualityChoice.valueOf(prefs.getString("videoQuality", null)!!) }.getOrDefault(VideoQualityChoice.EFFICIENT_1080)
        set(v) = prefs.edit().putString("videoQuality", v.name).apply()

    /** Flytande widget ovanpå andra appar. Av som standard (samtal startas från samtalsnotisen). */
    var floatingWidget: Boolean
        get() = prefs.getBoolean("floatingWidget", false)
        set(v) = prefs.edit().putBoolean("floatingWidget", v).apply()

    /** Visa "Starta timer" när telefon eller WhatsApp ringer. */
    var askOnCalls: Boolean
        get() = prefs.getBoolean("askOnCalls", true)
        set(v) = prefs.edit().putBoolean("askOnCalls", v).apply()

    /** Informationsmeddelandet spelas automatiskt när ett telefon- eller WhatsApp-samtal besvaras. */
    var infoMessageAuto: Boolean
        get() = prefs.getBoolean("infoMessageAuto", false)
        set(v) = prefs.edit().putBoolean("infoMessageAuto", v).apply()

    /** Informationsmeddelandets format: "ogg" (standard) eller "mp3". */
    var infoMessageFormat: String
        get() = prefs.getString("infoMessageFormat", "ogg") ?: "ogg"
        set(v) = prefs.edit().putString("infoMessageFormat", v).apply()

    /** Slå på högtalaren medan meddelandet spelas, så att motparten hör det. */
    var infoMessageSpeaker: Boolean
        get() = prefs.getBoolean("infoMessageSpeaker", true)
        set(v) = prefs.edit().putBoolean("infoMessageSpeaker", v).apply()

    var infoSeconds: Int
        get() = prefs.getInt("infoSeconds", 60)
        set(v) = prefs.edit().putInt("infoSeconds", v.coerceIn(0, 60)).apply()

    var bankgiro: String
        get() = prefs.getString("bankgiro", "") ?: ""
        set(v) = prefs.edit().putString("bankgiro", v.trim()).apply()

    /** IBAN för betalning från utlandet (sparas utan mellanslag). */
    var iban: String
        get() = prefs.getString("iban", "") ?: ""
        set(v) = prefs.edit().putString("iban", v.filterNot(Char::isWhitespace).uppercase()).apply()

    /** BIC/SWIFT för banken. */
    var bic: String
        get() = prefs.getString("bic", "") ?: ""
        set(v) = prefs.edit().putString("bic", v.trim().uppercase()).apply()

    var bankName: String
        get() = prefs.getString("bankName", "") ?: ""
        set(v) = prefs.edit().putString("bankName", v.trim()).apply()

    /** Kontohavare (standard: företagsnamnet). */
    var accountHolder: String
        get() = prefs.getString("accountHolder", "Scandinavian Nexum Consulting AB") ?: ""
        set(v) = prefs.edit().putString("accountHolder", v.trim()).apply()

    var clearingNumber: String
        get() = prefs.getString("clearing", "") ?: ""
        set(v) = prefs.edit().putString("clearing", v.trim()).apply()

    var accountNumber: String
        get() = prefs.getString("accountNumber", "") ?: ""
        set(v) = prefs.edit().putString("accountNumber", v.trim()).apply()

    /** Alla bankuppgifter på en gång (Inställningar › Bankuppgifter och Justera i dokumentet). */
    var bank: se.snc.uhmolah.contract.BankDetails
        get() = se.snc.uhmolah.contract.BankDetails(accountHolder, bankName, clearingNumber, accountNumber, iban, bic, bankgiro)
        set(b) { accountHolder = b.accountHolder; bankName = b.bankName; clearingNumber = b.clearing; accountNumber = b.accountNumber
                 iban = b.iban; bic = b.bic; bankgiro = b.bankgiro }

    fun company() = se.snc.uhmolah.contract.Company(
        orgNumber = companyOrgNumber.ifBlank { "[ORG.NR]" },
        ceoName = ceoName.ifBlank { "[CEO NAMN]" },
        bankgiro = bankgiro.ifBlank { "[BANKGIRO]" },
        bank = bank,
    )

    /** "sv" eller "en". Sparas av Android per app (fungerar även i systemets språkinställningar). */
    /**
     * Appens språk. Sparas även i inställningarna: i bakgrunden (när en bokning stannar på sluttiden, i notisen,
     * efter omstart) kan systemets språkval för appen vara tomt, och då ska dokumenten ändå bli på rätt språk.
     */
    var language: String
        get() {
            val sys = AppCompatDelegate.getApplicationLocales().toLanguageTags().take(2)
            val lang = if (sys.isNotBlank()) sys.also { if (prefs.getString("language", null) != it) prefs.edit().putString("language", it).apply() }
                else prefs.getString("language", null) ?: "sv"
            se.snc.uhmolah.domain.Billing.english = lang == "en"
            return lang
        }
        set(v) {
            prefs.edit().putString("language", v).apply()
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(v)); se.snc.uhmolah.domain.Billing.english = v == "en"
        }

    /** Valuta för alla belopp (ISO 4217-kod, t.ex. SEK, EUR, USD). */
    var currency: String
        get() = (prefs.getString("currency", "SEK") ?: "SEK").also { se.snc.uhmolah.domain.Billing.currency = it }
        set(v) { prefs.edit().putString("currency", v).apply(); se.snc.uhmolah.domain.Billing.currency = v }

    /** Moms i procent (standard 25). */
    var vatPercent: Long
        get() = prefs.getLong("vat_percent", 25).also { se.snc.uhmolah.domain.Billing.vatPercent = it }
        set(v) { prefs.edit().putLong("vat_percent", v).apply(); se.snc.uhmolah.domain.Billing.vatPercent = v }

    /** Skatt att avsätta: av som standard. Visas bara i appen, aldrig i dokumenten. */
    var taxEnabled: Boolean
        get() = prefs.getBoolean("tax_enabled", false)
        set(v) { prefs.edit().putBoolean("tax_enabled", v).apply(); syncTax() }

    var taxPercent: Long
        get() = prefs.getLong("tax_percent", 30)
        set(v) { prefs.edit().putLong("tax_percent", v).apply(); syncTax() }

    private fun syncTax() { se.snc.uhmolah.domain.Billing.taxPercent = if (taxEnabled) taxPercent else null }

    /** Läser valuta, moms, skatt och språk till beräkningen (vid start och innan dokument skapas). */
    fun applyMoney() { currency; vatPercent; syncTax(); language }
}

enum class IconChoice { DARK, LIGHT }

/** Byter appikonen på hemskärmen genom att slå på ett av två activity-alias. */
object AppIcon {
    fun current(context: Context): IconChoice {
        val light = ComponentName(context, "${context.packageName}.LauncherLight")
        return if (context.packageManager.getComponentEnabledSetting(light) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
            IconChoice.LIGHT else IconChoice.DARK
    }

    fun set(context: Context, choice: IconChoice) {
        val pm = context.packageManager
        fun alias(name: String) = ComponentName(context, "${context.packageName}.$name")
        val (on, off) = if (choice == IconChoice.LIGHT) "LauncherLight" to "LauncherDark" else "LauncherDark" to "LauncherLight"
        pm.setComponentEnabledSetting(alias(on), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(alias(off), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
}

/** Ljud: .ogg (Opus 32 kbit/s mono, ca 0,24 MB/min) eller .m4a (AAC 64 kbit/s mono, ca 0,48 MB/min). */
enum class AudioFormatChoice(val extension: String, val mime: String) {
    OGG_OPUS("ogg", "audio/ogg"),
    M4A_AAC("m4a", "audio/mp4"),
}

/**
 * Video sparas som .mp4 med AAC-ljud. Bithastigheten styr storleken per kamera:
 * effektiv 1080p ca 6 Mbit/s (ca 45 MB/min), sparläge 720p ca 2,5 Mbit/s (ca 19 MB/min),
 * 480p ca 1 Mbit/s (ca 7,5 MB/min), bästa kvalitet = kamerans standard (ca 90–120 MB/min).
 */
enum class VideoQualityChoice(val bitRate: Int?) {
    EFFICIENT_1080(6_000_000),
    SAVE_720(2_500_000),
    LOW_480(1_000_000),
    BEST_1080(null),
}

/** Båda kamerorna samtidigt (standard), bara bakkameran eller bara framkameran. */
enum class CameraChoice { BOTH, BACK, FRONT }

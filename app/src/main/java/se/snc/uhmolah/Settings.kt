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
        get() = Source.valueOf(prefs.getString("source", Source.MICROPHONE.name)!!)
        set(v) = prefs.edit().putString("source", v.name).apply()

    var dualCamera: Boolean
        get() = prefs.getBoolean("dualCamera", true)
        set(v) = prefs.edit().putBoolean("dualCamera", v).apply()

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
    var infoSeconds: Int
        get() = prefs.getInt("infoSeconds", 60)
        set(v) = prefs.edit().putInt("infoSeconds", v.coerceIn(0, 60)).apply()

    var bankgiro: String
        get() = prefs.getString("bankgiro", "") ?: ""
        set(v) = prefs.edit().putString("bankgiro", v.trim()).apply()

    fun company() = se.snc.uhmolah.contract.Company(
        orgNumber = companyOrgNumber.ifBlank { "[ORG.NR]" },
        ceoName = ceoName.ifBlank { "[CEO NAMN]" },
        bankgiro = bankgiro.ifBlank { "[BANKGIRO]" },
    )

    /** "sv" eller "en". Sparas av Android per app (fungerar även i systemets språkinställningar). */
    var language: String
        get() = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { "sv" }.take(2)
        set(v) = AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(v))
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

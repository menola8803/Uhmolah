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

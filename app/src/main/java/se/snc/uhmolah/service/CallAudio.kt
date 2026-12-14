package se.snc.uhmolah.service

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Vad telefonen klarar när det gäller samtalsljud. */
object CallAudio {
    private const val CAPTURE_AUDIO_OUTPUT = "android.permission.CAPTURE_AUDIO_OUTPUT"

    /** Sant när Uhmolah är installerad som systemapp (modulen) och får spela in båda parter. */
    fun canRecordBothSides(context: Context): Boolean =
        context.checkSelfPermission(CAPTURE_AUDIO_OUTPUT) == PackageManager.PERMISSION_GRANTED

    /** Appen är gjord för LineageOS 23/24 på OnePlus 13R (giulia). */
    fun isTargetDevice(): Boolean {
        val oneplus13r = Build.DEVICE.equals("giulia", ignoreCase = true) ||
            Build.MODEL.uppercase() in setOf("CPH2691", "CPH2645", "CPH2647") || Build.MODEL.contains("13R", ignoreCase = true)
        // LineageOS: egenskapen ro.lineage.version finns (Build.DISPLAY innehåller inte alltid "lineage").
        val lineage = sysProp("ro.lineage.version").isNotBlank() || sysProp("ro.lineage.build.version").isNotBlank() ||
            Build.DISPLAY.contains("lineage", ignoreCase = true) || Build.FINGERPRINT.contains("lineage", ignoreCase = true)
        return oneplus13r && lineage
    }

    /** Läser en systemegenskap med getprop (dolda API:er är spärrade för appar). */
    fun sysProp(key: String): String = runCatching {
        val p = ProcessBuilder("/system/bin/getprop", key).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().use { it.readText() }.trim().also { p.waitFor() }
    }.getOrDefault("")

    /** Visas i kortet: modell, kodnamn och LineageOS-version, så att det syns vad appen ser. */
    fun deviceText(): String {
        val ver = sysProp("ro.lineage.version").ifBlank { sysProp("ro.lineage.build.version") }
        return "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}) · " + (if (ver.isNotBlank()) "LineageOS $ver" else "Android ${Build.VERSION.RELEASE}")
    }

    /** Kontroll i Inställningar › Behörigheter: var stannar installationen av rotmodulen? */
    data class Check(val apkInSystem: Boolean, val runsAsSystemApp: Boolean, val permissionGranted: Boolean, val screenWithoutAsking: Boolean)

    fun check(context: Context): Check {
        val info = context.applicationInfo
        val system = (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (info.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return Check(
            // Filen syns inte alltid för appen (KernelSU döljer monteringen för vanliga appar), men är
            // Uhmolah systemapp har systemet hittat modulens kopia.
            apkInSystem = java.io.File("/system/priv-app/Uhmolah/Uhmolah.apk").exists() || system,
            runsAsSystemApp = system,
            permissionGranted = canRecordBothSides(context),
            screenWithoutAsking = screenWithoutAsking(context),
        )
    }

    /** Rotmodulen tillåter skärminspelning utan frågan (appop PROJECT_MEDIA = allow). */
    fun screenWithoutAsking(context: Context): Boolean = runCatching {
        val ops = context.getSystemService(android.app.AppOpsManager::class.java)
        ops.unsafeCheckOpNoThrow("android:project_media", android.os.Process.myUid(), context.packageName) == android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
}

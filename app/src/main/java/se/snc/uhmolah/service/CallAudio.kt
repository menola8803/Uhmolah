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

    private fun sysProp(key: String): String = runCatching {
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, key) as String
    }.getOrDefault("")

    /** Kontroll i Inställningar › Behörigheter: var stannar installationen av rotmodulen? */
    data class Check(val apkInSystem: Boolean, val runsAsSystemApp: Boolean, val permissionGranted: Boolean)

    fun check(context: Context): Check {
        val info = context.applicationInfo
        val system = (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (info.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return Check(
            apkInSystem = java.io.File("/system/priv-app/Uhmolah/Uhmolah.apk").exists(),
            runsAsSystemApp = system,
            permissionGranted = canRecordBothSides(context),
        )
    }
}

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
    fun isTargetDevice(): Boolean =
        Build.DEVICE.equals("giulia", ignoreCase = true) && Build.DISPLAY.contains("lineage", ignoreCase = true)
}

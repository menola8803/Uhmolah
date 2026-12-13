package se.snc.uhmolah.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import java.time.LocalDateTime
import java.time.ZoneId

/** Telefonnumret för det senaste samtalet ur samtalsloggen (kräver READ_CALL_LOG). */
object CallLogLookup {
    fun lastNumber(context: Context, since: LocalDateTime): String? {
        if (context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return null
        val sinceMs = since.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER),
                "${CallLog.Calls.DATE} >= ?", arrayOf(sinceMs.toString()), "${CallLog.Calls.DATE} DESC",
            )?.use { c -> if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null }
        }.getOrNull()
    }
}

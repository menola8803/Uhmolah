package se.snc.uhmolah.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract

/**
 * WhatsApp lämnar bara kontaktens namn. Numret hämtas från telefonens kontakter, i tur och ordning:
 *  1. WhatsApp-kontot i kontakterna (WhatsApp lägger in "nummer@s.whatsapp.net" för varje kontakt)
 *  2. telefonnummer för kontakten med exakt samma namn (huvudnummer, sedan mobil)
 *  3. samma sak men utan hänsyn till stora/små bokstäver och extra mellanslag
 * Kräver behörigheten Kontakter.
 */
object ContactLookup {
    private const val WA_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.profile"
    private const val WA_W4B_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.w4b.profile"

    fun hasPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun numberForName(context: Context, name: String?): String? {
        if (name.isNullOrBlank() || !hasPermission(context)) return null
        val n = name.trim()
        return runCatching { fromWhatsApp(context, n) }.getOrNull()
            ?: runCatching { fromPhones(context, "${ContactsContract.Data.DISPLAY_NAME} = ?", arrayOf(n)) }.getOrNull()
            ?: runCatching { fromPhones(context, "TRIM(${ContactsContract.Data.DISPLAY_NAME}) LIKE ?", arrayOf(n.replace(Regex("\\s+"), " "))) }.getOrNull()
    }

    private fun fromWhatsApp(context: Context, name: String): String? =
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI, arrayOf(ContactsContract.Data.DATA1),
            "${ContactsContract.Data.MIMETYPE} IN (?, ?) AND ${ContactsContract.Data.DISPLAY_NAME} LIKE ?",
            arrayOf(WA_MIME, WA_W4B_MIME, name), null,
        )?.use { c ->
            if (!c.moveToFirst()) null
            else c.getString(0)?.substringBefore('@')?.filter { it.isDigit() }?.takeIf { it.length >= 6 }?.let { "+$it" }
        }

    private fun fromPhones(context: Context, sel: String, args: Array<String>): String? =
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY),
            sel, args, null,
        )?.use { c ->
            val all = buildList { while (c.moveToNext()) add(Triple(c.getString(0), c.getInt(1), c.getInt(2))) }
            (all.firstOrNull { it.third == 1 }
                ?: all.firstOrNull { it.second == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE }
                ?: all.firstOrNull())?.first?.replace(" ", "")?.replace("-", "")
        }
}

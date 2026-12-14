package se.snc.uhmolah.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract

/**
 * WhatsApp lämnar bara kontaktens namn. Numret hämtas från telefonens kontakter (samma namn),
 * helst ett mobilnummer. Kräver behörigheten Kontakter.
 */
object ContactLookup {
    fun numberForName(context: Context, name: String?): String? {
        if (name.isNullOrBlank()) return null
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} = ?", arrayOf(name.trim()), null,
            )?.use { c ->
                val all = buildList { while (c.moveToNext()) add(Triple(c.getString(0), c.getInt(1), c.getInt(2))) }
                (all.firstOrNull { it.third == 1 }
                    ?: all.firstOrNull { it.second == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE }
                    ?: all.firstOrNull())?.first?.replace(" ", "")
            }
        }.getOrNull()
    }
}

package se.snc.uhmolah.domain

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.util.Base64

/**
 * Signerade licensnycklar: UHM2-XXXX-XXXX-…
 *
 * Nyckeln innehåller formatversion, slutår och ett slumpat id, signerat med ECDSA P-256.
 * Bara den som har den privata nyckeln (på laptopen, tools/UhmolahLicens.java) kan skapa
 * giltiga nycklar. Appen innehåller bara den publika nyckeln och kan därför bara kontrollera.
 */
object LicenseKey {
    /** Publik nyckel från "java UhmolahLicens.java init". */
    const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAERUfWNkprAFya9exs98y1KYaNEYxzEGNB8fr+HogC6VjviL8C7AOsyDU4Xd5mPkaHyDJ1Kh/NBsqmCzdKXI7ugA=="

    private const val PREFIX = "UHM2-"

    /** Gamla osignerade nycklar (UHM-XXXX-XXXX-XXXX-2050) gäller inte längre. */
    fun isOldFormat(key: String) = Regex("""^UHM-[0-9A-Z]{4}-[0-9A-Z]{4}-[0-9A-Z]{4}-\d{4}$""").matches(key.trim().uppercase())
    private const val B32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ" // Crockford Base32
    private const val PAYLOAD = 6
    private const val SIG = 64

    data class Info(val validUntil: LocalDate, val id: String)

    fun parse(key: String): Info? {
        val k = key.trim().uppercase()
        if (!k.startsWith(PREFIX)) return null
        val all = unbase32(k.removePrefix(PREFIX)) ?: return null
        if (all.size != PAYLOAD + SIG || all[0].toInt() != 2) return null
        val ok = runCatching {
            val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY)))
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(pub); update(all, 0, PAYLOAD); verify(rawToDer(all.copyOfRange(PAYLOAD, PAYLOAD + SIG)))
            }
        }.getOrDefault(false)
        if (!ok) return null
        val year = 2000 + (all[1].toInt() and 0xFF)
        val id = all.copyOfRange(2, 6).joinToString("") { "%02X".format(it) }
        return Info(LocalDate.of(year, 12, 31), id)
    }

    fun isValid(key: String, today: LocalDate = LocalDate.now()): Boolean =
        parse(key)?.let { !today.isAfter(it.validUntil) } ?: false

    private fun unbase32(text: String): ByteArray? {
        val t = text.replace("-", "").replace(" ", "").replace('O', '0').replace('I', '1').replace('L', '1')
        val out = java.io.ByteArrayOutputStream(); var buf = 0; var bits = 0
        for (c in t) {
            val v = B32.indexOf(c); if (v < 0) return null
            buf = (buf shl 5) or v; bits += 5
            if (bits >= 8) { out.write((buf shr (bits - 8)) and 0xFF); bits -= 8 }
        }
        return out.toByteArray()
    }

    private fun rawToDer(raw: ByteArray): ByteArray {
        fun intBytes(v: ByteArray): ByteArray {
            var i = 0; while (i < v.size - 1 && v[i].toInt() == 0) i++
            val t = v.copyOfRange(i, v.size)
            return if (t[0].toInt() and 0x80 != 0) byteArrayOf(0) + t else t
        }
        val r = intBytes(raw.copyOfRange(0, 32)); val s = intBytes(raw.copyOfRange(32, 64))
        return byteArrayOf(0x30, (4 + r.size + s.size).toByte(), 0x02, r.size.toByte()) + r +
            byteArrayOf(0x02, s.size.toByte()) + s
    }
}

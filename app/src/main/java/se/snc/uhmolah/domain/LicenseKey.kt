package se.snc.uhmolah.domain

import java.time.LocalDate

/**
 * Licensnyckel i formatet UHM-XXXX-XXXX-XXXX-2050, giltig t.o.m. 31 december det angivna året.
 * Kontrollsiffran (sista tecknet i tredje gruppen) skyddar mot skrivfel, inte mot förfalskning.
 */
object LicenseKey {
    private val PATTERN = Regex("""^UHM-([A-Z0-9]{4})-([A-Z0-9]{4})-([A-Z0-9]{4})-(\d{4})$""")
    private const val ALPHABET = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    data class Info(val validUntil: LocalDate)

    fun parse(key: String): Info? {
        val m = PATTERN.matchEntire(key.trim().uppercase()) ?: return null
        val body = m.groupValues[1] + m.groupValues[2] + m.groupValues[3].dropLast(1)
        if (checkChar(body) != m.groupValues[3].last()) return null
        val year = m.groupValues[4].toInt()
        if (year !in 2026..2050) return null
        return Info(LocalDate.of(year, 12, 31))
    }

    fun isValid(key: String, today: LocalDate = LocalDate.now()): Boolean =
        parse(key)?.let { !today.isAfter(it.validUntil) } ?: false

    /** Skapar en nyckel av 11 tecken (A–Z, 0–9) plus slutår. */
    fun create(body11: String, year: Int = 2050): String {
        val b = body11.uppercase()
        require(b.length == 11 && b.all { it in ALPHABET })
        val c = checkChar(b)
        return "UHM-${b.substring(0, 4)}-${b.substring(4, 8)}-${b.substring(8, 11)}$c-$year"
    }

    private fun checkChar(body: String): Char {
        var sum = 0
        body.forEachIndexed { i, ch ->
            val v = ALPHABET.indexOf(ch).coerceAtLeast(0)
            sum += v * (i + 3)
        }
        return ALPHABET[sum % ALPHABET.length]
    }
}

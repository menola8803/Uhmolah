package se.snc.uhmolah.domain

/** Kontroll av IBAN enligt ISO 13616 (mod 97). Mellanslag tillåts. */
object Iban {
    fun isValid(input: String): Boolean {
        val s = input.filterNot(Char::isWhitespace).uppercase()
        if (s.length !in 15..34 || !s.all { it.isLetterOrDigit() } || !s.take(2).all(Char::isLetter)) return false
        val moved = s.drop(4) + s.take(4)
        var rest = 0
        for (ch in moved) {
            val v = if (ch.isDigit()) ch - '0' else ch - 'A' + 10
            rest = if (v >= 10) (rest * 100 + v) % 97 else (rest * 10 + v) % 97
        }
        return rest == 1
    }
}

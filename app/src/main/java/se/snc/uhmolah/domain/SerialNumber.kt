package se.snc.uhmolah.domain

/**
 * Serienummer: UHM-ÅÅÅÅ-NNNNNN, t.ex. UHM-2026-000124.
 * Varje fil i ärendet får ett eget nummer som bygger på serienumret:
 *  S = skärmbild, B = bild, V = video, R = röstinspelning.
 *  Ex: UHM-2026-000124-B01, UHM-2026-000124-V02, UHM-2026-000124-R01.
 */
data class SerialNumber(val year: Int, val sequence: Int) {
    init {
        require(sequence in 1..999_999) { "Löpnumret måste vara 1–999999" }
    }

    override fun toString(): String = "$PREFIX-$year-${sequence.toString().padStart(6, '0')}"

    /** Ärendemappen heter som serienumret, t.ex. UHM-2026-000004. */
    val caseFolderName: String get() = toString()

    /** Mappnamn i version 1.0.x (Case-UHM-…), läses fortfarande. */
    val legacyFolderName: String get() = "Case-$this"

    fun fileId(kind: FileKind, index: Int): String {
        require(index in 1..99)
        return "$this-${kind.letter}${index.toString().padStart(2, '0')}"
    }

    fun next(currentYear: Int): SerialNumber =
        if (currentYear != year) SerialNumber(currentYear, 1) else SerialNumber(year, sequence + 1)

    companion object {
        const val PREFIX = "UHM"
        private val PATTERN = Regex("""^UHM-(\d{4})-(\d{6})$""")

        fun parse(text: String): SerialNumber? {
            val m = PATTERN.matchEntire(text.trim()) ?: return null
            return SerialNumber(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
    }
}

enum class FileKind(val letter: Char, val extension: String) {
    SCREENSHOT('S', "png"),
    PHOTO('B', "jpg"),
    VIDEO('V', "mp4"),
    /** Filändelsen för röst följer inställningen (ogg eller m4a). */
    VOICE('R', "ogg"),
}

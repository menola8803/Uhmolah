package se.snc.uhmolah.domain

/** Taxa som väljs efter samtalet. Priser exklusive moms. */
enum class Rate(val pricePerMinute: Long) {
    /** Standardinteraktion och rådgivning: 9 kr per minut. */
    STANDARD(9),
    /** Kritiskt läge: 200 kr per minut. */
    CRITICAL(200),
    /** Eget pris per minut, skrivs in manuellt (CaseRecord.manualPrice). */
    MANUAL(0),
}

/**
 * Prisregler:
 *  - Timern startar när samtalet börjar. De första sekunderna (0–60, inställbart) är informationstid:
 *    motparten informeras om att interaktionen spelas in och debiteras. Ingen debitering då.
 *  - När informationstiden har passerat startar inspelning och debitering.
 *  - Varje påbörjad minut efter informationstiden debiteras som en hel minut.
 *  - Taxan (9, 200 eller eget pris per minut) väljs efter samtalet. Moms enligt Inställningar › Debitering (standard 25 %).
 *  - Belopp skrivs alltid med valutans tre bokstäver efter summan: "2 400 SEK", "45 EUR".
 */
object Billing {
    /** Moms i procent (Inställningar › Debitering). Standard 25. Låses per ärende och bokning när de skapas. */
    @Volatile var vatPercent: Long = 25

    /** Momssatsen som gäller just nu (namnet är kvar från när den alltid var 25 %). */
    val VAT_PERCENT: Long get() = vatPercent

    /** Skatt att avsätta (visas bara i appen, aldrig i dokumenten). Av = null. */
    @Volatile var taxPercent: Long? = null

    /** Skatt att avsätta på ett belopp exklusive moms, eller null när skatt är avslagen. */
    fun tax(amountExclVat: Long): Long? = taxPercent?.let { (amountExclVat * it + 50) / 100 }

    data class Result(
        val totalSeconds: Long,
        val infoSeconds: Long,
        val billableSeconds: Long,
        val startedMinutes: Long,
        val pricePerMinute: Long,
        val amountSek: Long,
        val vatPercent: Long = Billing.vatPercent,
    ) {
        /** Moms i hela enheter (avrundat). */
        val vatSek: Long get() = (amountSek * vatPercent + 50) / 100
        val totalInclVatSek: Long get() = amountSek + vatSek
    }

    fun calculate(totalSeconds: Long, infoSeconds: Long = 0, pricePerMinute: Long = Rate.CRITICAL.pricePerMinute, vatPercent: Long = Billing.vatPercent): Result {
        require(totalSeconds >= 0) { "Tiden kan inte vara negativ" }
        val info = infoSeconds.coerceIn(0, 60)
        val billable = (totalSeconds - info).coerceAtLeast(0)
        val minutes = (billable + 59) / 60 // varje påbörjad minut efter informationstiden
        return Result(totalSeconds, info, billable, minutes, pricePerMinute, minutes * pricePerMinute, vatPercent)
    }

    /** "12 min 30 s" */
    fun formatDuration(seconds: Long): String = "${seconds / 60} min ${"%02d".format(seconds % 60)} s"

    /** Vald valuta (ISO 4217, Inställningar › Debitering › Valuta). Standard SEK. */
    @Volatile var currency: String = "SEK"

    /** Appens språk är engelska (sätts från inställningarna). */
    @Volatile var english: Boolean = false

    private fun digits(amount: Long) =
        (if (amount < 0) "-" else "") + kotlin.math.abs(amount).toString().reversed().chunked(3).joinToString(" ").reversed()

    /** Valutans tre bokstäver (SEK, EUR, USD …), på båda språken. */
    @Suppress("UNUSED_PARAMETER")
    fun unit(en: Boolean = english, cur: String = currency): String = cur

    /** Belopp med valutans tre bokstäver efter summan, på båda språken: "2 400 SEK", "45 EUR". */
    @Suppress("UNUSED_PARAMETER")
    fun money(amount: Long, en: Boolean = english, cur: String = currency): String = "${digits(amount)} $cur"

    /** Pris per minut, t.ex. "9 SEK/min", "45 EUR/min". */
    fun perMinute(price: Long, en: Boolean = english): String = money(price, en) + "/min"

    /** Kör [block] med en annan valuta (t.ex. ärendets egen när dess dokument skapas). */
    @Synchronized
    fun <T> withCurrency(cur: String, vat: Long = vatPercent, block: () -> T): T {
        val prev = currency; val prevVat = vatPercent
        currency = cur.ifBlank { prev }; vatPercent = vat
        try { return block() } finally { currency = prev; vatPercent = prevVat }
    }

    /** Belopp i appens språk och vald valuta (namnet är kvar sedan valutan alltid var SEK). */
    fun formatSek(amount: Long): String = money(amount, english)
}

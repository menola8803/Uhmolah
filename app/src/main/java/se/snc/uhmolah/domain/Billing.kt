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
 *  - Taxan (9 kr, 200 kr eller eget pris per minut) väljs efter samtalet. Moms 25 % tillkommer.
 */
object Billing {
    const val VAT_PERCENT = 25L

    data class Result(
        val totalSeconds: Long,
        val infoSeconds: Long,
        val billableSeconds: Long,
        val startedMinutes: Long,
        val pricePerMinute: Long,
        val amountSek: Long,
    ) {
        /** Moms i hela kronor (avrundat). */
        val vatSek: Long get() = (amountSek * VAT_PERCENT + 50) / 100
        val totalInclVatSek: Long get() = amountSek + vatSek
    }

    fun calculate(totalSeconds: Long, infoSeconds: Long = 0, pricePerMinute: Long = Rate.CRITICAL.pricePerMinute): Result {
        require(totalSeconds >= 0) { "Tiden kan inte vara negativ" }
        val info = infoSeconds.coerceIn(0, 60)
        val billable = (totalSeconds - info).coerceAtLeast(0)
        val minutes = (billable + 59) / 60 // varje påbörjad minut efter informationstiden
        return Result(totalSeconds, info, billable, minutes, pricePerMinute, minutes * pricePerMinute)
    }

    /** "12 min 30 s" */
    fun formatDuration(seconds: Long): String = "${seconds / 60} min ${"%02d".format(seconds % 60)} s"

    /** Vald valuta (ISO 4217, Inställningar › Debitering › Valuta). Standard SEK. */
    @Volatile var currency: String = "SEK"

    /** Appens språk är engelska (sätts från inställningarna). */
    @Volatile var english: Boolean = false

    private fun digits(amount: Long) =
        (if (amount < 0) "-" else "") + kotlin.math.abs(amount).toString().reversed().chunked(3).joinToString(" ").reversed()

    /** Valutans tecken: svenska kronor "kr" på svenska, annars koden (SEK, EUR, USD …). */
    fun unit(en: Boolean = english, cur: String = currency): String = if (cur == "SEK" && !en) "kr" else cur

    /** Belopp i en valuta (standard: vald valuta): "2 400 kr" (svenska, SEK), "SEK 2 400" (engelska) eller "2 400 EUR" / "EUR 2 400". */
    fun money(amount: Long, en: Boolean = english, cur: String = currency): String =
        if (en) "$cur ${digits(amount)}" else "${digits(amount)} ${unit(false, cur)}"

    /** Pris per minut, t.ex. "9 kr/min", "SEK 9/min", "9 EUR/min". */
    fun perMinute(price: Long, en: Boolean = english): String = money(price, en) + "/min"

    /** Kör [block] med en annan valuta (t.ex. ärendets egen när dess dokument skapas). */
    @Synchronized
    fun <T> withCurrency(cur: String, block: () -> T): T {
        val prev = currency
        currency = cur.ifBlank { prev }
        try { return block() } finally { currency = prev }
    }

    /** Belopp i appens språk och vald valuta (namnet är kvar sedan valutan alltid var SEK). */
    fun formatSek(amount: Long): String = money(amount, english)
}

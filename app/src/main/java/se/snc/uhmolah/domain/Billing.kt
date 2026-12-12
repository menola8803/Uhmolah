package se.snc.uhmolah.domain

/**
 * Prisregler enligt direktiv från SNC:s CEO:
 *  - Första minuten är endast informativ och debiteras inte.
 *  - Därefter faktureras 200 kr per minut.
 *  - Varje påbörjad minut faktureras som en hel minut.
 */
object Billing {
    const val INFO_SECONDS = 60L
    const val PRICE_PER_MINUTE_SEK = 200L

    data class Result(
        val totalSeconds: Long,
        val billableSeconds: Long,
        val startedMinutes: Long,
        val pricePerMinute: Long,
        val amountSek: Long,
    )

    fun calculate(totalSeconds: Long, pricePerMinute: Long = PRICE_PER_MINUTE_SEK): Result {
        require(totalSeconds >= 0) { "Tiden kan inte vara negativ" }
        val billable = (totalSeconds - INFO_SECONDS).coerceAtLeast(0)
        val minutes = (billable + 59) / 60 // varje påbörjad minut
        return Result(totalSeconds, billable, minutes, pricePerMinute, minutes * pricePerMinute)
    }

    /** "12 min 30 s" */
    fun formatDuration(seconds: Long): String = "${seconds / 60} min ${"%02d".format(seconds % 60)} s"

    /** "2 400 kr" med mellanslag som tusentalsavgränsare. */
    fun formatSek(amount: Long): String {
        val digits = amount.toString().reversed().chunked(3).joinToString(" ").reversed()
        return "$digits kr"
    }
}

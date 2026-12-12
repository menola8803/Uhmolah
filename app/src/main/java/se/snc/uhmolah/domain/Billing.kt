package se.snc.uhmolah.domain

/**
 * Prisregler enligt direktiv från SNC:s CEO:
 *  - Första minuten är informativ: motparten får veta att samtalet är konsulttid.
 *  - Debitering sker från första sekunden: 200 kr per minut.
 *  - Varje påbörjad minut faktureras som en hel minut (6 s = 1 minut = 200 kr).
 */
object Billing {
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
        val billable = totalSeconds
        val minutes = (billable + 59) / 60 // varje påbörjad minut, från första sekunden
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

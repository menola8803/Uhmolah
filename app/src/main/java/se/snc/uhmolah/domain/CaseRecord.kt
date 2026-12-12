package se.snc.uhmolah.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class Source { MICROPHONE, MEDIA, PHONE_CALL, APP_CALL, DUAL_VIDEO }

/** Allt som hör till ett ärende och som skrivs in i avtalet. */
data class CaseRecord(
    val serial: SerialNumber,
    val source: Source,
    val start: LocalDateTime,
    val stop: LocalDateTime? = null,
    val place: String = "",
    val phoneNumber: String? = null,
    val counterpartName: String = "",
    val organisation: String = "",
    val orgNumber: String = "",
    val files: List<String> = emptyList(),
) {
    val totalSeconds: Long
        get() = stop?.let { java.time.Duration.between(start, it).seconds.coerceAtLeast(0) } ?: 0

    val billing: Billing.Result get() = Billing.calculate(totalSeconds)

    companion object {
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd 'kl.' HH:mm:ss")
        val FILE_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
    }
}

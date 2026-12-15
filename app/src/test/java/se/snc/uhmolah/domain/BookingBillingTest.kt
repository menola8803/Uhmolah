package se.snc.uhmolah.domain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Bokningar: påbörjad timme eller minut, belopp och valuta. */
class BookingBillingTest {
    private val start = LocalDateTime.of(2026, 12, 15, 10, 0, 0)
    private fun booking(rate: Long, unit: Booking.RateUnit, seconds: Long) = Booking(
        id = "BKG-2026-000001", date = LocalDate.of(2026, 12, 15), from = LocalTime.of(10, 0), to = LocalTime.of(11, 0),
        ratePerHour = rate, unit = unit, startedAt = start, stoppedAt = start.plusSeconds(seconds), status = Booking.Status.DONE,
    )

    @After fun reset() { Billing.currency = "SEK"; Billing.english = false }

    @Test fun perHourChargesEveryCommencedHour() {
        assertEquals(0, booking(1200, Booking.RateUnit.HOUR, 0).startedHours())
        assertEquals(1, booking(1200, Booking.RateUnit.HOUR, 1).startedHours())
        assertEquals(1, booking(1200, Booking.RateUnit.HOUR, 3600).startedHours())
        assertEquals(2, booking(1200, Booking.RateUnit.HOUR, 3601).startedHours())
        assertEquals(2400, booking(1200, Booking.RateUnit.HOUR, 4200).amount())
    }

    @Test fun perMinuteChargesEveryCommencedMinute() {
        val b = booking(45, Booking.RateUnit.MINUTE, 10 * 60 + 5)
        assertEquals(11, b.startedHours())
        assertEquals(495, b.amount())
        assertEquals(124, b.vat())
        assertEquals(619, b.total())
        assertEquals("11 påbörjade minuter", b.hoursText(false))
        assertEquals("11 commenced minutes", b.hoursText(true))
        assertEquals("per commenced minute", b.perUnitText(true))
    }

    @Test fun equipmentIsFreeTextAndOldKeysStillRead() {
        val b = booking(1, Booking.RateUnit.HOUR, 0).copy(equipment = listOf("mobile"), equipmentNote = "Drönare")
        assertEquals("Mobil, Drönare", b.equipmentText(false))
        assertEquals("Mobile phone, Drönare", b.equipmentText(true))
    }

    @Test fun moneyFollowsCurrencyAndLanguage() {
        assertEquals("1 200 kr", Billing.money(1200, false))
        assertEquals("SEK 1 200", Billing.money(1200, true))
        Billing.currency = "EUR"
        assertEquals("1 200 EUR", Billing.money(1200, false))
        assertEquals("EUR 1 200", Billing.money(1200, true))
        assertEquals("9 EUR/min", Billing.perMinute(9, false))
        assertEquals("EUR", Billing.unit(false))
    }
}

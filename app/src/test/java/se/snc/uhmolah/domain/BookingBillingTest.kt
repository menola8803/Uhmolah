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

    @After fun reset() { Billing.currency = "SEK"; Billing.english = false; Billing.vatPercent = 25; Billing.taxPercent = null }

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

    @Test fun moneyAlwaysHasThreeLettersAfterTheAmount() {
        assertEquals("1 200 SEK", Billing.money(1200, false))
        assertEquals("1 200 SEK", Billing.money(1200, true))
        Billing.currency = "EUR"
        assertEquals("1 200 EUR", Billing.money(1200, false))
        assertEquals("1 200 EUR", Billing.money(1200, true))
        assertEquals("9 EUR/min", Billing.perMinute(9, false))
        assertEquals("EUR", Billing.unit(false))
        assertEquals("45 AED", Billing.money(45, cur = "AED"))
    }

    @Test fun vatIsLockedPerBookingAndTaxIsOffByDefault() {
        assertEquals(null as Long?, Billing.tax(1000))
        Billing.vatPercent = 12
        val b = booking(1000, Booking.RateUnit.HOUR, 3600)
        Billing.vatPercent = 25
        assertEquals(12, b.vatPercent)
        assertEquals(120, b.vat())
        Billing.taxPercent = 30
        assertEquals(300L, Billing.tax(1000))
        assertEquals(0, Billing.calculate(0, 0, 9, vatPercent = 0).vatSek)
        assertEquals(24, Billing.calculate(120, 0, 100, vatPercent = 12).vatSek)   // 2 min × 100 = 200, 12 % = 24
    }

    @Test fun tapStartsPausesResumesAndPausesAreNotCharged() {
        val booked = Booking(id = "BKG-2026-000002", date = LocalDate.of(2026, 12, 15), from = LocalTime.of(10, 0), to = LocalTime.of(11, 0),
            ratePerHour = 10, unit = Booking.RateUnit.MINUTE)
        val t0 = start
        assertEquals(booked, booked.toggled(t0))                 // inte börjad: ett tryck startar inte
        assertEquals(Booking.Status.BOOKED, booked.autoStarted(t0.minusMinutes(1)).status)
        val running = booked.autoStarted(t0.plusSeconds(30))     // startar automatiskt på bokad tid
        assertEquals(t0, running.startedAt)
        assertEquals(Booking.Status.RUNNING, running.status)
        val paused = running.toggled(t0.plusMinutes(10))          // 10 min arbete
        assertEquals(Booking.Status.PAUSED, paused.status)
        assertEquals(600, paused.seconds(t0.plusMinutes(40)))     // pausen räknas inte
        val resumed = paused.toggled(t0.plusMinutes(40))          // 30 min paus
        assertEquals(Booking.Status.RUNNING, resumed.status)
        assertEquals(1800, resumed.pausedSeconds)
        val done = resumed.stopped(t0.plusMinutes(45))            // 5 min till
        assertEquals(Booking.Status.DONE, done.status)
        assertEquals(900, done.seconds())
        assertEquals(15, done.startedHours())
        assertEquals(150, done.amount())
        assertEquals(done, done.toggled())                        // klar ändras inte av ett tryck
    }

    @Test fun allDayStartsAtMidnight() {
        val b = Booking(id = "BKG-2026-000004", date = LocalDate.of(2026, 12, 16), from = LocalTime.of(9, 0), to = LocalTime.of(17, 0), allDay = true)
        assertEquals(LocalDate.of(2026, 12, 16).atStartOfDay(), b.scheduledStart)
        assertEquals(Booking.Status.RUNNING, b.autoStarted(LocalDate.of(2026, 12, 16).atTime(0, 1)).status)
    }

    @Test fun stopWhilePausedCountsThePause() {
        val b = Booking(id = "BKG-2026-000003", date = LocalDate.of(2026, 12, 15), from = LocalTime.of(10, 0), to = LocalTime.of(11, 0))
            .autoStarted(start).toggled(start.plusMinutes(20)).stopped(start.plusMinutes(50))
        assertEquals(1200, b.seconds())
        assertEquals(1800, b.pauseSeconds())
    }

    @Test fun stopsAutomaticallyAtTheBookedEnd() {
        // 10:00–11:00, appen stängd hela tiden: startar 10:00 och stannar 11:00
        val b = Booking(id = "BKG-2026-000005", date = LocalDate.of(2026, 12, 15), from = LocalTime.of(10, 0), to = LocalTime.of(11, 0))
        val later = start.plusHours(3)
        val done = b.autoStarted(later).autoStopped(later)
        assertEquals(Booking.Status.DONE, done.status)
        assertEquals(start.plusHours(1), done.stoppedAt)
        assertEquals(3600, done.seconds())
        // Pausad 10:30 och aldrig fortsatt: pausen räknas till sluttiden
        val p = b.autoStarted(start).toggled(start.plusMinutes(30)).autoStopped(later)
        assertEquals(1800, p.seconds())
        // Flera hela dagar stannar 23:59 sista dagen
        val m = Booking(id = "BKG-2026-000006", date = LocalDate.of(2026, 12, 1), from = LocalTime.MIDNIGHT, to = LocalTime.of(23, 59),
            endDate = LocalDate.of(2026, 12, 3), allDay = true)
        val md = m.autoStarted(LocalDate.of(2026, 12, 5).atStartOfDay()).autoStopped(LocalDate.of(2026, 12, 5).atStartOfDay())
        assertEquals(LocalDate.of(2026, 12, 3).atTime(23, 59), md.stoppedAt)
        // Före sluttiden händer inget
        assertEquals(Booking.Status.RUNNING, b.autoStarted(start).autoStopped(start.plusMinutes(59)).status)
    }
}

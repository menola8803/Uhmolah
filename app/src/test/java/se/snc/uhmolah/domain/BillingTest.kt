package se.snc.uhmolah.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BillingTest {
    @Test fun noChargeDuringInformationPeriod() {
        assertEquals(0, Billing.calculate(0, 60).amountSek)
        assertEquals(0, Billing.calculate(45, 60).amountSek)
        assertEquals(0, Billing.calculate(60, 60).amountSek)
    }

    @Test fun everyStartedMinuteAfterInformationIsBilled() {
        assertEquals(1, Billing.calculate(61, 60, 200).startedMinutes)
        assertEquals(200, Billing.calculate(61, 60, 200).amountSek)
        assertEquals(400, Billing.calculate(121, 60, 200).amountSek)
    }

    @Test fun zeroInformationBillsFromFirstSecond() {
        assertEquals(200, Billing.calculate(6, 0, 200).amountSek)
    }

    @Test fun standardAndCriticalRates() {
        // 12 min 30 s − 60 s information = 11 min 30 s → 12 påbörjade minuter
        val std = Billing.calculate(750, 60, Rate.STANDARD.pricePerMinute)
        assertEquals(12, std.startedMinutes)
        assertEquals(108, std.amountSek)
        assertEquals(27, std.vatSek)
        assertEquals(135, std.totalInclVatSek)
        val crit = Billing.calculate(750, 60, Rate.CRITICAL.pricePerMinute)
        assertEquals(2400, crit.amountSek)
        assertEquals(600, crit.vatSek)
        assertEquals(3000, crit.totalInclVatSek)
    }

    @Test fun formatting() {
        assertEquals("12 min 30 s", Billing.formatDuration(750))
        assertEquals("2 400 SEK", Billing.formatSek(2400))
        assertEquals("1 234 567 SEK", Billing.formatSek(1234567))
    }
}

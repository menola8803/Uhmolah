package se.snc.uhmolah.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BillingTest {
    @Test fun billedFromFirstSecond() {
        assertEquals(0, Billing.calculate(0).amountSek)
        assertEquals(200, Billing.calculate(6).amountSek)
        assertEquals(200, Billing.calculate(60).amountSek)
    }

    @Test fun everyStartedMinuteIsBilled() {
        assertEquals(2, Billing.calculate(61).startedMinutes)
        assertEquals(400, Billing.calculate(61).amountSek)
        assertEquals(400, Billing.calculate(120).amountSek)
        assertEquals(600, Billing.calculate(121).amountSek)
    }

    @Test fun contractExample() {
        // 12 min 30 s → 13 påbörjade minuter × 200 kr = 2 600 kr
        val r = Billing.calculate(12 * 60 + 30)
        assertEquals(13, r.startedMinutes)
        assertEquals(2600, r.amountSek)
        assertEquals(650, r.vatSek)
        assertEquals(3250, r.totalInclVatSek)
    }

    @Test fun formatting() {
        assertEquals("12 min 30 s", Billing.formatDuration(750))
        assertEquals("2 600 kr", Billing.formatSek(2600))
        assertEquals("200 kr", Billing.formatSek(200))
        assertEquals("1 234 567 kr", Billing.formatSek(1234567))
    }
}

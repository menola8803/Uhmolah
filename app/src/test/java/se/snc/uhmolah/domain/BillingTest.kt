package se.snc.uhmolah.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BillingTest {
    @Test fun firstMinuteIsFree() {
        assertEquals(0, Billing.calculate(0).amountSek)
        assertEquals(0, Billing.calculate(60).amountSek)
    }

    @Test fun everyStartedMinuteIsBilled() {
        assertEquals(1, Billing.calculate(61).startedMinutes)
        assertEquals(200, Billing.calculate(61).amountSek)
        assertEquals(200, Billing.calculate(120).amountSek)
        assertEquals(400, Billing.calculate(121).amountSek)
    }

    @Test fun contractExample() {
        // 12 min 30 s − 1 min info = 11 min 30 s → 12 påbörjade min × 200 kr = 2 400 kr
        val r = Billing.calculate(12 * 60 + 30)
        assertEquals(690, r.billableSeconds)
        assertEquals(12, r.startedMinutes)
        assertEquals(2400, r.amountSek)
    }

    @Test fun formatting() {
        assertEquals("12 min 30 s", Billing.formatDuration(750))
        assertEquals("2 400 kr", Billing.formatSek(2400))
        assertEquals("200 kr", Billing.formatSek(200))
        assertEquals("1 234 567 kr", Billing.formatSek(1234567))
    }
}

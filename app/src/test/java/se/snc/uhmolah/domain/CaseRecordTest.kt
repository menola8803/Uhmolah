package se.snc.uhmolah.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class CaseRecordTest {
    @Test fun totalTimeMatchesTheShownStartAndStop() {
        // Start 10:47:49.900 och stopp 10:48:02.100 visas som 10:47:49 och 10:48:02 → 13 s, inte 12 s.
        val start = LocalDateTime.of(2026, 12, 14, 10, 47, 49, 900_000_000)
        val stop = LocalDateTime.of(2026, 12, 14, 10, 48, 2, 100_000_000)
        val r = CaseRecord(SerialNumber(2026, 14), Source.DUAL_VIDEO, start, stop = stop)
        assertEquals(13, r.totalSeconds)
    }

    @Test fun noStopMeansZero() {
        val r = CaseRecord(SerialNumber(2026, 1), Source.MICROPHONE, LocalDateTime.of(2026, 1, 1, 0, 0))
        assertEquals(0, r.totalSeconds)
    }
}

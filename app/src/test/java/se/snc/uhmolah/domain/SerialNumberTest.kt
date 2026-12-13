package se.snc.uhmolah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SerialNumberTest {
    @Test fun format() {
        val s = SerialNumber(2026, 124)
        assertEquals("UHM-2026-000124", s.toString())
        assertEquals("UHM-2026-000124", s.caseFolderName)
        assertEquals("Case-UHM-2026-000124", s.legacyFolderName)
        assertEquals("UHM-2026-000124-B01", s.fileId(FileKind.PHOTO, 1))
        assertEquals("UHM-2026-000124-V02", s.fileId(FileKind.VIDEO, 2))
        assertEquals("UHM-2026-000124-R01", s.fileId(FileKind.VOICE, 1))
        assertEquals("UHM-2026-000124-S01", s.fileId(FileKind.SCREENSHOT, 1))
    }

    @Test fun nextResetsOnNewYear() {
        assertEquals(SerialNumber(2026, 125), SerialNumber(2026, 124).next(2026))
        assertEquals(SerialNumber(2027, 1), SerialNumber(2026, 124).next(2027))
    }

    @Test fun parse() {
        assertEquals(SerialNumber(2026, 124), SerialNumber.parse("UHM-2026-000124"))
        assertNull(SerialNumber.parse("MSF-2026-000124"))
    }

    @Test fun signedLicenseKeyUntil2050() {
        val key = "UHM2-08SD-S880-8ZCQ-38YK-HYAY-V34B-HCNE-T511-XB5W-GCXX-JPXV-4GV9-YZPQ-RVEH-69JT-GMKC-9ZC6-TQTA-5Z2V-2E20-NT00-4FNW-XJ72-5HF5-1GQB-FB77-XFA0-R174"
        val info = LicenseKey.parse(key)
        assertEquals(LocalDate.of(2050, 12, 31), info?.validUntil)
        assertTrue(LicenseKey.isValid(key, LocalDate.of(2050, 12, 31)))
        assertFalse(LicenseKey.isValid(key, LocalDate.of(2051, 1, 1)))
        assertTrue(LicenseKey.isValid(key.lowercase(), LocalDate.of(2030, 1, 1)))
        // Ett ändrat tecken gör signaturen ogiltig.
        val last = key.last()
        assertFalse(LicenseKey.isValid(key.dropLast(1) + (if (last == 'Z') 'Y' else 'Z'), LocalDate.of(2030, 1, 1)))
        // Gamla nycklar utan signatur godtas inte längre.
        assertFalse(LicenseKey.isValid("UHM-S9Q8-9HKT-07FB-2050", LocalDate.of(2030, 1, 1)))
    }
}

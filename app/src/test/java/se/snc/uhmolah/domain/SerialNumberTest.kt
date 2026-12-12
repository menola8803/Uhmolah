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
        assertEquals("Case-UHM-2026-000124", s.caseFolderName)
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

    @Test fun licenseKeyUntil2050() {
        val key = LicenseKey.create("SNC2026UHMA", 2050)
        assertTrue(LicenseKey.isValid(key, LocalDate.of(2050, 12, 31)))
        assertFalse(LicenseKey.isValid(key, LocalDate.of(2051, 1, 1)))
        val broken = key.replaceRange(4, 5, if (key[4] == 'A') "B" else "A")
        assertFalse(LicenseKey.isValid(broken, LocalDate.of(2030, 1, 1)))
    }
}

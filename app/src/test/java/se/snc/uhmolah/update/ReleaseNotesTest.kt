package se.snc.uhmolah.update

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesTest {
    private val body = "- Ny funktion\n- Rättning\n\n### English\n\n- New feature\n- Fix"

    @Test fun swedish() = assertEquals("• Ny funktion\n• Rättning", UpdateChecker.cleanNotes(body, "sv"))
    @Test fun english() = assertEquals("• New feature\n• Fix", UpdateChecker.cleanNotes(body, "en"))
    @Test fun onlySwedishFallsBack() = assertEquals("• Bara svenska", UpdateChecker.cleanNotes("- Bara svenska", "en"))
}

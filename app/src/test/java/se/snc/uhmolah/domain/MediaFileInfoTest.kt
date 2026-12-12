package se.snc.uhmolah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaFileInfoTest {
    @Test fun kindFromFileName() {
        assertEquals(MediaKind.VOICE, MediaKind.of("UHM-2026-000004-R01.ogg"))
        assertEquals(MediaKind.VIDEO_BACK, MediaKind.of("UHM-2026-000004-V01_bak.mp4"))
        assertEquals(MediaKind.VIDEO_FRONT, MediaKind.of("UHM-2026-000004-V01_fram.mp4"))
        assertEquals(MediaKind.VIDEO_DUAL, MediaKind.of("UHM-2026-000004-V01_dubbel.mp4"))
        assertEquals(MediaKind.SCREENSHOT, MediaKind.of("UHM-2026-000004-S01.png"))
        assertEquals(MediaKind.PHOTO, MediaKind.of("UHM-2026-000004-B01.jpg"))
        assertNull(MediaKind.of("Avtal_UHM-2026-000004.pdf"))
        assertNull(MediaKind.of("Faktura_UHM-2026-000004.pdf"))
    }

    @Test fun sizeText() {
        assertEquals("3,2 MB", MediaFileInfo("a", MediaKind.VOICE, 3_200_000).sizeText("sv"))
        assertEquals("3.2 MB", MediaFileInfo("a", MediaKind.VOICE, 3_200_000).sizeText("en"))
        assertEquals("850 kB", MediaFileInfo("a", MediaKind.VOICE, 850_000).sizeText("sv"))
    }
}

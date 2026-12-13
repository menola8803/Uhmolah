package se.snc.uhmolah.service

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

/**
 * Osynlig aktivitet som ber användaren godkänna skärminspelning. Används för skärmbilden
 * med serienummer och för att fånga telefonens interna ljud. Android kräver detta godkännande.
 */
class CaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQUEST)
    }

    @Deprecated("Activity result API räcker här")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val mode = intent.getStringExtra(RecorderService.EXTRA_MODE)
        val granted = requestCode == REQUEST && resultCode == RESULT_OK && data != null
        // Ljudläge skickas alltid vidare: nekat betyder att bara mikrofonen spelas in.
        if (granted || mode == RecorderService.MODE_AUDIO || mode == RecorderService.MODE_SCREEN) {
            startService(
                Intent(this, RecorderService::class.java)
                    .setAction(RecorderService.ACTION_SCREENSHOT)
                    .putExtra(RecorderService.EXTRA_MODE, mode)
                    .putExtra(RecorderService.EXTRA_PROJECTION_CODE, resultCode)
                    .putExtra(RecorderService.EXTRA_PROJECTION_DATA, if (granted) data else null)
            )
        }
        finish()
    }

    private companion object { const val REQUEST = 7 }
}

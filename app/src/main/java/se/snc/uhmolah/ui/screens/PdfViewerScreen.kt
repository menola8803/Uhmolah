package se.snc.uhmolah.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.contract.Sharer
import se.snc.uhmolah.contract.ZoomablePages
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.theme.LocalUhm

/**
 * Visar en PDF i appen: alla sidor under varandra, scrolla med ett finger, nyp för att zooma,
 * dubbeltryck för 2,5×. Dela och Öppna i annan app finns under dokumentet.
 */
@Composable
fun PdfViewerScreen(uriText: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalUhm.current
    val en = AppSettings(ctx).language == "en"
    val uri = Uri.parse(uriText)
    val pages by produceState<List<Bitmap>?>(null, uriText) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { fd ->
                    PdfRenderer(fd).use { r ->
                        (0 until r.pageCount).map { i ->
                            r.openPage(i).use { p ->
                                val scale = 2f
                                Bitmap.createBitmap((p.width * scale).toInt(), (p.height * scale).toInt(), Bitmap.Config.ARGB_8888).also { b ->
                                    b.eraseColor(Color.WHITE)
                                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(title, crumb = if (en) "Document" else "Dokument", onBack = onBack)
        val p = pages
        when {
            p == null -> CircularProgressIndicator(color = c.gold)
            p.isEmpty() -> Label(if (en) "The document could not be opened." else "Dokumentet kunde inte öppnas.")
            else -> {
                Label(if (en) "Scroll with one finger · pinch to zoom · double-tap for 2.5×" else "Scrolla med ett finger · nyp för att zooma · dubbeltryck för 2,5×")
                ZoomablePages(p)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton(if (en) "Share" else "Dela", Modifier.weight(1f)) { Sharer.share(ctx, listOf(uri), "application/pdf", title) }
            PlainButton(if (en) "Open in another app" else "Öppna i annan app", Modifier.weight(1f)) {
                runCatching {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}

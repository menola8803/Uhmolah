package se.snc.uhmolah.ui.screens

import android.content.Intent
import android.graphics.Bitmap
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
 * Visar ett dokument (PDF, DOCX, ODT) i appen: alla sidor under varandra, scrolla med ett finger, nyp för att zooma,
 * dubbeltryck för 2,5×. Dela och Öppna i annan app finns under dokumentet.
 */
@Composable
fun PdfViewerScreen(uriText: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalUhm.current
    val en = AppSettings(ctx).language == "en"
    val uri = Uri.parse(uriText)
    // PDF, DOCX och ODT: samma inläsning som i Redigera dokument, sedan sidorna som bilder
    val pages by produceState<List<Bitmap>?>(null, uriText) {
        value = runCatching {
            val activity = ctx.findActivity() ?: error("Ingen aktivitet")
            val f = se.snc.uhmolah.docs.DocLoader.copy(ctx, uri)
            val p = se.snc.uhmolah.docs.DocLoader.open(activity, f) { _, _ -> }
            withContext(Dispatchers.IO) {
                (0 until p.count).map { i -> p.render(i, 1240).let { b -> if (b.isMutable) b else b.copy(Bitmap.Config.ARGB_8888, false) } }
            }.also { runCatching { p.close() } }
        }.getOrDefault(emptyList())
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
        se.snc.uhmolah.ui.EqualRow(8.dp) {
            GoldButton(if (en) "Share" else "Dela", Modifier.weight(1f)) { Sharer.share(ctx, listOf(uri), if (title.endsWith(".pdf")) "application/pdf" else se.snc.uhmolah.storage.CaseStorage.mimeFor(title.substringAfterLast('.')), title) }
            PlainButton(if (en) "Open in another app" else "Öppna i annan app", Modifier.weight(1f)) {
                runCatching {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, se.snc.uhmolah.storage.CaseStorage.mimeFor(title.substringAfterLast('.')))
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}

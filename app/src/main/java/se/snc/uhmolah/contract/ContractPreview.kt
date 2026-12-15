package se.snc.uhmolah.contract

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.ui.theme.LocalUhm

/**
 * Avtalet som riktiga sidor (samma ritning som PDF:en), med signatur och sigill på plats.
 * Sidorna läggs under varandra så att man scrollar genom hela avtalet i den omgivande vyn.
 */
@Composable
fun ContractPreview(record: CaseRecord, company: Company, modifier: Modifier = Modifier) = DocPreview(record, company, invoice = false, modifier)

/** Fakturan som sidor (appens språk), med sigillet. */
@Composable
fun InvoicePreview(record: CaseRecord, company: Company, modifier: Modifier = Modifier) = DocPreview(record, company, invoice = true, modifier)

@Composable
private fun DocPreview(record: CaseRecord, company: Company, invoice: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val c = LocalUhm.current
    var pages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(record, company, invoice) {
        pages = withContext(Dispatchers.Default) {
            val repo = SignatureSealRepository(ctx)
            val settings = repo.load()
            fun bmp(i: DocxWriter.Image?) = i?.let { BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }
            val media = runCatching { CaseStorage(ctx).mediaInfo(record.serial) }.getOrDefault(emptyList())
            val lang = if (se.snc.uhmolah.AppSettings(ctx).language == "en") "en" else "sv"
            val doc = if (invoice) InvoiceWriter.build(record, company, lang) else ContractText.build(record, company, ContractText.LANGUAGE, media)
            val layout = if (invoice) ContractLayout(doc, null, null) else
                ContractLayout(doc, bmp(repo.signatureImage()), bmp(repo.sealImage(settings)), settings.sealOverSignature)
            val scale = 2f
            (0 until layout.pageCount).map { i ->
                Bitmap.createBitmap((595 * scale).toInt(), (842 * scale).toInt(), Bitmap.Config.ARGB_8888).also { b ->
                    val canvas = Canvas(b); canvas.scale(scale, scale); layout.draw(canvas, i)
                }
            }
        }
    }
    ZoomablePages(pages, modifier)
}

/**
 * Sidor under varandra; den omgivande vyn scrollar genom hela dokumentet. Nyp med två fingrar för att
 * zooma (1–5×), dra för att flytta när inzoomat (sidan scrollar vidare vid kanten), dubbeltryck växlar 1× / 2,5×.
 */
@Composable
fun ZoomablePages(pages: List<Bitmap>, modifier: Modifier = Modifier) {
    val c = LocalUhm.current
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    Column(
        modifier.fillMaxWidth().clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { tap ->
                    if (scale > 1f) { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero }
                    else {
                        scale = 2.5f
                        // Zooma mot platsen man trycker på
                        val cx = size.width / 2f; val cy = size.height / 2f
                        val maxX = size.width * (scale - 1) / 2f; val maxY = size.height * (scale - 1) / 2f
                        offset = androidx.compose.ui.geometry.Offset(
                            ((cx - tap.x) * (scale - 1)).coerceIn(-maxX, maxX), ((cy - tap.y) * (scale - 1)).coerceIn(-maxY, maxY))
                    }
                })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2) {
                            // Två fingrar: zooma och flytta.
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                            val pan = event.calculatePan()
                            val maxX = size.width * (scale - 1) / 2f; val maxY = size.height * (scale - 1) / 2f
                            offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else androidx.compose.ui.geometry.Offset(
                                (offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (scale > 1f) {
                            // Ett finger inzoomat: flytta dokumentet, men när kanten nås scrollar sidan vidare
                            // (inget fastnar). Bara den del av rörelsen som används förbrukas.
                            val pan = event.calculatePan()
                            val maxX = size.width * (scale - 1) / 2f; val maxY = size.height * (scale - 1) / 2f
                            val nx = (offset.x + pan.x).coerceIn(-maxX, maxX); val ny = (offset.y + pan.y).coerceIn(-maxY, maxY)
                            val usedY = kotlin.math.abs(ny - offset.y) > 0.5f
                            val usedX = kotlin.math.abs(nx - offset.x) > 0.5f
                            offset = androidx.compose.ui.geometry.Offset(nx, ny)
                            if (usedY || (usedX && kotlin.math.abs(pan.x) > kotlin.math.abs(pan.y)))
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                        // Ett finger utan zoom: inget förbrukas, sidan scrollar som vanligt.
                    } while (event.changes.any { it.pressed })
                    // Nästan ingen zoom (t.ex. ett oavsiktligt nyp): tillbaka till 1×, så att scrollen inte låses.
                    if (scale < 1.08f) { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero }
                }
            }
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        pages.forEach { page ->
            Image(page.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().aspectRatio(page.width.toFloat() / page.height).border(1.dp, c.line))
        }
    }
}

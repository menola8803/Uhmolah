package se.snc.uhmolah.docs

import android.app.Activity
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.snc.uhmolah.storage.CaseStorage

/**
 * DOCX styr: har ett avtal (eller en faktura) sparats om som DOCX – t.ex. ändrat i Word – efter att PDF:en skrevs,
 * görs PDF:en om från DOCX-filen så att båda visar samma sak. Körs när bokningen eller ärendet öppnas.
 */
object DocSync {
    /** Sekunder DOCX måste vara nyare än PDF:en (appen skriver båda nästan samtidigt). */
    private const val MARGIN_S = 10

    /** Returnerar antalet PDF:er som gjordes om. */
    suspend fun syncPdfs(activity: Activity, storage: CaseStorage, files: List<CaseStorage.CaseFile>): Int {
        var n = 0
        for (docx in files.filter { it.name.endsWith(".docx", true) }) {
            val pdf = files.firstOrNull { it.name.equals(docx.name.dropLast(5) + ".pdf", true) } ?: continue
            if (docx.modified <= pdf.modified + MARGIN_S) continue
            runCatching {
                val copy = DocLoader.copy(activity, docx.uri)
                val pages = DocLoader.open(activity, copy) { _, _ -> }
                withContext(Dispatchers.IO) {
                    storage.write(pdf.uri) { out ->
                        val d = PdfDocument()
                        for (i in 0 until pages.count) {
                            val w = pages.widthPt(i).toInt().coerceAtLeast(1); val h = pages.heightPt(i).toInt().coerceAtLeast(1)
                            val page = d.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                            val bmp = pages.render(i, 1654)
                            page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                            d.finishPage(page)
                        }
                        d.writeTo(out); d.close()
                    }
                }
                runCatching { pages.close() }
                n++
            }
        }
        return n
    }
}

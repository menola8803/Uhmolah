package se.snc.uhmolah.contract

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.storage.CaseStorage
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val ext: String) { DOCX("docx"), ODT("odt"), PDF("pdf"), PNG("png"), JPG("jpg"), JPEG("jpeg") }

/** Skapar avtalet i valt format och sparar det i ärendemappen. */
class DocumentExporter(private val context: Context) {

    private val storage = CaseStorage(context)
    private val signSeal = SignatureSealRepository(context)

    fun export(record: CaseRecord, format: ExportFormat, finished: Boolean, company: Company = se.snc.uhmolah.AppSettings(context).company(), demo: Boolean = false): Uri {
        val sections = ContractText.sections(record, company)
        val title = ContractText.title(record)
        val draft = if (finished) "" else "_utkast"
        val name = "Avtal_${record.serial}$draft.${format.ext}"
        val uri = if (demo) storage.createDemoFile("Demo-$name", CaseStorage.mimeFor(format.ext))
            else storage.createFile(record.serial, name, CaseStorage.mimeFor(format.ext))
        val caption = "${company.name} · ${company.ceoName}"
        val signature = signSeal.signatureImage()
        val seal = signSeal.sealImage()
        storage.write(uri) { out ->
            when (format) {
                ExportFormat.DOCX -> DocxWriter().write(out, title, sections, signature, seal, caption)
                ExportFormat.ODT -> writeOdt(out, title, sections, caption)
                ExportFormat.PDF -> writePdf(out, title, sections, signature, seal, caption)
                ExportFormat.PNG -> renderPage(title, sections, signature, seal, caption).compress(Bitmap.CompressFormat.PNG, 100, out)
                ExportFormat.JPG, ExportFormat.JPEG -> renderPage(title, sections, signature, seal, caption).compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }
        return uri
    }

    // A4 i punkter (72 dpi)
    private val pageW = 595
    private val pageH = 842

    private fun draw(canvas: Canvas, scale: Float, title: String, sections: List<ContractText.Section>,
                     signature: DocxWriter.Image?, seal: DocxWriter.Image?, caption: String) {
        canvas.save(); canvas.scale(scale, scale)
        canvas.drawColor(Color.WHITE)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x1B, 0x22, 0x30); textSize = 9.5f }
        val bold = Paint(ink).apply { isFakeBoldText = true; textSize = 11f }
        var y = 50f
        canvas.drawText(title, 40f, y, Paint(bold).apply { textSize = 15f }); y += 24f
        for (s in sections) {
            canvas.drawText(s.title, 40f, y, bold); y += 15f
            for (line in s.body) for (part in wrap(line, ink, pageW - 80f)) { canvas.drawText(part, 40f, y, ink); y += 12.5f }
            y += 6f
        }
        y += 10f
        signature?.let {
            val bmp = BitmapFactory.decodeByteArray(it.png, 0, it.png.size)
            canvas.drawBitmap(bmp, null, RectF(40f, y, 40f + it.widthPx * 0.75f, y + it.heightPx * 0.75f), null)
        }
        seal?.let {
            val bmp = BitmapFactory.decodeByteArray(it.png, 0, it.png.size)
            val s = it.widthPx * 0.75f
            canvas.drawBitmap(bmp, null, RectF(110f, y - 15f, 110f + s, y - 15f + s), null)
        }
        y += 70f
        canvas.drawLine(40f, y, 260f, y, ink); y += 12f
        canvas.drawText(caption, 40f, y, ink)
        canvas.restore()
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val out = mutableListOf<String>(); var line = ""
        for (word in text.split(" ")) {
            val cand = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(cand) > maxWidth && line.isNotEmpty()) { out += line; line = word } else line = cand
        }
        if (line.isNotEmpty()) out += line
        return out
    }

    private fun writePdf(out: OutputStream, title: String, sections: List<ContractText.Section>,
                         signature: DocxWriter.Image?, seal: DocxWriter.Image?, caption: String) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        draw(page.canvas, 1f, title, sections, signature, seal, caption)
        doc.finishPage(page); doc.writeTo(out); doc.close()
    }

    private fun renderPage(title: String, sections: List<ContractText.Section>,
                           signature: DocxWriter.Image?, seal: DocxWriter.Image?, caption: String): Bitmap {
        val scale = 2f
        val bmp = Bitmap.createBitmap((pageW * scale).toInt(), (pageH * scale).toInt(), Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp), scale, title, sections, signature, seal, caption)
        return bmp
    }

    /** Minimal OpenDocument-text. "mimetype" måste ligga först och okomprimerad. */
    private fun writeOdt(out: OutputStream, title: String, sections: List<ContractText.Section>, caption: String) {
        fun esc(s: String) = DocxWriter.esc(s)
        val body = buildString {
            append("<text:h text:outline-level=\"1\">${esc(title)}</text:h>")
            sections.forEach { s ->
                append("<text:h text:outline-level=\"2\">${esc(s.title)}</text:h>")
                s.body.forEach { append("<text:p>${esc(it)}</text:p>") }
            }
            append("<text:p>______________________________</text:p><text:p>${esc(caption)}</text:p>")
        }
        val content = """<?xml version="1.0" encoding="UTF-8"?><office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" office:version="1.2"><office:body><office:text>$body</office:text></office:body></office:document-content>"""
        val manifest = """<?xml version="1.0" encoding="UTF-8"?><manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.2"><manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.text"/><manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/></manifest:manifest>"""
        ZipOutputStream(out).use { zip ->
            val mime = "application/vnd.oasis.opendocument.text".toByteArray()
            zip.putNextEntry(ZipEntry("mimetype").apply {
                method = ZipEntry.STORED; size = mime.size.toLong(); compressedSize = mime.size.toLong()
                crc = CRC32().apply { update(mime) }.value
            })
            zip.write(mime); zip.closeEntry()
            zip.putNextEntry(ZipEntry("content.xml")); zip.write(content.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("META-INF/manifest.xml")); zip.write(manifest.toByteArray()); zip.closeEntry()
        }
    }
}

/** Delning via Androids egen delningsmeny (kontakter, WhatsApp, e-post, Snabbdelning m.fl.) med förhandsvisning. */
object Sharer {
    fun share(context: Context, uris: List<Uri>, mime: String, title: String) {
        val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
            else Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)) }
        send.type = mime
        send.putExtra(Intent.EXTRA_SUBJECT, title)
        send.putExtra(Intent.EXTRA_TITLE, title)
        // ClipData gör att delningsmenyn visar en förhandsvisning och får läsrätt till filerna.
        send.clipData = android.content.ClipData.newUri(context.contentResolver, title, uris[0]).apply {
            uris.drop(1).forEach { addItem(android.content.ClipData.Item(it)) }
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
    }
}

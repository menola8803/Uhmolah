package se.snc.uhmolah.docs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import se.snc.uhmolah.contract.Company
import se.snc.uhmolah.contract.ExportFormat
import se.snc.uhmolah.contract.SignatureSealRepository
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.storage.CaseStorage
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Bränner in de placerade fälten, signaturen och sigillet i dokumentets sidor och sparar i
 * ärendemappen (Download/Uhmolah/<serienummer>/) i valt format, och alltid även som PDF och DOCX.
 */
class DocExporter(private val context: Context) {

    private val storage = CaseStorage(context)
    private val signSeal = SignatureSealRepository(context)

    fun export(
        pages: Pages, items: List<Placed>, record: CaseRecord, company: Company,
        baseName: String, format: ExportFormat, finished: Boolean,
    ): List<Uri> {
        val rendered = (0 until pages.count).map { i -> renderPage(pages, i, items.filter { it.page == i }, record, company) }
        val draft = if (finished) "" else "_utkast"
        val name = "${baseName}_${record.serial}$draft"
        // Valt format först; PDF och DOCX sparas och delas alltid också.
        val chosen = make(format, rendered, pages, record, name)
        val extra = listOf(ExportFormat.PDF, ExportFormat.DOCX).filter { it != format }
            .flatMap { runCatching { make(it, rendered, pages, record, name) }.getOrDefault(emptyList()) }
        // Delas: valt format plus PDF och DOCX
        return chosen + extra
    }

    private fun make(format: ExportFormat, rendered: List<Bitmap>, pages: Pages, record: CaseRecord, name: String): List<Uri> {
        val mime = CaseStorage.mimeFor(format.ext)
        fun one(fileName: String, block: (OutputStream) -> Unit): Uri =
            (storage.find(record.serial, fileName) ?: storage.createFile(record.serial, fileName, mime)).also { storage.write(it, block) }

        return when (format) {
            ExportFormat.PDF -> listOf(one("$name.pdf") { out ->
                val doc = PdfDocument()
                rendered.forEachIndexed { i, bmp ->
                    val w = pages.widthPt(i).toInt(); val h = pages.heightPt(i).toInt()
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                    page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                    doc.finishPage(page)
                }
                doc.writeTo(out); doc.close()
            })
            ExportFormat.PNG, ExportFormat.JPG, ExportFormat.JPEG -> rendered.mapIndexed { i, bmp ->
                val suffix = if (rendered.size > 1) "_s${i + 1}" else ""
                one("$name$suffix.${format.ext}") { out ->
                    if (format == ExportFormat.PNG) bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    else bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            }
            ExportFormat.DOCX -> listOf(one("$name.docx") { out -> writeDocx(out, rendered, pages) })
            ExportFormat.ODT -> listOf(one("$name.odt") { out -> writeOdt(out, rendered, pages) })
        }
    }

    /** En sida med fälten inritade, ca 200 dpi för A4. */
    fun renderPage(pages: Pages, i: Int, items: List<Placed>, record: CaseRecord, company: Company, widthPx: Int = 1654): Bitmap {
        val src = pages.render(i, widthPx)
        val bmp = if (src.isMutable) src else src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(bmp)
        val W = bmp.width.toFloat(); val H = bmp.height.toFloat()
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x1B, 0x22, 0x30); textSize = W * 0.018f }
        val sig = signSeal.signatureBitmap()
        val seal = signSeal.sealImage().let { BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }
        for (p in items) {
            val w = p.w * W
            when (p.kind) {
                FieldKind.SIGNATURE -> sig?.let { b ->
                    val h = w * b.height / b.width
                    c.drawBitmap(b, null, RectF(p.x * W - w / 2, p.y * H - h / 2, p.x * W + w / 2, p.y * H + h / 2), Paint(Paint.FILTER_BITMAP_FLAG))
                }
                FieldKind.SEAL -> c.drawBitmap(seal, null, RectF(p.x * W - w / 2, p.y * H - w / 2, p.x * W + w / 2, p.y * H + w / 2), Paint(Paint.FILTER_BITMAP_FLAG))
                else -> {
                    val value = p.kind.value(record, company)
                    var size = W * 0.018f
                    text.textSize = size
                    while (text.measureText(value) > w && size > W * 0.009f) { size *= 0.92f; text.textSize = size }
                    c.drawText(value, p.x * W - text.measureText(value) / 2, p.y * H + size / 3, text)
                }
            }
        }
        return bmp
    }

    private fun jpeg(b: Bitmap) = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()

    /** Word-fil där varje sida är en bild (som i Sign när PDF blir Word). */
    private fun writeDocx(out: OutputStream, rendered: List<Bitmap>, pages: Pages) {
        val emuPerPt = 12700L
        val body = StringBuilder()
        rendered.forEachIndexed { i, _ ->
            val cx = (pages.widthPt(i) * 0.86f * emuPerPt).toLong()
            val cy = (pages.heightPt(i) * 0.86f * emuPerPt).toLong()
            body.append("""<w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="${i + 1}" name="Sida ${i + 1}"/>""")
            body.append("""<a:graphic><a:graphicData uri="$PIC"><pic:pic><pic:nvPicPr><pic:cNvPr id="${i + 1}" name="p${i + 1}.jpg"/><pic:cNvPicPr/></pic:nvPicPr>""")
            body.append("""<pic:blipFill><a:blip r:embed="rIdP${i + 1}"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""")
            body.append("""<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r>""")
            if (i < rendered.lastIndex) body.append("""<w:r><w:br w:type="page"/></w:r>""")
            body.append("</w:p>")
        }
        val doc = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="$PIC"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="567" w:right="567" w:bottom="567" w:left="567" w:header="0" w:footer="0" w:gutter="0"/></w:sectPr></w:body></w:document>"""
        val rels = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        rendered.indices.forEach { rels.append("""<Relationship Id="rIdP${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/p${it + 1}.jpg"/>""") }
        rels.append("</Relationships>")
        ZipOutputStream(out).use { z ->
            fun put(n: String, b: ByteArray) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="jpg" ContentType="image/jpeg"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""".toByteArray())
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""".toByteArray())
            put("word/document.xml", doc.toByteArray())
            put("word/_rels/document.xml.rels", rels.toString().toByteArray())
            rendered.forEachIndexed { i, b -> put("word/media/p${i + 1}.jpg", jpeg(b)) }
        }
    }

    /** OpenDocument-fil där varje sida är en bild. */
    private fun writeOdt(out: OutputStream, rendered: List<Bitmap>, pages: Pages) {
        val body = StringBuilder()
        rendered.forEachIndexed { i, _ ->
            val w = pages.widthPt(i) * 0.86f; val h = pages.heightPt(i) * 0.86f
            body.append("""<text:p text:style-name="${if (i > 0) "Brk" else "Std"}"><draw:frame text:anchor-type="as-char" svg:width="${w}pt" svg:height="${h}pt"><draw:image xlink:href="Pictures/p${i + 1}.jpg" xlink:type="simple" xlink:show="embed" xlink:actuate="onLoad"/></draw:frame></text:p>""")
        }
        val content = """<?xml version="1.0" encoding="UTF-8"?><office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" xmlns:draw="urn:oasis:names:tc:opendocument:xmlns:drawing:1.0" xmlns:svg="urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0" xmlns:xlink="http://www.w3.org/1999/xlink" xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0" xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0" office:version="1.2"><office:automatic-styles><style:style style:name="Std" style:family="paragraph"/><style:style style:name="Brk" style:family="paragraph"><style:paragraph-properties fo:break-before="page"/></style:style></office:automatic-styles><office:body><office:text>$body</office:text></office:body></office:document-content>"""
        val manifest = StringBuilder("""<?xml version="1.0" encoding="UTF-8"?><manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.2"><manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.text"/><manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>""")
        rendered.indices.forEach { manifest.append("""<manifest:file-entry manifest:full-path="Pictures/p${it + 1}.jpg" manifest:media-type="image/jpeg"/>""") }
        manifest.append("</manifest:manifest>")
        ZipOutputStream(out).use { z ->
            val mime = "application/vnd.oasis.opendocument.text".toByteArray()
            z.putNextEntry(ZipEntry("mimetype").apply {
                method = ZipEntry.STORED; size = mime.size.toLong(); compressedSize = mime.size.toLong()
                crc = CRC32().apply { update(mime) }.value
            }); z.write(mime); z.closeEntry()
            fun put(n: String, b: ByteArray) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
            put("content.xml", content.toByteArray())
            put("META-INF/manifest.xml", manifest.toString().toByteArray())
            rendered.forEachIndexed { i, b -> put("Pictures/p${i + 1}.jpg", jpeg(b)) }
        }
    }

    private companion object {
        const val PIC = "http://schemas.openxmlformats.org/drawingml/2006/picture"
    }
}

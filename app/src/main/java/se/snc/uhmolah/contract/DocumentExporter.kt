package se.snc.uhmolah.contract

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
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
        val lang = se.snc.uhmolah.AppSettings(context).language
        val doc = ContractText.build(record, company, lang, if (demo) emptyList() else storage.mediaInfo(record.serial))
        val draft = if (finished) "" else if (lang == "en") "_draft" else "_utkast"
        val base = if (lang == "en") "Agreement" else "Avtal"
        val name = "${base}_${record.serial}$draft.${format.ext}"
        val uri = if (demo) storage.createDemoFile("Demo-$name", CaseStorage.mimeFor(format.ext))
            else storage.createFile(record.serial, name, CaseStorage.mimeFor(format.ext))
        val settings = signSeal.load()
        val signature = signSeal.signatureImage()
        val seal = signSeal.sealImage(settings)
        storage.write(uri) { out ->
            when (format) {
                ExportFormat.DOCX -> DocxWriter().write(out, doc, signature, seal, settings.sealOverSignature)
                ExportFormat.ODT -> writeOdt(out, doc)
                ExportFormat.PDF -> writePdf(out, layout(doc, signature, seal, settings.sealOverSignature))
                ExportFormat.PNG -> renderAll(layout(doc, signature, seal, settings.sealOverSignature)).compress(Bitmap.CompressFormat.PNG, 100, out)
                ExportFormat.JPG, ExportFormat.JPEG -> renderAll(layout(doc, signature, seal, settings.sealOverSignature)).compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }
        return uri
    }

    private fun bmp(img: DocxWriter.Image?) = img?.let { BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }

    private fun layout(doc: ContractText.Doc, signature: DocxWriter.Image?, seal: DocxWriter.Image?, sealOver: Boolean) =
        ContractLayout(doc, bmp(signature), bmp(seal), sealOver)

    // A4 i punkter (72 dpi)
    private val pageW = 595
    private val pageH = 842

    private fun writePdf(out: OutputStream, layout: ContractLayout) {
        val pdf = PdfDocument()
        for (i in 0 until layout.pageCount) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create())
            layout.draw(page.canvas, i)
            pdf.finishPage(page)
        }
        pdf.writeTo(out); pdf.close()
    }

    /** Alla sidor under varandra i en bild (2× upplösning, 12 pt grå mellanrum). */
    private fun renderAll(layout: ContractLayout): Bitmap {
        val scale = 2f; val gap = 12
        val n = layout.pageCount
        val bmp = Bitmap.createBitmap((pageW * scale).toInt(), ((pageH * n + gap * (n - 1)) * scale).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(0xDD, 0xE1, 0xE6))
        for (i in 0 until n) {
            c.save(); c.scale(scale, scale); c.translate(0f, (i * (pageH + gap)).toFloat())
            layout.draw(c, i)
            c.restore()
        }
        return bmp
    }

    /** OpenDocument-text med samma struktur. "mimetype" måste ligga först och okomprimerad. */
    private fun writeOdt(out: OutputStream, doc: ContractText.Doc) {
        fun esc(s: String) = DocxWriter.esc(s).replace("\n", "<text:line-break/>")
        fun spans(sp: List<Span>) = sp.joinToString("") { if (it.bold) "<text:span text:style-name=\"B\">${esc(it.text)}</text:span>" else esc(it.text) }
        val body = buildString {
            for (b in doc.blocks) when (b) {
                is Block.Title -> {
                    append("<text:p text:style-name=\"Co\">${esc(b.company)}</text:p>")
                    append("<text:h text:style-name=\"T\" text:outline-level=\"1\">${esc(b.title)}</text:h>")
                    append("<text:p text:style-name=\"Sub\">${esc(b.subtitle)}</text:p>")
                }
                is Block.Para -> append("<text:p text:style-name=\"P\">${spans(b.spans)}</text:p>")
                is Block.Heading -> append("<text:h text:style-name=\"H\" text:outline-level=\"2\"><text:span text:style-name=\"N\">${esc(b.num)}</text:span> ${esc(b.text)}</text:h>")
                is Block.Clause -> append("<text:p text:style-name=\"Cl\">${esc(b.num)}<text:tab/>${spans(b.spans)}</text:p>")
                is Block.Bullets -> b.items.forEach { append("<text:p text:style-name=\"Bu\"><text:span text:style-name=\"N\">■</text:span><text:tab/>${esc(it)}</text:p>") }
                is Block.Table -> {
                    append("<table:table table:style-name=\"Tb\">")
                    b.weights.forEachIndexed { i, _ -> append("<table:table-column table:style-name=\"Tc$i${b.weights.size}${(b.weights[0]*100).toInt()}\"/>") }
                    append("<table:table-header-rows><table:table-row>")
                    b.header.forEach { append("<table:table-cell table:style-name=\"Hd\" office:value-type=\"string\"><text:p text:style-name=\"HdP\">${esc(it)}</text:p></table:table-cell>") }
                    append("</table:table-row></table:table-header-rows>")
                    b.rows.forEach { row ->
                        append("<table:table-row>")
                        row.forEachIndexed { i, v -> append("<table:table-cell table:style-name=\"${if (i == 0) "C0" else "C1"}\" office:value-type=\"string\"><text:p text:style-name=\"${if (i == 0) "CP0" else "CP1"}\">${esc(v)}</text:p></table:table-cell>") }
                        append("</table:table-row>")
                    }
                    append("</table:table><text:p/>")
                }
                is Block.PlaceDate -> {
                    append("<text:p text:style-name=\"P\"><text:span text:style-name=\"BN\">${esc(b.placeLabel)}</text:span> ${esc(b.place.ifBlank { "______________________________" })}</text:p>")
                    append("<text:p text:style-name=\"P\"><text:span text:style-name=\"BN\">${esc(b.dateLabel)}</text:span> ${esc(b.date)}</text:p>")
                }
                is Block.Signatures -> {
                    append("<text:p text:style-name=\"P\"><text:span text:style-name=\"BN\">${esc(b.companyTitle)}</text:span></text:p>")
                    append("<text:p>______________________________</text:p><text:p text:style-name=\"Mu\">${esc(b.signatureLabel)}</text:p>")
                    append("<text:p text:style-name=\"Mu\">${esc(b.ceoLine)}</text:p><text:p text:style-name=\"Mu\">${esc(b.regLine)}</text:p><text:p/>")
                    append("<text:p text:style-name=\"P\"><text:span text:style-name=\"BN\">${esc(b.counterpartyTitle)}</text:span></text:p>")
                    append("<text:p>______________________________</text:p><text:p text:style-name=\"Mu\">${esc(b.signatureLabel)}</text:p>")
                    append("<text:p>______________________________</text:p><text:p text:style-name=\"Mu\">${esc(b.nameLabel)}   ${esc(b.titleLabel)}</text:p>")
                }
            }
        }
        val cols = doc.blocks.filterIsInstance<Block.Table>().flatMap { t -> t.weights.mapIndexed { i, w -> "Tc$i${t.weights.size}${(t.weights[0]*100).toInt()}" to w } }.distinctBy { it.first }
            .joinToString("") { (n, w) -> "<style:style style:name=\"$n\" style:family=\"table-column\"><style:table-column-properties style:column-width=\"${"%.2f".format(java.util.Locale.ROOT, w * 17.0)}cm\"/></style:style>" }
        val styles = """<office:automatic-styles>
<style:style style:name="Co" style:family="paragraph"><style:text-properties fo:font-size="9pt" fo:font-weight="bold" fo:color="#2E75B6" fo:letter-spacing="0.08cm"/></style:style>
<style:style style:name="T" style:family="paragraph"><style:text-properties fo:font-size="22pt" fo:font-weight="bold" fo:color="#1F3A5F"/></style:style>
<style:style style:name="Sub" style:family="paragraph"><style:paragraph-properties fo:margin-bottom="0.5cm" fo:border-bottom="1.5pt solid #1F3A5F" fo:padding-bottom="0.2cm"/><style:text-properties fo:font-size="11pt" fo:font-style="italic" fo:color="#666666"/></style:style>
<style:style style:name="P" style:family="paragraph"><style:paragraph-properties fo:margin-bottom="0.2cm"/><style:text-properties fo:font-size="10.5pt"/></style:style>
<style:style style:name="H" style:family="paragraph"><style:paragraph-properties fo:margin-top="0.45cm" fo:margin-bottom="0.2cm" fo:border-bottom="0.6pt solid #2E75B6" fo:padding-bottom="0.08cm" fo:keep-with-next="always"/><style:text-properties fo:font-size="12.5pt" fo:font-weight="bold" fo:color="#1F3A5F"/></style:style>
<style:style style:name="Cl" style:family="paragraph"><style:paragraph-properties fo:margin-left="1.1cm" fo:text-indent="-1.1cm" fo:margin-bottom="0.15cm"><style:tab-stops><style:tab-stop style:position="0cm"/></style:tab-stops></style:paragraph-properties><style:text-properties fo:font-size="10.5pt"/></style:style>
<style:style style:name="Bu" style:family="paragraph"><style:paragraph-properties fo:margin-left="1.75cm" fo:text-indent="-0.6cm" fo:margin-bottom="0.08cm"/><style:text-properties fo:font-size="10.5pt"/></style:style>
<style:style style:name="Mu" style:family="paragraph"><style:text-properties fo:font-size="9.5pt" fo:color="#666666"/></style:style>
<style:style style:name="B" style:family="text"><style:text-properties fo:font-weight="bold"/></style:style>
<style:style style:name="BN" style:family="text"><style:text-properties fo:font-weight="bold" fo:color="#1F3A5F"/></style:style>
<style:style style:name="N" style:family="text"><style:text-properties fo:font-weight="bold" fo:color="#2E75B6"/></style:style>
<style:style style:name="Tb" style:family="table"><style:table-properties style:width="17cm" table:align="left"/></style:style>$cols
<style:style style:name="Hd" style:family="table-cell"><style:table-cell-properties fo:background-color="#1F3A5F" fo:padding="0.15cm" fo:border="0.5pt solid #C9CED6"/></style:style>
<style:style style:name="C0" style:family="table-cell"><style:table-cell-properties fo:background-color="#EAF0F8" fo:padding="0.15cm" fo:border="0.5pt solid #C9CED6"/></style:style>
<style:style style:name="C1" style:family="table-cell"><style:table-cell-properties fo:padding="0.15cm" fo:border="0.5pt solid #C9CED6"/></style:style>
<style:style style:name="HdP" style:family="paragraph"><style:text-properties fo:font-size="10pt" fo:font-weight="bold" fo:color="#FFFFFF"/></style:style>
<style:style style:name="CP0" style:family="paragraph"><style:text-properties fo:font-size="10pt" fo:font-weight="bold"/></style:style>
<style:style style:name="CP1" style:family="paragraph"><style:text-properties fo:font-size="10pt"/></style:style>
</office:automatic-styles>"""
        val ns = "xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\" xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\" xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\" xmlns:style=\"urn:oasis:names:tc:opendocument:xmlns:style:1.0\" xmlns:fo=\"urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0\""
        val content = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><office:document-content $ns office:version=\"1.2\">$styles<office:body><office:text>$body</office:text></office:body></office:document-content>"
        val pageStyles = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><office:document-styles $ns office:version=\"1.2\"><office:automatic-styles><style:page-layout style:name=\"pm\"><style:page-layout-properties fo:page-width=\"21cm\" fo:page-height=\"29.7cm\" fo:margin-top=\"1.2cm\" fo:margin-bottom=\"1.2cm\" fo:margin-left=\"2cm\" fo:margin-right=\"2cm\"/><style:header-style><style:header-footer-properties fo:margin-bottom=\"0.6cm\"/></style:header-style><style:footer-style><style:header-footer-properties fo:margin-top=\"0.5cm\"/></style:footer-style></style:page-layout></office:automatic-styles>" +
            "<office:master-styles><style:master-page style:name=\"Standard\" style:page-layout-name=\"pm\"><style:header><text:p>SNC Scandinavian Nexum Consulting AB  |  ${esc(doc.headerRight)}</text:p></style:header>" +
            "<style:footer><text:p>${esc(doc.footer)}  |  ${esc(doc.pageWord)} <text:page-number text:select-page=\"current\">1</text:page-number> ${esc(doc.ofWord)} <text:page-count>1</text:page-count></text:p></style:footer></style:master-page></office:master-styles></office:document-styles>"
        val manifest = """<?xml version="1.0" encoding="UTF-8"?><manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.2"><manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.text"/><manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/><manifest:file-entry manifest:full-path="styles.xml" manifest:media-type="text/xml"/></manifest:manifest>"""
        ZipOutputStream(out).use { zip ->
            val mime = "application/vnd.oasis.opendocument.text".toByteArray()
            zip.putNextEntry(ZipEntry("mimetype").apply {
                method = ZipEntry.STORED; size = mime.size.toLong(); compressedSize = mime.size.toLong()
                crc = CRC32().apply { update(mime) }.value
            })
            zip.write(mime); zip.closeEntry()
            zip.putNextEntry(ZipEntry("content.xml")); zip.write(content.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("styles.xml")); zip.write(pageStyles.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("META-INF/manifest.xml")); zip.write(manifest.toByteArray()); zip.closeEntry()
        }
    }
}

/** Hela ärendemappen: alla filer delas på en gång (WhatsApp, Thunderbird/K-9, Gmail, Snabbdelning, Filer …). */
object CaseSharer {
    fun shareCase(context: Context, serial: se.snc.uhmolah.domain.SerialNumber): Int {
        val files = CaseStorage(context).listCaseFiles(serial)
        if (files.isEmpty()) return 0
        val mimes = files.map { it.mime }.distinct()
        val mime = when {
            mimes.size == 1 -> mimes[0]
            mimes.all { it.startsWith("audio/") } -> "audio/*"
            mimes.all { it.startsWith("image/") } -> "image/*"
            else -> "*/*"
        }
        Sharer.share(context, files.map { it.uri }, mime, serial.toString())
        return files.size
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

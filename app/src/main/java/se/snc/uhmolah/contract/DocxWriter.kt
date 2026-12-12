package se.snc.uhmolah.contract

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Skriver en .docx utan externa bibliotek.
 * Ett dokument har högst EN signatur och ETT sigill. Sigillet läggs fritt ovanpå signaturen
 * (genomskinligheten finns redan i sigillets PNG, se SealRenderer).
 */
class DocxWriter {

    data class Image(val png: ByteArray, val widthPx: Int, val heightPx: Int)

    fun write(
        out: OutputStream,
        title: String,
        sections: List<ContractText.Section>,
        signature: Image?,
        seal: Image?,
        signatureCaption: String,
    ) {
        ZipOutputStream(out).use { zip ->
            zip.put("[Content_Types].xml", CONTENT_TYPES)
            zip.put("_rels/.rels", ROOT_RELS)
            zip.put("word/_rels/document.xml.rels", documentRels(signature != null, seal != null))
            zip.put("word/document.xml", document(title, sections, signature, seal, signatureCaption))
            signature?.let { zip.putBytes("word/media/signature.png", it.png) }
            seal?.let { zip.putBytes("word/media/seal.png", it.png) }
        }
    }

    private fun document(
        title: String,
        sections: List<ContractText.Section>,
        signature: Image?,
        seal: Image?,
        caption: String,
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:document xmlns:w="$W" xmlns:r="$R" xmlns:wp="$WP" xmlns:a="$A" xmlns:pic="$PIC"><w:body>""")
        append(paragraph(title, bold = true, size = 32))
        sections.forEach { s ->
            append(paragraph(s.title, bold = true, size = 24))
            s.body.forEach { append(paragraph(it)) }
        }
        // Signaturrad: signaturen inline, sigillet förankrat ovanpå.
        append("<w:p>")
        if (seal != null) append(run(anchor(seal, "rIdSeal", 2, offsetXpx = 90, offsetYpx = -20)))
        if (signature != null) append(run(inline(signature, "rIdSig", 1)))
        append("</w:p>")
        append(paragraph("______________________________"))
        append(paragraph(caption))
        append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="0" w:footer="0" w:gutter="0"/></w:sectPr>""")
        append("</w:body></w:document>")
    }

    private fun paragraph(text: String, bold: Boolean = false, size: Int = 22): String {
        val rpr = buildString {
            append("<w:rPr>")
            if (bold) append("<w:b/>")
            append("""<w:sz w:val="$size"/></w:rPr>""")
        }
        return """<w:p><w:r>$rpr<w:t xml:space="preserve">${esc(text)}</w:t></w:r></w:p>"""
    }

    private fun run(drawing: String) = "<w:r><w:drawing>$drawing</w:drawing></w:r>"

    private fun graphic(img: Image, relId: String, id: Int, name: String): String {
        val cx = img.widthPx * EMU; val cy = img.heightPx * EMU
        return """<a:graphic><a:graphicData uri="$PIC"><pic:pic><pic:nvPicPr><pic:cNvPr id="$id" name="$name"/><pic:cNvPicPr/></pic:nvPicPr>""" +
            """<pic:blipFill><a:blip r:embed="$relId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
            """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic>"""
    }

    private fun inline(img: Image, relId: String, id: Int): String {
        val cx = img.widthPx * EMU; val cy = img.heightPx * EMU
        return """<wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="$id" name="Signatur"/>""" +
            graphic(img, relId, id, "signature.png") + "</wp:inline>"
    }

    private fun anchor(img: Image, relId: String, id: Int, offsetXpx: Int, offsetYpx: Int): String {
        val cx = img.widthPx * EMU; val cy = img.heightPx * EMU
        return """<wp:anchor distT="0" distB="0" distL="0" distR="0" simplePos="0" relativeHeight="251659264" behindDoc="0" locked="0" layoutInCell="1" allowOverlap="1">""" +
            """<wp:simplePos x="0" y="0"/>""" +
            """<wp:positionH relativeFrom="column"><wp:posOffset>${offsetXpx * EMU}</wp:posOffset></wp:positionH>""" +
            """<wp:positionV relativeFrom="paragraph"><wp:posOffset>${offsetYpx * EMU}</wp:posOffset></wp:positionV>""" +
            """<wp:extent cx="$cx" cy="$cy"/><wp:effectExtent l="0" t="0" r="0" b="0"/><wp:wrapNone/><wp:docPr id="$id" name="Sigill"/><wp:cNvGraphicFramePr/>""" +
            graphic(img, relId, id, "seal.png") + "</wp:anchor>"
    }

    private fun documentRels(sig: Boolean, seal: Boolean) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        if (sig) append("""<Relationship Id="rIdSig" Type="$IMG_REL" Target="media/signature.png"/>""")
        if (seal) append("""<Relationship Id="rIdSeal" Type="$IMG_REL" Target="media/seal.png"/>""")
        append("</Relationships>")
    }

    private fun ZipOutputStream.put(name: String, text: String) = putBytes(name, text.toByteArray(Charsets.UTF_8))
    private fun ZipOutputStream.putBytes(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name)); write(bytes); closeEntry()
    }

    companion object {
        private const val EMU = 9525L // 1 px vid 96 dpi
        private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
        private const val A = "http://schemas.openxmlformats.org/drawingml/2006/main"
        private const val PIC = "http://schemas.openxmlformats.org/drawingml/2006/picture"
        private const val IMG_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"

        private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>"""
        private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""

        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    }
}

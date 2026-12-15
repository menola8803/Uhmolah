package se.snc.uhmolah.contract

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Skriver avtalet som .docx utan externa bibliotek, i samma stil som SNC:s dokument:
 * sidhuvud och sidfot ("Sida x av y"), marinblå rubriker med blå nummer, tabeller med marinblå
 * rubrikrad och ljusblå första kolumn. Ett dokument har högst EN signatur och ETT sigill.
 */
class DocxWriter {

    data class Image(val png: ByteArray, val widthPx: Int, val heightPx: Int)

    fun write(out: OutputStream, doc: ContractText.Doc, signature: Image?, seal: Image?, sealOverSignature: Boolean = true) {
        ZipOutputStream(out).use { zip ->
            zip.put("[Content_Types].xml", CONTENT_TYPES)
            zip.put("_rels/.rels", ROOT_RELS)
            zip.put("word/_rels/document.xml.rels", documentRels(signature != null, seal != null))
            zip.put("word/styles.xml", STYLES)
            zip.put("word/header1.xml", header(doc))
            zip.put("word/footer1.xml", footer(doc))
            zip.put("word/document.xml", document(doc, signature, seal, sealOverSignature))
            signature?.let { zip.putBytes("word/media/signature.png", it.png) }
            seal?.let { zip.putBytes("word/media/seal.png", it.png) }
        }
    }

    // ---------- byggstenar ----------

    private fun rpr(size: Int = 21, color: String? = null, bold: Boolean = false, italic: Boolean = false, spacing: Int = 0) = buildString {
        append("<w:rPr>")
        if (bold) append("<w:b/>")
        if (italic) append("<w:i/>")
        if (color != null) append("""<w:color w:val="$color"/>""")
        if (spacing != 0) append("""<w:spacing w:val="$spacing"/>""")
        append("""<w:sz w:val="$size"/><w:szCs w:val="$size"/></w:rPr>""")
    }

    private fun r(text: String, size: Int = 21, color: String? = null, bold: Boolean = false, italic: Boolean = false, spacing: Int = 0): String {
        val parts = text.split("\n")
        return parts.mapIndexed { i, s ->
            (if (i > 0) "<w:r><w:br/></w:r>" else "") +
                """<w:r>${rpr(size, color, bold, italic, spacing)}<w:t xml:space="preserve">${esc(s)}</w:t></w:r>"""
        }.joinToString("")
    }

    private fun p(runs: String, after: Int = 120, before: Int = 0, indLeft: Int = 0, hanging: Int = 0, keepNext: Boolean = false, border: String = "") =
        """<w:p><w:pPr>${if (keepNext) "<w:keepNext/>" else ""}$border<w:spacing w:before="$before" w:after="$after" w:line="276" w:lineRule="auto"/>""" +
            (if (indLeft > 0) """<w:ind w:left="$indLeft" w:hanging="$hanging"/>""" else "") +
            """</w:pPr>$runs</w:p>"""

    private fun spans(sp: List<Span>, size: Int = 21) = sp.joinToString("") { r(it.text, size, INK, it.bold) }

    private fun table(t: Block.Table): String {
        val total = 9638
        val widths = t.weights.map { (it * total).toInt() }
        fun cell(text: String, w: Int, fill: String, color: String, bold: Boolean) =
            """<w:tc><w:tcPr><w:tcW w:w="$w" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$fill"/>""" +
                """<w:tcMar><w:top w:w="90" w:type="dxa"/><w:left w:w="120" w:type="dxa"/><w:bottom w:w="90" w:type="dxa"/><w:right w:w="120" w:type="dxa"/></w:tcMar></w:tcPr>""" +
                text.split("\n").joinToString("") { p(r(it, 20, color, bold), after = 0) } + "</w:tc>"
        val border = """<w:tblBorders>""" + listOf("top", "left", "bottom", "right", "insideH", "insideV")
            .joinToString("") { """<w:$it w:val="single" w:sz="4" w:space="0" w:color="C9CED6"/>""" } + "</w:tblBorders>"
        return buildString {
            append("""<w:tbl><w:tblPr><w:tblW w:w="$total" w:type="dxa"/>$border<w:tblLayout w:type="fixed"/></w:tblPr><w:tblGrid>""")
            widths.forEach { append("""<w:gridCol w:w="$it"/>""") }
            append("</w:tblGrid>")
            append("<w:tr><w:trPr><w:tblHeader/><w:cantSplit/></w:trPr>")
            t.header.forEachIndexed { i, h -> append(cell(h, widths[i], NAVY, "FFFFFF", true)) }
            append("</w:tr>")
            t.rows.forEach { row ->
                append("<w:tr><w:trPr><w:cantSplit/></w:trPr>")
                row.forEachIndexed { i, v -> append(cell(v, widths[i], if (i == 0) LIGHT else "FFFFFF", INK, i == 0)) }
                append("</w:tr>")
            }
            append("</w:tbl>")
            append(p("", after = 120))
        }
    }

    private fun signatures(s: Block.Signatures, signature: Image?, seal: Image?, sealOver: Boolean): String {
        val half = 4819
        val noBorders = """<w:tblBorders>""" + listOf("top", "left", "bottom", "right", "insideH", "insideV")
            .joinToString("") { """<w:$it w:val="nil"/>""" } + "</w:tblBorders>"
        val line = """<w:pBdr><w:bottom w:val="single" w:sz="6" w:space="1" w:color="1A1A1A"/></w:pBdr>"""
        fun col(content: String) = """<w:tc><w:tcPr><w:tcW w:w="$half" w:type="dxa"/></w:tcPr>$content</w:tc>"""
        val drawings = buildString {
            if (seal != null) append(run(anchor(seal, "rIdSeal", 2, offsetXpx = if (sealOver) 90 else 200, offsetYpx = -30)))
            if (signature != null) append(run(inline(signature, "rIdSig", 1)))
        }
        val left = p(r(s.companyTitle, 22, NAVY, true), after = 200) +
            p(drawings.ifEmpty { r(" ") }, after = 0, border = line) +
            p(r(s.signatureLabel, 18, GREY), after = 360) +
            p(r(" "), after = 0, border = line) +
            p(r(s.ceoLine, 19, GREY, true), after = 0) +
            p(r(s.regLine, 17, GREY), after = 0)
        val right = p(r(" "), after = 0)
        return """<w:tbl><w:tblPr><w:tblW w:w="9638" w:type="dxa"/>$noBorders<w:tblLayout w:type="fixed"/></w:tblPr>""" +
            """<w:tblGrid><w:gridCol w:w="$half"/><w:gridCol w:w="$half"/></w:tblGrid><w:tr><w:trPr><w:cantSplit/></w:trPr>""" +
            col(left) + col(right) + "</w:tr></w:tbl>"
    }

    private fun document(doc: ContractText.Doc, signature: Image?, seal: Image?, sealOver: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:document xmlns:w="$W" xmlns:r="$R" xmlns:wp="$WP" xmlns:a="$A" xmlns:pic="$PIC"><w:body>""")
        for (b in doc.blocks) when (b) {
            is Block.Title -> {
                append(p(r(b.company, 18, BLUE, true, spacing = 60), after = 80))
                append(p(r(b.title, 44, NAVY, true), after = 40))
                append(p(r(b.subtitle, 22, GREY, italic = true), after = 360,
                    border = """<w:pBdr><w:bottom w:val="single" w:sz="18" w:space="8" w:color="$NAVY"/></w:pBdr>"""))
            }
            is Block.Para -> append(p(spans(b.spans), after = 160))
            is Block.Heading -> append(p(r(b.num + "  ", 25, BLUE, true) + r(b.text, 25, NAVY, true), before = 280, after = 140, keepNext = true,
                border = """<w:pBdr><w:bottom w:val="single" w:sz="6" w:space="4" w:color="$BLUE"/></w:pBdr>"""))
            is Block.Clause -> append(p(r(b.num, 21, INK) + "<w:r><w:tab/></w:r>" + spans(b.spans), after = 100, indLeft = 640, hanging = 640))
            is Block.Bullets -> b.items.forEach { append(p(r("■", 12, BLUE) + "<w:r><w:tab/></w:r>" + r(it, 21, INK), after = 60, indLeft = 1000, hanging = 360)) }
            is Block.Table -> append(table(b))
            is Block.PlaceDate -> {
                append(p(r(b.placeLabel + "\t", 21, NAVY, true) + r(b.place.ifBlank { "______________________________" }), after = 160))
                append(p(r(b.dateLabel + "\t", 21, NAVY, true) + r(b.date), after = 320))
            }
            is Block.Signatures -> append(signatures(b, signature, seal, sealOver))
        }
        // Dokument utan signaturblock (t.ex. faktura): sigillet nere till höger efter innehållet.
        if (seal != null && doc.blocks.none { it is Block.Signatures }) {
            append("""<w:p><w:pPr><w:jc w:val="right"/><w:spacing w:before="240"/></w:pPr>""" + run(inline(seal, "rIdSeal", 3)) + "</w:p>")
        }
        append("""<w:sectPr><w:headerReference w:type="default" r:id="rIdHdr"/><w:footerReference w:type="default" r:id="rIdFtr"/>""")
        append("""<w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1700" w:right="1134" w:bottom="1300" w:left="1134" w:header="700" w:footer="600" w:gutter="0"/></w:sectPr>""")
        append("</w:body></w:document>")
    }

    private fun header(doc: ContractText.Doc) = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:hdr xmlns:w="$W">""" +
        """<w:p><w:pPr><w:pBdr><w:bottom w:val="single" w:sz="4" w:space="4" w:color="C9CED6"/></w:pBdr><w:tabs><w:tab w:val="right" w:pos="9638"/></w:tabs></w:pPr>""" +
        r("SNC ", 26, NAVY, true) + r("Scandinavian Nexum Consulting AB", 17, GREY) + "<w:r><w:tab/></w:r>" + r(doc.headerRight, 17, GREY) +
        "</w:p></w:hdr>"

    private fun field(code: String) =
        """<w:r>${rpr(15, GREY)}<w:fldChar w:fldCharType="begin"/></w:r><w:r>${rpr(15, GREY)}<w:instrText xml:space="preserve"> $code </w:instrText></w:r>""" +
            """<w:r>${rpr(15, GREY)}<w:fldChar w:fldCharType="separate"/></w:r><w:r>${rpr(15, GREY)}<w:t>1</w:t></w:r><w:r>${rpr(15, GREY)}<w:fldChar w:fldCharType="end"/></w:r>"""

    private fun footer(doc: ContractText.Doc) = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:ftr xmlns:w="$W">""" +
        """<w:p><w:pPr><w:pBdr><w:top w:val="single" w:sz="4" w:space="4" w:color="C9CED6"/></w:pBdr><w:tabs><w:tab w:val="right" w:pos="9638"/></w:tabs></w:pPr>""" +
        r(doc.footer, 15, GREY) + "<w:r><w:tab/></w:r>" + r("${doc.pageWord} ", 15, GREY) + field("PAGE") + r(" ${doc.ofWord} ", 15, GREY) + field("NUMPAGES") +
        "</w:p></w:ftr>"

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
        append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""<Relationship Id="rIdHdr" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
        append("""<Relationship Id="rIdFtr" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
        if (sig) append("""<Relationship Id="rIdSig" Type="$IMG_REL" Target="media/signature.png"/>""")
        if (seal) append("""<Relationship Id="rIdSeal" Type="$IMG_REL" Target="media/seal.png"/>""")
        append("</Relationships>")
    }

    private fun ZipOutputStream.put(name: String, text: String) = putBytes(name, text.toByteArray(Charsets.UTF_8))
    private fun ZipOutputStream.putBytes(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name)); write(bytes); closeEntry()
    }

    companion object {
        const val NAVY = "1F3A5F"
        const val BLUE = "2E75B6"
        const val INK = "1A1A1A"
        const val GREY = "666666"
        const val LIGHT = "EAF0F8"

        private const val EMU = 9525L // 1 px vid 96 dpi
        private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
        private const val A = "http://schemas.openxmlformats.org/drawingml/2006/main"
        private const val PIC = "http://schemas.openxmlformats.org/drawingml/2006/picture"
        private const val IMG_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"

        private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/><Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/></Types>"""
        private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""
        private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:cs="Calibri" w:eastAsia="Calibri"/><w:sz w:val="21"/><w:lang w:val="sv-SE"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="120"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style></w:styles>"""

        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    }
}

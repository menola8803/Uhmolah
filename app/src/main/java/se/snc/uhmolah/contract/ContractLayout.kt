package se.snc.uhmolah.contract

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/**
 * Ritar avtalet på A4-sidor (595 × 842 pt) i samma stil som SNC:s dokument:
 * sidhuvud "SNC Scandinavian Nexum Consulting AB | Org.nr | snc.center", marinblå rubriker med blå
 * nummer, tabeller med marinblå rubrikrad och ljusblå första kolumn, sidfot med "Sida x av y".
 * Signaturen och sigillet ritas in på signatursidan.
 */
class ContractLayout(
    private val doc: ContractText.Doc,
    private val signature: Bitmap?,
    private val seal: Bitmap?,
    private val sealOverSignature: Boolean = true,
) {
    private val L = 57f
    private val R = 538f
    private val TOP = 92f
    private val BOTTOM = 790f
    private val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
    private var y = TOP

    val pageCount: Int get() = pages.size

    private val sans = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    private val sansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val sansItalic = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)

    private fun paint(size: Float, color: Int = INK, bold: Boolean = false, italic: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; textAlign = align
            typeface = when { bold -> sansBold; italic -> sansItalic; else -> sans }
        }

    init { layout() }

    private fun newPage() { pages.add(mutableListOf()); y = TOP }
    private fun op(block: (Canvas) -> Unit) { pages.last() += block }
    private fun ensure(h: Float) { if (y + h > BOTTOM) newPage() }

    /** Radbryter text med blandad fetstil. Returnerar rader av (ord, fet). */
    private fun wrap(spans: List<Span>, width: Float, size: Float): List<List<Pair<String, Boolean>>> {
        val normal = paint(size); val bold = paint(size, bold = true)
        val lines = mutableListOf<MutableList<Pair<String, Boolean>>>(mutableListOf())
        var w = 0f
        for (s in spans) for ((i, part) in s.text.split("\n").withIndex()) {
            if (i > 0) { lines.add(mutableListOf()); w = 0f }
            val tokens = Regex("""\S+\s*|\s+""").findAll(part).map { it.value }.toList()
            for (tok in tokens) {
                val p = if (s.bold) bold else normal
                val tw = p.measureText(tok)
                if (w + p.measureText(tok.trimEnd()) > width && lines.last().isNotEmpty()) { lines.add(mutableListOf()); w = 0f }
                val t = if (lines.last().isEmpty()) tok.trimStart() else tok
                lines.last() += t to s.bold; w += if (t === tok) tw else p.measureText(t)
            }
        }
        return lines
    }

    private fun drawLine(c: Canvas, line: List<Pair<String, Boolean>>, x: Float, baseline: Float, size: Float, color: Int = INK) {
        val normal = paint(size, color); val bold = paint(size, color, bold = true)
        var cx = x
        for ((t, b) in line) { val p = if (b) bold else normal; c.drawText(t, cx, baseline, p); cx += p.measureText(t) }
    }

    private fun text(spans: List<Span>, x: Float, width: Float, size: Float, lh: Float, color: Int = INK) {
        for (line in wrap(spans, width, size)) {
            ensure(lh)
            val by = y + size
            op { drawLine(it, line, x, by, size, color) }
            y += lh
        }
    }

    private fun layout() {
        newPage()
        for (b in doc.blocks) when (b) {
            is Block.Title -> {
                val p = paint(9f, BLUE, bold = true).apply { letterSpacing = 0.32f }
                val cy = y + 9f; op { it.drawText(b.company, L, cy, p) }; y += 22f
                text(listOf(Span(b.title, true)), L, R - L, 22f, 27f, NAVY)
                y += 2f
                val sy = y + 11f; op { it.drawText(b.subtitle, L, sy, paint(11f, GREY, italic = true)) }; y += 22f
                val ly = y; op { it.drawRect(L, ly, R, ly + 2.5f, Paint().apply { color = NAVY }) }; y += 22f
            }
            is Block.Para -> { text(b.spans, L, R - L, 10.5f, 15f); y += 8f }
            is Block.Heading -> {
                ensure(60f); y += 12f
                val by = y + 13f
                op {
                    it.drawText(b.num, L, by, paint(12.5f, BLUE, bold = true))
                    it.drawText(b.text, L + 24f + (if (b.num.length > 2) 6f else 0f), by, paint(12.5f, NAVY, bold = true))
                    it.drawLine(L, by + 6f, R, by + 6f, Paint().apply { color = BLUE; strokeWidth = 0.8f })
                }
                y += 28f
            }
            is Block.Clause -> {
                val lines = wrap(b.spans, R - L - 32f, 10.5f)
                lines.forEachIndexed { i, line ->
                    ensure(15f)
                    val by = y + 10.5f
                    op { c -> if (i == 0) c.drawText(b.num, L, by, paint(10.5f)); drawLine(c, line, L + 32f, by, 10.5f) }
                    y += 15f
                }
                y += 5f
            }
            is Block.Bullets -> for (item in b.items) {
                val lines = wrap(listOf(Span(item)), R - L - 46f, 10.5f)
                lines.forEachIndexed { i, line ->
                    ensure(15f)
                    val by = y + 10.5f
                    op { c ->
                        if (i == 0) c.drawRect(L + 32f, by - 6f, L + 37f, by - 1f, Paint().apply { color = BLUE })
                        drawLine(c, line, L + 46f, by, 10.5f)
                    }
                    y += 15f
                }
                y += 3f
            }
            is Block.Table -> table(b)
            is Block.PlaceDate -> {
                ensure(50f)
                for ((label, value) in listOf(b.placeLabel to b.place, b.dateLabel to b.date)) {
                    val by = y + 11f
                    op {
                        it.drawText(label, L, by, paint(10.5f, NAVY, bold = true))
                        it.drawText(value, L + 130f, by - 1f, paint(10.5f))
                        it.drawLine(L + 128f, by + 3f, L + 370f, by + 3f, Paint().apply { color = GREY; strokeWidth = 0.6f })
                    }
                    y += 24f
                }
                y += 10f
            }
            is Block.Signatures -> signatures(b)
        }
    }

    private fun table(t: Block.Table) {
        val total = R - L
        val widths = t.weights.map { it * total }
        val pad = 7f; val size = 10f; val lh = 13.5f
        fun cellLines(text: String, w: Float, bold: Boolean) = text.split("\n").flatMap { wrap(listOf(Span(it, bold)), w - 2 * pad, size) }
        fun row(cells: List<String>, header: Boolean) {
            val lines = cells.mapIndexed { i, s -> cellLines(s, widths[i], header || i == 0) }
            val h = lines.maxOf { it.size } * lh + 2 * pad
            ensure(h)
            val top = y
            op { c ->
                var x = L
                cells.indices.forEach { i ->
                    val bg = when { header -> NAVY; i == 0 -> LIGHT; else -> Color.WHITE }
                    c.drawRect(x, top, x + widths[i], top + h, Paint().apply { color = bg })
                    c.drawRect(x, top, x + widths[i], top + h, Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f })
                    lines[i].forEachIndexed { j, line ->
                        drawLine(c, line, x + pad, top + pad + size + j * lh, size, if (header) Color.WHITE else INK)
                    }
                    x += widths[i]
                }
            }
            y += h
        }
        ensure(60f)
        row(t.header, true)
        t.rows.forEach { row(it, false) }
        y += 14f
    }

    private fun signatures(s: Block.Signatures) {
        ensure(200f)
        val colW = 220f
        val left = L + 4f; val right = L + 252f
        val top = y
        op { c ->
            val title = paint(11f, NAVY, bold = true)
            s.companyTitle.split("\n").forEachIndexed { i, l -> c.drawText(l, left, top + 12f + i * 14f, title) }
            c.drawText(s.counterpartyTitle, right, top + 12f, title)
            // Signaturlinje SNC: signatur ovanför linjen, sigillet ovanpå
            val lineY = top + 92f
            signature?.let { sig ->
                val h = 46f; val w = (h * sig.width / sig.height).coerceAtMost(colW - 10f)
                c.drawBitmap(sig, null, RectF(left + 4f, lineY - h - 2f, left + 4f + w, lineY - 2f), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            seal?.let { sl ->
                val sz = 70f
                val sx = if (sealOverSignature) left + 70f else left + colW - sz
                c.drawBitmap(sl, null, RectF(sx, lineY - sz + 12f, sx + sz, lineY + 12f), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            val line = Paint().apply { color = INK; strokeWidth = 0.8f }
            c.drawLine(left, lineY, left + colW, lineY, line)
            c.drawText(s.signatureLabel, left, lineY + 14f, paint(10f, GREY))
            c.drawLine(left, lineY + 56f, left + colW, lineY + 56f, line)
            c.drawText(s.ceoLine, left, lineY + 70f, paint(10f, GREY, bold = true))
            c.drawText(s.regLine, left - 4f, lineY + 86f, paint(9f, GREY))
            // Motparten
            val rl = top + 74f
            c.drawLine(right, rl, right + colW, rl, line)
            c.drawText(s.signatureLabel, right, rl + 14f, paint(10f, GREY))
            c.drawLine(right, rl + 56f, right + colW, rl + 56f, line)
            val nl = paint(10f, GREY)
            c.drawText(s.nameLabel, right, rl + 70f, nl)
            c.drawText(s.titleLabel, right + nl.measureText(s.nameLabel + "  "), rl + 70f, paint(10f, GREY, bold = true))
        }
        y += 200f
    }

    /** Ritar sida [index] på en canvas i pt-skala (595 × 842). */
    fun draw(c: Canvas, index: Int) {
        c.drawColor(Color.WHITE)
        // Sidhuvud
        val snc = paint(13f, NAVY, bold = true)
        c.drawText("SNC", L, 52f, snc)
        c.drawText("Scandinavian Nexum Consulting AB", L + snc.measureText("SNC") + 6f, 52f, paint(8.5f, GREY))
        c.drawText(doc.headerRight, R, 52f, paint(8.5f, GREY, align = Paint.Align.RIGHT))
        c.drawLine(L, 60f, R, 60f, Paint().apply { color = BORDER; strokeWidth = 0.6f })
        // Innehåll
        pages[index].forEach { it(c) }
        // Sidfot
        c.drawLine(L, 804f, R, 804f, Paint().apply { color = BORDER; strokeWidth = 0.6f })
        c.drawText(doc.footer, L, 817f, paint(7.5f, GREY))
        c.drawText("${doc.pageWord} ${index + 1} ${doc.ofWord} $pageCount", R, 817f, paint(7.5f, GREY, align = Paint.Align.RIGHT))
    }

    companion object {
        val NAVY = Color.rgb(0x1F, 0x3A, 0x5F)
        val BLUE = Color.rgb(0x2E, 0x75, 0xB6)
        val INK = Color.rgb(0x1A, 0x1A, 0x1A)
        val GREY = Color.rgb(0x66, 0x66, 0x66)
        val LIGHT = Color.rgb(0xEA, 0xF0, 0xF8)
        val BORDER = Color.rgb(0xC9, 0xCE, 0xD6)
    }
}

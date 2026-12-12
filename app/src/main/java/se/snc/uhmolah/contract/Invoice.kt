package se.snc.uhmolah.contract

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.storage.CaseStorage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Faktura för ärendet: Faktura_<serienummer>.pdf i ärendemappen.
 * 200 kr per påbörjad minut exklusive moms; 25 % moms läggs på.
 */
class InvoiceWriter(private val context: Context) {

    fun fileName(record: CaseRecord) = "Faktura_${record.serial}.pdf"

    fun write(record: CaseRecord, company: Company = se.snc.uhmolah.AppSettings(context).company()): Uri {
        val storage = CaseStorage(context)
        val uri = storage.createFile(record.serial, fileName(record), "application/pdf")
        storage.write(uri) { out ->
            val doc = PdfDocument()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            draw(page.canvas, record, company)
            doc.finishPage(page); doc.writeTo(out); doc.close()
        }
        return uri
    }

    private fun draw(c: android.graphics.Canvas, r: CaseRecord, co: Company) {
        val ink = Color.rgb(0x1B, 0x22, 0x30); val mute = Color.rgb(0x5C, 0x6B, 0x69); val gold = Color.rgb(0x85, 0x59, 0x0C)
        fun p(size: Float, color: Int = ink, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; isFakeBoldText = bold; textAlign = align }
        val b = r.billing
        val date = (r.stop ?: r.start).toLocalDate()
        val due = date.plusDays(co.paymentDays.toLong())
        val d = DateTimeFormatter.ISO_LOCAL_DATE
        fun or(v: String?, ph: String) = v?.takeIf { it.isNotBlank() } ?: ph

        // Rubrik och säljare
        c.drawText("FAKTURA", 40f, 70f, p(26f, ink, true))
        c.drawText(co.name.uppercase(), 555f, 52f, p(9f, gold, true, Paint.Align.RIGHT))
        c.drawText("Org.nr ${co.orgNumber}", 555f, 66f, p(9f, mute, align = Paint.Align.RIGHT))
        c.drawText("Momsreg.nr ${co.vatNumber}", 555f, 78f, p(9f, mute, align = Paint.Align.RIGHT))

        // Fakturauppgifter
        var y = 120f
        listOf(
            "Fakturanummer" to r.serial.toString(),
            "Fakturadatum" to date.format(d),
            "Förfallodatum" to due.format(d),
            "Betalningsvillkor" to "${co.paymentDays} dagar netto",
            "Avtal" to "Avtal om arvode – ${r.serial}",
        ).forEach { (k, v) ->
            c.drawText(k, 40f, y, p(9.5f, mute)); c.drawText(v, 150f, y, p(9.5f)); y += 15f
        }

        // Köpare
        var by = 120f
        c.drawText("KÖPARE", 340f, by, p(9f, gold, true)); by += 15f
        listOf(
            or(r.counterpartName, "[NAMN]"), or(r.organisation, "[FÖRETAG/INSTITUTION]"),
            "Org.nr ${or(r.orgNumber, "[ORG.NR]")}", "Tel ${or(r.phoneNumber, "[TELEFON]")}",
        ).forEach { c.drawText(it, 340f, by, p(9.5f)); by += 14f }

        // Specifikation
        y = maxOf(y, by) + 30f
        val line = Paint().apply { color = ink; strokeWidth = 1f }
        c.drawText("Beskrivning", 40f, y, p(9.5f, ink, true))
        c.drawText("Antal", 360f, y, p(9.5f, ink, true, Paint.Align.RIGHT))
        c.drawText("Á-pris", 450f, y, p(9.5f, ink, true, Paint.Align.RIGHT))
        c.drawText("Belopp", 555f, y, p(9.5f, ink, true, Paint.Align.RIGHT))
        y += 6f; c.drawLine(40f, y, 555f, y, line); y += 16f
        val stopTime = r.stop?.toLocalTime()?.withNano(0) ?: "–"
        c.drawText("Konsulttid enligt avtal ${r.serial}", 40f, y, p(9.5f))
        c.drawText("${b.startedMinutes} min", 360f, y, p(9.5f, align = Paint.Align.RIGHT))
        c.drawText(Billing.formatSek(b.pricePerMinute), 450f, y, p(9.5f, align = Paint.Align.RIGHT))
        c.drawText(Billing.formatSek(b.amountSek), 555f, y, p(9.5f, align = Paint.Align.RIGHT))
        y += 13f
        c.drawText("${r.start.toLocalDate()} kl. ${r.start.toLocalTime().withNano(0)}–$stopTime · ${Billing.formatDuration(b.totalSeconds)}, varje påbörjad minut debiteras", 40f, y, p(8.5f, mute))
        y += 10f; c.drawLine(40f, y, 555f, y, line); y += 22f

        // Summering
        fun total(k: String, v: String, bold: Boolean = false) {
            c.drawText(k, 450f, y, p(if (bold) 11f else 9.5f, ink, bold, Paint.Align.RIGHT))
            c.drawText(v, 555f, y, p(if (bold) 11f else 9.5f, ink, bold, Paint.Align.RIGHT)); y += if (bold) 20f else 15f
        }
        total("Summa exkl. moms", Billing.formatSek(b.amountSek))
        total("Moms ${Billing.VAT_PERCENT} %", Billing.formatSek(b.vatSek))
        y += 4f; c.drawLine(330f, y - 10f, 555f, y - 10f, line)
        total("Att betala", Billing.formatSek(b.totalInclVatSek), bold = true)

        // Betalning
        y += 24f
        c.drawText("BETALNING", 40f, y, p(9f, gold, true)); y += 15f
        c.drawText("Kontohavare: ${co.bank.accountHolder.ifBlank { co.name }}", 40f, y, p(9.5f)); y += 14f
        c.drawText("Bankgiro: ${co.bankgiro}", 40f, y, p(9.5f)); y += 14f
        if (co.bankName.isNotBlank()) { c.drawText("Bank: ${co.bankName}", 40f, y, p(9.5f)); y += 14f }
        if (co.bank.clearing.isNotBlank() || co.bank.accountNumber.isNotBlank()) {
            c.drawText("Clearing / konto: ${listOf(co.bank.clearing, co.bank.accountNumber).filter { it.isNotBlank() }.joinToString(" / ")}", 40f, y, p(9.5f)); y += 14f
        }
        c.drawText("IBAN: ${co.ibanFormatted.ifBlank { "[IBAN]" }}", 40f, y, p(9.5f)); y += 14f
        c.drawText("BIC/SWIFT: ${co.bic.ifBlank { "[BIC]" }}", 40f, y, p(9.5f)); y += 14f
        c.drawText("Ange fakturanummer ${r.serial} som referens.", 40f, y, p(9.5f)); y += 14f
        c.drawText("Förfaller ${due.format(d)}.", 40f, y, p(9.5f))

        c.drawText("${co.name} · Org.nr ${co.orgNumber} · ${LocalDate.now().year}", 297f, 815f, p(8f, mute, align = Paint.Align.CENTER))
    }
}

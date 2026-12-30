package se.snc.uhmolah.contract

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.storage.CaseStorage
import java.time.format.DateTimeFormatter

/**
 * Faktura för ärendet, på appens språk (svenska: Faktura_<serienummer>.pdf, engelska: Invoice_<serienummer>.pdf),
 * i samma stil som avtalet (sidhuvud, marinblå rubriker, tabeller, sidfot). Ritas med [ContractLayout].
 * Taxa 9, 200 eller eget pris per påbörjad minut efter informationstiden, exklusive moms; moms enligt ärendets momssats läggs på.
 */
class InvoiceWriter(private val context: Context) {

    private val lang get() = se.snc.uhmolah.AppSettings(context).language.let { if (it == "en") "en" else "sv" }

    fun fileName(record: CaseRecord) = fileName(context, record)

    /** [demo] = standardfakturan i Download/Demo (Demo-Faktura_… / Demo-Invoice_…). Sparas som PDF och DOCX. */
    fun write(record: CaseRecord, company: Company = se.snc.uhmolah.AppSettings(context).company(), demo: Boolean = false): Uri {
        val storage = CaseStorage(context)
        val uri = if (demo) storage.createDemoFile("Demo-" + fileName(record), "application/pdf")
            else storage.createFile(record.serial, fileName(record), "application/pdf")
        val repo = SignatureSealRepository(context)
        val settings = repo.load()
        val sigImg = repo.signatureImage()
        val sealImg = repo.sealImage(settings)
        fun bmp(i: DocxWriter.Image?) = i?.let { BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }
        val doc = build(record, company, lang)
        // Signatur och sigill i underskriftsblocket, som i avtalet
        val layout = ContractLayout(doc, bmp(sigImg), bmp(sealImg), settings.sealOverSignature)
        storage.write(uri) { out ->
            val pdf = PdfDocument()
            for (i in 0 until layout.pageCount) {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
                layout.draw(page.canvas, i)
                pdf.finishPage(page)
            }
            pdf.writeTo(out); pdf.close()
        }
        // Samma faktura som Word-fil (DOCX) bredvid PDF:en
        runCatching {
            val docxName = docxName(fileName(record))
            val mime = CaseStorage.mimeFor("docx")
            val d = if (demo) storage.createDemoFile("Demo-$docxName", mime) else storage.createFile(record.serial, docxName, mime)
            storage.write(d) { out -> DocxWriter().write(out, doc, sigImg, sealImg, settings.sealOverSignature) }
        }
        return uri
    }

    companion object {
        fun fileName(context: Context, record: CaseRecord): String =
            if (se.snc.uhmolah.AppSettings(context).language == "en") "Invoice_${record.serial}.pdf" else "Faktura_${record.serial}.pdf"

        /** Faktura_….pdf → Faktura_….docx */
        fun docxName(pdfName: String) = pdfName.removeSuffix(".pdf") + ".docx"

        private fun or(v: String?, ph: String) = v?.takeIf { it.isNotBlank() } ?: ph

        /** Fakturans innehåll som block (samma byggstenar som avtalet). */
        fun build(r: CaseRecord, co: Company, lang: String): ContractText.Doc =
            Billing.withCurrency(r.currency, r.vatPercent) { buildIn(r, co, lang) }

        private fun buildIn(r: CaseRecord, co: Company, lang: String): ContractText.Doc {
            val en = lang == "en"
            val b = r.billing
            val d = DateTimeFormatter.ISO_LOCAL_DATE
            val date = (r.stop ?: r.start).toLocalDate()
            val due = date.plusDays(co.paymentDays.toLong())
            fun sek(v: Long) = Billing.money(v, en)
            val rateName = ContractText.rateName(r.rate, en)
            val channel = r.channel.label(lang)
            val buyer = listOf(r.counterpartName, r.organisation).filter { it.isNotBlank() }.joinToString(", ")
            val blocks = listOf(
                Block.Title(co.name.uppercase(), if (en) "Invoice" else "Faktura",
                    if (en) "Interaction and advice – ${r.serial}" else "Interaktion och rådgivning – ${r.serial}"),
                Block.Table(listOf(if (en) "Invoice details" else "Fakturauppgifter", ""), listOf(
                    listOf(if (en) "Invoice number" else "Fakturanummer", r.serial.toString()),
                    listOf(if (en) "Invoice date" else "Fakturadatum", date.format(d)),
                    listOf(if (en) "Due date" else "Förfallodatum", due.format(d)),
                    listOf(if (en) "Payment terms" else "Betalningsvillkor", if (en) "${co.paymentDays} days net" else "${co.paymentDays} dagar netto"),
                    listOf(if (en) "Agreement" else "Avtal", ContractText.fileBase(r)),
                ), listOf(0.34f, 0.66f)),
                Block.Heading("1.", if (en) "SELLER AND BUYER" else "SÄLJARE OCH KÖPARE"),
                Block.Table(listOf(if (en) "Party" else "Part", if (en) "Details" else "Uppgifter"), listOf(
                    listOf(if (en) "Seller" else "Säljare", "${co.name}\n" + (if (en) "Company reg. no. " else "Org.nr ") + co.orgNumber +
                        "\n" + (if (en) "VAT no. " else "Momsreg.nr ") + co.vatNumber + "\nwww.${co.website}"),
                    listOf(if (en) "Buyer" else "Köpare", or(buyer, "______________________") +
                        "\n" + (if (en) "ID no.: " else "Person-/org.nr: ") + or(r.orgNumber, "________________") +
                        "\n" + (if (en) "Telephone: " else "Telefon: ") + or(r.phoneNumber, "–")),
                ), listOf(0.29f, 0.71f)),
                Block.Heading("2.", if (en) "SPECIFICATION" else "SPECIFIKATION"),
                Block.Table(listOf(if (en) "Item" else "Uppgift", if (en) "Details" else "Detaljer"), listOf(
                    listOf(if (en) "Date" else "Datum", date.format(d)),
                    listOf(if (en) "Channel" else "Kanal", channel),
                    *listOfNotNull(r.callType(en)?.let { listOf(if (en) "Call type" else "Samtalstyp", it) }).toTypedArray(),
                    listOf(if (en) "Type of interaction" else "Typ av interaktion", rateName),
                    listOf("Start / " + (if (en) "stop" else "stopp"), r.start.toLocalTime().withNano(0).toString() + " – " + (r.stop?.toLocalTime()?.withNano(0)?.toString() ?: "–")),
                    listOf(if (en) "Total time" else "Total tid", Billing.formatDuration(b.totalSeconds)),
                    listOf(if (en) "Information period" else "Informationstid", "${b.infoSeconds} s " + if (en) "(free of charge)" else "(ingen avgift)"),
                    listOf(if (en) "Time charged" else "Debiterad tid", "${b.startedMinutes} × ${sek(b.pricePerMinute)}"),
                ), listOf(0.34f, 0.66f)),
                Block.Table(listOf(if (en) "Amount" else "Belopp", ""), listOf(
                    listOf(if (en) "Amount excl. VAT" else "Summa exkl. moms", sek(b.amountSek)),
                    listOf((if (en) "VAT " else "Moms ") + "${Billing.VAT_PERCENT} %", sek(b.vatSek)),
                    listOf(if (en) "Total to pay" else "Att betala", sek(b.totalInclVatSek)),
                ), listOf(0.34f, 0.66f)),
                Block.Heading("3.", if (en) "PAYMENT" else "BETALNING"),
                Block.Para(listOf(Span(if (en) "Please pay by the due date and state the invoice number ${r.serial} as reference."
                    else "Betala senast på förfallodagen och ange fakturanumret ${r.serial} som referens."))),
                ContractText.paymentBlock(r, co, en),
                // Underskrift för SNC (signatur och sigill), som i avtalet
                Block.Signatures(if (en) "For Scandinavian Nexum\nConsulting AB (SNC)" else "För Scandinavian Nexum\nConsulting AB (SNC)",
                    "", if (en) "Signature" else "Underskrift", "${co.ceoName} CEO",
                    (if (en) "Company reg. no. " else "Org.nr ") + co.orgNumber, "", ""),
            )
            return ContractText.Doc(
                blocks,
                (if (en) "Org. no. " else "Org.nr ") + co.orgNumber + "  |  " + co.website,
                co.name + " – " + (if (en) "Invoice " else "Faktura ") + r.serial,
                if (en) "Page" else "Sida", if (en) "of" else "av",
            )
        }
    }
}

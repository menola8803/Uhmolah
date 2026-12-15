package se.snc.uhmolah.contract

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.Booking
import se.snc.uhmolah.storage.BookingStore
import se.snc.uhmolah.storage.CaseStorage
import java.time.format.DateTimeFormatter

/**
 * Alla dokument sparas som både PDF och DOCX, på språket i Inställningar › Språk (svenska eller engelska).
 *  - Notes_BKG-….pdf/.docx: anteckningarna
 * Dokumenten för en bokning, i samma stil som avtalet, i Download/Uhmolah/Booking/BKG-…/:
 *  - Booking_BKG-….pdf/.docx: bokningsbekräftelse, skapas när bokningen sparas
 *  - Report_BKG-….pdf/.docx: uppdragsrapport med tid, utrustning, filer och anteckningar
 *  - Faktura_/Invoice_BKG-….pdf/.docx: faktura på appens språk, pris × påbörjade timmar eller minuter + moms
 */
class BookingDocs(private val context: Context) {
    private val storage = CaseStorage(context)
    private val repo = SignatureSealRepository(context)
    private val co get() = se.snc.uhmolah.AppSettings(context).company()
    private val lang get() = if (se.snc.uhmolah.AppSettings(context).language == "en") "en" else "sv"

    fun confirmationBase(b: Booking) = "Booking_${b.id}"
    fun reportBase(b: Booking) = "Report_${b.id}"
    fun invoiceName(b: Booking) = (if (lang == "en") "Invoice_" else "Faktura_") + b.id + ".pdf"

    fun writeConfirmation(b: Booking) { write(b, confirmationBase(b), confirmation(b, co, lang), docx = true) }

    /** Rapport, faktura och anteckningar när uppdraget avslutas. */
    fun writeFinal(b: Booking) {
        val files = storage.listBookingFiles(b.id).filter { isMedia(it.name) }
        write(b, reportBase(b), report(b, co, files, lang), docx = true)
        write(b, invoiceName(b).removeSuffix(".pdf"), invoice(b, co, lang), docx = true, sealOnly = true)
        // Anteckningarna som dokument (PDF och DOCX)
        if (b.notes.isNotBlank() || b.fileNotes.isNotEmpty()) write(b, "Notes_${b.id}", notes(b, co, lang), docx = true, sealOnly = true)
    }

    private fun write(b: Booking, base: String, doc: ContractText.Doc, docx: Boolean, sealOnly: Boolean = false) {
        val settings = repo.load()
        val sig = if (sealOnly) null else repo.signatureImage()
        val seal = repo.sealImage(settings)
        fun bmp(i: DocxWriter.Image?) = i?.let { BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }
        val layout = ContractLayout(doc, bmp(sig), if (sealOnly) null else bmp(seal), settings.sealOverSignature)
        val pdf = storage.createBookingFile(b.id, "$base.pdf", "application/pdf")
        storage.write(pdf) { out ->
            val d = PdfDocument()
            for (i in 0 until layout.pageCount) {
                val page = d.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
                layout.draw(page.canvas, i)
                if (sealOnly && i == layout.pageCount - 1) bmp(seal)?.let {
                    page.canvas.drawBitmap(it, null, android.graphics.RectF(445f, 690f, 535f, 780f), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                }
                d.finishPage(page)
            }
            d.writeTo(out); d.close()
        }
        if (docx) {
            val uri = storage.createBookingFile(b.id, "$base.docx", CaseStorage.mimeFor("docx"))
            storage.write(uri) { out -> DocxWriter().write(out, doc, sig, seal, settings.sealOverSignature) }
        }
    }

    fun pdfUri(b: Booking, base: String): Uri? = storage.listBookingFiles(b.id).firstOrNull { it.name == "$base.pdf" }?.uri

    companion object {
        private val D = DateTimeFormatter.ISO_LOCAL_DATE
        fun isMedia(name: String) = name.substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png", "mp4", "ogg", "m4a", "mp3")
        private fun sek(v: Long, en: Boolean) = Billing.money(v, en)
        private fun or(v: String, ph: String = "–") = v.ifBlank { ph }
        private fun header(co: Company, en: Boolean = true) = (if (en) "Org. no. " else "Org.nr ") + "${co.orgNumber}  |  ${co.website}"

        private fun client(b: Booking, en: Boolean = true) = listOf(b.name, b.company, b.orgNo.takeIf { it.isNotBlank() }?.let { (if (en) "reg. no. " else "org.nr ") + it })
            .filterNotNull().filter { it.isNotBlank() }.joinToString(", ").ifBlank { "______________________" }

        /** Bokningsbekräftelse på valt språk (Inställningar › Språk). */
        fun confirmation(b: Booking, co: Company, lang: String = "en"): ContractText.Doc {
            val en = lang == "en"
            fun t(e: String, sv: String) = if (en) e else sv
            val blocks = listOf(
                Block.Title(co.name.uppercase(), t("Booking Confirmation", "Bokningsbekräftelse"), t("Assignment with the CEO of SNC", "Uppdrag med SNC:s vd") + " – ${b.id}"),
                Block.Para(listOf(Span(t(
                    "This confirms the booking below. The assignment is charged at the agreed rate ${b.perUnitText(true)}, excluding ${b.vatPercent} % VAT. Payment terms are ${co.paymentDays} days net from the invoice date.",
                    "Härmed bekräftas bokningen nedan. Uppdraget debiteras med överenskommet pris ${b.perUnitText(false)}, exklusive ${b.vatPercent} % moms. Betalningsvillkor ${co.paymentDays} dagar netto från fakturadatum.")))),
                Block.Heading("1.", t("BOOKING", "BOKNING")),
                Block.Table(listOf(t("Item", "Uppgift"), t("Details", "Detaljer")), listOf(
                    listOf(t("Booking no.", "Bokningsnummer"), b.id),
                    listOf(t("Date and time", "Datum och tid"), b.whenText(en)),
                    listOf(t("Place", "Plats"), or(b.place)),
                    listOf(t("Client", "Kund"), client(b, en)),
                    listOf(t("Assignment", "Uppdrag"), or(b.assignment)),
                    listOf(t("Equipment", "Utrustning"), or(b.equipmentText(en))),
                    listOf(t("Rate", "Pris"), b.money(b.ratePerHour, en) + " " + b.perUnitText(en) + t(" (excl. VAT)", " (exkl. moms)")),
                ), listOf(0.30f, 0.70f)),
                Block.Heading("2.", t("COMPANY", "FÖRETAG")),
                Block.Para(listOf(Span(t("${co.name}, company reg. no. ${co.orgNumber}, represented by ${co.ceoName}, CEO. www.${co.website}",
                    "${co.name}, org.nr ${co.orgNumber}, företrätt av ${co.ceoName}, vd. www.${co.website}")))),
                Block.PlaceDate(t("Place:", "Ort:"), b.place, t("Date:", "Datum:"), java.time.LocalDate.now().format(D)),
                Block.Signatures(t("For Scandinavian Nexum\nConsulting AB (SNC)", "För Scandinavian Nexum\nConsulting AB (SNC)"), "", t("Signature", "Underskrift"),
                    "${co.ceoName} " + t("CEO", "vd"), t("Company reg. no. ", "Org.nr ") + co.orgNumber, "", ""),
            )
            return ContractText.Doc(blocks, header(co, en), "${co.name} – " + t("Booking Confirmation", "Bokningsbekräftelse"), t("Page", "Sida"), t("of", "av"))
        }

        /** Uppdragsrapport på valt språk. */
        fun report(b: Booking, co: Company, files: List<CaseStorage.CaseFile>, lang: String = "en"): ContractText.Doc {
            val en = lang == "en"
            fun t(e: String, sv: String) = if (en) e else sv
            val time = (b.startedAt?.toLocalTime()?.withNano(0)?.toString() ?: "–") + " – " +
                (b.stoppedAt?.toLocalTime()?.withNano(0)?.toString() ?: "–") +
                " (" + b.durationText() + " = " + b.hoursText(en) + ")"
            val fileRows = files.map { f ->
                val kb = f.sizeBytes / 1024
                listOf(f.name, (if (kb > 1024) "%.1f MB".format(java.util.Locale.ROOT, kb / 1024.0) else "$kb kB"), or(b.fileNotes[f.name] ?: ""))
            }
            val blocks = buildList {
                add(Block.Title(co.name.uppercase(), t("Assignment Report", "Uppdragsrapport"), t("Booking ", "Bokning ") + b.id))
                add(Block.Heading("1.", t("ASSIGNMENT", "UPPDRAG")))
                add(Block.Table(listOf(t("Item", "Uppgift"), t("Details", "Detaljer")), listOf(
                    listOf(t("Booking no.", "Bokningsnummer"), b.id),
                    listOf(t("Client", "Kund"), client(b, en)),
                    listOf(t("Booked", "Bokat"), b.whenText(en)),
                    listOf(t("Place", "Plats"), or(b.place)),
                    listOf(t("Assignment", "Uppdrag"), or(b.assignment)),
                    listOf(t("Equipment", "Utrustning"), or(b.equipmentText(en))),
                    listOf(t("Time spent", "Använd tid"), time),
                ) + (if (b.pauseSeconds() > 0) listOf(listOf(t("Pauses (not charged)", "Pauser (debiteras inte)"),
                    "${b.pauseSeconds() / 3600} h ${(b.pauseSeconds() / 60) % 60} min")) else emptyList()) + listOf(
                    listOf(t("Rate", "Pris"), b.money(b.ratePerHour, en) + " " + b.perUnitText(en)),
                    listOf(t("Time charged", "Debiterad tid"), "${b.startedHours()} × " + b.money(b.ratePerHour, en)),
                    listOf(t("Amount excl. VAT", "Belopp exkl. moms"), b.money(b.amount(), en)),
                    listOf(t("VAT", "Moms") + " ${b.vatPercent} %", b.money(b.vat(), en)),
                    listOf(t("Total incl. VAT", "Totalt inkl. moms"), b.money(b.total(), en)),
                ), listOf(0.30f, 0.70f)))
                add(Block.Heading("2.", t("FILES AND NOTES", "FILER OCH ANTECKNINGAR")))
                if (fileRows.isEmpty()) add(Block.Para(listOf(Span(t("No photos, videos or recordings.", "Inga foton, videor eller inspelningar.")))))
                else add(Block.Table(listOf(t("File", "Fil"), t("Size", "Storlek"), t("Note", "Anteckning")), fileRows, listOf(0.42f, 0.14f, 0.44f)))
                if (b.notes.isNotBlank()) add(Block.Para(listOf(Span(t("Notes: ", "Anteckningar: "), true), Span(b.notes))))
                add(Block.PlaceDate(t("Place:", "Ort:"), b.place, t("Date:", "Datum:"), (b.stoppedAt ?: b.startedAt)?.toLocalDate()?.format(D) ?: b.date.format(D)))
                add(Block.Signatures(t("For Scandinavian Nexum\nConsulting AB (SNC)", "För Scandinavian Nexum\nConsulting AB (SNC)"), "", t("Signature", "Underskrift"),
                    "${co.ceoName} " + t("CEO", "vd"), t("Company reg. no. ", "Org.nr ") + co.orgNumber, "", ""))
            }
            return ContractText.Doc(blocks, header(co, en), "${co.name} – " + t("Assignment Report", "Uppdragsrapport"), t("Page", "Sida"), t("of", "av"))
        }

        /** Anteckningarna på valt språk. */
        fun notes(b: Booking, co: Company, lang: String = "en"): ContractText.Doc {
            val en = lang == "en"
            fun t(e: String, sv: String) = if (en) e else sv
            val blocks = mutableListOf<Block>(
                Block.Title(co.name.uppercase(), t("Notes", "Anteckningar"), t("Booking ", "Bokning ") + b.id),
                Block.Table(listOf(t("Item", "Uppgift"), t("Details", "Detaljer")), listOf(
                    listOf(t("Booking no.", "Bokningsnummer"), b.id),
                    listOf(t("Client", "Kund"), client(b, en)),
                    listOf(t("Date and time", "Datum och tid"), b.whenText(en)),
                    listOf(t("Place", "Plats"), or(b.place)),
                    listOf(t("Assignment", "Uppdrag"), or(b.assignment)),
                ), listOf(0.32f, 0.68f)),
            )
            if (b.notes.isNotBlank()) {
                blocks += Block.Heading("1.", t("GENERAL NOTES", "ALLMÄNNA ANTECKNINGAR"))
                b.notes.split("\n").filter { it.isNotBlank() }.forEach { blocks += Block.Para(listOf(Span(it))) }
            }
            if (b.fileNotes.isNotEmpty()) {
                blocks += Block.Heading(if (b.notes.isNotBlank()) "2." else "1.", t("NOTES PER FILE", "ANTECKNINGAR PER FIL"))
                blocks += Block.Table(listOf(t("File", "Fil"), t("Note", "Anteckning")), b.fileNotes.map { (f, n) -> listOf(f, n) }, listOf(0.42f, 0.58f))
            }
            return ContractText.Doc(blocks, header(co, en), "${co.name} – " + t("Notes", "Anteckningar") + " ${b.id}", t("Page", "Sida"), t("of", "av"))
        }

        fun invoice(b: Booking, co: Company, lang: String): ContractText.Doc {
            val en = lang == "en"
            val date = (b.stoppedAt ?: java.time.LocalDateTime.now()).toLocalDate()
            val due = date.plusDays(co.paymentDays.toLong())
            val blocks = listOf(
                Block.Title(co.name.uppercase(), if (en) "Invoice" else "Faktura",
                    if (en) "Assignment – ${b.id}" else "Uppdrag – ${b.id}"),
                Block.Table(listOf(if (en) "Invoice details" else "Fakturauppgifter", ""), listOf(
                    listOf(if (en) "Invoice number" else "Fakturanummer", b.id),
                    listOf(if (en) "Invoice date" else "Fakturadatum", date.format(D)),
                    listOf(if (en) "Due date" else "Förfallodatum", due.format(D)),
                    listOf(if (en) "Payment terms" else "Betalningsvillkor", if (en) "${co.paymentDays} days net" else "${co.paymentDays} dagar netto"),
                ), listOf(0.34f, 0.66f)),
                Block.Heading("1.", if (en) "SELLER AND BUYER" else "SÄLJARE OCH KÖPARE"),
                Block.Table(listOf(if (en) "Party" else "Part", if (en) "Details" else "Uppgifter"), listOf(
                    listOf(if (en) "Seller" else "Säljare", "${co.name}\n" + (if (en) "Company reg. no. " else "Org.nr ") + co.orgNumber +
                        "\n" + (if (en) "VAT no. " else "Momsreg.nr ") + co.vatNumber + "\nwww.${co.website}"),
                    listOf(if (en) "Buyer" else "Köpare", listOf(b.company, b.name).filter { it.isNotBlank() }.joinToString("\n").ifBlank { "______________________" } +
                        "\n" + (if (en) "Reg. no.: " else "Org.nr: ") + or(b.orgNo, "________________")),
                ), listOf(0.29f, 0.71f)),
                Block.Heading("2.", if (en) "SPECIFICATION" else "SPECIFIKATION"),
                Block.Table(listOf(if (en) "Item" else "Uppgift", if (en) "Details" else "Detaljer"), listOf(
                    listOf(if (en) "Assignment" else "Uppdrag", or(b.assignment)),
                    listOf(if (en) "Booked" else "Bokat", b.whenText(en)),
                    listOf(if (en) "Place" else "Plats", or(b.place)),
                    listOf(if (en) "Time" else "Tid", b.durationText() + " = " + b.hoursText(en)),
                    listOf(if (en) "Rate" else "Pris", b.money(b.ratePerHour, en) + " " + b.perUnitText(en)),
                    listOf(if (en) "Time charged" else "Debiterad tid", "${b.startedHours()} × " + b.money(b.ratePerHour, en)),
                ), listOf(0.34f, 0.66f)),
                Block.Table(listOf(if (en) "Amount" else "Belopp", ""), listOf(
                    listOf(if (en) "Amount excl. VAT" else "Summa exkl. moms", b.money(b.amount(), en)),
                    listOf((if (en) "VAT " else "Moms ") + "${b.vatPercent} %", b.money(b.vat(), en)),
                    listOf(if (en) "Total to pay" else "Att betala", b.money(b.total(), en)),
                ), listOf(0.34f, 0.66f)),
                Block.Heading("3.", if (en) "PAYMENT" else "BETALNING"),
                Block.Para(listOf(Span(if (en) "Please pay by the due date and state the invoice number ${b.id} as reference."
                    else "Betala senast på förfallodagen och ange fakturanumret ${b.id} som referens."))),
                ContractText.paymentDetails(co, en, b.id),
            )
            return ContractText.Doc(blocks, header(co, en), co.name + if (en) " – Invoice" else " – Faktura", if (en) "Page" else "Sida", if (en) "of" else "av")
        }
    }
}

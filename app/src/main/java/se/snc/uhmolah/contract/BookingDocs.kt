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
 * Ett enda dokument per bokning: avtalet Agreement_BKG-….docx och samma som .pdf, i Download/Uhmolah/Booking/BKG-…/,
 * alltid på engelska. Det skapas när bokningen sparas (bokad tid och pris) och skrivs om när uppdraget
 * har stoppats, då med tid, pauser, debiterade enheter, belopp, moms, att betala, betalningsuppgifter och alla
 * filer (foto, video, röst) med anteckningar. Äldre separata dokument (bekräftelse, rapport, faktura, anteckningar)
 * tas bort när avtalet skrivs.
 */
class BookingDocs(private val context: Context) {
    private val storage = CaseStorage(context)
    private val repo = SignatureSealRepository(context)
    private val co get() = se.snc.uhmolah.AppSettings(context).company()
    /** Bokningens avtal skrivs alltid på engelska (oavsett appens språk). */
    private val lang get() = "en"

    fun agreementBase(b: Booking) = "Agreement_${b.id}"

    /** Avtalet (DOCX och PDF). Stoppad bokning: med tid, belopp och filer. */
    fun writeAgreement(b: Booking) = synchronized(CaseStorage.WRITE) {
        val files = storage.listBookingFiles(b.id).filter { isMedia(it.name) }.sortedBy { it.name }
        write(b, agreementBase(b), agreement(b, co, files, lang), docx = true)
        // Bara ett avtal: tidigare separata dokument och eventuella dubbletter ("… (1).pdf") tas bort
        val after = storage.listBookingFiles(b.id)
        val old = listOf("Booking_", "Report_", "Invoice_", "Faktura_", "Notes_").map { it + b.id }
        after.filter { f -> old.any { f.name.startsWith("$it.") || f.name.startsWith("$it (") } }.forEach { runCatching { storage.delete(it.uri) } }
        runCatching { storage.deleteDuplicates(after, agreementBase(b)) }
    }

    /** Kallas när bokningen sparas. */
    fun writeConfirmation(b: Booking) = writeAgreement(b)

    /** Kallas när uppdraget stoppas (själv, på sluttiden eller i notisen). */
    fun writeFinal(b: Booking) = writeAgreement(b)

    private fun write(b: Booking, base: String, doc: ContractText.Doc, docx: Boolean, sealOnly: Boolean = false) {
        val settings = repo.load()
        val sig = if (sealOnly) null else repo.signatureImage()
        val seal = repo.sealImage(settings)
        fun bmp(i: DocxWriter.Image?) = i?.let { BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }
        val layout = ContractLayout(doc, bmp(sig), if (sealOnly) null else bmp(seal), settings.sealOverSignature)
        // DOCX först, sedan PDF: PDF:en är aldrig äldre än DOCX-filen när appen själv skriver dem
        if (docx) {
            val uri = storage.createBookingFile(b.id, "$base.docx", CaseStorage.mimeFor("docx"))
            storage.write(uri) { out -> DocxWriter().write(out, doc, sig, seal, settings.sealOverSignature) }
        }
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

        /**
         * Avtalet för en bokning. Före stopp: bokad tid, pris och villkor. Efter stopp: dessutom tid, pauser,
         * debiterade enheter, belopp, moms, att betala, förfallodag, betalningsuppgifter och filerna med anteckningar.
         */
        fun agreement(b: Booking, coIn: Company, files: List<CaseStorage.CaseFile>, lang: String = "en"): ContractText.Doc {
            val en = lang == "en"
            // Demo: exempel på bankuppgifter om SNC:s egna inte är ifyllda, så att demoavtalet är komplett
            val co = if (b.demo && coIn.bank.iban.isBlank()) coIn.copy(
                bank = coIn.bank.copy(bankName = "Example Bank (demo)", clearing = "5000", accountNumber = "000 000 00",
                    iban = "SE4550000000058398257466", bic = "EXMPSESS", bankgiro = "000-0000 (demo)"),
                bankgiro = "000-0000 (demo)",
            ) else coIn
            fun t(e: String, sv: String) = if (en) e else sv
            val done = b.status == Booking.Status.DONE
            val started = b.startedAt != null
            var n = 0
            fun h(e: String, sv: String) = Block.Heading("${++n}.", t(e, sv))
            val blocks = buildList {
                add(Block.Title(co.name.uppercase(), t("Assignment Agreement", "Uppdragsavtal"), t("Assignment with the CEO of SNC", "Uppdrag med SNC:s vd") + " – ${b.id}"))
                add(Block.Para(listOf(Span(t(
                    "This agreement covers the assignment below. It is charged at the agreed rate ${b.perUnitText(true)}, excluding ${b.vatPercent} % VAT. Payment terms are ${co.paymentDays} days net from the date the assignment was completed.",
                    "Detta avtal gäller uppdraget nedan. Det debiteras med överenskommet pris ${b.perUnitText(false)}, exklusive ${b.vatPercent} % moms. Betalningsvillkor ${co.paymentDays} dagar netto från dagen uppdraget avslutades.")))))
                add(h("ASSIGNMENT", "UPPDRAG"))
                add(Block.Table(listOf(t("Item", "Uppgift"), t("Details", "Detaljer")), listOf(
                    listOf(t("Booking no.", "Bokningsnummer"), b.id),
                    listOf(t("Booked", "Bokat"), b.whenText(en)),
                    listOf(t("Place", "Plats"), or(b.place)),
                    listOf(t("Client", "Kund"), client(b, en)),
                ) + listOfNotNull(
                    b.address.takeIf { it.isNotBlank() }?.let { listOf(t("Address", "Adress"), it) },
                    b.phone.takeIf { it.isNotBlank() }?.let { listOf(t("Phone", "Telefon"), it) },
                    b.email.takeIf { it.isNotBlank() }?.let { listOf(t("Email", "E-post"), it) },
                ) + listOf(
                    listOf(t("Assignment", "Uppdrag"), or(b.assignment)),
                    listOf(t("Equipment", "Utrustning"), or(b.equipmentText(en))),
                    listOf(t("Rate", "Pris"), b.money(b.ratePerHour, en) + " " + b.perUnitText(en) + t(" (excl. VAT)", " (exkl. moms)")),
                ), listOf(0.30f, 0.70f)))
                add(h("TIME AND PRICE", "TID OCH PRIS"))
                if (!started) add(Block.Para(listOf(Span(t(
                    "The timer starts automatically at the booked start time and stops at the booked end time. The amount is calculated when the assignment has been completed.",
                    "Timern startar automatiskt på bokad starttid och stannar på bokad sluttid. Beloppet räknas ut när uppdraget är avslutat.")))))
                else {
                    val p = b.pauseSeconds()
                    add(Block.Table(listOf(t("Item", "Uppgift"), t("Details", "Detaljer")), listOfNotNull(
                        listOf(t("Started", "Startat"), b.startedAt!!.withNano(0).toString().replace('T', ' ')),
                        listOf(t("Stopped", "Stoppat"), b.stoppedAt?.withNano(0)?.toString()?.replace('T', ' ') ?: t("ongoing", "pågår")),
                        if (p > 0) listOf(t("Pauses (not charged)", "Pauser (debiteras inte)"), "${p / 3600} h ${(p / 60) % 60} min") else null,
                        listOf(t("Time worked", "Arbetad tid"), b.durationText()),
                        listOf(t("Charged", "Debiteras"), b.hoursText(en) + " × " + b.money(b.ratePerHour, en)),
                    ), listOf(0.30f, 0.70f)))
                    add(Block.Table(listOf(t("Amount", "Belopp"), ""), listOf(
                        listOf(t("Amount excl. VAT", "Summa exkl. moms"), b.money(b.amount(), en)),
                        listOf(t("VAT ", "Moms ") + "${b.vatPercent} %", b.money(b.vat(), en)),
                        listOf(t("Total to pay", "Att betala"), b.money(b.total(), en)),
                    ), listOf(0.30f, 0.70f)))
                }
                add(h("PAYMENT", "BETALNING"))
                if (done) {
                    val date = b.stoppedAt!!.toLocalDate()
                    add(Block.Para(listOf(Span(t(
                        "Please pay ${b.money(b.total(), true)} by ${date.plusDays(co.paymentDays.toLong()).format(D)} and state ${b.id} as reference.",
                        "Betala ${b.money(b.total(), false)} senast ${date.plusDays(co.paymentDays.toLong()).format(D)} och ange ${b.id} som referens.")))))
                } else add(Block.Para(listOf(Span(t("Payment ${co.paymentDays} days net after the assignment, with ${b.id} as reference.",
                    "Betalning ${co.paymentDays} dagar netto efter uppdraget, med ${b.id} som referens.")))))
                add(ContractText.paymentDetails(co, en, b.id))
                if (files.isNotEmpty() || b.notes.isNotBlank()) {
                    add(h("FILES AND NOTES", "FILER OCH ANTECKNINGAR"))
                    if (files.isNotEmpty()) add(Block.Table(listOf(t("File", "Fil"), t("Size", "Storlek"), t("Note", "Anteckning")), files.map { f ->
                        val kb = f.sizeBytes / 1024
                        listOf(f.name, if (kb > 1024) "%.1f MB".format(java.util.Locale.ROOT, kb / 1024.0) else "$kb kB", or(b.fileNotes[f.name] ?: ""))
                    }, listOf(0.42f, 0.14f, 0.44f)))
                    if (b.notes.isNotBlank()) add(Block.Para(listOf(Span(t("Notes: ", "Anteckningar: "), true), Span(b.notes))))
                }
                add(h("PARTIES", "PARTER"))
                add(Block.Para(listOf(Span(t("${co.name}, company reg. no. ${co.orgNumber}, represented by ${co.ceoName}, CEO. www.${co.website}",
                    "${co.name}, org.nr ${co.orgNumber}, företrätt av ${co.ceoName}, vd. www.${co.website}")))))
                add(Block.PlaceDate(t("Place:", "Ort:"), b.place, t("Date:", "Datum:"), (b.stoppedAt?.toLocalDate() ?: java.time.LocalDate.now()).format(D)))
                add(Block.Signatures(t("For Scandinavian Nexum\nConsulting AB (SNC)", "För Scandinavian Nexum\nConsulting AB (SNC)"), t("For the Client", "För Kunden"), t("Signature", "Underskrift"),
                    "${co.ceoName} " + t("CEO", "VD"), t("Company reg. no. ", "Org.nr ") + co.orgNumber, t("Name in block letters", "Namnförtydligande"), t("Title", "Titel")))
            }
            return ContractText.Doc(blocks, header(co, en), "${co.name} – " + t("Assignment Agreement", "Uppdragsavtal") + " ${b.id}", t("Page", "Sida"), t("of", "av"))
        }
    }
}

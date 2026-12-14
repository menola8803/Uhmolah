package se.snc.uhmolah.contract

import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.Rate
import se.snc.uhmolah.domain.Source

/** Företagsuppgifter (SNC). */
data class Company(
    val name: String = "Scandinavian Nexum Consulting AB",
    val orgNumber: String = "559581-2412",
    val ceoName: String = "Claes Shakoor Sundman",
    val bankgiro: String = "[BANKGIRO]",
    val paymentDays: Int = 30,
    val website: String = "snc.center",
    val bank: BankDetails = BankDetails(),
) {
    val iban: String get() = bank.iban
    val bic: String get() = bank.bic
    val bankName: String get() = bank.bankName
    /** IBAN i grupper om fyra: SE45 5000 0000 0583 9825 7466. */
    val ibanFormatted: String get() = bank.ibanFormatted

    /** Momsregistreringsnummer: SE + org.nr (10 siffror) + 01. */
    val vatNumber: String
        get() = orgNumber.filter(Char::isDigit).takeIf { it.length == 10 }?.let { "SE${it}01" } ?: "[MOMSREG.NR]"
}

/**
 * Bankuppgifter för betalning. Sparas under Inställningar › Bankuppgifter och skrivs in i avtalet
 * (punkt 7.4) och fakturan. Ändras de, i Inställningar eller via Justera i ett dokument, sparas de på
 * båda ställena och dokumenten skrivs om.
 */
data class BankDetails(
    val accountHolder: String = "Scandinavian Nexum Consulting AB",
    val bankName: String = "",
    val clearing: String = "",
    val accountNumber: String = "",
    val iban: String = "",
    val bic: String = "",
    val bankgiro: String = "",
) {
    val ibanFormatted: String get() = iban.filterNot(Char::isWhitespace).uppercase().chunked(4).joinToString(" ")
}

/** Byggstenar i avtalet. Samma struktur ritas som PDF, Word, ODT och bild. */
sealed interface Block {
    data class Title(val company: String, val title: String, val subtitle: String) : Block
    data class Para(val spans: List<Span>) : Block
    data class Heading(val num: String, val text: String) : Block
    data class Clause(val num: String, val spans: List<Span>) : Block
    data class Bullets(val items: List<String>) : Block
    data class Table(val header: List<String>, val rows: List<List<String>>, val weights: List<Float>) : Block
    data class PlaceDate(val placeLabel: String, val place: String, val dateLabel: String, val date: String) : Block
    data class Signatures(
        val companyTitle: String, val counterpartyTitle: String, val signatureLabel: String,
        val ceoLine: String, val regLine: String, val nameLabel: String, val titleLabel: String,
    ) : Block
}

data class Span(val text: String, val bold: Boolean = false)

private fun t(text: String) = listOf(Span(text))

/**
 * Avtalet byggt efter SNC:s dokument "Interaction and Advisory Fee Agreement":
 * samma rubriker, tabeller och ordning, ifyllt med ärendets uppgifter och appens prisregler.
 */
object ContractText {

    /** Avtalet skrivs alltid på engelska (som SNC:s dokument "Interaction and Advisory Fee Agreement"). */
    const val LANGUAGE = "en"

    /** Filnamn utan ändelse: Agreement_UHM-2026-000004. */
    fun fileBase(record: CaseRecord) = "Agreement_${record.serial}"

    class Doc(val blocks: List<Block>, val headerRight: String, val footer: String, val pageWord: String, val ofWord: String)

    fun title(record: CaseRecord, lang: String = "sv") =
        if (lang == "en") "Interaction and Advisory Fee Agreement – ${record.serial}" else "Avtal om arvode för interaktion och rådgivning – ${record.serial}"

    /**
     * [created] = filerna som appen skapar för ärendet (avtal .docx/.pdf och faktura), se [createdFiles].
     * De listas i en egen tabell under de använda filerna.
     */
    fun build(
        r: CaseRecord, co: Company, lang: String = "sv",
        media: List<se.snc.uhmolah.domain.MediaFileInfo> = emptyList(),
        created: List<String> = emptyList(),
    ): Doc {
        val en = lang == "en"
        val d = if (en) english(r, co) else swedish(r, co)
        val tables = listOfNotNull(mediaTable(r, media, en), createdTable(created, en))
        return d.withTables(tables)
    }

    /** Filerna som skapas för ärendet: Agreement_….docx, Agreement_….pdf och fakturan. */
    fun createdFiles(r: CaseRecord, invoiceFileName: String) =
        listOf("${fileBase(r)}.docx", "${fileBase(r)}.pdf", invoiceFileName)

    /** Lägger tabellerna över filer direkt efter tabellen i punkt 11. */
    private fun Doc.withTables(tables: List<Block>): Doc {
        val i = blocks.indexOfFirst { it is Block.Heading && it.num == "11." }
        if (i < 0) return this
        val at = blocks.drop(i).indexOfFirst { it is Block.Table }.let { if (it < 0) i + 1 else i + it + 1 }
        return Doc(blocks.take(at) + tables + blocks.drop(at), headerRight, footer, pageWord, ofWord)
    }

    /** Skapade filer med typ. Storlek anges inte: avtalet kan inte veta sin egen storlek innan det är skrivet. */
    private fun createdTable(created: List<String>, en: Boolean): Block.Table? {
        if (created.isEmpty()) return null
        fun type(name: String) = when {
            name.startsWith("Agreement_") && name.endsWith(".docx") -> if (en) "Agreement (Word)" else "Avtal (Word)"
            name.startsWith("Agreement_") && name.endsWith(".pdf") -> if (en) "Agreement (PDF)" else "Avtal (PDF)"
            name.startsWith("Invoice_") || name.startsWith("Faktura_") -> if (en) "Invoice (PDF)" else "Faktura (PDF)"
            else -> name.substringAfterLast('.').uppercase()
        }
        return Block.Table(
            if (en) listOf("File created", "Type") else listOf("Skapad fil", "Typ"),
            created.map { listOf(it, type(it)) },
            listOf(0.72f, 0.28f),
        )
    }

    /** Filerna som användes i ärendet och deras storlek. Filnamnet visar om det är röst (R), video (V) eller bild (S/B). */
    private fun mediaTable(r: CaseRecord, media: List<se.snc.uhmolah.domain.MediaFileInfo>, en: Boolean): Block.Table {
        val lang = if (en) "en" else "sv"
        val rows = if (media.isNotEmpty()) media.map { listOf(it.name, it.sizeText(lang)) }
            else r.files.map { listOf(it, "–") }
        return Block.Table(
            if (en) listOf("File used", "Size") else listOf("Använd fil", "Storlek"),
            rows.ifEmpty { listOf(listOf("–", "–")) },
            listOf(0.72f, 0.28f),
        )
    }

    private fun or(v: String?, ph: String) = v?.takeIf { it.isNotBlank() } ?: ph

    private fun channel(s: Source, en: Boolean) = when (s) {
        Source.PHONE_CALL -> if (en) "Telephone call" else "Telefonsamtal"
        Source.APP_CALL -> if (en) "App call (WhatsApp)" else "Appsamtal (WhatsApp)"
        Source.MICROPHONE -> if (en) "Voice recording (microphone)" else "Röstinspelning (mikrofon)"
        Source.MEDIA -> if (en) "Screen recording (picture and sound from the phone)" else "Skärminspelning (bild och ljud från mobilen)"
        Source.DUAL_VIDEO -> if (en) "Video, front and back camera" else "Video, fram- och bakkamera"
    }

    fun rateName(rate: Rate, en: Boolean) =
        if (rate == Rate.CRITICAL) (if (en) "Critical situation" else "Kritiskt läge")
        else (if (en) "Standard interaction and advice" else "Standardinteraktion och rådgivning")

    private fun sek(v: Long, en: Boolean) = if (en) "SEK " + Billing.formatSek(v).removeSuffix(" kr") else Billing.formatSek(v)

    private fun interactionRows(r: CaseRecord, en: Boolean): List<List<String>> {
        val b = r.billing
        val stamp = CaseRecord.STAMP
        val rows = listOf(
            (if (en) "Serial number" else "Serienummer") to r.serial.toString(),
            (if (en) "Channel" else "Kanal") to r.channel.label(if (en) "en" else "sv"),
            (if (en) "Counterparty" else "Motpart") to or(listOf(r.counterpartName, r.organisation).filter { it.isNotBlank() }.joinToString(", "), "–"),
            (if (en) "Telephone" else "Telefon") to or(r.phoneNumber, "–"),
            "Start" to r.start.format(stamp).let { if (en) it.replace("kl.", "at") else it },
            (if (en) "Stop" else "Stopp") to (r.stop?.format(stamp)?.let { if (en) it.replace("kl.", "at") else it } ?: "–"),
            (if (en) "Place" else "Plats") to or(r.place, "–"),
            (if (en) "Total time" else "Total tid") to Billing.formatDuration(b.totalSeconds),
            (if (en) "Information period" else "Informationstid") to "${b.infoSeconds} s " + if (en) "(free of charge)" else "(ingen avgift)",
            (if (en) "Time charged" else "Debiterad tid") to "${b.startedMinutes} " + when {
                en -> if (b.startedMinutes == 1L) "commenced minute" else "commenced minutes"
                else -> if (b.startedMinutes == 1L) "påbörjad minut" else "påbörjade minuter"
            },
            (if (en) "Type of interaction" else "Typ av interaktion") to "${rateName(r.rate, en)} – ${sek(b.pricePerMinute, en)} " + if (en) "per minute" else "per minut",
            (if (en) "Amount excl. VAT" else "Summa exkl. moms") to sek(b.amountSek, en),
            (if (en) "VAT" else "Moms") + " ${Billing.VAT_PERCENT} %" to sek(b.vatSek, en),
            (if (en) "Total incl. VAT" else "Att betala inkl. moms") to sek(b.totalInclVatSek, en),
        )
        return rows.map { listOf(it.first, it.second) }
    }

    /** Betalningsuppgifter: kontohavare, bank, IBAN, BIC/SWIFT, bankgiro och referens. */
    /** Betalningsuppgifterna som tabell, även för fakturan. */
    fun paymentBlock(r: CaseRecord, co: Company, en: Boolean) = paymentTable(r, co, en)

    private fun paymentTable(r: CaseRecord, co: Company, en: Boolean) = Block.Table(
        if (en) listOf("Payment details", "") else listOf("Betalningsuppgifter", ""),
        listOfNotNull(
            (if (en) "Account holder" else "Kontohavare") to or(co.bank.accountHolder, co.name),
            // Tomma fält (inte ifyllda under Inställningar › Bankuppgifter) visas inte i avtal och faktura.
            co.bank.bankName.takeIf { it.isNotBlank() }?.let { "Bank" to it },
            if (co.bank.clearing.isNotBlank() || co.bank.accountNumber.isNotBlank())
                (if (en) "Clearing / account no." else "Clearing / kontonummer") to listOf(co.bank.clearing, co.bank.accountNumber).filter { it.isNotBlank() }.joinToString(" / ")
            else null,
            co.ibanFormatted.takeIf { it.isNotBlank() }?.let { "IBAN" to it },
            co.bic.takeIf { it.isNotBlank() }?.let { "BIC/SWIFT" to it },
            co.bank.bankgiro.takeIf { it.isNotBlank() && !it.startsWith("[") }?.let { "Bankgiro" to it },
            (if (en) "Payment reference" else "Betalningsreferens") to r.serial.toString(),
        ).map { listOf(it.first, it.second) },
        listOf(0.34f, 0.66f),
    )

    private fun counterpartName(r: CaseRecord) =
        or(listOf(r.counterpartName, r.organisation).filter { it.isNotBlank() }.joinToString(", "), "______________________")

    private fun english(r: CaseRecord, co: Company): Doc {
        val info = r.infoSeconds
        val blocks = listOf(
            Block.Title(co.name.uppercase(), "Interaction and Advisory Fee Agreement", "Billing for Interaction with and Advice from the CEO of SNC"),
            Block.Para(listOf(
                Span("This Interaction and Advisory Fee Agreement (the “"), Span("Agreement", true),
                Span("”) sets out the terms under which ${co.name} (“"), Span("SNC", true), Span("” or the “"), Span("Company", true),
                Span("”) charges for interaction with, and advice provided by, its CEO, ${co.ceoName} (the “"), Span("CEO", true),
                Span("”). The CEO's time is a business resource of SNC, and time spent on matters raised by the Counterparty is time taken from the CEO's work for SNC."),
            )),
            Block.Heading("1.", "PARTIES"),
            Block.Table(listOf("Party", "Details"), listOf(
                listOf("Company", "${co.name}\nCompany registration number: ${co.orgNumber}\nRepresented by: ${co.ceoName}, CEO\nWebsite: www.${co.website}"),
                listOf("Counterparty", "Name / Company name: ${counterpartName(r)}\n" +
                    "Personal ID no./Company reg. no.: ${or(r.orgNumber, "________________")}\nAddress: ______________________\n" +
                    "E-mail / Telephone: ${or(r.phoneNumber, "______________________")}\nContact person: ${or(r.counterpartName, "______________________")}"),
            ), listOf(0.29f, 0.71f)),
            Block.Heading("2.", "SCOPE"),
            Block.Clause("2.1", t("This Agreement applies to all interaction with, and all advice provided by, the CEO at the request or initiative of the Counterparty, irrespective of the channel used.")),
            Block.Clause("2.2", t("Chargeable interaction includes, without limitation:")),
            Block.Bullets(listOf("e-mail correspondence;", "chat and messaging services;", "Application installation of a third party;", "telephone and video calls;",
                "meetings, whether physical or digital;", "discussions, consultations and advice, whether formal or informal;",
                "document handling, including reading, reviewing, drafting, editing and commenting on documents.")),
            Block.Clause("2.3", t("Time spent on preparation and follow-up that is directly related to an interaction is chargeable as part of that interaction.")),
            Block.Heading("3.", "INFORMATION PERIOD AND RECORDING"),
            Block.Clause("3.1", t("The first $info seconds of each call or interaction are an information period and are free of charge.")),
            Block.Clause("3.2", t("During the information period the Counterparty is informed that the interaction is recorded and charged in accordance with this Agreement once the information period has passed.")),
            Block.Clause("3.3", t("When the information period has passed, recording and charging start. The timer stops when the call ends or when it is stopped manually.")),
            Block.Heading("4.", "FEES"),
            Block.Table(listOf("Type of interaction", "Fee"), listOf(
                listOf("Standard interaction and advice", "SEK 9 per minute (excl. VAT)"),
                listOf("Critical situations (see section 5)", "SEK 200 per minute (excl. VAT)"),
                listOf("Information period ($info seconds)", "Free of charge"),
            ), listOf(0.46f, 0.54f)),
            Block.Clause("4.1", t("Time is charged per commenced minute after the information period, based on the time recorded by SNC.")),
            Block.Clause("4.2", t("VAT and any other applicable taxes are added to all fees in accordance with applicable law.")),
            Block.Heading("5.", "CRITICAL SITUATIONS – SEK 200 PER MINUTE"),
            Block.Clause("5.1", t("A critical situation exists where the Counterparty's request or conduct requires the CEO's immediate or prioritised attention and thereby prevents the CEO from carrying out his work for SNC. Examples include urgent demands for an immediate response, escalations, unscheduled interruptions and requests made outside agreed times.")),
            Block.Clause("5.2", listOf(Span("Interaction in a critical situation is charged at "), Span("SEK 200 (two hundred Swedish kronor) per minute", true), Span(", excluding VAT."))),
            Block.Clause("5.3", t("The CEO decides whether a situation is critical. Where reasonably practicable, the Counterparty shall be informed before or at the start of the interaction that the critical-situation rate applies.")),
            Block.Heading("6.", "RELATIONSHIP TO ASSIGNMENT AGREEMENTS"),
            Block.Clause("6.1", t("Fees under this Agreement are charged in addition to, and separately from, any assignment agreement or other service agreement between the Counterparty and SNC or ${co.ceoName}.")),
            Block.Clause("6.2", t("Where an assignment agreement exists, SNC may, where required, also charge fees under this Agreement for interaction and advice that falls outside, or goes beyond, what is expressly covered and paid for under that assignment agreement.")),
            Block.Clause("6.3", t("This Agreement does not limit any fees or rights under an existing assignment agreement.")),
            Block.Heading("7.", "INVOICING AND PAYMENT"),
            Block.Clause("7.1", t("SNC invoices chargeable time monthly in arrears, or after each interaction, at SNC's discretion. Each invoice shall state the date, channel, type of interaction and time charged.")),
            Block.Clause("7.2", t("Payment terms are thirty (30) days net from the invoice date.")),
            Block.Clause("7.3", t("Any objection to an invoice must be submitted in writing within five (5) days of the invoice date. Otherwise, the invoice is deemed accepted.")),
            Block.Clause("7.4", t("Payment shall be made to the account below, stating the serial number ${r.serial} as reference. Payments from abroad are made by IBAN and BIC/SWIFT.")),
            paymentTable(r, co, en = true),
            Block.Heading("8.", "CONFIDENTIALITY AND DATA PROTECTION"),
            Block.Clause("8.1", t("Both parties shall keep confidential any information received from the other party in connection with this Agreement, unless the information is already public or disclosure is required by law.")),
            Block.Clause("8.2", t("Personal data shall be processed in accordance with the General Data Protection Regulation (GDPR) and other applicable data protection laws.")),
            Block.Heading("9.", "TERM AND TERMINATION"),
            Block.Clause("9.1", t("This Agreement takes effect on the date of signature and remains in force until terminated.")),
            Block.Clause("9.2", t("Either party may terminate this Agreement by written notice. Termination takes effect on receipt of the notice.")),
            Block.Clause("9.3", t("Fees for interaction that took place before termination remain payable after termination.")),
            Block.Heading("10.", "GOVERNING LAW AND DISPUTES"),
            Block.Clause("10.1", t("This Agreement is governed by the laws of Sweden.")),
            Block.Clause("10.2", t("Any dispute arising from this Agreement shall be settled by a Swedish general court.")),
            Block.Clause("10.3", t("Any amendment or addition to this Agreement must be made in writing and signed by both parties.")),
            Block.Heading("11.", "SNC CEO DETAILS – RECORDED INTERACTION"),
            Block.Table(listOf("Item", "Details"), interactionRows(r, true), listOf(0.34f, 0.66f)),
            Block.Heading("12.", "PLACE, DATE AND SIGNATURES"),
            Block.Para(t("This Agreement has been executed in two (2) identical copies, of which each party has received one.")),
            Block.PlaceDate("Place:", or(r.place, ""), "Date:", (r.stop ?: r.start).toLocalDate().toString()),
            Block.Signatures("For Scandinavian Nexum\nConsulting AB (SNC)", "For the Counterparty", "Signature",
                "${co.ceoName} CEO", "Company reg. no. ${co.orgNumber}", "Name in block letters", "Title"),
        )
        return Doc(blocks, "Org. no. ${co.orgNumber}  |  ${co.website}", "${co.name} – Interaction and Advisory Fee Agreement", "Page", "of")
    }

    private fun swedish(r: CaseRecord, co: Company): Doc {
        val info = r.infoSeconds
        val blocks = listOf(
            Block.Title(co.name.uppercase(), "Avtal om arvode för interaktion och rådgivning", "Debitering för interaktion med och rådgivning från SNC:s VD"),
            Block.Para(listOf(
                Span("Detta avtal om arvode för interaktion och rådgivning (”"), Span("Avtalet", true),
                Span("”) anger villkoren för hur ${co.name} (”"), Span("SNC", true), Span("” eller ”"), Span("Bolaget", true),
                Span("”) debiterar för interaktion med, och rådgivning från, sin VD ${co.ceoName} (”"), Span("VD", true),
                Span("”). VD:s tid är en affärsresurs för SNC, och tid som läggs på frågor från Motparten är tid som tas från VD:s arbete för SNC."),
            )),
            Block.Heading("1.", "PARTER"),
            Block.Table(listOf("Part", "Uppgifter"), listOf(
                listOf("Bolaget", "${co.name}\nOrganisationsnummer: ${co.orgNumber}\nFöreträds av: ${co.ceoName}, VD\nWebbplats: www.${co.website}"),
                listOf("Motpart", "Namn / Företagsnamn: ${counterpartName(r)}\n" +
                    "Person-/organisationsnummer: ${or(r.orgNumber, "________________")}\nAdress: ______________________\n" +
                    "E-post / Telefon: ${or(r.phoneNumber, "______________________")}\nKontaktperson: ${or(r.counterpartName, "______________________")}"),
            ), listOf(0.29f, 0.71f)),
            Block.Heading("2.", "OMFATTNING"),
            Block.Clause("2.1", t("Avtalet gäller all interaktion med, och all rådgivning från, VD på Motpartens begäran eller initiativ, oavsett vilken kanal som används.")),
            Block.Clause("2.2", t("Debiterbar interaktion omfattar bland annat:")),
            Block.Bullets(listOf("e-postkorrespondens;", "chatt och meddelandetjänster;", "installation av applikationer åt tredje part;", "telefon- och videosamtal;",
                "möten, fysiska eller digitala;", "diskussioner, konsultationer och rådgivning, formella eller informella;",
                "dokumenthantering, inklusive att läsa, granska, skriva, redigera och kommentera dokument.")),
            Block.Clause("2.3", t("Tid för förberedelse och uppföljning som har direkt samband med en interaktion debiteras som en del av den interaktionen.")),
            Block.Heading("3.", "INFORMATIONSTID OCH INSPELNING"),
            Block.Clause("3.1", t("De första $info sekunderna av varje samtal eller interaktion är informationstid och är kostnadsfria.")),
            Block.Clause("3.2", t("Under informationstiden informeras Motparten om att interaktionen spelas in och debiteras enligt detta Avtal när informationstiden har passerat.")),
            Block.Clause("3.3", t("När informationstiden har passerat startar inspelning och debitering. Timern stoppas när samtalet avslutas eller när den stoppas manuellt.")),
            Block.Heading("4.", "ARVODEN"),
            Block.Table(listOf("Typ av interaktion", "Arvode"), listOf(
                listOf("Standardinteraktion och rådgivning", "9 kr per minut (exkl. moms)"),
                listOf("Kritiska situationer (se punkt 5)", "200 kr per minut (exkl. moms)"),
                listOf("Informationstid ($info sekunder)", "Kostnadsfri"),
            ), listOf(0.46f, 0.54f)),
            Block.Clause("4.1", t("Tid debiteras per påbörjad minut efter informationstiden, baserat på den tid som SNC har registrerat.")),
            Block.Clause("4.2", t("Moms och andra tillämpliga skatter tillkommer på alla arvoden enligt gällande lag.")),
            Block.Heading("5.", "KRITISKA SITUATIONER – 200 KR PER MINUT"),
            Block.Clause("5.1", t("En kritisk situation föreligger när Motpartens begäran eller agerande kräver VD:s omedelbara eller prioriterade uppmärksamhet och därmed hindrar VD från att utföra sitt arbete för SNC. Exempel är krav på omedelbart svar, eskaleringar, oplanerade avbrott och förfrågningar utanför överenskomna tider.")),
            Block.Clause("5.2", listOf(Span("Interaktion i en kritisk situation debiteras med "), Span("200 kr (tvåhundra svenska kronor) per minut", true), Span(", exklusive moms."))),
            Block.Clause("5.3", t("VD avgör om en situation är kritisk. När det är praktiskt möjligt ska Motparten informeras före eller i början av interaktionen om att taxan för kritiska situationer gäller.")),
            Block.Heading("6.", "FÖRHÅLLANDE TILL UPPDRAGSAVTAL"),
            Block.Clause("6.1", t("Arvoden enligt detta Avtal debiteras utöver, och separat från, eventuella uppdragsavtal eller andra tjänsteavtal mellan Motparten och SNC eller ${co.ceoName}.")),
            Block.Clause("6.2", t("Om ett uppdragsavtal finns får SNC vid behov även debitera arvode enligt detta Avtal för interaktion och rådgivning som faller utanför, eller går utöver, det som uttryckligen omfattas och betalas enligt uppdragsavtalet.")),
            Block.Clause("6.3", t("Detta Avtal begränsar inte arvoden eller rättigheter enligt ett befintligt uppdragsavtal.")),
            Block.Heading("7.", "FAKTURERING OCH BETALNING"),
            Block.Clause("7.1", t("SNC fakturerar debiterbar tid månadsvis i efterskott, eller efter varje interaktion, enligt SNC:s bedömning. Varje faktura ska ange datum, kanal, typ av interaktion och debiterad tid.")),
            Block.Clause("7.2", t("Betalningsvillkor är trettio (30) dagar netto från fakturadatum.")),
            Block.Clause("7.3", t("Invändningar mot en faktura ska lämnas skriftligen inom fem (5) dagar från fakturadatum. Annars anses fakturan godkänd.")),
            Block.Clause("7.4", t("Betalning görs till kontot nedan med serienumret ${r.serial} som referens. Betalning från utlandet görs med IBAN och BIC/SWIFT.")),
            paymentTable(r, co, en = false),
            Block.Heading("8.", "SEKRETESS OCH DATASKYDD"),
            Block.Clause("8.1", t("Båda parter ska hålla information som mottagits från den andra parten i samband med detta Avtal konfidentiell, om inte informationen redan är offentlig eller ska lämnas ut enligt lag.")),
            Block.Clause("8.2", t("Personuppgifter ska behandlas enligt dataskyddsförordningen (GDPR) och annan tillämplig dataskyddslagstiftning.")),
            Block.Heading("9.", "GILTIGHET OCH UPPSÄGNING"),
            Block.Clause("9.1", t("Avtalet gäller från undertecknandet och tills vidare.")),
            Block.Clause("9.2", t("Vardera parten får säga upp Avtalet skriftligen. Uppsägningen gäller när den har mottagits.")),
            Block.Clause("9.3", t("Arvoden för interaktion som ägt rum före uppsägningen ska betalas även efter uppsägningen.")),
            Block.Heading("10.", "TILLÄMPLIG LAG OCH TVISTER"),
            Block.Clause("10.1", t("Svensk lag ska tillämpas på detta Avtal.")),
            Block.Clause("10.2", t("Tvister med anledning av detta Avtal ska avgöras av svensk allmän domstol.")),
            Block.Clause("10.3", t("Ändringar eller tillägg till detta Avtal ska göras skriftligen och undertecknas av båda parter.")),
            Block.Heading("11.", "SNC CEO-UPPGIFTER – REGISTRERAD INTERAKTION"),
            Block.Table(listOf("Uppgift", "Detaljer"), interactionRows(r, false), listOf(0.34f, 0.66f)),
            Block.Heading("12.", "ORT, DATUM OCH UNDERSKRIFTER"),
            Block.Para(t("Avtalet har upprättats i två (2) likalydande exemplar, av vilka parterna har tagit var sitt.")),
            Block.PlaceDate("Ort:", or(r.place, ""), "Datum:", (r.stop ?: r.start).toLocalDate().toString()),
            Block.Signatures("För Scandinavian Nexum\nConsulting AB (SNC)", "För Motparten", "Underskrift",
                "${co.ceoName} VD", "Org.nr ${co.orgNumber}", "Namnförtydligande", "Titel"),
        )
        return Doc(blocks, "Org.nr ${co.orgNumber}  |  ${co.website}", "${co.name} – Avtal om arvode för interaktion och rådgivning", "Sida", "av")
    }
}

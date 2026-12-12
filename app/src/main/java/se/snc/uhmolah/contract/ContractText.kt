package se.snc.uhmolah.contract

import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord

/** Standardavtalet: "SNC – Avtal om arvode". Fältvärden som saknas visas inom hakparentes. */
data class Company(
    val name: String = "Scandinavian Nexum Consulting AB",
    val orgNumber: String = "[ORG.NR]",
    val ceoName: String = "[CEO NAMN]",
    val bankgiro: String = "[BANKGIRO]",
    val paymentDays: Int = 30,
) {
    /** Momsregistreringsnummer: SE + org.nr (10 siffror) + 01. */
    val vatNumber: String
        get() = orgNumber.filter(Char::isDigit).takeIf { it.length == 10 }?.let { "SE${it}01" } ?: "[MOMSREG.NR]"
}

object ContractText {

    data class Section(val title: String, val body: List<String>)

    fun title(record: CaseRecord) = "Avtal om arvode – ${record.serial}"

    fun sections(record: CaseRecord, company: Company = Company()): List<Section> {
        val b = record.billing
        fun or(v: String?, ph: String) = v?.takeIf { it.isNotBlank() } ?: ph
        val stop = record.stop
        return listOf(
            Section(
                "1. Parter",
                listOf(
                    "Uppdragsgivare: ${company.name}, org.nr ${company.orgNumber}.",
                    "Motpart: ${or(record.counterpartName, "[NAMN]")}, ${or(record.organisation, "[FÖRETAG/INSTITUTION]")}, " +
                        "org.nr ${or(record.orgNumber, "[ORG.NR]")}, tel ${or(record.phoneNumber, "[TELEFON]")}.",
                ),
            ),
            Section(
                "2. Konsulttid och debitering",
                listOf(
                    "Enligt direktiv från SNC:s CEO är den första minuten informativ: motparten informeras om att " +
                        "samtalet är konsulttid. Debitering sker från första sekunden med ${Billing.PRICE_PER_MINUTE_SEK} kr per minut, " +
                        "och varje påbörjad minut faktureras som en hel minut. Priset är exklusive moms; ${Billing.VAT_PERCENT} % moms tillkommer. Beräkning, se punkt 4.",
                ),
            ),
            Section(
                "3. SNC CEO-uppgifter",
                listOf(
                    "CEO: ${company.ceoName}",
                    "Serienummer: ${record.serial}",
                    "Namn: ${or(record.counterpartName, "[NAMN]")}",
                    "Företag/institution: ${or(record.organisation, "[FÖRETAG/INSTITUTION]")}",
                    "Org.nr: ${or(record.orgNumber, "[ORG.NR]")}",
                    "Telefon: ${or(record.phoneNumber, "[TELEFON]")}",
                    "Start: ${record.start.format(CaseRecord.STAMP)}",
                    "Stopp: ${stop?.format(CaseRecord.STAMP) ?: "[PÅGÅR]"}",
                    "Plats: ${or(record.place, "[PLATS]")}",
                ) + record.files.map { "Fil: $it" },
            ),
            Section(
                "4. Uträkning av tid och pris",
                listOf(
                    "Total samtalstid: ${Billing.formatDuration(b.totalSeconds)}",
                    "Påbörjade minuter: ${b.startedMinutes} min",
                    "Pris per minut: ${Billing.formatSek(b.pricePerMinute)}",
                    "Summa exkl. moms: ${b.startedMinutes} × ${Billing.formatSek(b.pricePerMinute)} = ${Billing.formatSek(b.amountSek)}",
                    "Moms ${Billing.VAT_PERCENT} %: ${Billing.formatSek(b.vatSek)}",
                    "Att fakturera inkl. moms: ${Billing.formatSek(b.totalInclVatSek)}",
                ),
            ),
        )
    }
}

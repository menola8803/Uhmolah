package se.snc.uhmolah.service

import android.content.Context
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.contract.BankDetails
import se.snc.uhmolah.storage.CaseArchive

/**
 * Sparar bankuppgifterna i Inställningar och skriver om avtal (.docx, .pdf) och faktura för alla ärenden,
 * så att Inställningar och dokumenten alltid visar samma uppgifter. Används både från
 * Inställningar › Bankuppgifter och när bankuppgifterna justeras i ett dokument. Returnerar antal ärenden.
 */
object BankUpdate {
    fun apply(context: Context, bank: BankDetails): Int {
        AppSettings(context).bank = bank
        val cases = CaseArchive(context).all().filter { it.stop != null }
        cases.forEach { RecorderService.writeCaseDocuments(context, it) }
        return cases.size
    }
}

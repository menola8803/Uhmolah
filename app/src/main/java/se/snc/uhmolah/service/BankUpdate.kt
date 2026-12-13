package se.snc.uhmolah.service

import android.content.Context
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.contract.BankDetails

/**
 * Sparar SNC:s bankuppgifter i Inställningar. De läggs in i nya avtal och fakturor (och i det avtal som
 * justeras). Tidigare, redan skickade dokument ändras inte.
 */
object BankUpdate {
    fun apply(context: Context, bank: BankDetails): Int {
        AppSettings(context).bank = bank
        return 0
    }
}

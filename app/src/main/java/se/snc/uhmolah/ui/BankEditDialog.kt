package se.snc.uhmolah.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.contract.BankDetails
import se.snc.uhmolah.domain.Iban
import se.snc.uhmolah.ui.theme.LocalUhm

/**
 * ✎ Bankuppgifter under ett dokument: IBAN, BIC, bank och bankgiro kan fyllas i efteråt. Sparas som SNC:s
 * bankuppgifter (samma som Inställningar › Bankuppgifter) och [onSaved] skapar dokumenten igen med dem.
 */
@Composable
fun BankEditDialog(onDismiss: () -> Unit, onSaved: (BankDetails) -> Unit) {
    val ctx = LocalContext.current
    val c = LocalUhm.current
    val settings = remember { AppSettings(ctx) }
    val en = settings.language == "en"
    var bank by remember { mutableStateOf(settings.bank) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(if (en) "Bank details (IBAN)" else "Bankuppgifter (IBAN)", color = c.ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(bank.iban, { bank = bank.copy(iban = it.uppercase()) }, label = { Text("IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (bank.iban.isNotBlank()) Text(
                    if (Iban.isValid(bank.iban)) (if (en) "✓ Valid IBAN" else "✓ Giltigt IBAN") else (if (en) "✗ The IBAN is not valid" else "✗ IBAN är inte giltigt"),
                    color = if (Iban.isValid(bank.iban)) c.ok else c.warn, fontSize = 12.sp)
                OutlinedTextField(bank.bic, { bank = bank.copy(bic = it.uppercase()) }, label = { Text("BIC/SWIFT") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bank.bankName, { bank = bank.copy(bankName = it) }, label = { Text(if (en) "Bank" else "Bank") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bank.bankgiro, { bank = bank.copy(bankgiro = it) }, label = { Text("Bankgiro") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(if (en) "Saved as SNC's bank details; the documents are created again with them."
                    else "Sparas som SNC:s bankuppgifter; dokumenten skapas igen med dem.", color = c.mute, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { settings.bank = bank; onSaved(bank) }) {
            Text(if (en) "Save and update documents" else "Spara och uppdatera dokumenten", color = c.accentInk, fontWeight = FontWeight.ExtraBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (en) "Cancel" else "Avbryt", color = c.ink) } },
    )
}

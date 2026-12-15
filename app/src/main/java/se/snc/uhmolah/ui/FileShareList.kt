package se.snc.uhmolah.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.contract.Sharer
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.ui.theme.LocalUhm

/**
 * Alla filer i en mapp (dokument, foto, video, ljud …): kryssa i, tryck på namnet för att öppna,
 * ↗ delar en fil. Under listan: Dela valda (n) och Dela alla (N).
 */
@Composable
fun FileShareList(files: List<CaseStorage.CaseFile>, title: String, onOpen: (CaseStorage.CaseFile) -> Unit) {
    val ctx = LocalContext.current
    val c = LocalUhm.current
    val en = AppSettings(ctx).language == "en"
    val picked = remember(files.map { it.uri }) { mutableStateListOf<android.net.Uri>() }
    fun share(list: List<CaseStorage.CaseFile>) {
        if (list.isEmpty()) return
        val mime = list.map { it.mime }.distinct().singleOrNull() ?: "*/*"
        Sharer.share(ctx, list.map { it.uri }, mime, if (list.size == 1) list[0].name else title)
    }
    UhmCard {
        Text((if (en) "All files" else "Alla filer") + " (${files.size})", color = c.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
        if (files.isEmpty()) { Label(if (en) "No files yet." else "Inga filer än."); return@UhmCard }
        Row(Modifier.fillMaxWidth().clickable {
            if (picked.size == files.size) picked.clear() else { picked.clear(); picked.addAll(files.map { it.uri }) }
        }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(picked.size == files.size, null, colors = CheckboxDefaults.colors(checkedColor = c.gold, checkmarkColor = c.onGold))
            Label(if (en) "Select all" else "Markera alla")
        }
        files.forEach { f ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Checkbox(f.uri in picked, { on -> if (on) picked.add(f.uri) else picked.remove(f.uri) },
                    colors = CheckboxDefaults.colors(checkedColor = c.gold, checkmarkColor = c.onGold))
                Column(Modifier.weight(1f).clickable { onOpen(f) }) {
                    Text(f.name, color = c.accentInk, fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (f.sizeBytes > 0) Label(if (f.sizeBytes > 1024 * 1024) "%.1f MB".format(f.sizeBytes / 1048576.0) else "${(f.sizeBytes / 1024).coerceAtLeast(1)} kB")
                }
                GoldOutlineButton("↗", Modifier.width(52.dp), true) { share(listOf(f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldOutlineButton((if (en) "Share selected" else "Dela valda") + " (${picked.size})", Modifier.weight(1f), picked.isNotEmpty()) {
                share(files.filter { it.uri in picked })
            }
            GoldButton((if (en) "Share all" else "Dela alla") + " (${files.size})", Modifier.weight(1f)) { share(files) }
        }
    }
}

package se.snc.uhmolah.ui.screens

import android.content.Intent
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.contract.BookingDocs
import se.snc.uhmolah.contract.Sharer
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.Booking
import se.snc.uhmolah.storage.BookingStore
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.RowKV
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.theme.LocalUhm
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Svensk eller engelsk text efter appens språk. */
@Composable
private fun tr(sv: String, en: String): String = if (AppSettings(LocalContext.current).language == "en") en else sv

private fun isEn(c: android.content.Context) = AppSettings(c).language == "en"
private fun locale(c: android.content.Context) = if (isEn(c)) Locale.ENGLISH else Locale.forLanguageTag("sv")

private fun open(c: android.content.Context, uri: Uri, mime: String) {
    runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

// ============================================================ Kalender

/** Bokningar: månadskalender med prickar på bokade dagar, lista och + Ny bokning. */
@Composable
fun BookingsScreen(onBack: () -> Unit, onNew: (LocalDate) -> Unit, onOpen: (String) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val store = remember { BookingStore(ctx) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val bookings = store.all()
    val days = bookings.map { it.date }.toSet()
    val loc = locale(ctx)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(tr("Bokningar", "Bookings"), crumb = tr("Hem", "Home"), onBack = onBack)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton("‹", Modifier.size(56.dp, 48.dp)) { month = month.minusMonths(1); selected = null }
            Text(month.month.getDisplayName(TextStyle.FULL_STANDALONE, loc).replaceFirstChar { it.uppercase() } + " " + month.year,
                color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            PlainButton("›", Modifier.size(56.dp, 48.dp)) { month = month.plusMonths(1); selected = null }
        }
        // Veckodagar och dagar (måndag först)
        val names = (1..7).map { java.time.DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, loc) }
        Row { names.forEach { Text(it, color = c.mute, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) } }
        val first = month.atDay(1)
        val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
        val today = LocalDate.now()
        for (w in 0 until 6) {
            val weekStart = start.plusDays(w * 7L)
            if (w > 0 && weekStart.month != month.month && weekStart.isAfter(month.atEndOfMonth())) break
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (d in 0 until 7) {
                    val day = weekStart.plusDays(d.toLong())
                    val inMonth = day.month == month.month
                    val sel = day == selected
                    Box(
                        Modifier.weight(1f).height(44.dp)
                            .background(if (sel) c.gold.copy(alpha = 0.18f) else c.surface, RoundedCornerShape(10.dp))
                            .border(if (day == today || sel) 1.5.dp else 0.dp, if (day == today || sel) c.gold else c.surface, RoundedCornerShape(10.dp))
                            .clickable { selected = if (sel) null else day },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(day.dayOfMonth.toString(), color = if (inMonth) c.ink else c.mute.copy(alpha = 0.5f), fontSize = 13.sp)
                            if (day in days) Box(Modifier.size(6.dp).background(c.gold, CircleShape))
                        }
                    }
                }
            }
        }
        val list = if (selected != null) bookings.filter { it.date == selected }
            else bookings.filter { !it.date.isBefore(today) || it.status == Booking.Status.RUNNING }
        Label(if (selected != null) selected!!.toString() else tr("Kommande", "Upcoming"))
        if (list.isEmpty()) Label(tr("Inga bokningar.", "No bookings."))
        list.forEach { b -> BookingCard(b) { onOpen(b.id) } }
        GoldButton(tr("+ Ny bokning", "+ New booking")) { onNew(selected ?: today) }
        if (bookings.any { it.date.isBefore(today) && it.status != Booking.Status.RUNNING } && selected == null) {
            Label(tr("Tidigare", "Earlier"))
            bookings.filter { it.date.isBefore(today) && it.status != Booking.Status.RUNNING }.reversed().take(20).forEach { b -> BookingCard(b) { onOpen(b.id) } }
        }
        Label(tr("Sparas i Download/Uhmolah/Booking/", "Saved in Download/Uhmolah/Booking/"))
    }
}

@Composable
private fun BookingCard(b: Booking, onClick: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val loc = locale(ctx)
    UhmCard(Modifier.clickable(onClick = onClick), highlight = b.status == Booking.Status.RUNNING) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.date.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + b.date.dayOfMonth + " " +
                b.date.month.getDisplayName(TextStyle.SHORT, loc) + " · ${b.from}–${b.to}",
                color = c.ink, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text(when (b.status) {
                Booking.Status.BOOKED -> tr("Bokad", "Booked")
                Booking.Status.RUNNING -> tr("Pågår", "In progress")
                Booking.Status.DONE -> tr("Klar", "Done")
            }, color = if (b.status == Booking.Status.DONE) c.mute else c.ok, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
        Label(listOf(b.name, b.company + (if (b.orgNo.isNotBlank()) " (${b.orgNo})" else "")).filter { it.isNotBlank() }.joinToString(" · "))
        Label(listOf(b.place, b.assignment, if (b.ratePerHour > 0) Billing.formatSek(b.ratePerHour) + "/h" else "").filter { it.isNotBlank() }.joinToString(" · "))
        Text(b.id, color = c.mute, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
    }
}

// ============================================================ Ny / ändra bokning

/** En sida: när, vem, uppdrag, utrustning och timpris. Bara datum, tid och namn krävs. */
@Composable
fun BookingEditScreen(id: String?, date: LocalDate, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val store = remember { BookingStore(ctx) }
    val existing = remember(id) { id?.let { store.get(it) } }
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf(existing?.date ?: date) }
    var from by remember { mutableStateOf(existing?.from ?: LocalTime.of(10, 0)) }
    var to by remember { mutableStateOf(existing?.to ?: LocalTime.of(11, 0)) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var company by remember { mutableStateOf(existing?.company ?: "") }
    var orgNo by remember { mutableStateOf(existing?.orgNo ?: "") }
    var place by remember { mutableStateOf(existing?.place ?: "") }
    var assignment by remember { mutableStateOf(existing?.assignment ?: "") }
    var equipment by remember { mutableStateOf(existing?.equipment ?: listOf("mobile")) }
    var other by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf(existing?.ratePerHour?.takeIf { it > 0 }?.toString() ?: "") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val loc = locale(ctx)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(if (existing == null) tr("Ny bokning", "New booking") else existing.id, crumb = tr("Bokningar", "Bookings"), onBack = onBack)
        UhmCard {
            Label(tr("När", "When"))
            PlainButton(d.dayOfWeek.getDisplayName(TextStyle.FULL, loc) + " " + d.dayOfMonth + " " +
                d.month.getDisplayName(TextStyle.FULL, loc) + " " + d.year) {
                android.app.DatePickerDialog(ctx, { _, y, m, day -> d = LocalDate.of(y, m + 1, day) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlainButton(tr("Från ", "From ") + from, Modifier.weight(1f)) {
                    android.app.TimePickerDialog(ctx, { _, h, m -> from = LocalTime.of(h, m); if (!to.isAfter(from)) to = from.plusHours(1) }, from.hour, from.minute, true).show()
                }
                PlainButton(tr("Till ", "To ") + to, Modifier.weight(1f)) {
                    android.app.TimePickerDialog(ctx, { _, h, m -> to = LocalTime.of(h, m) }, to.hour, to.minute, true).show()
                }
            }
        }
        UhmCard {
            Label(tr("Vem och var", "Who and where"))
            OutlinedTextField(name, { name = it }, label = { Text(tr("Namn", "Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(company, { company = it }, label = { Text(tr("Företag", "Company")) }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(orgNo, { orgNo = it }, label = { Text(tr("Org.nr", "Reg. no.")) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(place, { place = it }, label = { Text(tr("Plats", "Place")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        UhmCard {
            Label(tr("Uppdrag", "Assignment"))
            OutlinedTextField(assignment, { assignment = it }, label = { Text(tr("Beskrivning", "Description")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Label(tr("Utrustning", "Equipment"))
            Booking.EQUIPMENT.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (k, names) ->
                        val on = k in equipment
                        Choice(if (isEn(ctx)) names.second else names.first, on, Modifier.weight(1f)) {
                            equipment = if (on) equipment - k else equipment + k
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            equipment.filter { it !in Booking.EQUIPMENT.keys }.forEach { k ->
                Choice(k, true, Modifier.fillMaxWidth(), singleLine = true) { equipment = equipment - k }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(other, { other = it }, label = { Text(tr("Annat", "Other")) }, singleLine = true, modifier = Modifier.weight(1f))
                PlainButton("+", Modifier.size(56.dp, 52.dp)) { other.trim().takeIf { it.isNotBlank() }?.let { equipment = equipment + it; other = "" } }
            }
        }
        UhmCard {
            OutlinedTextField(rate, { v -> rate = v.filter(Char::isDigit) }, label = { Text(tr("Pris per timme (kr)", "Hourly rate (SEK)")) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            Label(tr("Exklusive moms 25 %. Debiteras på exakt tid (timpris × tid).", "Excluding 25 % VAT. Charged on the exact time (rate × time)."))
        }
        GoldButton(tr("Spara bokning", "Save booking"), enabled = !busy && name.isNotBlank()) {
            busy = true
            scope.launch {
                val b = withContext(Dispatchers.IO) {
                    val bid = existing?.id ?: store.takeNextId(d)
                    val b = (existing ?: Booking(bid, d, from, to)).copy(
                        date = d, from = from, to = to, name = name.trim(), company = company.trim(), orgNo = orgNo.trim(),
                        place = place.trim(), assignment = assignment.trim(), equipment = equipment, ratePerHour = rate.toLongOrNull() ?: 0)
                    store.save(b)
                    runCatching { BookingDocs(ctx).writeConfirmation(b) }
                    b
                }
                busy = false
                status = (if (isEn(ctx)) "${b.id} booked · saved in Booking/" else "${b.id} bokad · sparad i Booking/")
                android.widget.Toast.makeText(ctx, "✓ $status", android.widget.Toast.LENGTH_SHORT).show()
                onSaved(b.id)
            }
        }
        if (name.isBlank()) Label(tr("Fyll i namn för att spara.", "Enter a name to save."))
        status?.let { Text("✓ $it", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
    }
}

// ============================================================ Uppdraget

/** Uppdraget: timer, foto, video, röst, anteckningar per fil och avsluta med rapport och faktura. */
@Composable
fun BookingDetailScreen(id: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val store = remember { BookingStore(ctx) }
    val storage = remember { CaseStorage(ctx) }
    val docs = remember { BookingDocs(ctx) }
    val scope = rememberCoroutineScope()
    var b by remember { mutableStateOf(store.get(id)) }
    var tick by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf(storage.listBookingFiles(id)) }
    var notes by remember { mutableStateOf(b?.notes ?: "") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    val en = isEn(ctx)
    fun refreshFiles() { files = storage.listBookingFiles(id) }
    fun update(f: (Booking) -> Booking) { b?.let { val n = f(it); store.save(n); b = n } }

    LaunchedEffect(b?.status) { while (b?.status == Booking.Status.RUNNING) { delay(1000); tick++ } }

    fun nextName(letter: Char, ext: String): String {
        val n = files.count { it.name.startsWith("$id-$letter") } + 1
        return b!!.fileName(letter, n, ext)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pendingUri?.let { if (!ok) storage.delete(it) }; pendingUri = null; refreshFiles()
    }
    val takeVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { ok ->
        pendingUri?.let { if (!ok) storage.delete(it) }; pendingUri = null; refreshFiles()
    }
    // Röst: inspelning direkt i appen (ogg/Opus) till bokningens mapp.
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recUri by remember { mutableStateOf<Uri?>(null) }
    var recFd by remember { mutableStateOf<android.os.ParcelFileDescriptor?>(null) }
    fun stopVoice() {
        recorder?.let { r -> runCatching { r.stop() }; r.release() }
        runCatching { recFd?.close() }
        recUri?.let { storage.publish(it) }
        recorder = null; recUri = null; recFd = null; refreshFiles()
    }
    DisposableEffect(Unit) { onDispose { if (recorder != null) stopVoice() } }

    val booking = b ?: run { Header(id, onBack = onBack); return }
    val now = LocalDateTime.now().also { tick }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(booking.company.ifBlank { booking.name }, crumb = booking.id, onBack = onBack)
        UhmCard(highlight = booking.status == Booking.Status.RUNNING) {
            Label(booking.date.toString() + " · ${booking.from}–${booking.to}" + (if (booking.place.isNotBlank()) " · ${booking.place}" else ""))
            RowKV(tr("Kund", "Client"), listOf(booking.name, booking.company, booking.orgNo).filter { it.isNotBlank() }.joinToString(", "))
            if (booking.assignment.isNotBlank()) RowKV(tr("Uppdrag", "Assignment"), booking.assignment)
            if (booking.equipment.isNotEmpty()) RowKV(tr("Utrustning", "Equipment"), booking.equipmentText(en))
            RowKV(tr("Timpris", "Hourly rate"), Billing.formatSek(booking.ratePerHour) + tr(" exkl. moms", " excl. VAT"))
            if (booking.status != Booking.Status.BOOKED) {
                val s = booking.seconds(now)
                Text("%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60), color = c.ink, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Label(booking.hoursText(en, now) + " · " + Billing.formatSek(booking.amount(now)) + tr(" exkl. moms", " excl. VAT") +
                    " · " + Billing.formatSek(booking.total(now)) + tr(" inkl. moms", " incl. VAT"))
            }
        }
        when (booking.status) {
            Booking.Status.BOOKED -> {
                GoldButton(tr("▶ Starta uppdraget (timer)", "▶ Start the assignment (timer)")) {
                    update { it.copy(startedAt = LocalDateTime.now(), status = Booking.Status.RUNNING) }
                }
                PlainButton(tr("Ändra bokningen", "Change the booking"), onClick = onEdit)
            }
            Booking.Status.RUNNING -> {}
            Booking.Status.DONE -> Text("✓ " + tr("Uppdraget är avslutat. Rapport och faktura finns i mappen.", "The assignment is finished. Report and invoice are in the folder."),
                color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        // Foto, video och röst får bokningens nummer i filnamnet.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton(tr("Foto", "Photo"), Modifier.weight(1f)) {
                val uri = storage.createBookingFile(id, nextName('F', "jpg"), "image/jpeg", pending = false)
                pendingUri = uri; runCatching { takePhoto.launch(uri) }
            }
            PlainButton("Video", Modifier.weight(1f)) {
                val uri = storage.createBookingFile(id, nextName('V', "mp4"), "video/mp4", pending = false)
                pendingUri = uri; runCatching { takeVideo.launch(uri) }
            }
            PlainButton(if (recorder != null) tr("■ Röst", "■ Voice") else tr("Röst", "Voice"), Modifier.weight(1f)) {
                if (recorder != null) stopVoice() else runCatching {
                    val uri = storage.createBookingFile(id, nextName('R', "ogg"), "audio/ogg")
                    val fd = storage.openForWrite(uri)
                    val r = MediaRecorder(ctx).apply {
                        setAudioSource(MediaRecorder.AudioSource.MIC)
                        setOutputFormat(MediaRecorder.OutputFormat.OGG)
                        setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                        setAudioEncodingBitRate(32_000); setAudioSamplingRate(48_000); setAudioChannels(1)
                        setOutputFile(fd.fileDescriptor); prepare(); start()
                    }
                    recorder = r; recUri = uri; recFd = fd
                }.onFailure { status = tr("Röstinspelningen kunde inte starta.", "The voice recording could not start.") }
            }
        }
        if (recorder != null) Text("● " + tr("Spelar in röst …", "Recording voice …"), color = c.record, fontWeight = FontWeight.Bold, fontSize = 13.sp)

        val media = files.filter { BookingDocs.isMedia(it.name) }
        if (media.isNotEmpty()) UhmCard {
            Label(tr("Filer (namn och anteckning i rapporten)", "Files (name and note in the report)"))
            media.forEach { f ->
                var note by remember(f.name) { mutableStateOf(booking.fileNotes[f.name] ?: "") }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(f.name, color = c.ink, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.weight(1f).clickable { open(ctx, f.uri, f.mime) })
                    Label(if (f.sizeBytes > 1024 * 1024) "%.1f MB".format(f.sizeBytes / 1048576.0) else "${f.sizeBytes / 1024} kB")
                }
                OutlinedTextField(note, { v -> note = v; update { it.copy(fileNotes = it.fileNotes + (f.name to v)) } },
                    label = { Text(tr("Anteckning", "Note")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        OutlinedTextField(notes, { v -> notes = v; update { it.copy(notes = v) } }, label = { Text(tr("Anteckningar", "Notes")) },
            minLines = 4, modifier = Modifier.fillMaxWidth())

        if (booking.status == Booking.Status.RUNNING) GoldButton(tr("■ Avsluta uppdraget och skapa dokument", "■ Finish the assignment and create documents"), enabled = !busy) {
            if (recorder != null) stopVoice()
            busy = true
            update { it.copy(stoppedAt = LocalDateTime.now(), status = Booking.Status.DONE) }
            scope.launch {
                val done = b!!
                withContext(Dispatchers.IO) { runCatching { docs.writeFinal(done) } }
                busy = false; refreshFiles()
                status = tr("Rapport och faktura har sparats i Booking/${done.id}/", "Report and invoice have been saved in Booking/${done.id}/")
            }
        }
        // Dokumenten i mappen
        val pdfs = files.filter { it.name.endsWith(".pdf") }
        if (pdfs.isNotEmpty()) UhmCard {
            Label(tr("Dokument", "Documents"))
            pdfs.forEach { f -> PlainButton(f.name) { open(ctx, f.uri, f.mime) } }
        }
        if (booking.status == Booking.Status.DONE) PlainButton(tr("Skapa dokumenten igen", "Create the documents again"), Modifier.fillMaxWidth()) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { docs.writeFinal(b!!) } }
                busy = false; refreshFiles(); status = tr("Dokumenten har skapats igen", "The documents have been created again")
            }
        }
        if (files.isNotEmpty()) GoldButton(tr("Dela bokningen", "Share the booking")) {
            Sharer.share(ctx, files.map { it.uri }, "*/*", id)
        }
        status?.let { Text("✓ $it", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        Label("Download/Uhmolah/Booking/$id/")
        if (booking.status != Booking.Status.RUNNING) PlainButton(tr("Ta bort bokningen", "Delete the booking")) {
            store.remove(id); onBack()
        }
    }
}

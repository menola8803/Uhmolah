package se.snc.uhmolah.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.contract.ContractText
import se.snc.uhmolah.contract.DocumentExporter
import se.snc.uhmolah.contract.ExportFormat
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.LicenseKey
import se.snc.uhmolah.domain.demoRecord
import se.snc.uhmolah.service.FloatingWidgetService
import se.snc.uhmolah.service.RecordingSession
import se.snc.uhmolah.storage.CaseArchive
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.SineWaves
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.theme.LocalUhm

/** Skapar demodokumenten i Download/Demo (en gång, eller när man ber om det). */
fun createDemoFiles(context: Context, force: Boolean = false): Boolean {
    val s = AppSettings(context)
    if (s.demoCreated && !force) return false
    return runCatching {
        val e = DocumentExporter(context)
        e.export(demoRecord(), ExportFormat.DOCX, finished = true, demo = true)
        e.export(demoRecord(), ExportFormat.PDF, finished = true, demo = true)
        se.snc.uhmolah.contract.InvoiceWriter(context).write(demoRecord(), demo = true)
        s.demoCreated = true
    }.isSuccess
}

// ---------------- Behörigheter ----------------

private data class Perm(val title: Int, val sub: Int, val granted: (Context) -> Boolean, val runtime: List<String>?, val settingsAction: String?)

private fun has(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

private val PERMS = listOf(
    Perm(R.string.p_mic, R.string.p_mic_sub, { has(it, Manifest.permission.RECORD_AUDIO) }, listOf(Manifest.permission.RECORD_AUDIO), null),
    Perm(R.string.p_camera, R.string.p_camera_sub, { has(it, Manifest.permission.CAMERA) }, listOf(Manifest.permission.CAMERA), null),
    Perm(R.string.p_calls, R.string.p_calls_sub, { has(it, Manifest.permission.READ_PHONE_STATE) && has(it, Manifest.permission.READ_CALL_LOG) },
        listOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG), null),
    Perm(R.string.p_location, R.string.p_location_sub, { has(it, Manifest.permission.ACCESS_COARSE_LOCATION) },
        listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION), null),
    Perm(R.string.p_contacts, R.string.p_contacts_sub, { has(it, Manifest.permission.READ_CONTACTS) }, listOf(Manifest.permission.READ_CONTACTS), null),
    Perm(R.string.p_notifications, R.string.p_notifications_sub, { has(it, Manifest.permission.POST_NOTIFICATIONS) }, listOf(Manifest.permission.POST_NOTIFICATIONS), null),
    Perm(R.string.p_wa_calls, R.string.p_wa_calls_sub, { se.snc.uhmolah.call.WhatsAppCallListener.isEnabled(it) }, null, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
    Perm(R.string.p_overlay, R.string.p_overlay_sub, { Settings.canDrawOverlays(it) }, null, Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    Perm(R.string.p_install, R.string.p_install_sub, { it.packageManager.canRequestPackageInstalls() }, null, Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
)

/** Alla behörigheter med status. Används i installationsguiden och under Inställningar › Behörigheter. */
@Composable
fun PermissionsPanel() {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        if (AppSettings(ctx).floatingWidget && Settings.canDrawOverlays(ctx)) runCatching { ctx.startForegroundService(Intent(ctx, FloatingWidgetService::class.java)) }
        onPauseOrDispose { }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    fun openAppInfo() = ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(stringResource(R.string.permissions_tap_hint))
        PERMS.forEach { p ->
            val ok = refresh >= 0 && p.granted(ctx)
            // Tryck på kortet: telefonens inställning för behörigheten öppnas, så att den kan ändras (även när den är tillåten).
            UhmCard(Modifier.clickable {
                runCatching {
                    when {
                        p.settingsAction == Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS ->
                            ctx.startActivity(Intent(p.settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        p.settingsAction != null ->
                            ctx.startActivity(Intent(p.settingsAction, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        else -> openAppInfo()
                    }
                }.onFailure { openAppInfo() }
            }, highlight = ok) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(p.title), color = c.ink, fontWeight = FontWeight.Bold)
                        Text(stringResource(p.sub), color = c.mute, fontSize = 12.sp)
                    }
                    Text(stringResource(if (ok) R.string.allowed else R.string.not_allowed) + " ›", color = if (ok) c.ok else c.warn, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                if (!ok) {
                    if (p.title == R.string.p_overlay) {
                        Text(stringResource(R.string.overlay_steps), color = c.ink, fontSize = 12.sp)
                        se.snc.uhmolah.ui.EqualRow(8.dp) {
                            PlainButton(stringResource(R.string.overlay_open_app), Modifier.weight(1f)) { openAppInfo() }
                            GoldButton(stringResource(R.string.allow), Modifier.weight(1f)) {
                                ctx.startActivity(Intent(p.settingsAction, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    } else {
                        GoldButton(stringResource(R.string.allow)) {
                            when {
                                p.runtime != null -> request.launch(p.runtime.toTypedArray())
                                p.settingsAction == Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS -> ctx.startActivity(
                                    Intent(p.settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                                p.settingsAction != null -> ctx.startActivity(
                                    Intent(p.settingsAction, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                        if (p.runtime != null) TextButton(onClick = { openAppInfo() }) { Text(stringResource(R.string.denied_open_settings), color = c.mute, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.permissions), crumb = stringResource(R.string.settings), onBack = onBack)
        // Samtalsljud (rotmodulen) överst, så att kontrollerna syns direkt.
        SystemModeCard()
        PermissionsPanel()
    }
}

// ---------------- Installationsguide (första start) ----------------

@Composable
fun SetupScreen(onDone: () -> Unit, onSignature: () -> Unit, onSeal: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var step by remember { mutableIntStateOf(0) }
    var ceo by remember { mutableStateOf(settings.ceoName) }
    var orgNo by remember { mutableStateOf(settings.companyOrgNumber) }
    var key by remember { mutableStateOf(settings.licenseKey) }
    var bankgiro by remember { mutableStateOf(settings.bankgiro) }
    val total = 4

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Label(stringResource(R.string.setup_step, step + 1, total))
        when (step) {
            0 -> {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Spacer(Modifier.height(40.dp))
                    Text(ARABIC_NAME, color = c.accentInk, fontSize = 88.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.Serif)
                    SineWaves(Modifier.width(220.dp).height(56.dp), c.accentInk, strokeScale = 0.55f)
                    Text("UHMOLAH", color = c.ink, fontSize = 13.sp, letterSpacing = 10.sp)
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.setup_welcome), color = c.ink, fontSize = 15.sp, textAlign = TextAlign.Center)
                }
            }
            1 -> {
                Text(stringResource(R.string.permissions), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Label(stringResource(R.string.setup_permissions_sub))
                PermissionsPanel()
            }
            2 -> {
                Text(stringResource(R.string.company_details), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Label(stringResource(R.string.company_details_sub))
                OutlinedTextField(ceo, { ceo = it }, label = { Text(stringResource(R.string.ceo_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(orgNo, { orgNo = it }, label = { Text(stringResource(R.string.company_org_no)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bankgiro, { bankgiro = it }, label = { Text(stringResource(R.string.bankgiro)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(key, { key = it.uppercase() }, label = { Text(stringResource(R.string.license_key)) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                if (key.isNotBlank()) Label(
                    if (LicenseKey.isValid(key)) stringResource(R.string.key_ok, LicenseKey.parse(key)!!.validUntil.toString())
                    else if (LicenseKey.isOldFormat(key)) stringResource(R.string.key_old_format)
                    else stringResource(R.string.key_invalid)
                )
            }
            else -> {
                Text(stringResource(R.string.signature_seal), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Label(stringResource(R.string.setup_signature_sub))
                Column(Modifier.fillMaxWidth().background(c.paper).border(1.dp, c.line).padding(14.dp)) {
                    se.snc.uhmolah.ui.SignatureBlock(caption = "Scandinavian Nexum Consulting AB · ${ceo.ifBlank { "[CEO NAMN]" }}")
                }
                GoldButton(stringResource(R.string.sign_landscape)) { onSignature() }
                PlainButton(stringResource(R.string.adjust_seal)) { onSeal() }
            }
        }
        Spacer(Modifier.height(8.dp))
        se.snc.uhmolah.ui.EqualRow(10.dp) {
            if (step > 0) PlainButton(stringResource(R.string.back), Modifier.weight(1f)) { step-- }
            GoldButton(stringResource(if (step < total - 1) R.string.next else R.string.finish_setup), Modifier.weight(1f)) {
                if (step == 2) {
                    settings.ceoName = ceo; settings.companyOrgNumber = orgNo; settings.bankgiro = bankgiro
                    if (LicenseKey.isValid(key)) settings.licenseKey = key
                }
                if (step < total - 1) step++ else {
                    settings.setupDone = true
                    createDemoFiles(ctx)
                    onDone()
                }
            }
        }
        if (step < total - 1) TextButton(onClick = { settings.setupDone = true; createDemoFiles(ctx); onDone() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.skip_setup), color = c.mute)
        }
    }
}

// ---------------- Arkiv ----------------

@Composable
fun ArchiveScreen(onBack: () -> Unit, onOpen: () -> Unit, onOpenBooking: (String) -> Unit = {}) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val en = AppSettings(ctx).language == "en"
    val archive = remember { CaseArchive(ctx) }
    val bookingStore = remember { se.snc.uhmolah.storage.BookingStore(ctx) }
    val caseStorage = remember { se.snc.uhmolah.storage.CaseStorage(ctx) }
    var list by remember { mutableStateOf(archive.all()) }
    var stopped by remember { mutableStateOf(0) }
    val bookings = remember(stopped) { bookingStore.all() }
    // Antal dokument (PDF och DOCX) i varje boknings mapp
    val docCount = remember(bookings) {
        bookings.associate { b -> b.id to runCatching { caseStorage.listBookingFiles(b.id).count { it.name.endsWith(".pdf") || it.name.endsWith(".docx") } }.getOrDefault(0) }
    }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var askCase by remember { mutableStateOf<CaseRecord?>(null) }
    // Två flikar: Pågående (bokade och pågående bokningar, ofärdiga ärenden) och Avklarade (klara bokningar, färdiga ärenden)
    var ongoingTab by remember { mutableStateOf(true) }
    val ongoingBookings = bookings.filter { it.status != se.snc.uhmolah.domain.Booking.Status.DONE }.sortedBy { it.date.atTime(it.from) }
    val doneBookings = bookings.filter { it.status == se.snc.uhmolah.domain.Booking.Status.DONE }.sortedByDescending { it.stoppedAt ?: it.date.atTime(it.to) }
    val ongoingCases = list.filter { !it.finished }
    val doneCases = list.filter { it.finished }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(R.string.archive), onBack = onBack)
        Label("Download / Uhmolah")
        se.snc.uhmolah.ui.EqualRow(8.dp) {
            Choice((if (en) "In progress" else "Pågående") + " (${ongoingBookings.size + ongoingCases.size})", ongoingTab, Modifier.weight(1f)) { ongoingTab = true }
            Choice((if (en) "Completed" else "Avklarade") + " (${doneBookings.size + doneCases.size})", !ongoingTab, Modifier.weight(1f)) { ongoingTab = false }
        }
        // Överblick: hur många som är igång eller pausade och vad de är värda just nu (räknas upp varje sekund)
        val activeB = bookings.filter { it.active }
        if (ongoingTab && activeB.isNotEmpty()) {
            var sec by remember { mutableStateOf(0) }
            androidx.compose.runtime.LaunchedEffect(activeB.size) { while (true) { kotlinx.coroutines.delay(1000); sec++ } }
            val now = java.time.LocalDateTime.now().also { sec }
            se.snc.uhmolah.ui.UhmCard(highlight = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text((if (en) "▶ ${activeB.count { it.status == se.snc.uhmolah.domain.Booking.Status.RUNNING }} running · ⏸ ${activeB.count { it.status == se.snc.uhmolah.domain.Booking.Status.PAUSED }} paused"
                        else "▶ ${activeB.count { it.status == se.snc.uhmolah.domain.Booking.Status.RUNNING }} igång · ⏸ ${activeB.count { it.status == se.snc.uhmolah.domain.Booking.Status.PAUSED }} pausade"),
                        color = c.ink, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    // Summa per valuta (bokningar kan ha olika valutor)
                    Text(activeB.groupBy { it.cur }.map { (cur, l) -> Billing.money(l.sumOf { it.total(now) }, en, cur) }.joinToString(" + "),
                        color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                }
                Label(if (en) "Running total of all started bookings, incl. VAT" else "Löpande summa för alla startade bokningar, inkl. moms")
            }
        }
        val shownBookings = if (ongoingTab) ongoingBookings else doneBookings
        val shownCases = if (ongoingTab) ongoingCases else doneCases
        if (shownBookings.isEmpty() && shownCases.isEmpty()) Label(stringResource(R.string.nothing_yet))
        if (shownBookings.isNotEmpty()) {
            Text((if (en) "Bookings" else "Bokningar") + " · Download/Uhmolah/Booking/", color = c.ink, fontWeight = FontWeight.ExtraBold)
            shownBookings.forEach { b -> BookingCard(b, docCount[b.id], onStop = { stopBookingNow(ctx, b.id); stopped++ },
                onDelete = { files -> deleteBookingNow(ctx, b.id, files); stopped++ },
                onToggle = { toggleBookingNow(ctx, b.id); stopped++ }, onRefresh = { stopped++ }) { onOpenBooking(b.id) } }
        }
        if (shownCases.isNotEmpty()) Text((if (en) "Calls and recordings" else "Samtal och inspelningar"), color = c.ink, fontWeight = FontWeight.ExtraBold)
        shownCases.forEach { r ->
            Column(
                Modifier.fillMaxWidth().background(c.surface).border(1.dp, c.line)
                    .pointerInput(r.serial) { detectTapGestures(onTap = { RecordingSession.show(r); onOpen() }, onLongPress = { askCase = r }) }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row {
                    Text(r.serial.caseFolderName, color = c.accentInk, fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(Billing.money(r.billing.amountSek, cur = r.currency), color = c.ink, fontWeight = FontWeight.ExtraBold)
                }
                Text(
                    "${r.start.format(CaseRecord.STAMP)} · ${Billing.formatDuration(r.totalSeconds)} · ${stringResource(sourceLabel(r.source))}",
                    color = c.mute, fontSize = 12.sp,
                )
                if (r.counterpartName.isNotBlank() || r.phoneNumber != null) Text(listOfNotNull(r.counterpartName.ifBlank { null }, r.phoneNumber).joinToString(" · "), color = c.ink, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (r.finished) R.string.finished else R.string.unfinished), color = if (r.finished) c.ok else c.warn, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (confirmDelete == r.serial.toString()) {
                        TextButton(onClick = { archive.delete(r.serial); list = archive.all(); confirmDelete = null }) { Text(stringResource(R.string.confirm_delete), color = c.warn, fontSize = 12.sp) }
                    } else TextButton(onClick = { confirmDelete = r.serial.toString() }) { Text(stringResource(R.string.delete), color = c.mute, fontSize = 12.sp) }
                }
            }
        }
        if (shownBookings.isNotEmpty() || shownCases.isNotEmpty())
            Label(if (en) "Tap to open · press and hold to delete" else "Tryck för att öppna · håll in för att ta bort")
        Label(stringResource(R.string.archive_note))
    }
    // Håll in på ett ärende: bekräfta borttagning (filerna kan tas bort samtidigt)
    askCase?.let { r ->
        val n = remember(r.serial) { runCatching { caseStorage.listCaseFiles(r.serial).size }.getOrDefault(0) }
        DeleteDialog(r.serial.toString(), "Uhmolah/${r.serial.caseFolderName}/", n, deleteFilesDefault = true, onDismiss = { askCase = null }) { withFiles ->
            archive.delete(r.serial)
            if (withFiles) caseStorage.listCaseFiles(r.serial).forEach { caseStorage.delete(it.uri) }
            list = archive.all(); askCase = null
            android.widget.Toast.makeText(ctx, (if (en) "Deleted: " else "Borttagen: ") + r.serial, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

// ---------------- Standardavtalet ----------------

/**
 * Standarddokument (Dokument och mallar): standardavtalet (engelska) eller standardfakturan (appens språk).
 * Visas som sidor; Redigera öppnar dokumentet i redigeraren där fält, signatur och sigill placeras.
 * Fasta uppgifter (företag, bank) ändras i Inställningar och följer med i nya dokument.
 */
@Composable
fun DefaultContractScreen(invoice: Boolean = false, onBack: () -> Unit, onEdit: (String) -> Unit = {}) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val company = remember { AppSettings(ctx).company() }
    val r = remember { demoRecord() }
    var status by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(if (invoice) R.string.default_invoice else R.string.default_contract), crumb = stringResource(R.string.documents_templates), onBack = onBack)
        Label(stringResource(if (invoice) R.string.default_invoice_note else R.string.default_contract_preview_note))
        GoldButton(stringResource(R.string.edit_document)) {
            if (createDemoFiles(ctx, force = true)) {
                val storage = se.snc.uhmolah.storage.CaseStorage(ctx)
                val name = if (invoice) "Demo-" + se.snc.uhmolah.contract.InvoiceWriter.fileName(ctx, r)
                    else "Demo-${se.snc.uhmolah.contract.ContractText.fileBase(r)}.pdf"
                storage.findDemo(name)?.let { onEdit(it.toString()) } ?: run { status = ctx.getString(R.string.file_missing, name) }
            } else status = ctx.getString(R.string.export_failed, "")
        }
        // Dela standarddokumentet som PDF och DOCX
        PlainButton(stringResource(R.string.share) + " · PDF + DOCX") {
            if (createDemoFiles(ctx, force = true)) {
                val storage = se.snc.uhmolah.storage.CaseStorage(ctx)
                val pdf = if (invoice) "Demo-" + se.snc.uhmolah.contract.InvoiceWriter.fileName(ctx, r)
                    else "Demo-${se.snc.uhmolah.contract.ContractText.fileBase(r)}.pdf"
                val names = listOf(pdf, pdf.removeSuffix(".pdf") + ".docx")
                val uris = names.mapNotNull { storage.findDemo(it) }
                if (uris.isEmpty()) status = ctx.getString(R.string.file_missing, names.joinToString())
                else se.snc.uhmolah.contract.Sharer.share(ctx, uris, "*/*", pdf.removeSuffix(".pdf"))
            } else status = ctx.getString(R.string.export_failed, "")
        }
        if (status.isNotEmpty()) Label(status)
        se.snc.uhmolah.ui.StatusToast(status.ifEmpty { null })
        if (invoice) se.snc.uhmolah.contract.InvoicePreview(r, company) else se.snc.uhmolah.contract.ContractPreview(r, company)
    }
}

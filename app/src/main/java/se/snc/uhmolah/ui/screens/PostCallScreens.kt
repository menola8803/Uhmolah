package se.snc.uhmolah.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.contract.ContractPreview
import se.snc.uhmolah.contract.ContractText
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.Channel
import se.snc.uhmolah.domain.MediaKind
import se.snc.uhmolah.domain.Rate
import se.snc.uhmolah.service.RecorderService
import se.snc.uhmolah.service.RecordingSession
import se.snc.uhmolah.storage.CaseArchive
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.RowKV
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.theme.LocalUhm

/*
 * Flödet efter ett samtal eller en inspelning:
 *   Granska (lyssna/titta, kanal, taxa) → Uppgifter (motpart) → OK (avtal .docx/.pdf + faktura med
 *   signatur och sigill) → Avtal klart (scrolla sidorna) → Justera.
 */

/** Sparar ärendet och visar det. Dokumenten skrivs bara om när [rewrite] (OK och Justera › Klar). */
private fun saveCase(ctx: android.content.Context, r: CaseRecord, rewrite: Boolean) {
    CaseArchive(ctx).save(r)
    if (rewrite) RecorderService.writeCaseDocuments(ctx, r)
    RecordingSession.show(r)
}

@Composable
private fun channelLabel(ch: Channel): String = ch.label(if (AppSettings(LocalContext.current).language == "en") "en" else "sv")

/** Kanaler att välja mellan för samtal. Manuella inspelningar har sin kanal given. */
private val CALL_CHANNELS = listOf(Channel.PHONE, Channel.WHATSAPP, Channel.WHATSAPP_VIDEO, Channel.ZOOM, Channel.TEAMS)

/** Steg 1: Granska – lyssna eller titta, kontrollera kanalen och välj 9 eller 200 kr. */
@Composable
fun ReviewScreen(onNext: () -> Unit, onHome: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val record by RecordingSession.lastFinished.collectAsState()
    val r = record
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.review_title), crumb = stringResource(R.string.finished_title), onBack = onHome)
        if (r == null) { Label(stringResource(R.string.nothing_yet)); return@Column }
        UhmCard {
            Label(stringResource(R.string.case_serial))
            Text(r.serial.toString(), color = c.accentInk, fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        MediaPlayers(r)

        var channel by remember(r.serial) { mutableStateOf(r.channel) }
        var rate by remember(r.serial) { mutableStateOf(r.rate) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.channel), color = c.ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("✓ " + stringResource(R.string.channel_auto), color = c.ok, fontSize = 12.sp)
        }
        // Manuell inspelning (röst, video, media): kanalen är given av inspelningen, inga val.
        // Samtal: välj bland samtalskanalerna (Zoom och Teams kan appen inte känna igen själv).
        if (channel in CALL_CHANNELS) CALL_CHANNELS.chunked(2).forEach { row ->
            se.snc.uhmolah.ui.EqualRow(8.dp) {
                row.forEach { ch -> Choice(channelLabel(ch), channel == ch, Modifier.weight(1f)) { channel = ch } }
            }
        } else UhmCard { Text(channelLabel(channel), color = c.ink, fontWeight = FontWeight.Bold) }
        var manual by remember(r.serial) { mutableStateOf(initialManual(ctx, r)) }
        Text(stringResource(R.string.rate), color = c.ink, fontWeight = FontWeight.Bold)
        RatePicker(rate, manual, { rate = it }, { manual = it })
        val b = r.copy(rate = rate, manualPrice = manual.toLongOrNull() ?: 0).billing
        UhmCard {
            RowKV(stringResource(R.string.total_time), Billing.formatDuration(b.totalSeconds))
            RowKV(stringResource(R.string.info_period), "${b.infoSeconds} s")
            RowKV(stringResource(R.string.charged), stringResource(R.string.n_minutes, b.startedMinutes))
            RowKV(stringResource(R.string.amount_excl_vat), Billing.money(b.amountSek, cur = r.currency))
            RowKV(stringResource(R.string.vat_pct, b.vatPercent.toInt()), Billing.money(b.vatSek, cur = r.currency))
            RowKV(stringResource(R.string.to_invoice), Billing.money(b.totalInclVatSek, cur = r.currency), bold = true)
            // Skatt att avsätta: bara här i appen, aldrig i dokumenten (Inställningar › Debitering, standard av)
            Billing.tax(b.amountSek)?.let { RowKV(stringResource(R.string.tax_set_aside, Billing.taxPercent!!.toInt()), Billing.money(it, cur = r.currency)) }
        }
        GoldButton(stringResource(R.string.continue_)) {
            if (rate == Rate.MANUAL && (manual.toLongOrNull() ?: 0) <= 0) {
                android.widget.Toast.makeText(ctx, trc(ctx, "Skriv in ett pris per minut", "Enter a price per minute"), android.widget.Toast.LENGTH_LONG).show()
                return@GoldButton
            }
            if (rate == Rate.MANUAL) rememberManual(ctx, manual)
            saveCase(ctx, r.copy(channel = channel, rate = rate, manualPrice = manual.toLongOrNull() ?: 0, rateChosen = true), rewrite = false)
            onNext()
        }
    }
}

/** Uppspelning av ärendets ljud (i appen) och video/bilder (i telefonens spelare/visare). */
@Composable
private fun MediaPlayers(r: CaseRecord, withDocuments: Boolean = false) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val storage = remember { CaseStorage(ctx) }
    val all = remember(r.serial, r.files) { runCatching { storage.listCaseFiles(r.serial) }.getOrDefault(emptyList()) }
    val files = all.filter { MediaKind.of(it.name) != null }
    val viewer = se.snc.uhmolah.ui.LocalDocViewer.current
    // Dokumenten i ärendemappen (avtal .docx/.pdf och faktura), öppnas i appens egen visare.
    if (withDocuments) all.filter { MediaKind.of(it.name) == null }.forEach { f ->
        UhmCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(40.dp).background(c.surface, CircleShape).border(1.5.dp, c.gold.copy(alpha = 0.7f), CircleShape).clickable {
                        se.snc.uhmolah.ui.openFile(ctx, viewer, f.uri, f.name, f.mime)
                    },
                    contentAlignment = Alignment.Center,
                ) { Text("▤", color = c.accentInk, fontWeight = FontWeight.ExtraBold) }
                Column(Modifier.weight(1f)) {
                    Text(f.name, color = c.ink, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Label(stringResource(R.string.document_file) + " · " +
                        se.snc.uhmolah.domain.MediaFileInfo(f.name, MediaKind.VOICE, f.sizeBytes).sizeText(AppSettings(ctx).language))
                }
            }
        }
    }
    var playing by remember { mutableStateOf<String?>(null) }
    // Filen som ligger i spelaren (spelar eller pausad), och var i filen man är.
    var loaded by remember { mutableStateOf<String?>(null) }
    var posMs by remember { mutableIntStateOf(0) }
    val player = remember { arrayOfNulls<MediaPlayer>(1) }
    DisposableEffect(Unit) { onDispose { player[0]?.release(); player[0] = null } }
    LaunchedEffect(playing) {
        while (playing != null) { posMs = runCatching { player[0]?.currentPosition ?: 0 }.getOrDefault(0); kotlinx.coroutines.delay(200) }
    }
    fun load(f: se.snc.uhmolah.storage.CaseStorage.CaseFile): MediaPlayer? {
        if (loaded != f.name || player[0] == null) {
            player[0]?.release()
            player[0] = MediaPlayer.create(ctx, f.uri)?.apply { setOnCompletionListener { playing = null; posMs = 0; seekTo(0) } }
            loaded = if (player[0] != null) f.name else null
            posMs = 0
        }
        return player[0]
    }
    if (files.isEmpty()) {
        Text("● " + stringResource(R.string.no_recording_files), color = c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        r.audioError?.let { Label(stringResource(R.string.audio_failed, it)) }
        return
    }
    files.forEach { f ->
        val kind = MediaKind.of(f.name)!!
        UhmCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(40.dp).background(c.surface, CircleShape).border(1.5.dp, c.gold.copy(alpha = 0.7f), CircleShape).clickable {
                        if (kind == MediaKind.VOICE) {
                            if (playing == f.name) { player[0]?.pause(); playing = null }
                            else {
                                // Fortsätter där man pausade eller spolade.
                                if (playing != null && playing != f.name) player[0]?.pause()
                                val mp = load(f)
                                mp?.start()
                                playing = if (mp != null) f.name else null
                            }
                        } else {
                            val view = Intent(Intent.ACTION_VIEW).setDataAndType(f.uri, f.mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { ctx.startActivity(view) }
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) { Text(if (playing == f.name) "❚❚" else "▶", color = c.accentInk, fontWeight = FontWeight.ExtraBold) }
                Column(Modifier.weight(1f)) {
                    Text(f.name, color = c.ink, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Label("${kind.label(if (AppSettings(ctx).language == "en") "en" else "sv")} · " +
                        se.snc.uhmolah.domain.MediaFileInfo(f.name, kind, f.sizeBytes).sizeText(AppSettings(ctx).language))
                }
            }
            if (kind == MediaKind.VOICE && r.audioPeak == 0)
                Text("● " + stringResource(R.string.audio_silent_file), color = c.warn, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            // Spola i ljudfilen: dra i reglaget. Tiden visas som nu / total.
            if (kind == MediaKind.VOICE) {
                val durMs = remember(f.uri) {
                    runCatching {
                        val mmr = android.media.MediaMetadataRetriever()
                        try { mmr.setDataSource(ctx, f.uri); mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toInt() ?: 0 }
                        finally { mmr.release() }
                    }.getOrDefault(0)
                }
                val here = if (loaded == f.name) posMs else 0
                if (durMs > 0) {
                    androidx.compose.material3.Slider(colors = se.snc.uhmolah.ui.goldSliderColors(),
                        value = here.coerceIn(0, durMs).toFloat(),
                        onValueChange = { v -> load(f)?.seekTo(v.toInt()); posMs = v.toInt() },
                        valueRange = 0f..durMs.toFloat(),
                    )
                    fun mmss(ms: Int) = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)
                    Row { Label(mmss(here)); Spacer(Modifier.weight(1f)); Label(mmss(durMs)) }
                }
            }
        }
    }
}

/** Steg 2: Uppgifter om motparten. OK skapar avtal (.docx/.pdf) och faktura med signatur och sigill. */
@Composable
fun DetailsScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val record by RecordingSession.lastFinished.collectAsState()
    val r = record
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(R.string.details_title), crumb = r?.serial?.toString(), onBack = onBack)
        if (r == null) { Label(stringResource(R.string.nothing_yet)); return@Column }
        var orgNo by remember(r.serial) { mutableStateOf(r.orgNumber) }
        var name by remember(r.serial) { mutableStateOf(r.counterpartName) }
        var place by remember(r.serial) { mutableStateOf(r.place) }
        // Saknas numret (samtalsloggen skrivs först när samtalet är slut) hämtas det härifrån.
        var phone by remember(r.serial) { mutableStateOf(r.phoneNumber.orEmpty().ifBlank {
            when (r.source) {
                se.snc.uhmolah.domain.Source.PHONE_CALL -> se.snc.uhmolah.call.CallLogLookup.lastNumber(ctx, r.start.minusMinutes(2)).orEmpty()
                // WhatsApp: numret från kontakterna, även om namnet ändras här nedan.
                se.snc.uhmolah.domain.Source.APP_CALL -> se.snc.uhmolah.call.ContactLookup.numberForName(ctx, r.counterpartName).orEmpty()
                else -> ""
            }
        }) }
        // Ändrat namn: leta upp numret igen om fältet är tomt.
        androidx.compose.runtime.LaunchedEffect(name) {
            if (phone.isBlank() && r.source == se.snc.uhmolah.domain.Source.APP_CALL)
                se.snc.uhmolah.call.ContactLookup.numberForName(ctx, name)?.let { phone = it }
        }
        if (r.source == se.snc.uhmolah.domain.Source.APP_CALL && phone.isBlank() && !se.snc.uhmolah.call.ContactLookup.hasPermission(ctx))
            Text("● " + stringResource(R.string.contacts_needed), color = c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        var busy by remember { mutableStateOf(false) }
        OutlinedTextField(orgNo, { orgNo = it }, label = { Text(stringResource(R.string.f_org_or_personal_no)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.f_first_last_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(place, { place = it }, label = { Text(stringResource(R.string.f_calling_from)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.f_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        UhmCard {
            RowKV(stringResource(R.string.case_serial), r.serial.toString())
            RowKV(stringResource(R.string.channel), channelLabel(r.channel))
            RowKV(stringResource(R.string.start), r.start.format(CaseRecord.STAMP))
            RowKV(stringResource(R.string.stop), r.stop?.format(CaseRecord.STAMP) ?: "–")
            RowKV(stringResource(R.string.rate), "${Billing.money(r.pricePerMinute, cur = r.currency)}/min · ${Billing.money(r.billing.totalInclVatSek, cur = r.currency)}")
        }
        GoldButton(stringResource(if (busy) R.string.creating_documents else R.string.ok_create_documents), enabled = !busy) {
            busy = true
            val updated = r.copy(orgNumber = orgNo.trim(), counterpartName = name.trim(), place = place.trim(),
                phoneNumber = phone.trim().ifBlank { null })
            scope.launch {
                withContext(Dispatchers.IO) { saveCase(ctx, updated, rewrite = true) }
                busy = false
                android.widget.Toast.makeText(ctx, "✓ " + ctx.getString(R.string.saved_case, updated.serial.caseFolderName), android.widget.Toast.LENGTH_LONG).show()
                onDone()
            }
        }
        Label(stringResource(R.string.ok_create_documents_sub))
    }
}

/** Steg 3: Avtal klart – hela avtalet sida för sida, med Justera, Faktura och Dela. */
@Composable
fun AgreementReadyScreen(onAdjust: () -> Unit, onShare: () -> Unit, onHome: () -> Unit, onPlace: (String) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val record by RecordingSession.lastFinished.collectAsState()
    val r = record
    val company = remember { AppSettings(ctx).company() }
    val storage = remember { CaseStorage(ctx) }
    var bankMsgSync by remember { mutableStateOf<String?>(null) }
    val viewer = se.snc.uhmolah.ui.LocalDocViewer.current
    // Avtal och faktura öppnas i appens egen visare
    fun open(name: String) {
        val uri = r?.let { storage.find(it.serial, name) } ?: return
        se.snc.uhmolah.ui.openFile(ctx, viewer, uri, name, CaseStorage.mimeFor(name.substringAfterLast('.')))
    }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(R.string.agreement_ready), crumb = r?.let { ContractText.fileBase(it) }, onBack = onHome)
        if (r == null) { Label(stringResource(R.string.nothing_yet)); return@Column }
        Label(stringResource(R.string.saved_as_docx_pdf, "Download/Uhmolah/${r.serial.caseFolderName}/"))
        ContractPreview(r, company)
        // Filerna som hör till ärendet (inspelningar och dokument), längst ner före knapparna.
        Text(stringResource(R.string.case_files), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Label(stringResource(R.string.case_files_sub, "Download/Uhmolah/${r.serial.caseFolderName}/"))
        MediaPlayers(r, withDocuments = true)
        // Bara ett dokument (avtalet med belopp och betalning) – ingen separat faktura
        PlainButton(stringResource(R.string.adjust), onClick = onAdjust)
        PlainButton(stringResource(R.string.move_signature_seal)) {
            storage.find(r.serial, "${ContractText.fileBase(r)}.pdf")?.let { onPlace(it.toString()) }
        }
        // Alla filer i ärendemappen: öppna, dela en och en, valda eller alla
        // Äldre ärenden: separata fakturor och dubbletter tas bort, avtalet är det enda dokumentet
        LaunchedEffect(r.serial) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { se.snc.uhmolah.service.RecorderService.removeExtraDocuments(ctx.applicationContext, r) }
            }
        }
        var caseFiles by remember(r.serial, r.files) { mutableStateOf(runCatching { storage.listCaseFiles(r.serial).sortedBy { it.name } }.getOrDefault(emptyList())) }
        // DOCX styr: avtal eller faktura som sparats om som DOCX (t.ex. i Word) får en ny PDF
        LaunchedEffect(r.serial) {
            val act = ctx.findActivity() ?: return@LaunchedEffect
            if (se.snc.uhmolah.docs.DocSync.syncPdfs(act, storage, caseFiles) > 0) {
                caseFiles = storage.listCaseFiles(r.serial).sortedBy { it.name }
                bankMsgSync = trc(ctx, "PDF uppdaterad från den sparade DOCX-filen", "PDF updated from the saved DOCX file")
            }
        }
        se.snc.uhmolah.ui.FileShareList(caseFiles, r.serial.toString()) { f -> se.snc.uhmolah.ui.openFile(ctx, viewer, f.uri, f.name, f.mime) }
        // ✎ IBAN och bank i efterhand: sparas, avtal och faktura skapas igen
        var editBank by remember { mutableStateOf(false) }
        var bankMsg by remember { mutableStateOf<String?>(null) }
        bankMsgSync?.let { bankMsg = it; bankMsgSync = null }
        PlainButton("✎ " + trc(ctx, "IBAN och bank i dokumenten", "IBAN and bank in the documents")) { editBank = true }
        if (editBank) se.snc.uhmolah.ui.BankEditDialog(onDismiss = { editBank = false }) {
            editBank = false
            val app = ctx.applicationContext
            kotlin.concurrent.thread { se.snc.uhmolah.service.RecorderService.writeCaseDocuments(app, r) }
            bankMsg = trc(ctx, "Bankuppgifterna sparade – avtal och faktura uppdateras", "Bank details saved – the agreement and invoice are being updated")
        }
        bankMsg?.let { Text("✓ $it", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        se.snc.uhmolah.ui.StatusToast(bankMsg?.let { "✓ $it" })
        GoldButton(stringResource(R.string.share), onClick = onShare)
    }
}

/** Steg 4: Justera – fält, taxa, kanal och SNC:s bankuppgifter. Klar skriver om .docx, .pdf och fakturan. */
@Composable
fun AdjustScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val record by RecordingSession.lastFinished.collectAsState()
    val r = record
    val settings = remember { AppSettings(ctx) }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(R.string.adjust_agreement), crumb = r?.serial?.toString(), onBack = onBack)
        if (r == null) { Label(stringResource(R.string.nothing_yet)); return@Column }
        var orgNo by remember(r.serial) { mutableStateOf(r.orgNumber) }
        var name by remember(r.serial) { mutableStateOf(r.counterpartName) }
        var company by remember(r.serial) { mutableStateOf(r.organisation) }
        var place by remember(r.serial) { mutableStateOf(r.place) }
        var phone by remember(r.serial) { mutableStateOf(r.phoneNumber.orEmpty()) }
        var rate by remember(r.serial) { mutableStateOf(r.rate) }
        var manual by remember(r.serial) { mutableStateOf(initialManual(ctx, r)) }
        var channel by remember(r.serial) { mutableStateOf(r.channel) }
        var bank by remember { mutableStateOf(settings.bank) }
        var showBank by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }

        UhmCard {
            Text(stringResource(R.string.counterpart), fontWeight = FontWeight.ExtraBold, color = c.ink)
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.f_first_last_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(company, { company = it }, label = { Text(stringResource(R.string.f_org)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(orgNo, { orgNo = it }, label = { Text(stringResource(R.string.f_org_or_personal_no)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.f_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(place, { place = it }, label = { Text(stringResource(R.string.f_calling_from)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        UhmCard {
            Text(stringResource(R.string.rate), fontWeight = FontWeight.ExtraBold, color = c.ink)
            RatePicker(rate, manual, { rate = it }, { manual = it })
            Text(stringResource(R.string.channel), fontWeight = FontWeight.ExtraBold, color = c.ink)
            if (channel in CALL_CHANNELS) CALL_CHANNELS.chunked(2).forEach { row ->
                se.snc.uhmolah.ui.EqualRow(8.dp) {
                    row.forEach { ch -> Choice(channelLabel(ch), channel == ch, Modifier.weight(1f)) { channel = ch } }
                }
            } else Text(channelLabel(channel), color = c.ink)
        }
        UhmCard {
            Row(Modifier.clickable { showBank = !showBank }, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.snc_bank_details), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                Text(if (showBank) "–" else "+", color = c.accentInk, fontWeight = FontWeight.ExtraBold)
            }
            Label(stringResource(R.string.snc_bank_details_sub))
            if (showBank) {
                OutlinedTextField(bank.bankName, { bank = bank.copy(bankName = it) }, label = { Text(stringResource(R.string.bank_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bank.iban, { bank = bank.copy(iban = it.uppercase()) }, label = { Text("IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (bank.iban.isNotBlank()) Text(
                    if (se.snc.uhmolah.domain.Iban.isValid(bank.iban)) "✓ " + stringResource(R.string.iban_ok) else "✗ " + stringResource(R.string.iban_invalid),
                    color = if (se.snc.uhmolah.domain.Iban.isValid(bank.iban)) c.ok else c.warn, fontSize = 13.sp)
                OutlinedTextField(bank.bic, { bank = bank.copy(bic = it.uppercase()) }, label = { Text("BIC/SWIFT") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bank.bankgiro, { bank = bank.copy(bankgiro = it) }, label = { Text(stringResource(R.string.bankgiro)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        GoldButton(stringResource(if (busy) R.string.creating_documents else R.string.done_update_documents), enabled = !busy) {
            if (rate == Rate.MANUAL && (manual.toLongOrNull() ?: 0) <= 0) {
                android.widget.Toast.makeText(ctx, trc(ctx, "Skriv in ett pris per minut", "Enter a price per minute"), android.widget.Toast.LENGTH_LONG).show()
                return@GoldButton
            }
            if (rate == Rate.MANUAL) rememberManual(ctx, manual)
            busy = true
            // SNC:s bankuppgifter sparas även i Inställningar › Bankuppgifter.
            if (bank != settings.bank) settings.bank = bank
            val updated = r.copy(orgNumber = orgNo.trim(), counterpartName = name.trim(), organisation = company.trim(),
                place = place.trim(), phoneNumber = phone.trim().ifBlank { null }, rate = rate,
                manualPrice = manual.toLongOrNull() ?: 0, channel = channel, rateChosen = true)
            scope.launch {
                withContext(Dispatchers.IO) { saveCase(ctx, updated, rewrite = true) }
                busy = false
                android.widget.Toast.makeText(ctx, "✓ " + ctx.getString(R.string.saved_case, updated.serial.caseFolderName), android.widget.Toast.LENGTH_LONG).show()
                onBack()
            }
        }
    }
}

/** Senaste manuella pris (kr/min) föreslås nästa gång. */
private fun initialManual(ctx: android.content.Context, r: se.snc.uhmolah.domain.CaseRecord): String =
    if (r.manualPrice > 0) r.manualPrice.toString()
    else ctx.getSharedPreferences("rate", android.content.Context.MODE_PRIVATE).getLong("manual", 0).takeIf { it > 0 }?.toString().orEmpty()

private fun rememberManual(ctx: android.content.Context, manual: String) {
    manual.toLongOrNull()?.takeIf { it > 0 }?.let {
        ctx.getSharedPreferences("rate", android.content.Context.MODE_PRIVATE).edit().putLong("manual", it).apply()
    }
}

/** Taxa: 9 kr/min, 200 kr/min eller eget pris per minut (skrivs in). */
@Composable
private fun RatePicker(rate: Rate, manual: String, onRate: (Rate) -> Unit, onManual: (String) -> Unit) {
    val ctx = LocalContext.current
    se.snc.uhmolah.ui.EqualRow(8.dp) {
        Choice(Billing.perMinute(9) + " · " + trc(ctx, "standard", "standard"), rate == Rate.STANDARD, Modifier.weight(1f)) { onRate(Rate.STANDARD) }
        Choice(Billing.perMinute(200) + " · " + trc(ctx, "kritiskt", "critical"), rate == Rate.CRITICAL, Modifier.weight(1f)) { onRate(Rate.CRITICAL) }
    }
    Choice(trc(ctx, "Eget pris · ${Billing.unit()}/min", "Own price · ${Billing.unit()}/min"), rate == Rate.MANUAL, Modifier.fillMaxWidth()) { onRate(Rate.MANUAL) }
    if (rate == Rate.MANUAL) OutlinedTextField(
        manual, { v -> onManual(v.filter(Char::isDigit).take(6)) },
        label = { Text(trc(ctx, "Pris per minut (${Billing.unit()}, exkl. moms)", "Price per minute (${Billing.unit()}, excl. VAT)")) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
    )
}

private fun trc(ctx: android.content.Context, sv: String, en: String) =
    if (se.snc.uhmolah.AppSettings(ctx).language == "en") en else sv

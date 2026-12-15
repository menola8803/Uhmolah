package se.snc.uhmolah.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import se.snc.uhmolah.ui.sideScrollbar
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.contract.ContractText
import se.snc.uhmolah.domain.Billing
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.Source
import se.snc.uhmolah.service.CallAudio
import se.snc.uhmolah.service.RecorderService
import se.snc.uhmolah.service.RecordingSession
import se.snc.uhmolah.storage.SerialStore
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.RowKV
import se.snc.uhmolah.ui.SineWaves
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.theme.LocalUhm
import java.time.ZoneId

const val ARABIC_NAME = "عموله"

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val c = LocalUhm.current
    LaunchedEffect(Unit) { delay(1400); onDone() }
    Box(Modifier.fillMaxSize().background(c.ground), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(ARABIC_NAME, color = c.accentInk, fontSize = 96.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.Serif)
            SineWaves(Modifier.width(240.dp).height(64.dp), c.accentInk, strokeScale = 0.55f)
            Text("UHMOLAH", color = c.ink, fontSize = 13.sp, letterSpacing = 10.sp)
            Text(stringResource(R.string.tagline), color = c.mute, fontSize = 12.sp)
        }
    }
}

@Composable
fun HomeScreen(onStarted: () -> Unit, onSettings: () -> Unit, onArchive: () -> Unit, onBookings: () -> Unit = {}) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var source by remember { mutableStateOf(settings.source) }
    val next = remember { SerialStore(ctx).peekNext() }

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ARABIC_NAME, color = c.ink, fontSize = 52.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.Serif)
                SineWaves(Modifier.width(120.dp).height(22.dp), c.accentInk, strokeScale = 0.42f)
                Text("UHMOLAH", color = c.accentInk, fontSize = 11.sp, letterSpacing = 5.sp)
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(stringResource(R.string.archive), false, singleLine = true, onClick = onArchive)
                Choice(stringResource(R.string.settings), false, singleLine = true, onClick = onSettings)
            }
        }

        UhmCard {
            Label(stringResource(R.string.next_serial))
            Text(next.toString(), color = c.accentInk, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.size(200.dp).border(10.dp, c.subtle, CircleShape).background(c.surface, CircleShape),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text("00:00", color = c.ink, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.min1_info_price, settings.infoSeconds, Billing.money(9) + " / " + Billing.money(200)), color = c.mute, fontSize = 13.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp))
            }
        }

        Label(stringResource(R.string.source))
        // Tre inspelningssätt med ikon: röst (mikrofon), video (båda kamerorna) och skärm (bild och ljud från mobilen).
        val options = listOf(
            Triple(Source.MICROPHONE, R.string.src_mic, se.snc.uhmolah.ui.SourceIcon.MIC),
            Triple(Source.DUAL_VIDEO, R.string.src_video, se.snc.uhmolah.ui.SourceIcon.VIDEO),
            Triple(Source.MEDIA, R.string.src_media, se.snc.uhmolah.ui.SourceIcon.SCREEN),
        )
        // Fyra rutor, två och två: Röst, Video / Skärm, Bokning (öppnar kalendern; visar nästa bokning).
        val en = settings.language == "en"
        val upcoming = remember { se.snc.uhmolah.storage.BookingStore(ctx).all()
            .filter { !it.endDate.isBefore(java.time.LocalDate.now()) && it.status != se.snc.uhmolah.domain.Booking.Status.DONE }
            .minByOrNull { it.date.atTime(it.from) } }
        val bookingLabel = (if (en) "Booking" else "Bokning") +
            (upcoming?.let { "\n" + "${it.date.dayOfMonth}/${it.date.monthValue}" + if (it.allDay) "" else " ${it.from}" } ?: "")
        se.snc.uhmolah.ui.EqualRow(8.dp) {
            options.take(2).forEach { (s, label, icon) ->
                Choice(stringResource(label), source == s, Modifier.weight(1f).heightIn(min = 104.dp), icon = icon) { source = s; settings.source = s }
            }
        }
        se.snc.uhmolah.ui.EqualRow(8.dp) {
            options.drop(2).forEach { (s, label, icon) ->
                Choice(stringResource(label), source == s, Modifier.weight(1f).heightIn(min = 104.dp), icon = icon) { source = s; settings.source = s }
            }
            Choice(bookingLabel, false, Modifier.weight(1f).heightIn(min = 104.dp), icon = se.snc.uhmolah.ui.SourceIcon.CALENDAR, onClick = onBookings)
        }
        Text(stringResource(when (source) {
            Source.DUAL_VIDEO -> R.string.src_video_sub
            Source.MEDIA -> R.string.src_media_sub
            else -> R.string.src_mic_sub
        }), color = c.mute, fontSize = 12.sp)


        GoldButton(stringResource(R.string.start_timer)) {
            RecorderService.start(ctx, source, manual = true); onStarted()
        }
        Text(stringResource(R.string.or_double_tap), color = c.mute, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun RecordingScreen(onCancelled: () -> Unit = {}, onFinished: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val record by RecordingSession.current.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val r = record
    // Stoppas inspelningen utifrån (motparten lade på, widgeten, notisen) går skärmen vidare till Granska.
    var wasRecording by remember { mutableStateOf(false) }
    LaunchedEffect(r == null) {
        if (r != null) wasRecording = true
        else if (wasRecording) { if (RecordingSession.lastCancelled != null && RecordingSession.lastFinished.value?.serial != RecordingSession.lastCancelled?.serial) onCancelled() else onFinished() }
    }
    val seconds = if (r?.waitingForAnswer == true) 0L else r?.let { (now - it.start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()).coerceAtLeast(0) / 1000 } ?: 0L
    val info = r?.infoSeconds?.toLong() ?: 0L
    val inInfo = seconds < info
    val std = Billing.calculate(seconds, info, se.snc.uhmolah.domain.Rate.STANDARD.pricePerMinute)
    val crit = Billing.calculate(seconds, info, se.snc.uhmolah.domain.Rate.CRITICAL.pricePerMinute)

    Column(
        Modifier.fillMaxSize().background(c.ground).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Informationsmeddelandet för hand vid samtal (eller automatiskt enligt Inställningar › Debitering)
        // Informationsmeddelandet kan spelas (▶) och stoppas (■) vid alla inspelningar: samtal, röst, video och skärm.
        if (r != null) {
            val msgPlaying by se.snc.uhmolah.service.InfoMessagePlayer.playing.collectAsState()
            PlainButton(stringResource(if (msgPlaying) R.string.info_message_stop else R.string.info_message_play)) {
                se.snc.uhmolah.service.InfoMessagePlayer.toggle(ctx)
            }
            // Texten för det valda meddelandet, så att den också kan läsas upp
            val msg = remember { se.snc.uhmolah.service.InfoMessages.active(ctx) }
            UhmCard {
                Label(msg.name)
                val textScroll = androidx.compose.foundation.rememberScrollState()
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().then(Modifier.heightIn(max = if (r.source == Source.DUAL_VIDEO) 110.dp else 260.dp))
                        .sideScrollbar(textScroll, thumb = c.gold, track = c.line)
                        .verticalScroll(textScroll),
                ) { Text(msg.text, color = c.ink, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(end = 14.dp)) }
            }
        }
        // Startat medan det ringer: väntar på att samtalet besvaras.
        if (r?.waitingForAnswer == true) {
            UhmCard(highlight = true) {
                Text(stringResource(R.string.waiting_answer), color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Label(stringResource(R.string.waiting_answer_sub))
            }
        } else if (inInfo) {
            UhmCard(highlight = true) {
                Text(stringResource(R.string.info_period_left, info - seconds), color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Label(stringResource(R.string.info_period_tell))
            }
        } else Text(stringResource(R.string.recording_now), color = c.warn, fontWeight = FontWeight.ExtraBold)
        r?.phoneNumber?.let {
            UhmCard {
                Text(it, fontFamily = FontFamily.Monospace, color = c.ink, fontSize = 15.sp)
                Label(stringResource(R.string.phone_added))
            }
        }
        if (r?.source == Source.PHONE_CALL) {
            Label(stringResource(if (CallAudio.canRecordBothSides(ctx)) R.string.call_audio_both else R.string.call_audio_mic))
        }
        r?.let {
            Text(it.serial.toString(), color = c.accentInk, fontFamily = FontFamily.Monospace)
            Label(stringResource(R.string.started_at, it.start.format(CaseRecord.STAMP)))
        }
        if (r?.source == Source.DUAL_VIDEO) DualViewfinder(Modifier.fillMaxWidth().weight(1f, fill = false))
        Text(
            "%02d:%02d".format(seconds / 60, seconds % 60), color = c.ink, fontSize = if (r?.source == Source.DUAL_VIDEO) 40.sp else 68.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        if (r?.source != Source.DUAL_VIDEO) SineWaves(Modifier.fillMaxWidth().height(60.dp), c.gold)
        se.snc.uhmolah.ui.EqualRow(10.dp) {
            UhmCard(Modifier.weight(1f)) { Label(Billing.perMinute(9)); Text(Billing.formatSek(std.amountSek), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
            UhmCard(Modifier.weight(1f)) { Label(Billing.perMinute(200)); Text(Billing.formatSek(crit.amountSek), color = c.accentInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
        }
        Spacer(Modifier.weight(1f))
        GoldButton(stringResource(R.string.stop_and_finish)) { RecorderService.stop(ctx); onFinished() }
    }
}

@Composable
fun FinishedScreen(onOpenContract: () -> Unit, onShare: () -> Unit, onHome: () -> Unit, onViewInApp: (String) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val record by RecordingSession.lastFinished.collectAsState()
    var msg by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.finished_title), onBack = onHome)
        val r = record ?: run { Label(stringResource(R.string.nothing_yet)); return@Column }
        val b = r.billing
        val storage = remember { se.snc.uhmolah.storage.CaseStorage(ctx) }
        fun open(name: String) {
            val uri = storage.find(r.serial, name)
            if (uri == null) { msg = ctx.getString(R.string.file_missing, name); return }
            val mime = se.snc.uhmolah.storage.CaseStorage.mimeFor(name.substringAfterLast('.'))
            val view = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            // Finns ingen app som kan visa filen öppnas PDF/Word i appens egen visare.
            if (view.resolveActivity(ctx.packageManager) != null) ctx.startActivity(view)
            else if (mime == "application/pdf" || name.endsWith(".docx")) onViewInApp(uri.toString())
            else msg = ctx.getString(R.string.no_app_for_file)
        }
        UhmCard {
            Text("${r.serial} · ${stringResource(sourceLabel(r.source))}", color = c.accentInk, fontFamily = FontFamily.Monospace)
            RowKV(stringResource(R.string.start), r.start.format(CaseRecord.STAMP))
            RowKV(stringResource(R.string.stop), r.stop?.format(CaseRecord.STAMP) ?: "–")
            RowKV(stringResource(R.string.time_minus_info), "${Billing.formatDuration(b.totalSeconds)} → ${b.startedMinutes} min")
            RowKV(stringResource(R.string.amount_excl_vat), Billing.money(b.amountSek, cur = r.currency))
            RowKV(stringResource(R.string.vat_pct, b.vatPercent.toInt()), Billing.money(b.vatSek, cur = r.currency))
            RowKV(stringResource(R.string.to_invoice), Billing.money(b.totalInclVatSek, cur = r.currency), bold = true)
            // Skatt att avsätta: bara i appen, aldrig i dokumenten
            Billing.tax(b.amountSek)?.let { RowKV(stringResource(R.string.tax_set_aside, Billing.taxPercent!!.toInt()), Billing.money(it, cur = r.currency)) }
        }
        se.snc.uhmolah.ui.EqualRow(10.dp) {
            GoldButton(stringResource(R.string.open_contract), Modifier.weight(1f)) { open("${se.snc.uhmolah.contract.ContractText.fileBase(r)}.pdf") }
            GoldButton(stringResource(R.string.open_invoice), Modifier.weight(1f)) { open(se.snc.uhmolah.contract.InvoiceWriter.fileName(ctx, r)) }
        }
        UhmCard {
            Text("Download/Uhmolah/${r.serial.caseFolderName}/", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = c.mute)
            Label(stringResource(R.string.tap_to_open))
            val inv = se.snc.uhmolah.contract.InvoiceWriter.fileName(ctx, r)
            val docNames = listOf("${se.snc.uhmolah.contract.ContractText.fileBase(r)}.pdf", "${se.snc.uhmolah.contract.ContractText.fileBase(r)}.docx",
                inv, se.snc.uhmolah.contract.InvoiceWriter.docxName(inv))
            fun share(names: List<String>) {
                val uris = names.mapNotNull { storage.find(r.serial, it) }
                if (uris.isEmpty()) { msg = ctx.getString(R.string.file_missing, names.joinToString()); return }
                val mime = names.map { se.snc.uhmolah.storage.CaseStorage.mimeFor(it.substringAfterLast('.')) }.distinct().singleOrNull() ?: "*/*"
                se.snc.uhmolah.contract.Sharer.share(ctx, uris, mime, if (names.size == 1) names[0] else r.serial.toString())
            }
            GoldButton(stringResource(R.string.share) + " · PDF + DOCX", Modifier.fillMaxWidth()) { share(docNames) }
            // ✎ IBAN och bank i efterhand: sparas och avtal och faktura skapas igen
            var editBank by remember { mutableStateOf(false) }
            val en = AppSettings(ctx).language == "en"
            PlainButton("✎ " + (if (en) "IBAN and bank in the documents" else "IBAN och bank i dokumenten")) { editBank = true }
            if (editBank) se.snc.uhmolah.ui.BankEditDialog(onDismiss = { editBank = false }) {
                editBank = false
                kotlin.concurrent.thread {
                    RecorderService.writeCaseDocuments(ctx.applicationContext, r)
                }
                msg = if (en) "✓ Bank details saved – the agreement and invoice are being updated" else "✓ Bankuppgifterna sparade – avtal och faktura uppdateras"
            }
        }
        // Alla filer i ärendemappen: dela en och en, valda eller alla tillsammans
        val caseFiles = remember(r.serial, r.stop) { storage.listCaseFiles(r.serial).sortedBy { it.name } }
        se.snc.uhmolah.ui.FileShareList(caseFiles, r.serial.toString()) { f -> open(f.name) }
        if (msg.isNotEmpty()) Label(msg)
        se.snc.uhmolah.ui.StatusToast(msg.ifEmpty { null })
        se.snc.uhmolah.ui.EqualRow(10.dp) {
            PlainButton(stringResource(R.string.edit_details), Modifier.weight(1f), onOpenContract)
            GoldButton(stringResource(R.string.share), Modifier.weight(1f), onClick = onShare)
        }
    }
}

@Composable
fun ContractScreen(onBack: () -> Unit, onShare: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val finished by RecordingSession.lastFinished.collectAsState()
    val current by RecordingSession.current.collectAsState()
    val r = finished ?: current
    val company = remember { AppSettings(ctx).company() }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(R.string.contract), onBack = onBack)
        if (r == null) { Label(stringResource(R.string.nothing_yet)); return@Column }
        var name by remember(r.serial) { mutableStateOf(r.counterpartName) }
        var org by remember(r.serial) { mutableStateOf(r.organisation) }
        var orgNo by remember(r.serial) { mutableStateOf(r.orgNumber) }
        var phone by remember(r.serial) { mutableStateOf(r.phoneNumber.orEmpty()) }
        var place by remember(r.serial) { mutableStateOf(r.place) }
        var saved by remember(r.serial) { mutableStateOf(false) }
        UhmCard {
            Text(stringResource(R.string.counterpart), fontWeight = FontWeight.ExtraBold, color = c.ink)
            androidx.compose.material3.OutlinedTextField(name, { name = it; saved = false }, label = { Text(stringResource(R.string.f_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            androidx.compose.material3.OutlinedTextField(org, { org = it; saved = false }, label = { Text(stringResource(R.string.f_org)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            androidx.compose.material3.OutlinedTextField(orgNo, { orgNo = it; saved = false }, label = { Text(stringResource(R.string.f_org_no)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            androidx.compose.material3.OutlinedTextField(phone, { phone = it; saved = false }, label = { Text(stringResource(R.string.f_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            androidx.compose.material3.OutlinedTextField(place, { place = it; saved = false }, label = { Text(stringResource(R.string.f_place)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            GoldButton(stringResource(if (saved) R.string.saved else R.string.save_details)) {
                val updated = r.copy(counterpartName = name.trim(), organisation = org.trim(), orgNumber = orgNo.trim(),
                    phoneNumber = phone.trim().ifBlank { null }, place = place.trim())
                if (updated.stop != null) {
                    se.snc.uhmolah.storage.CaseArchive(ctx).save(updated)
                    RecorderService.writeCaseDocuments(ctx, updated)
                }
                RecordingSession.show(updated); saved = true
            }
        }
        se.snc.uhmolah.contract.ContractPreview(r, company)
        GoldButton(stringResource(R.string.sign_and_share), onClick = onShare)
    }
}

fun sourceLabel(s: Source) = when (s) {
    Source.MICROPHONE -> R.string.src_mic
    Source.MEDIA -> R.string.src_media
    Source.PHONE_CALL -> R.string.src_call
    Source.APP_CALL -> R.string.src_app_call
    Source.DUAL_VIDEO -> R.string.src_video
}


/**
 * Båda kamerorna live, som sökarna i CamOne: bakkameran överst, framkameran under, med guldlinjen emellan
 * och i samma format (stående 3:4) som filmen. Visas bara när dubbelvideo spelas in.
 */
@Composable
fun DualViewfinder(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val rec by se.snc.uhmolah.service.LiveCamera.recorder.collectAsState()
    var ready by remember { mutableStateOf(false) }
    // En yta som renderaren ritar filmbilden i (samma bild som filmen); inga byten i kamerornas utdata.
    val surfaceState = remember { mutableStateOf<Triple<android.view.Surface, Int, Int>?>(null) }
    val view = remember {
        android.view.TextureView(ctx).apply {
            surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                    surfaceState.value = Triple(android.view.Surface(st), w, h)
                }
                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                    surfaceState.value?.let { surfaceState.value = Triple(it.first, w, h) }
                }
                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                    surfaceState.value?.first?.release(); surfaceState.value = null; return true
                }
                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) { ready = true }
            }
        }
    }
    val surface = surfaceState.value
    LaunchedEffect(rec, surface) {
        val r = rec ?: return@LaunchedEffect
        val s = surface ?: return@LaunchedEffect
        repeat(50) { if (r.isDual) { r.attachViewfinder(s.first, s.second, s.third); return@LaunchedEffect }; delay(100) }
    }
    DisposableEffect(rec) { onDispose { rec?.attachViewfinder(null, 0, 0) } }
    Box(
        modifier.aspectRatio(3f / 4f, matchHeightConstraintsFirst = true)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color.Black),
    ) {
        androidx.compose.ui.viewinterop.AndroidView({ view }, Modifier.fillMaxSize())
    }
    if (!ready && rec != null) Label(stringResource(R.string.viewfinder_starting))
}

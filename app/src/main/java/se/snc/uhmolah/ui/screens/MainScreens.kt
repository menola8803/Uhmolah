package se.snc.uhmolah.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
fun HomeScreen(onStarted: () -> Unit, onSettings: () -> Unit, onArchive: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var source by remember { mutableStateOf(settings.source) }
    var dual by remember { mutableStateOf(settings.dualCamera) }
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
            TextButton(onClick = onArchive) { Text(stringResource(R.string.archive), color = c.ink) }
            TextButton(onClick = onSettings) { Text("⚙", fontSize = 22.sp, color = c.ink) }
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
                Text(stringResource(R.string.min1_info_price), color = c.mute, fontSize = 13.sp)
            }
        }

        Label(stringResource(R.string.source))
        val options = listOf(
            Source.MICROPHONE to R.string.src_mic, Source.MEDIA to R.string.src_media,
            Source.PHONE_CALL to R.string.src_call, Source.APP_CALL to R.string.src_app_call,
            Source.DUAL_VIDEO to R.string.src_video,
        )
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (s, label) ->
                    Choice(stringResource(label), source == s, Modifier.weight(1f)) { source = s; settings.source = s }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        UhmCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.dual_camera), color = c.ink, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.dual_camera_sub), color = c.mute, fontSize = 12.sp)
                }
                Switch(checked = dual, onCheckedChange = { dual = it; settings.dualCamera = it })
            }
        }

        GoldButton(stringResource(R.string.start_timer)) {
            RecorderService.start(ctx, source); onStarted()
        }
        Text(stringResource(R.string.or_double_tap), color = c.mute, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun RecordingScreen(onFinished: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val record by RecordingSession.current.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val r = record
    val seconds = r?.let { (now - it.start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()).coerceAtLeast(0) / 1000 } ?: 0L
    val bill = Billing.calculate(seconds)

    Column(
        Modifier.fillMaxSize().background(c.ground).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.recording_now), color = c.warn, fontWeight = FontWeight.ExtraBold)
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
        Text(
            "%02d:%02d".format(seconds / 60, seconds % 60), color = c.ink, fontSize = 68.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        SineWaves(Modifier.fillMaxWidth().height(60.dp), c.gold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UhmCard(Modifier.weight(1f)) { Label(stringResource(R.string.to_invoice)); Text(Billing.formatSek(bill.amountSek), color = c.accentInk, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
            UhmCard(Modifier.weight(1f)) { Label(stringResource(R.string.rate_from_min2)); Text("200 kr/min", color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
        }
        Spacer(Modifier.weight(1f))
        GoldButton(stringResource(R.string.stop_and_finish)) { RecorderService.stop(ctx); onFinished() }
    }
}

@Composable
fun FinishedScreen(onOpenContract: () -> Unit, onShare: () -> Unit, onHome: () -> Unit) {
    val c = LocalUhm.current
    val record by RecordingSession.lastFinished.collectAsState()
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.finished_title), onBack = onHome)
        val r = record ?: run { Label(stringResource(R.string.nothing_yet)); return@Column }
        val b = r.billing
        UhmCard {
            Text("${r.serial} · ${stringResource(sourceLabel(r.source))}", color = c.accentInk, fontFamily = FontFamily.Monospace)
            RowKV(stringResource(R.string.start), r.start.format(CaseRecord.STAMP))
            RowKV(stringResource(R.string.stop), r.stop?.format(CaseRecord.STAMP) ?: "–")
            RowKV(stringResource(R.string.time_minus_info), "${Billing.formatDuration(b.totalSeconds)} → ${b.startedMinutes} min")
            RowKV(stringResource(R.string.to_invoice), Billing.formatSek(b.amountSek), bold = true)
        }
        UhmCard {
            Text("Download/Uhmolah/${r.serial.caseFolderName}/", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = c.mute)
            (listOf("Avtal_${r.serial}.docx") + r.files).forEach { Text("• $it", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = c.ink) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlainButton(stringResource(R.string.open_contract), Modifier.weight(1f), onOpenContract)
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
                if (updated.stop != null) se.snc.uhmolah.storage.CaseArchive(ctx).save(updated)
                RecordingSession.show(updated); saved = true
            }
        }
        Column(
            Modifier.fillMaxWidth().background(c.paper).border(1.dp, c.line).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("SCANDINAVIAN NEXUM CONSULTING AB", color = c.accentInk, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            Text(ContractText.title(r), color = c.paperInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            ContractText.sections(r, company).forEach { s ->
                Text(s.title, color = c.paperInk, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                s.body.forEach { Text(it, color = c.paperInk, fontSize = 11.sp) }
            }
            se.snc.uhmolah.ui.SignatureBlock(
                caption = "${company.name} · ${company.ceoName}",
                counterpartCaption = stringResource(R.string.counterpart) + ": " + r.counterpartName.ifBlank { "[NAMN]" },
            )
        }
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


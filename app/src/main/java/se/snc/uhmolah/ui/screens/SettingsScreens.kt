package se.snc.uhmolah.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import se.snc.uhmolah.contract.CaseSharer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import se.snc.uhmolah.AppIcon
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.IconChoice
import se.snc.uhmolah.BuildConfig
import se.snc.uhmolah.R
import se.snc.uhmolah.ThemeChoice
import se.snc.uhmolah.contract.DocumentExporter
import se.snc.uhmolah.contract.ExportFormat
import se.snc.uhmolah.contract.Sharer
import se.snc.uhmolah.contract.SignatureSealRepository
import se.snc.uhmolah.domain.LicenseKey
import se.snc.uhmolah.service.CallAudio
import se.snc.uhmolah.service.RecordingSession
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.RowKV
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.theme.LocalUhm
import se.snc.uhmolah.update.UpdateChecker
import java.time.LocalDate

@Composable
fun SettingsScreen(
    onBack: () -> Unit, onThemeChanged: (ThemeChoice) -> Unit,
    onSignature: () -> Unit, onTemplates: () -> Unit, onUpdates: () -> Unit, onPermissions: () -> Unit,
    onManual: () -> Unit = {},
) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var theme by remember { mutableStateOf(settings.theme) }
    var lang by remember { mutableStateOf(settings.language) }
    var key by remember { mutableStateOf("") }
    var changeKey by remember { mutableStateOf(false) }
    var savedKey by remember { mutableStateOf(settings.licenseKey) }
    var keyMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var icon by remember { mutableStateOf(AppIcon.current(ctx)) }
    var audioFmt by remember { mutableStateOf(settings.audioFormat) }
    var videoQ by remember { mutableStateOf(settings.videoQuality) }
    var camera by remember { mutableStateOf(settings.cameraChoice) }
    var askCalls by remember { mutableStateOf(settings.askOnCalls) }
    var msgFormat by remember { mutableStateOf(settings.infoMessageFormat) }
    var msgAuto by remember { mutableStateOf(settings.infoMessageAuto) }
    var msgSpeaker by remember { mutableStateOf(settings.infoMessageSpeaker) }
    var msgs by remember { mutableStateOf(se.snc.uhmolah.service.InfoMessages.all(ctx)) }
    var activeMsg by remember { mutableStateOf(se.snc.uhmolah.service.InfoMessages.active(ctx).id) }
    var msgText by remember { mutableStateOf(se.snc.uhmolah.service.InfoMessages.active(ctx).text) }
    var msgName by remember { mutableStateOf(se.snc.uhmolah.service.InfoMessages.active(ctx).name) }
    var msgSaved by remember { mutableStateOf(false) }
    // Lägg till ett meddelande på ett annat språk: välj ljudfilen, skriv sedan namn (språk) och text.
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            se.snc.uhmolah.service.InfoMessages.add(ctx, "", "", uri)?.let { m ->
                se.snc.uhmolah.service.InfoMessages.setActive(ctx, m.id)
                msgs = se.snc.uhmolah.service.InfoMessages.all(ctx); activeMsg = m.id; msgText = ""; msgName = m.name
            }
        }
    }
    var widgetOn by remember { mutableStateOf(settings.floatingWidget) }
    var ceo by remember { mutableStateOf(settings.ceoName) }
    var orgNo by remember { mutableStateOf(settings.companyOrgNumber) }
    var bank by remember { mutableStateOf(settings.bank) }
    var bankMsg by remember { mutableStateOf("") }
    val savedInfo = LicenseKey.parse(savedKey)
    val active = LicenseKey.isValid(savedKey)
    var infoSec by remember { mutableIntStateOf(settings.infoSeconds) }
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = section != null) { section = null }

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val titles = mapOf(
            "license" to R.string.license_key, "company" to R.string.company_details, "bank" to R.string.bank_details,
            "billing" to R.string.billing, "media" to R.string.media, "permissions" to R.string.permissions,
            "appearance" to R.string.appearance, "update" to R.string.manual_update,
        )
        Header(
            section?.let { stringResource(titles[it] ?: R.string.settings) } ?: stringResource(R.string.settings),
            crumb = if (section != null) stringResource(R.string.settings) else null,
            onBack = { if (section != null) section = null else onBack() },
        )
        when (section) {
            null -> {
                // Menyknappar: varje del öppnas för sig, så att man slipper scrolla.
                val tiles = listOf(
                    "license" to (stringResource(R.string.license_key) to if (active) stringResource(R.string.license_active_badge) else stringResource(R.string.license_missing_short)),
                    "company" to (stringResource(R.string.company_details) to settings.companyOrgNumber),
                    "bank" to (stringResource(R.string.bank_details) to bank.ibanFormatted.ifBlank { stringResource(R.string.not_filled_in) }),
                    "billing" to (stringResource(R.string.billing) to "$infoSec s · 9 / 200 kr"),
                    "media" to (stringResource(R.string.media) to stringResource(R.string.media_summary)),
                    "signature" to (stringResource(R.string.signature_seal) to stringResource(R.string.signatures_count)),
                    "templates" to (stringResource(R.string.documents_templates) to ""),
                    "permissions" to (stringResource(R.string.permissions) to if (CallAudio.canRecordBothSides(ctx)) stringResource(R.string.call_audio_short) else ""),
                    "appearance" to (stringResource(R.string.appearance) to (if (lang == "en") "English" else "Svenska")),
                    "update" to (stringResource(R.string.manual_update) to "v" + BuildConfig.VERSION_NAME),
                    "manual" to (stringResource(R.string.manual) to stringResource(R.string.manual_sub)),
                )
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (id, t) ->
                            UhmCard(Modifier.weight(1f).clickable {
                                when (id) { "signature" -> onSignature(); "templates" -> onTemplates(); "manual" -> onManual(); else -> section = id }
                            }, highlight = id == "license" && !active) {
                                Text(t.first, fontWeight = FontWeight.ExtraBold, color = c.ink, fontSize = 15.sp)
                                if (t.second.isNotBlank()) Text(t.second, color = c.mute, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text(stringResource(R.string.developed_by), color = c.mute, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            "license" -> {
                UhmCard(highlight = active) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.license_key), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                        if (active) Text(stringResource(R.string.license_active_badge), color = c.ok, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                    if (active && savedInfo != null) {
                        Label(stringResource(R.string.valid_until, savedInfo.validUntil.toString()))
                    }
                    // Med en giltig nyckel visas inte nyckeln eller fältet; bara status och "Byt nyckel".
                    if (active && !changeKey) {
                        TextButton(onClick = { changeKey = true; key = ""; keyMessage = null }) { Text(stringResource(R.string.change_key) + " ›", color = c.ink) }
                        keyMessage?.let { (ok, text) -> Text((if (ok) "✓ " else "✗ ") + text, color = if (ok) c.ok else c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    } else {
                        OutlinedTextField(
                            value = key, onValueChange = { key = it.uppercase(); keyMessage = null },
                            placeholder = { Text("UHM2-…") }, singleLine = false, minLines = 2, maxLines = 5,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        GoldButton(stringResource(R.string.confirm_key), enabled = key.isNotBlank()) {
                            val parsed = LicenseKey.parse(key)
                            keyMessage = when {
                                parsed == null && LicenseKey.isOldFormat(key) -> false to ctx.getString(R.string.key_old_format)
                                parsed == null -> false to ctx.getString(R.string.key_invalid)
                                !LicenseKey.isValid(key) -> false to ctx.getString(R.string.key_expired, parsed.validUntil.toString())
                                else -> {
                                    settings.licenseKey = key; savedKey = key; changeKey = false; key = ""
                                    true to ctx.getString(R.string.key_ok, parsed.validUntil.toString())
                                }
                            }
                        }
                        keyMessage?.let { (ok, text) ->
                            Text((if (ok) "✓ " else "✗ ") + text, color = if (ok) c.ok else c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        if (active) TextButton(onClick = { changeKey = false; key = ""; keyMessage = null }) { Text(stringResource(R.string.cancel), color = c.ink) }
                    }
                    if (!active && keyMessage == null) Label(stringResource(R.string.license_missing))
                }
            }
            "company" -> {
                UhmCard {
                    Text(stringResource(R.string.company_details), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    OutlinedTextField(ceo, { ceo = it; settings.ceoName = it }, label = { Text(stringResource(R.string.ceo_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(orgNo, { orgNo = it; settings.companyOrgNumber = it }, label = { Text(stringResource(R.string.company_org_no)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            "bank" -> {
                // Bankuppgifter: lagras här och skrivs in i avtalet (.docx/.pdf, punkt 7.4) och fakturan.
                UhmCard {
                    Text(stringResource(R.string.bank_details), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    Label(stringResource(R.string.bank_details_sub))
                    OutlinedTextField(bank.accountHolder, { bank = bank.copy(accountHolder = it); bankMsg = "" }, label = { Text(stringResource(R.string.account_holder)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bank.bankName, { bank = bank.copy(bankName = it); bankMsg = "" }, label = { Text(stringResource(R.string.bank_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bank.clearing, { bank = bank.copy(clearing = it); bankMsg = "" }, label = { Text(stringResource(R.string.clearing)) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number), modifier = Modifier.weight(0.4f))
                        OutlinedTextField(bank.accountNumber, { bank = bank.copy(accountNumber = it); bankMsg = "" }, label = { Text(stringResource(R.string.account_number)) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number), modifier = Modifier.weight(0.6f))
                    }
                    OutlinedTextField(bank.iban, { bank = bank.copy(iban = it.uppercase()); bankMsg = "" }, label = { Text("IBAN") }, singleLine = true,
                        placeholder = { Text("SE45 5000 0000 0583 9825 7466") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth())
                    if (bank.iban.isNotBlank()) Text(
                        if (se.snc.uhmolah.domain.Iban.isValid(bank.iban)) "✓ " + stringResource(R.string.iban_ok) else "✗ " + stringResource(R.string.iban_invalid),
                        color = if (se.snc.uhmolah.domain.Iban.isValid(bank.iban)) c.ok else c.warn, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(bank.bic, { bank = bank.copy(bic = it.uppercase()); bankMsg = "" }, label = { Text("BIC/SWIFT") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bank.bankgiro, { bank = bank.copy(bankgiro = it); bankMsg = "" }, label = { Text(stringResource(R.string.bankgiro)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    GoldButton(stringResource(R.string.bank_save)) {
                        val n = se.snc.uhmolah.service.BankUpdate.apply(ctx, bank)
                        bankMsg = ctx.getString(R.string.bank_saved)
                    }
                    if (bankMsg.isNotEmpty()) Text("✓ $bankMsg", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            "billing" -> {
                UhmCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.info_period), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                        Text("$infoSec s", color = c.accentInk, fontWeight = FontWeight.ExtraBold)
                    }
                    Slider(value = infoSec.toFloat(), onValueChange = { infoSec = it.toInt(); settings.infoSeconds = infoSec },
                        valueRange = 0f..60f, steps = 11)
                    Label(stringResource(R.string.info_period_sub))
                }
                // Informationsmeddelandet: text, förklaring, format, automatiskt, högtalare, provlyssna
                UhmCard {
                    Text(stringResource(R.string.info_message), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    Label(stringResource(R.string.info_message_sub))
                    // Språk/fil: välj vilket meddelande som spelas
                    Label(stringResource(R.string.info_message_language))
                    msgs.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { m -> Choice(m.name, activeMsg == m.id, Modifier.weight(1f)) {
                                activeMsg = m.id; se.snc.uhmolah.service.InfoMessages.setActive(ctx, m.id)
                                msgText = m.text; msgName = m.name } }
                            if (row.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                    val current = msgs.firstOrNull { it.id == activeMsg } ?: msgs.first()
                    if (!current.builtIn) OutlinedTextField(msgName, { msgName = it }, label = { Text(stringResource(R.string.info_message_name)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(msgText, { msgText = it }, label = { Text(stringResource(R.string.info_message_text_label)) },
                        minLines = 6, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlainButton(stringResource(R.string.save), Modifier.weight(1f)) {
                            se.snc.uhmolah.service.InfoMessages.update(ctx, current.copy(text = msgText, name = if (current.builtIn) current.name else msgName))
                            msgs = se.snc.uhmolah.service.InfoMessages.all(ctx); msgSaved = true
                        }
                        if (current.builtIn) PlainButton(stringResource(R.string.info_message_reset), Modifier.weight(1f)) {
                            se.snc.uhmolah.service.InfoMessages.resetBuiltInText(ctx)
                            msgs = se.snc.uhmolah.service.InfoMessages.all(ctx); msgText = msgs.first().text
                        } else PlainButton(stringResource(R.string.delete), Modifier.weight(1f)) {
                            se.snc.uhmolah.service.InfoMessages.remove(ctx, current.id)
                            msgs = se.snc.uhmolah.service.InfoMessages.all(ctx); activeMsg = se.snc.uhmolah.service.InfoMessages.BUILT_IN_ID
                            msgText = msgs.first().text
                        }
                    }
                    if (msgSaved) Text(stringResource(R.string.saved), color = c.ok, fontSize = 13.sp)
                    PlainButton(stringResource(R.string.info_message_add)) { pickAudio.launch(arrayOf("audio/*")) }
                    Label(stringResource(R.string.info_message_add_sub))
                    if ((msgs.firstOrNull { it.id == activeMsg } ?: msgs.first()).builtIn) Label(stringResource(R.string.info_message_format))
                    if ((msgs.firstOrNull { it.id == activeMsg } ?: msgs.first()).builtIn) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice(".ogg (Opus)", msgFormat == "ogg", Modifier.weight(1f), singleLine = true) { msgFormat = "ogg"; settings.infoMessageFormat = "ogg" }
                        Choice(".mp3", msgFormat == "mp3", Modifier.weight(1f), singleLine = true) { msgFormat = "mp3"; settings.infoMessageFormat = "mp3" }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.info_message_auto), color = c.ink, fontWeight = FontWeight.Bold)
                            Label(stringResource(R.string.info_message_auto_sub))
                        }
                        androidx.compose.material3.Switch(msgAuto, { msgAuto = it; settings.infoMessageAuto = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.info_message_speaker), color = c.ink, fontWeight = FontWeight.Bold)
                            Label(stringResource(R.string.info_message_speaker_sub))
                        }
                        androidx.compose.material3.Switch(msgSpeaker, { msgSpeaker = it; settings.infoMessageSpeaker = it })
                    }
                    val msgPlaying by se.snc.uhmolah.service.InfoMessagePlayer.playing.collectAsState()
                    PlainButton(stringResource(if (msgPlaying) R.string.info_message_stop else R.string.info_message_preview)) {
                        se.snc.uhmolah.service.InfoMessagePlayer.toggle(ctx)
                    }
                }
                UhmCard {
                    RowKV(stringResource(R.string.rate_per_minute), "9 kr / 200 kr")
                    RowKV(stringResource(R.string.serial_prefix), "UHM-${LocalDate.now().year}-")
                    RowKV(stringResource(R.string.case_folder), "Download/Uhmolah/UHM-${LocalDate.now().year}-000001")
                    RowKV(stringResource(R.string.demo_folder), "/Download/Demo")
                }
            }
            "media" -> {
                // Media: ljudformat och videokvalitet (förklaras i manualen)
                UhmCard {
                    Text(stringResource(R.string.media), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    Label(stringResource(R.string.audio_format))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice(stringResource(R.string.audio_ogg), audioFmt == se.snc.uhmolah.AudioFormatChoice.OGG_OPUS, Modifier.weight(1f)) {
                            audioFmt = se.snc.uhmolah.AudioFormatChoice.OGG_OPUS; settings.audioFormat = audioFmt }
                        Choice(stringResource(R.string.audio_m4a), audioFmt == se.snc.uhmolah.AudioFormatChoice.M4A_AAC, Modifier.weight(1f)) {
                            audioFmt = se.snc.uhmolah.AudioFormatChoice.M4A_AAC; settings.audioFormat = audioFmt }
                    }
                    Label(stringResource(if (audioFmt == se.snc.uhmolah.AudioFormatChoice.OGG_OPUS) R.string.audio_ogg_sub else R.string.audio_m4a_sub))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ask_on_calls), color = c.ink, fontWeight = FontWeight.Bold)
                    Label(stringResource(R.string.ask_on_calls_sub))
                }
                androidx.compose.material3.Switch(askCalls, { askCalls = it; settings.askOnCalls = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.floating_widget), color = c.ink, fontWeight = FontWeight.Bold)
                    Label(stringResource(R.string.floating_widget_sub))
                }
                androidx.compose.material3.Switch(widgetOn, {
                    widgetOn = it; settings.floatingWidget = it
                    val svc = android.content.Intent(ctx, se.snc.uhmolah.service.FloatingWidgetService::class.java)
                    if (it && android.provider.Settings.canDrawOverlays(ctx)) runCatching { ctx.startForegroundService(svc) }
                    else ctx.stopService(svc)
                })
            }
            Label(stringResource(R.string.camera_choice))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(se.snc.uhmolah.CameraChoice.BOTH to R.string.camera_both, se.snc.uhmolah.CameraChoice.BACK to R.string.camera_back,
                            se.snc.uhmolah.CameraChoice.FRONT to R.string.camera_front).forEach { (k, label) ->
                            Choice(stringResource(label), camera == k, Modifier.weight(1f)) { camera = k; settings.cameraChoice = k }
                        }
                    }
                    Label(stringResource(R.string.camera_choice_sub))
                    Label(stringResource(R.string.video_quality))
                    listOf(
                        se.snc.uhmolah.VideoQualityChoice.EFFICIENT_1080 to R.string.video_efficient,
                        se.snc.uhmolah.VideoQualityChoice.SAVE_720 to R.string.video_save,
                        se.snc.uhmolah.VideoQualityChoice.LOW_480 to R.string.video_low,
                        se.snc.uhmolah.VideoQualityChoice.BEST_1080 to R.string.video_best,
                    ).forEach { (q, label) ->
                        Choice(stringResource(label), videoQ == q, Modifier.fillMaxWidth()) { videoQ = q; settings.videoQuality = q }
                    }
                    Label(stringResource(when (videoQ) {
                        se.snc.uhmolah.VideoQualityChoice.EFFICIENT_1080 -> R.string.video_efficient_sub
                        se.snc.uhmolah.VideoQualityChoice.SAVE_720 -> R.string.video_save_sub
                        se.snc.uhmolah.VideoQualityChoice.LOW_480 -> R.string.video_low_sub
                        se.snc.uhmolah.VideoQualityChoice.BEST_1080 -> R.string.video_best_sub
                    }))
                }
            }
            "permissions" -> {
                UhmCard(highlight = CallAudio.canRecordBothSides(ctx)) {
                    Text(stringResource(R.string.system_mode), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    Label(stringResource(if (CallAudio.canRecordBothSides(ctx)) R.string.call_audio_both else R.string.system_mode_off))
                    if (!CallAudio.isTargetDevice()) Label(stringResource(R.string.not_target_device))
                }
                GoldButton(stringResource(R.string.permissions) + " ›", onClick = onPermissions)
            }
            "appearance" -> {
                Label(stringResource(R.string.language))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Svenska", lang == "sv", Modifier.weight(1f)) { lang = "sv"; settings.language = "sv" }
                    Choice("English", lang == "en", Modifier.weight(1f)) { lang = "en"; settings.language = "en" }
                }

                Label(stringResource(R.string.theme))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ThemeChoice.LIGHT to R.string.theme_light, ThemeChoice.DARK to R.string.theme_dark, ThemeChoice.SYSTEM to R.string.theme_system)
                        .forEach { (t, label) ->
                            Choice(stringResource(label), theme == t, Modifier.weight(1f)) { theme = t; settings.theme = t; onThemeChanged(t) }
                        }
                }

                Label(stringResource(R.string.icon_color))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(stringResource(R.string.icon_dark), icon == IconChoice.DARK, Modifier.weight(1f)) { icon = IconChoice.DARK; AppIcon.set(ctx, icon) }
                    Choice(stringResource(R.string.icon_light), icon == IconChoice.LIGHT, Modifier.weight(1f)) { icon = IconChoice.LIGHT; AppIcon.set(ctx, icon) }
                }
                Label(stringResource(R.string.icon_color_sub))
            }
            "update" -> {
                UhmCard {
                    Text(stringResource(R.string.manual_update), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    Label(stringResource(R.string.version_installed, BuildConfig.VERSION_NAME))
                    GoldButton(stringResource(R.string.check_update), onClick = onUpdates)
                }
            }
            else -> {}
        }
    }
}

@Composable
fun SignatureSetupScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val repo = remember { SignatureSealRepository(ctx) }
    var s by remember { mutableStateOf(repo.load()) }
    var sigVersion by remember { mutableIntStateOf(0) }
    val signLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { sigVersion++ }
    val pickSeal = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { ctx.contentResolver.openInputStream(it)?.use { input -> repo.saveSealSource(input.readBytes()) } }
    }

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.signature_seal), crumb = stringResource(R.string.settings), onBack = onBack)
        Label(stringResource(R.string.preview_in_contract))
        Column(Modifier.fillMaxWidth().background(c.paper).border(1.dp, c.line).padding(14.dp)) {
            key(sigVersion, s) { se.snc.uhmolah.ui.SignatureBlock(caption = AppSettings(ctx).company().let { "${it.name} · ${it.ceoName}" }) }
        }

        // Tre signaturer: välj vilken som används i dokumenten. Signera öppnar helskärm med menyn på sidan.
        var active by remember { mutableIntStateOf(repo.activeSlot) }
        (1..SignatureSealRepository.SLOTS).forEach { slot ->
            val sig = remember(sigVersion, slot) { repo.signatureBitmap(slot) }
            UhmCard(highlight = active == slot) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.signature_n, slot), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                    if (active == slot) Text(stringResource(R.string.signature_in_use), color = c.ok, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                Box(
                    Modifier.fillMaxWidth().height(110.dp).background(c.paper).border(1.dp, c.line).clickable(enabled = sig != null) {
                        repo.activeSlot = slot; active = slot; sigVersion++
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (sig != null) androidx.compose.foundation.Image(sig.asImageBitmap(), contentDescription = stringResource(R.string.signature_n, slot), modifier = Modifier.fillMaxSize().padding(10.dp))
                    else Label(stringResource(R.string.signature_slot_empty))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sig != null && active != slot) PlainButton(stringResource(R.string.signature_use), Modifier.weight(1f)) { repo.activeSlot = slot; active = slot; sigVersion++ }
                    GoldButton(stringResource(if (sig == null) R.string.signature_sign else R.string.edit_signature), Modifier.weight(1f)) {
                        signLauncher.launch(android.content.Intent(ctx, se.snc.uhmolah.contract.SignActivity::class.java)
                            .putExtra(se.snc.uhmolah.contract.SignActivity.EXTRA_SLOT, slot))
                    }
                }
                if (sig != null) TextButton(onClick = { repo.deleteSignature(slot); sigVersion++ }) { Text(stringResource(R.string.delete_signature), color = c.warn) }
            }
        }
        Label(stringResource(R.string.sign_landscape_sub))

        UhmCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.seal), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                TextButton(onClick = { pickSeal.launch("image/png") }) { Text(stringResource(R.string.upload_png), color = c.accentInk) }
            }
            Label(stringResource(R.string.seal_size, s.sealSizePx))
            Slider(value = s.sealSizePx.toFloat(), onValueChange = { s = s.copy(sealSizePx = it.toInt()); repo.save(s) }, valueRange = 40f..160f)
            Label(stringResource(R.string.seal_opacity, (s.sealOpacity * 100).toInt()))
            Slider(value = s.sealOpacity, onValueChange = { s = s.copy(sealOpacity = it); repo.save(s) }, valueRange = 0.1f..1f)
            Label(stringResource(R.string.seal_rotation, s.sealRotationDeg.toInt()))
            Slider(value = s.sealRotationDeg, onValueChange = { s = s.copy(sealRotationDeg = it); repo.save(s) }, valueRange = -45f..45f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.seal_over_signature), color = c.ink, modifier = Modifier.weight(1f))
                Switch(checked = s.sealOverSignature, onCheckedChange = { s = s.copy(sealOverSignature = it); repo.save(s) })
            }
        }
        Label(stringResource(R.string.one_signature_one_seal))
    }
}

@Composable
fun TemplatesScreen(onBack: () -> Unit, onDefault: () -> Unit, onOpenDoc: (String) -> Unit, onDefaultInvoice: () -> Unit = {}) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("templates", android.content.Context.MODE_PRIVATE) }
    val docs = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("docs", emptySet())!!.sorted()) } }
    fun save() = prefs.edit().putStringSet("docs", docs.toSet()).apply()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        if (uri.toString() !in docs) { docs += uri.toString(); save() }
        onOpenDoc(uri.toString())
    }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.documents_templates), crumb = stringResource(R.string.settings), onBack = onBack)
        // Två standarddokument: avtalet (alltid engelska) och fakturan (appens språk)
        UhmCard(highlight = true) {
            Label(stringResource(R.string.default_contract))
            Text("Interaction and Advisory Fee Agreement", fontWeight = FontWeight.ExtraBold, color = c.ink)
            Label(stringResource(R.string.default_contract_sub))
            GoldButton(stringResource(R.string.open_edit), onClick = onDefault)
        }
        UhmCard(highlight = true) {
            Label(stringResource(R.string.default_invoice))
            Text(stringResource(R.string.default_invoice_name), fontWeight = FontWeight.ExtraBold, color = c.ink)
            Label(stringResource(R.string.default_invoice_sub))
            GoldButton(stringResource(R.string.open_edit), onClick = onDefaultInvoice)
        }
        Label(stringResource(R.string.demo_folder_note))
        GoldButton(stringResource(R.string.fetch_document)) {
            pick.launch(arrayOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.oasis.opendocument.text", "application/pdf", "image/png", "image/jpeg",
                "application/octet-stream",
            ))
        }
        Label(stringResource(R.string.fetched_documents))
        if (docs.isEmpty()) Label(stringResource(R.string.no_documents_yet))
        docs.toList().forEach { d ->
            val u = Uri.parse(d)
            val name = remember(d) { se.snc.uhmolah.docs.DocLoader.displayName(ctx, u) }
            val placed = remember(d) { se.snc.uhmolah.docs.PlacementStore(ctx).load(d).size }
            UhmCard {
                Text(name, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Label(stringResource(R.string.fields_placed, placed))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton(stringResource(R.string.open), Modifier.weight(1f)) { onOpenDoc(d) }
                    PlainButton(stringResource(R.string.remove), Modifier.weight(1f)) {
                        docs.remove(d); save(); se.snc.uhmolah.docs.PlacementStore(ctx).delete(d)
                        runCatching { ctx.contentResolver.releasePersistableUriPermission(u, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    }
                }
            }
        }
        Label(stringResource(R.string.placeable_fields))
    }
}

@Composable
fun ShareScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var finished by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    val record = RecordingSession.lastFinished.value ?: RecordingSession.current.value

    fun export(): Pair<Uri, String>? = record?.let {
        val uri = DocumentExporter(ctx).export(it, format, finished)
        uri to CaseStorage.mimeFor(format.ext)
    }

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.share_document), onBack = onBack)
        if (record == null) { Label(stringResource(R.string.nothing_yet)); return@Column }
        // Hela ärendemappen UHM-…: alla filer (avtal, faktura, ljud, video, bilder)
        val files = remember(record.serial) { CaseStorage(ctx).listCaseFiles(record.serial) }
        val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
            if (tree != null) {
                runCatching { ctx.contentResolver.takePersistableUriPermission(tree, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                val n = CaseStorage(ctx).copyCaseTo(record.serial, tree)
                status = ctx.getString(R.string.copied_files, n, record.serial.toString())
            }
        }
        UhmCard(highlight = true) {
            Text(record.serial.toString(), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Label(stringResource(R.string.case_files_count, files.size))
            files.forEach { Text(it.name, color = c.ink, fontSize = 13.sp) }
            GoldButton(stringResource(R.string.share_whole_case)) {
                if (CaseSharer.shareCase(ctx, record.serial) == 0) status = ctx.getString(R.string.nothing_yet)
            }
            PlainButton(stringResource(R.string.copy_to_folder)) { pickFolder.launch(null) }
            Label(stringResource(R.string.share_whole_case_sub))
        }
        if (status.isNotEmpty()) Label(status)

        Text(stringResource(R.string.share_single_document), color = c.ink, fontWeight = FontWeight.ExtraBold)
        Label(stringResource(R.string.status))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(stringResource(R.string.finished), finished, Modifier.weight(1f)) { finished = true }
            Choice(stringResource(R.string.unfinished), !finished, Modifier.weight(1f)) { finished = false }
        }
        Label(stringResource(R.string.format))
        ExportFormat.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f -> Choice(".${f.ext}", format == f, Modifier.weight(1f), singleLine = true) { format = f } }
            }
        }
        GoldButton(stringResource(R.string.share)) {
            export()?.let { (u, m) -> Sharer.share(ctx, listOf(u), m, se.snc.uhmolah.contract.ContractText.fileBase(record)) }
        }
        PlainButton(stringResource(R.string.case_folder_save)) {
            export()?.let { status = ctx.getString(R.string.saved_in, "Download/Uhmolah/${record.serial.caseFolderName}/") }
        }
    }
}

@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val checker = remember { UpdateChecker(ctx) }
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var message by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(-1f) }
    var history by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header(stringResource(R.string.updates), crumb = stringResource(R.string.settings), onBack = onBack)
        release?.let { r ->
            UhmCard(highlight = true) {
                Text(stringResource(R.string.new_version), color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Text("Uhmolah ${r.version}", color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Label(stringResource(R.string.you_have, BuildConfig.VERSION_NAME, r.sizeBytes / 1_000_000))
                if (r.notes.isNotBlank()) {
                    Label(stringResource(R.string.whats_new))
                    Text(r.notes, color = c.ink, fontSize = 14.sp)
                }
                if (progress >= 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                GoldButton(stringResource(R.string.download_install), enabled = progress < 0f) {
                    scope.launch {
                        progress = 0f
                        runCatching { checker.install(checker.download(r) { progress = it }) }
                            .onFailure { message = ctx.getString(R.string.update_failed) }
                        progress = -1f
                    }
                }
            }
        }
        UhmCard {
            Text(stringResource(R.string.how_it_works), color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            Text("1. " + stringResource(R.string.step_download), color = c.ink)
            Text("2. " + stringResource(R.string.step_confirm), color = c.ink)
            Text("3. " + stringResource(R.string.step_restart), color = c.ink)
        }
        UhmCard {
            Text(stringResource(R.string.manual_update), color = c.ink, fontWeight = FontWeight.Bold)
            Label(stringResource(R.string.manual_update_sub))
            GoldButton(stringResource(R.string.check_update)) {
                scope.launch {
                    message = ctx.getString(R.string.checking)
                    val r = runCatching { checker.latest() }.getOrNull()
                    history = runCatching { checker.history() }.getOrDefault(emptyList())
                    release = r?.takeIf { checker.isNewer(it.version, BuildConfig.VERSION_NAME) }
                    message = when {
                        r == null -> ctx.getString(R.string.update_failed)
                        release == null -> ctx.getString(R.string.up_to_date)
                        else -> ""
                    }
                }
            }
            if (message.isNotEmpty()) Label(message)
        }
        if (history.isNotEmpty()) {
            Label(stringResource(R.string.version_history))
            history.forEach { (version, notes) ->
                UhmCard {
                    Text(stringResource(R.string.version_label, version), color = c.ink, fontWeight = FontWeight.ExtraBold)
                    Text(notes, color = c.ink, fontSize = 13.sp)
                }
            }
        }
        Text(stringResource(R.string.developed_by), color = c.mute, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

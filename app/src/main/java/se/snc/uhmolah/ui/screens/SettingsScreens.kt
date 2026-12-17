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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import se.snc.uhmolah.ui.SaveBar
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
    var widgetOn by remember { mutableStateOf(settings.floatingWidget) }
    var ceo by remember { mutableStateOf(settings.ceoName) }
    var orgNo by remember { mutableStateOf(settings.companyOrgNumber) }
    var bank by remember { mutableStateOf(settings.bank) }
    var bankMsg by remember { mutableStateOf("") }
    val savedInfo = LicenseKey.parse(savedKey)
    val active = LicenseKey.isValid(savedKey)
    var infoSec by remember { mutableIntStateOf(settings.infoSeconds) }
    var currency by remember { mutableStateOf(settings.currency) }
    var savedCurrency by remember { mutableStateOf(currency) }
    var vat by remember { mutableStateOf(settings.vatPercent.toString()) }
    var savedVat by remember { mutableStateOf(vat) }
    var taxOn by remember { mutableStateOf(settings.taxEnabled) }
    var taxPct by remember { mutableStateOf(settings.taxPercent.toString()) }
    var savedTax by remember { mutableStateOf(taxOn to taxPct) }
    val infoDraft = remember { InfoMessageDraft(ctx) }
    // Senast sparade värden per meny; jämförs med fälten för att visa "inte sparat".
    var savedCompany by remember { mutableStateOf(settings.ceoName to settings.companyOrgNumber) }
    var savedBank by remember { mutableStateOf(settings.bank) }
    var savedInfoSec by remember { mutableIntStateOf(settings.infoSeconds) }
    var savedMedia by remember { mutableStateOf(listOf<Any>(settings.audioFormat, settings.askOnCalls, settings.floatingWidget, settings.cameraChoice, settings.videoQuality)) }
    var savedLook by remember { mutableStateOf(Triple(settings.language, settings.theme, AppIcon.current(ctx))) }
    // Bekräftelse efter Spara (överlever att appen startas om vid byte av språk).
    var savedMsg by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = section != null) { section = null; savedMsg = null }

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
            onBack = { if (section != null) { section = null; savedMsg = null } else onBack() },
        )
        when (section) {
            null -> {
                // Menyknappar: varje del öppnas för sig, så att man slipper scrolla.
                val tiles = listOf(
                    "license" to (stringResource(R.string.license_key) to if (active) stringResource(R.string.license_active_badge) else stringResource(R.string.license_missing_short)),
                    "company" to (stringResource(R.string.company_details) to settings.companyOrgNumber),
                    "bank" to (stringResource(R.string.bank_details) to bank.ibanFormatted.ifBlank { stringResource(R.string.not_filled_in) }),
                    "billing" to (stringResource(R.string.billing) to "$infoSec s · " + se.snc.uhmolah.domain.Billing.currency + (if (lang == "en") " · VAT " else " · moms ") + se.snc.uhmolah.domain.Billing.vatPercent + " %"),
                    "media" to (stringResource(R.string.media) to stringResource(R.string.media_summary)),
                    "signature" to (stringResource(R.string.signature_seal) to stringResource(R.string.signatures_count)),
                    "templates" to (stringResource(R.string.documents_templates) to if (lang == "en") "Agreement, invoice" else "Avtal, faktura"),
                    "permissions" to (stringResource(R.string.permissions) to if (CallAudio.canRecordBothSides(ctx)) stringResource(R.string.call_audio_short) else ""),
                    "appearance" to (stringResource(R.string.appearance) to (if (lang == "en") "English" else "Svenska")),
                    "update" to (stringResource(R.string.manual_update) to "v" + BuildConfig.VERSION_NAME),
                    "manual" to (stringResource(R.string.manual) to stringResource(R.string.manual_sub)),
                )
                tiles.chunked(2).forEach { row ->
                    se.snc.uhmolah.ui.EqualRow(10.dp) {
                        row.forEach { (id, t) ->
                            // Alla rutor lika stora: samma minsta höjd i alla rader, rubrik högst två rader, undertext en rad
                            UhmCard(Modifier.weight(1f).heightIn(min = 104.dp).clickable {
                                when (id) { "signature" -> onSignature(); "templates" -> onTemplates(); "manual" -> onManual(); else -> { section = id; savedMsg = null } }
                            }, highlight = id == "license" && !active) {
                                Text(t.first, fontWeight = FontWeight.ExtraBold, color = c.ink, fontSize = 15.sp, maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, lineHeight = 19.sp)
                                Text(t.second.ifBlank { " " }, color = c.mute, fontSize = 12.sp, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
                        se.snc.uhmolah.ui.GoldOutlineButton(stringResource(R.string.confirm_key), enabled = key.isNotBlank()) {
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
                    OutlinedTextField(ceo, { ceo = it; savedMsg = null }, label = { Text(stringResource(R.string.ceo_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(orgNo, { orgNo = it; savedMsg = null }, label = { Text(stringResource(R.string.company_org_no)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    SaveBar(dirty = (ceo to orgNo) != savedCompany, savedText = savedMsg) {
                        settings.ceoName = ceo; settings.companyOrgNumber = orgNo; savedCompany = ceo to orgNo
                        savedMsg = ctx.getString(R.string.saved_company)
                    }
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
                    SaveBar(dirty = bank != savedBank, savedText = bankMsg.ifEmpty { null }, label = stringResource(R.string.bank_save)) {
                        se.snc.uhmolah.service.BankUpdate.apply(ctx, bank)
                        savedBank = bank
                        bankMsg = ctx.getString(R.string.bank_saved)
                    }
                }
            }
            "billing" -> {
                UhmCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.info_period), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                        Text("$infoSec s", color = c.accentInk, fontWeight = FontWeight.ExtraBold)
                    }
                    Slider(colors = se.snc.uhmolah.ui.goldSliderColors(), value = infoSec.toFloat(), onValueChange = { infoSec = it.toInt(); savedMsg = null },
                        valueRange = 0f..60f, steps = 11)
                    Label(stringResource(R.string.info_period_sub))
                }
                // Informationsmeddelanden: standard (låst) och egna, med text och ljudfil; följer appens språk
                InfoMessageSettings(infoDraft)
                CurrencyPicker(currency, lang == "en") { currency = it; savedMsg = null }
                // Moms (i dokumenten) och skatt att avsätta (bara i appen, standard av)
                UhmCard {
                    Text(if (lang == "en") "VAT" else "Moms", fontWeight = FontWeight.ExtraBold, color = c.ink)
                    androidx.compose.material3.OutlinedTextField(vat, { v -> vat = v.filter(Char::isDigit).take(2); savedMsg = null },
                        label = { Text(if (lang == "en") "VAT %" else "Moms %") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    se.snc.uhmolah.ui.EqualRow(8.dp) {
                        listOf("25", "12", "6", "0").forEach { p -> Choice("$p %", vat == p, Modifier.weight(1f), singleLine = true) { vat = p; savedMsg = null } }
                    }
                    Label(if (lang == "en") "Used in agreements, invoices and bookings. Each new case and booking keeps the rate it was created with."
                        else "Används i avtal, fakturor och bokningar. Varje nytt ärende och ny bokning behåller momssatsen den skapades med.")
                }
                UhmCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (lang == "en") "Tax to set aside" else "Skatt att avsätta", fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                        se.snc.uhmolah.ui.GoldSwitch(taxOn, { taxOn = it; savedMsg = null })
                    }
                    if (taxOn) androidx.compose.material3.OutlinedTextField(taxPct, { v -> taxPct = v.filter(Char::isDigit).take(2); savedMsg = null },
                        label = { Text(if (lang == "en") "Tax %" else "Skatt %") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    Label(if (lang == "en") "Off by default. Shown only in the app (after a call and in bookings), never in the documents."
                        else "Av som standard. Visas bara i appen (efter samtal och i bokningar), aldrig i dokumenten.")
                }
                UhmCard {
                    RowKV(stringResource(R.string.rate_per_minute), se.snc.uhmolah.domain.Billing.money(9) + " / " + se.snc.uhmolah.domain.Billing.money(200))
                    RowKV(stringResource(R.string.serial_prefix), "UHM-${LocalDate.now().year}-")
                    RowKV(stringResource(R.string.case_folder), "Download/Uhmolah/UHM-${LocalDate.now().year}-000001")
                    RowKV(stringResource(R.string.demo_folder), "/Download/Demo")
                }
                SaveBar(dirty = infoSec != savedInfoSec || infoDraft.dirty || currency != savedCurrency || vat != savedVat || (taxOn to taxPct) != savedTax, savedText = savedMsg) {
                    settings.infoSeconds = infoSec; savedInfoSec = infoSec
                    settings.currency = currency; savedCurrency = currency
                    settings.vatPercent = vat.toLongOrNull()?.coerceIn(0, 99) ?: 25; vat = settings.vatPercent.toString(); savedVat = vat
                    settings.taxPercent = taxPct.toLongOrNull()?.coerceIn(0, 99) ?: 30; taxPct = settings.taxPercent.toString()
                    settings.taxEnabled = taxOn; savedTax = taxOn to taxPct
                    infoDraft.save(ctx)
                    savedMsg = ctx.getString(R.string.saved_billing)
                }
            }
            "media" -> {
                // Media: ljudformat och videokvalitet (förklaras i manualen)
                UhmCard {
                    Text(stringResource(R.string.media), fontWeight = FontWeight.ExtraBold, color = c.ink)
                    Label(stringResource(R.string.audio_format))
                    se.snc.uhmolah.ui.EqualRow(8.dp) {
                        Choice(stringResource(R.string.audio_ogg), audioFmt == se.snc.uhmolah.AudioFormatChoice.OGG_OPUS, Modifier.weight(1f)) {
                            audioFmt = se.snc.uhmolah.AudioFormatChoice.OGG_OPUS; savedMsg = null }
                        Choice(stringResource(R.string.audio_m4a), audioFmt == se.snc.uhmolah.AudioFormatChoice.M4A_AAC, Modifier.weight(1f)) {
                            audioFmt = se.snc.uhmolah.AudioFormatChoice.M4A_AAC; savedMsg = null }
                    }
                    Label(stringResource(if (audioFmt == se.snc.uhmolah.AudioFormatChoice.OGG_OPUS) R.string.audio_ogg_sub else R.string.audio_m4a_sub))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ask_on_calls), color = c.ink, fontWeight = FontWeight.Bold)
                    Label(stringResource(R.string.ask_on_calls_sub))
                }
                se.snc.uhmolah.ui.GoldSwitch(askCalls, { askCalls = it; savedMsg = null })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.floating_widget), color = c.ink, fontWeight = FontWeight.Bold)
                    Label(stringResource(R.string.floating_widget_sub))
                }
                se.snc.uhmolah.ui.GoldSwitch(widgetOn, { widgetOn = it; savedMsg = null })
            }
            Label(stringResource(R.string.camera_choice))
                    se.snc.uhmolah.ui.EqualRow(8.dp) {
                        listOf(se.snc.uhmolah.CameraChoice.BOTH to R.string.camera_both, se.snc.uhmolah.CameraChoice.BACK to R.string.camera_back,
                            se.snc.uhmolah.CameraChoice.FRONT to R.string.camera_front).forEach { (k, label) ->
                            Choice(stringResource(label), camera == k, Modifier.weight(1f)) { camera = k; savedMsg = null }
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
                        Choice(stringResource(label), videoQ == q, Modifier.fillMaxWidth()) { videoQ = q; savedMsg = null }
                    }
                    Label(stringResource(when (videoQ) {
                        se.snc.uhmolah.VideoQualityChoice.EFFICIENT_1080 -> R.string.video_efficient_sub
                        se.snc.uhmolah.VideoQualityChoice.SAVE_720 -> R.string.video_save_sub
                        se.snc.uhmolah.VideoQualityChoice.LOW_480 -> R.string.video_low_sub
                        se.snc.uhmolah.VideoQualityChoice.BEST_1080 -> R.string.video_best_sub
                    }))
                    SaveBar(dirty = listOf<Any>(audioFmt, askCalls, widgetOn, camera, videoQ) != savedMedia, savedText = savedMsg) {
                        settings.audioFormat = audioFmt; settings.askOnCalls = askCalls; settings.floatingWidget = widgetOn
                        settings.cameraChoice = camera; settings.videoQuality = videoQ
                        val svc = android.content.Intent(ctx, se.snc.uhmolah.service.FloatingWidgetService::class.java)
                        if (widgetOn && android.provider.Settings.canDrawOverlays(ctx)) runCatching { ctx.startForegroundService(svc) }
                        else ctx.stopService(svc)
                        savedMedia = listOf(audioFmt, askCalls, widgetOn, camera, videoQ)
                        savedMsg = ctx.getString(R.string.saved_media)
                    }
                }
            }
            "permissions" -> {
                SystemModeCard()
                GoldButton(stringResource(R.string.permissions) + " ›", onClick = onPermissions)
            }
            "appearance" -> {
                Label(stringResource(R.string.language))
                se.snc.uhmolah.ui.EqualRow(8.dp) {
                    Choice("Svenska", lang == "sv", Modifier.weight(1f)) { lang = "sv"; savedMsg = null }
                    Choice("English", lang == "en", Modifier.weight(1f)) { lang = "en"; savedMsg = null }
                }

                Label(stringResource(R.string.theme))
                se.snc.uhmolah.ui.EqualRow(8.dp) {
                    listOf(ThemeChoice.LIGHT to R.string.theme_light, ThemeChoice.DARK to R.string.theme_dark, ThemeChoice.SYSTEM to R.string.theme_system)
                        .forEach { (t, label) ->
                            Choice(stringResource(label), theme == t, Modifier.weight(1f)) { theme = t; savedMsg = null }
                        }
                }

                Label(stringResource(R.string.icon_color))
                se.snc.uhmolah.ui.EqualRow(8.dp) {
                    Choice(stringResource(R.string.icon_dark), icon == IconChoice.DARK, Modifier.weight(1f)) { icon = IconChoice.DARK; savedMsg = null }
                    Choice(stringResource(R.string.icon_light), icon == IconChoice.LIGHT, Modifier.weight(1f)) { icon = IconChoice.LIGHT; savedMsg = null }
                }
                Label(stringResource(R.string.icon_color_sub))
                SaveBar(dirty = Triple(lang, theme, icon) != savedLook, savedText = savedMsg) {
                    savedLook = Triple(lang, theme, icon)
                    savedMsg = ctx.getString(R.string.saved_appearance)
                    settings.theme = theme; onThemeChanged(theme)
                    if (icon != AppIcon.current(ctx)) AppIcon.set(ctx, icon)
                    // Språket sist: appen ritas om på det nya språket, och bekräftelsen finns kvar.
                    if (lang != settings.language) {
                        settings.language = lang
                        // Notiskanalernas namn i LineageOS Inställningar på det nya språket.
                        runCatching { se.snc.uhmolah.service.Notifications.createChannels(ctx.createConfigurationContext(
                            android.content.res.Configuration(ctx.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag(lang)) })) }
                    }
                }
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
    var savedS by remember { mutableStateOf(s) }
    var sigVersion by remember { mutableIntStateOf(0) }
    var active by remember { mutableIntStateOf(repo.activeSlot) }
    var savedActive by remember { mutableIntStateOf(repo.activeSlot) }
    var status by remember { mutableStateOf<String?>(null) }
    var signingSlot by remember { mutableIntStateOf(0) }
    val signLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        sigVersion++
        // Bläck och linje ställs in vid signeringen och sparas där.
        repo.load().let { l -> s = s.copy(inkColor = l.inkColor, strokeWidthPx = l.strokeWidthPx); savedS = savedS.copy(inkColor = l.inkColor, strokeWidthPx = l.strokeWidthPx) }
        if (r.resultCode == android.app.Activity.RESULT_OK) status = ctx.getString(R.string.saved_signature_n, signingSlot)
    }
    val pickSeal = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            ctx.contentResolver.openInputStream(it)?.use { input -> repo.saveSealSource(input.readBytes()) }
            sigVersion++; status = ctx.getString(R.string.saved_seal_image)
        }
    }

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.signature_seal), crumb = stringResource(R.string.settings), onBack = onBack)
        Label(stringResource(R.string.preview_in_contract))
        Column(Modifier.fillMaxWidth().background(c.paper).border(1.dp, c.line).padding(14.dp)) {
            key(sigVersion, s, active) {
                se.snc.uhmolah.ui.SignatureBlock(caption = AppSettings(ctx).company().let { "${it.name} · ${it.ceoName}" }, previewSettings = s, previewSlot = active)
            }
        }

        // Tre signaturer: välj vilken som används i dokumenten. Signera öppnar helskärm med menyn på sidan.
        (1..SignatureSealRepository.SLOTS).forEach { slot ->
            val sig = remember(sigVersion, slot) { repo.signatureBitmap(slot) }
            UhmCard(highlight = active == slot) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.signature_n, slot), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                    if (active == slot) Text(stringResource(R.string.signature_in_use), color = c.ok, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                Box(
                    Modifier.fillMaxWidth().height(110.dp).background(c.paper).border(1.dp, c.line).clickable(enabled = sig != null) {
                        active = slot; status = null
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (sig != null) androidx.compose.foundation.Image(sig.asImageBitmap(), contentDescription = stringResource(R.string.signature_n, slot), modifier = Modifier.fillMaxSize().padding(10.dp))
                    else Label(stringResource(R.string.signature_slot_empty))
                }
                se.snc.uhmolah.ui.EqualRow(8.dp) {
                    if (sig != null && active != slot) PlainButton(stringResource(R.string.signature_use), Modifier.weight(1f)) { active = slot; status = null }
                    GoldButton(stringResource(if (sig == null) R.string.signature_sign else R.string.edit_signature), Modifier.weight(1f)) {
                        signingSlot = slot
                        signLauncher.launch(android.content.Intent(ctx, se.snc.uhmolah.contract.SignActivity::class.java)
                            .putExtra(se.snc.uhmolah.contract.SignActivity.EXTRA_SLOT, slot))
                    }
                }
                if (sig != null) TextButton(onClick = { repo.deleteSignature(slot); sigVersion++; status = ctx.getString(R.string.deleted_signature_n, slot) }) { Text(stringResource(R.string.delete_signature), color = c.warn) }
            }
        }
        Label(stringResource(R.string.sign_landscape_sub))

        UhmCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.seal), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                TextButton(onClick = { pickSeal.launch("image/png") }) { Text(stringResource(R.string.upload_png), color = c.accentInk) }
            }
            Label(stringResource(R.string.seal_size, s.sealSizePx))
            Slider(colors = se.snc.uhmolah.ui.goldSliderColors(), value = s.sealSizePx.toFloat(), onValueChange = { s = s.copy(sealSizePx = it.toInt()); status = null }, valueRange = 40f..160f)
            Label(stringResource(R.string.seal_opacity, (s.sealOpacity * 100).toInt()))
            Slider(colors = se.snc.uhmolah.ui.goldSliderColors(), value = s.sealOpacity, onValueChange = { s = s.copy(sealOpacity = it); status = null }, valueRange = 0.1f..1f)
            Label(stringResource(R.string.seal_rotation, s.sealRotationDeg.toInt()))
            Slider(colors = se.snc.uhmolah.ui.goldSliderColors(), value = s.sealRotationDeg, onValueChange = { s = s.copy(sealRotationDeg = it); status = null }, valueRange = -45f..45f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.seal_over_signature), color = c.ink, modifier = Modifier.weight(1f))
                se.snc.uhmolah.ui.GoldSwitch(s.sealOverSignature, { s = s.copy(sealOverSignature = it); status = null })
            }
        }
        Label(stringResource(R.string.one_signature_one_seal))
        SaveBar(dirty = s != savedS || active != savedActive, savedText = status) {
            repo.load().let { l -> s = s.copy(inkColor = l.inkColor, strokeWidthPx = l.strokeWidthPx) }
            repo.save(s); savedS = s
            if (repo.signatureBitmap(active) != null) repo.activeSlot = active
            savedActive = active
            sigVersion++
            status = ctx.getString(R.string.saved_signature_settings)
        }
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
                se.snc.uhmolah.ui.EqualRow(8.dp) {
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
            GoldButton(stringResource(R.string.share_whole_case)) {
                if (CaseSharer.shareCase(ctx, record.serial) == 0) status = ctx.getString(R.string.nothing_yet)
            }
            PlainButton(stringResource(R.string.copy_to_folder)) { pickFolder.launch(null) }
            Label(stringResource(R.string.share_whole_case_sub))
        }
        // En och en, valda eller alla tillsammans
        val viewer = se.snc.uhmolah.ui.LocalDocViewer.current
        se.snc.uhmolah.ui.FileShareList(files.sortedBy { it.name }, record.serial.toString()) { f ->
            se.snc.uhmolah.ui.openFile(ctx, viewer, f.uri, f.name, f.mime)
        }
        if (status.isNotEmpty()) Label(status)
        se.snc.uhmolah.ui.StatusToast(status.ifEmpty { null })

        Text(stringResource(R.string.share_single_document), color = c.ink, fontWeight = FontWeight.ExtraBold)
        Label(stringResource(R.string.status))
        se.snc.uhmolah.ui.EqualRow(8.dp) {
            Choice(stringResource(R.string.finished), finished, Modifier.weight(1f)) { finished = true }
            Choice(stringResource(R.string.unfinished), !finished, Modifier.weight(1f)) { finished = false }
        }
        Label(stringResource(R.string.format))
        ExportFormat.entries.chunked(3).forEach { row ->
            se.snc.uhmolah.ui.EqualRow(8.dp) {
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
                if (progress >= 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = c.gold, trackColor = c.mute.copy(alpha = 0.35f))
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

/** Samtalsljud från båda parter: rotmodulens tre kontroller med råd. Visas i Behörigheter. */
@Composable
fun SystemModeCard() {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    UhmCard(highlight = CallAudio.canRecordBothSides(ctx)) {
        Text(stringResource(R.string.system_mode), fontWeight = FontWeight.ExtraBold, color = c.ink)
        Label(stringResource(if (CallAudio.canRecordBothSides(ctx)) R.string.call_audio_both else R.string.system_mode_off))
        val target = remember { CallAudio.isTargetDevice() }
    Label(remember { CallAudio.deviceText() })
    if (!target) Label(stringResource(R.string.not_target_device))
        // Steg för steg: var stannar rotmodulen?
        val chk = remember { CallAudio.check(ctx) }
        listOf(
            chk.apkInSystem to R.string.module_check_mounted,
            chk.runsAsSystemApp to R.string.module_check_system_app,
            chk.permissionGranted to R.string.module_check_permission,
            chk.screenWithoutAsking to R.string.module_check_screen,
        ).forEach { (ok, label) ->
            Text((if (ok) "✓ " else "✗ ") + stringResource(label), color = if (ok) c.ok else c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        // Femte kontrollen: informationsmeddelandet kan spelas in i telefonsamtalet (behörighet från modulen 1.1.20)
        val intoCall = remember { ctx.checkSelfPermission("android.permission.MODIFY_PHONE_STATE") == android.content.pm.PackageManager.PERMISSION_GRANTED }
        val en5 = se.snc.uhmolah.AppSettings(ctx).language == "en"
        Text((if (intoCall) "✓ " else "✗ ") + (if (en5) "Information message is played into phone calls" else "Informationsmeddelandet spelas in i telefonsamtal"),
            color = if (intoCall) c.ok else c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (!intoCall) Label(if (en5) "Install the module from 1.1.20 and restart the phone. Until then the message is played through the speaker."
            else "Installera modulen från 1.1.20 och starta om telefonen. Till dess spelas meddelandet i högtalaren.")
        when {
            !chk.apkInSystem -> Label(stringResource(R.string.module_hint_not_mounted))
            !chk.runsAsSystemApp -> Label(stringResource(R.string.module_hint_reboot))
            !chk.permissionGranted -> Label(stringResource(R.string.module_hint_permission))
            !chk.screenWithoutAsking -> Label(stringResource(R.string.module_hint_screen))
        }
    }
}


/**
 * Valuta för alla belopp: alla valutor (ISO 4217) som telefonen känner till, med kod och namn på appens språk.
 * Sök på kod eller namn; vald valuta överst. Vanliga valutor visas först.
 */
@Composable
internal fun CurrencyPicker(selected: String, en: Boolean, onPick: (String) -> Unit) {
    val c = se.snc.uhmolah.ui.theme.LocalUhm.current
    val loc = if (en) java.util.Locale.ENGLISH else java.util.Locale.forLanguageTag("sv")
    val common = listOf("SEK", "EUR", "USD", "GBP", "NOK", "DKK", "CHF", "AED", "SAR", "IQD", "TRY", "JPY", "CNY")
    val all = remember(en) {
        java.util.Currency.getAvailableCurrencies()
            .map { it.currencyCode to it.getDisplayName(loc).replaceFirstChar { ch -> ch.titlecase(loc) } }
            .distinctBy { it.first }
            .sortedWith(compareBy<Pair<String, String>>({ val i = common.indexOf(it.first); if (i < 0) Int.MAX_VALUE else i }, { it.first }))
    }
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    se.snc.uhmolah.ui.UhmCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (en) "Currency" else "Valuta", fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
            Text(selected, color = c.accentInk, fontWeight = FontWeight.ExtraBold)
        }
        Label((all.firstOrNull { it.first == selected }?.second ?: selected) +
            (if (en) " · used for all amounts, documents and invoices" else " · används för alla belopp, dokument och fakturor"))
        // Sökrutan står alltid överst: skriv kod, namn eller land (t.ex. "eur", "dirham", "norsk") – träffarna visas direkt
        androidx.compose.material3.OutlinedTextField(query, { query = it; showAll = false },
            label = { Text(if (en) "Search currency (code or name)" else "Sök valuta (kod eller namn)") },
            placeholder = { Text(if (en) "e.g. EUR, dollar, dirham" else "t.ex. EUR, dollar, dirham") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            trailingIcon = { if (query.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { query = "" }) { Text("✕", color = c.mute) } })
        val q = query.trim()
        val hits = when {
            q.isNotBlank() -> all.filter { it.first.startsWith(q, true) } +
                all.filter { !it.first.startsWith(q, true) && (it.first.contains(q, true) || it.second.contains(q, true)) }
            showAll -> all
            else -> all.filter { it.first in common }
        }
        if (q.isBlank() && !showAll) Label(if (en) "Common currencies – or search above" else "Vanliga valutor – eller sök ovan")
        if (q.isNotBlank() && hits.isEmpty()) Label(if (en) "No currency matches \"$q\"." else "Ingen valuta matchar \"$q\".")
        // Högst 12 träffar åt gången, så att man aldrig behöver scrolla långt
        hits.take(if (showAll) hits.size else 12).forEach { (code, name) ->
            val on = code == selected
            Row(
                Modifier.fillMaxWidth().clickable { onPick(code); query = ""; showAll = false }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(code, color = if (on) c.accentInk else c.ink, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal, modifier = Modifier.width(56.dp))
                Text(name, color = if (on) c.accentInk else c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (on) Text("✓", color = c.accentInk, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (q.isNotBlank() && hits.size > 12) Label(if (en) "${hits.size - 12} more – type more letters" else "${hits.size - 12} till – skriv fler bokstäver")
        if (q.isBlank()) se.snc.uhmolah.ui.PlainButton(if (showAll) (if (en) "Show common only" else "Visa bara vanliga")
            else (if (en) "Show all ${all.size} currencies" else "Visa alla ${all.size} valutor")) { showAll = !showAll }
    }
}

package se.snc.uhmolah.ui.screens

import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.runtime.mutableFloatStateOf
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
    onSignature: () -> Unit, onTemplates: () -> Unit, onUpdates: () -> Unit,
) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var theme by remember { mutableStateOf(settings.theme) }
    var lang by remember { mutableStateOf(settings.language) }
    var key by remember { mutableStateOf(settings.licenseKey) }
    var savedKey by remember { mutableStateOf(settings.licenseKey) }
    var keyMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var icon by remember { mutableStateOf(AppIcon.current(ctx)) }
    val savedInfo = LicenseKey.parse(savedKey)
    val active = LicenseKey.isValid(savedKey)

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.settings), onBack = onBack)

        UhmCard(highlight = active) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.license_key), fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                if (active) Text(stringResource(R.string.license_active_badge), color = c.ok, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
            if (active && savedInfo != null) {
                Label(stringResource(R.string.valid_until, savedInfo.validUntil.toString()))
            }
            OutlinedTextField(
                value = key, onValueChange = { key = it.uppercase(); keyMessage = null },
                placeholder = { Text("UHM2-…") }, singleLine = false, minLines = 2, maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )
            GoldButton(stringResource(R.string.confirm_key), enabled = key.isNotBlank()) {
                val parsed = LicenseKey.parse(key)
                keyMessage = when {
                    parsed == null -> false to ctx.getString(R.string.key_invalid)
                    !LicenseKey.isValid(key) -> false to ctx.getString(R.string.key_expired, parsed.validUntil.toString())
                    else -> {
                        settings.licenseKey = key; savedKey = key
                        true to ctx.getString(R.string.key_ok, parsed.validUntil.toString())
                    }
                }
            }
            keyMessage?.let { (ok, text) ->
                Text((if (ok) "✓ " else "✗ ") + text, color = if (ok) c.ok else c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (!active && keyMessage == null) Label(stringResource(R.string.license_missing))
        }

        UhmCard {
            RowKV(stringResource(R.string.rate_per_minute), "200 kr")
            RowKV(stringResource(R.string.serial_prefix), "UHM-${LocalDate.now().year}-")
            RowKV(stringResource(R.string.case_folder), "Download/Uhmolah/Case-<snr>")
            RowKV(stringResource(R.string.demo_folder), "/Download/Demo")
            TextButton(onClick = onSignature) { Text(stringResource(R.string.signature_seal) + " ›", color = c.ink) }
            TextButton(onClick = onTemplates) { Text(stringResource(R.string.documents_templates) + " ›", color = c.ink) }
        }

        UhmCard(highlight = CallAudio.canRecordBothSides(ctx)) {
            Text(stringResource(R.string.system_mode), fontWeight = FontWeight.ExtraBold, color = c.ink)
            Label(stringResource(if (CallAudio.canRecordBothSides(ctx)) R.string.call_audio_both else R.string.system_mode_off))
            if (!CallAudio.isTargetDevice()) Label(stringResource(R.string.not_target_device))
        }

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

        UhmCard {
            Text(stringResource(R.string.manual_update), fontWeight = FontWeight.ExtraBold, color = c.ink)
            Label(stringResource(R.string.version_installed, BuildConfig.VERSION_NAME))
            GoldButton(stringResource(R.string.check_update), onClick = onUpdates)
        }
        Text(stringResource(R.string.developed_by), color = c.mute, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun SignatureSetupScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val repo = remember { SignatureSealRepository(ctx) }
    var s by remember { mutableStateOf(repo.load()) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val pickSeal = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { ctx.contentResolver.openInputStream(it)?.use { input -> repo.saveSealSource(input.readBytes()) } }
    }
    val ink = Color(s.inkColor)

    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.signature_seal), crumb = stringResource(R.string.settings), onBack = onBack)

        Label(stringResource(R.string.draw_signature))
        Canvas(
            Modifier.fillMaxWidth().height(160.dp).background(c.paper).border(1.dp, c.line)
                .onSizeChanged { canvasSize = androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current = listOf(it) },
                        onDrag = { change, _ -> current = current + change.position },
                        onDragEnd = { strokes += current; current = emptyList() },
                    )
                }
        ) {
            (strokes + listOf(current)).forEach { line ->
                line.zipWithNext { a, b -> drawLine(ink, a, b, strokeWidth = s.strokeWidthPx * density, cap = StrokeCap.Round) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton(stringResource(R.string.clear), Modifier.weight(1f)) { strokes.clear() }
            GoldButton(stringResource(R.string.save_signature), Modifier.weight(1f)) {
                repo.saveSignature(renderStrokes(strokes, canvasSize, s.strokeWidthPx * 2, s.inkColor))
            }
        }
        Label(stringResource(R.string.line_width, s.strokeWidthPx.toInt()))
        Slider(value = s.strokeWidthPx, onValueChange = { s = s.copy(strokeWidthPx = it); repo.save(s) }, valueRange = 1f..5f, steps = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(R.string.color))
            listOf(0xFF1B3A6B, 0xFF1B2230, 0xFF85590C).forEach { col ->
                Choice(" ", s.inkColor == col.toInt(), Modifier.weight(1f).background(Color(col))) { s = s.copy(inkColor = col.toInt()); repo.save(s) }
            }
        }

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

private fun renderStrokes(strokes: List<List<Offset>>, size: androidx.compose.ui.geometry.Size, width: Float, color: Int): Bitmap {
    val w = size.width.toInt().coerceAtLeast(1); val h = size.height.toInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; strokeWidth = width; style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND
    }
    strokes.forEach { line -> line.zipWithNext { a, b -> canvas.drawLine(a.x, a.y, b.x, b.y, paint) } }
    return bmp
}

@Composable
fun TemplatesScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("templates", android.content.Context.MODE_PRIVATE) }
    val docs = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("docs", emptySet())!!.sorted()) } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        docs += uri.toString()
        prefs.edit().putStringSet("docs", docs.toSet()).apply()
    }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(stringResource(R.string.documents_templates), crumb = stringResource(R.string.settings), onBack = onBack)
        UhmCard(highlight = true) {
            Label(stringResource(R.string.default_contract))
            Text("SNC – Avtal om arvode (.docx)", fontWeight = FontWeight.ExtraBold, color = c.ink)
            Label(stringResource(R.string.default_contract_sub))
        }
        GoldButton(stringResource(R.string.fetch_document)) {
            pick.launch(arrayOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.oasis.opendocument.text", "application/pdf", "image/png", "image/jpeg",
            ))
        }
        Label(stringResource(R.string.fetched_documents))
        docs.forEach { d ->
            UhmCard { Text(Uri.parse(d).lastPathSegment ?: d, color = c.ink, fontSize = 13.sp) }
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
        Text("Avtal_${record.serial}", color = c.ink, fontWeight = FontWeight.ExtraBold)
        Label(stringResource(R.string.status))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(stringResource(R.string.finished), finished, Modifier.weight(1f)) { finished = true }
            Choice(stringResource(R.string.unfinished), !finished, Modifier.weight(1f)) { finished = false }
        }
        Label(stringResource(R.string.format))
        ExportFormat.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f -> Choice(".${f.ext}", format == f, Modifier.weight(1f)) { format = f } }
            }
        }
        Label(stringResource(R.string.send_to))
        PlainButton(stringResource(R.string.email)) { export()?.let { (u, m) -> Sharer.email(ctx, u, m, "Avtal ${record.serial}") } }
        PlainButton("WhatsApp") { runCatching { export()?.let { (u, m) -> Sharer.whatsApp(ctx, u, m) } }.onFailure { status = ctx.getString(R.string.whatsapp_missing) } }
        PlainButton(stringResource(R.string.case_folder_save)) { export()?.let { status = ctx.getString(R.string.saved_in_case_folder) } }
        PlainButton(stringResource(R.string.other_app_folder)) { export()?.let { (u, m) -> Sharer.other(ctx, u, m) } }
        if (status.isNotEmpty()) Label(status)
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

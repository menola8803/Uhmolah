package se.snc.uhmolah.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.contract.ExportFormat
import se.snc.uhmolah.contract.Sharer
import se.snc.uhmolah.contract.SignatureSealRepository
import se.snc.uhmolah.docs.DocExporter
import se.snc.uhmolah.docs.DocLoader
import se.snc.uhmolah.docs.FieldKind
import se.snc.uhmolah.docs.Pages
import se.snc.uhmolah.docs.Placed
import se.snc.uhmolah.docs.PlacementStore
import se.snc.uhmolah.domain.demoRecord
import se.snc.uhmolah.service.RecordingSession
import se.snc.uhmolah.storage.CaseArchive
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.theme.LocalUhm
import kotlin.math.roundToInt

fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

fun fieldLabel(k: FieldKind) = when (k) {
    FieldKind.SERIAL -> R.string.f_serial
    FieldKind.PHONE -> R.string.f_phone
    FieldKind.PHOTO_NO -> R.string.f_photo_no
    FieldKind.VIDEO_NO -> R.string.f_video_no
    FieldKind.VOICE_NO -> R.string.f_voice_no
    FieldKind.NAME -> R.string.f_name
    FieldKind.ORGANISATION -> R.string.f_org
    FieldKind.ORG_NO -> R.string.f_org_no
    FieldKind.DATE -> R.string.f_date
    FieldKind.PLACE -> R.string.f_place
    FieldKind.SIGNATURE -> R.string.signature
    FieldKind.SEAL -> R.string.seal
}

/**
 * Öppnar ett hämtat dokument (PDF, Word, ODT eller bild). Tryck på en sida för att välja den,
 * lägg till fält och dra dem dit de ska. Placeringen sparas direkt, så att man slipper göra om.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentEditorScreen(docUri: String, onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = remember { Uri.parse(docUri) }
    val name = remember { DocLoader.displayName(ctx, uri) }
    val baseName = remember { name.substringBeforeLast('.') }
    val store = remember { PlacementStore(ctx) }
    val items = remember { mutableStateListOf<Placed>().apply { addAll(store.load(docUri)) } }
    val settings = remember { AppSettings(ctx) }
    val company = remember { settings.company() }
    val record = remember { RecordingSession.lastFinished.value ?: CaseArchive(ctx).all().firstOrNull() ?: demoRecord() }
    val signSeal = remember { SignatureSealRepository(ctx) }
    val sigBmp = remember { signSeal.signatureBitmap() }
    val sealBmp = remember { signSeal.sealImage().let { android.graphics.BitmapFactory.decodeByteArray(it.png, 0, it.png.size) } }

    var pages by remember { mutableStateOf<Pages?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf("") }
    var selectedPage by remember { mutableIntStateOf(0) }
    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var finished by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var statusOk by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(docUri) {
        runCatching {
            val activity = ctx.findActivity() ?: error("Ingen aktivitet")
            val f = DocLoader.copy(ctx, uri)
            DocLoader.open(activity, f) { i, n -> progress = "$i / $n" }
        }.onSuccess { pages = it }.onFailure { error = it.message ?: it.toString() }
    }
    DisposableEffect(Unit) { onDispose { pages?.close() } }

    fun persist() = store.save(docUri, items.toList())
    fun add(kind: FieldKind) {
        if (kind.single && items.any { it.kind == kind }) return
        items += Placed(System.nanoTime(), kind, selectedPage, 0.5f, if (kind.isImage) 0.8f else 0.5f, PlacementStore.defaultWidth(kind))
        persist()
    }

    Column(Modifier.fillMaxSize().background(c.ground).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Header(name, crumb = stringResource(R.string.edit_document), onBack = onBack)
        Label(stringResource(R.string.values_from, record.serial.toString()))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val p = pages
            when {
                error != null -> Label(stringResource(R.string.open_failed, error ?: ""))
                p == null -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = c.gold); Label(progress)
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(List(p.count) { it }) { i, _ ->
                        PageWithItems(
                            p, i, selected = i == selectedPage, items = items.filter { it.page == i },
                            record = record, companyName = company.name, ceo = company.ceoName,
                            sig = sigBmp, seal = sealBmp,
                            onSelect = { selectedPage = i },
                            onMove = { id, x, y ->
                                val idx = items.indexOfFirst { it.id == id }
                                if (idx >= 0) items[idx] = items[idx].copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f))
                            },
                            onMoveEnd = { persist() },
                            onRemove = { id -> items.removeAll { it.id == id }; persist() },
                        )
                    }
                }
            }
        }

        Label(stringResource(R.string.add_field_to_page, selectedPage + 1))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldKind.entries.forEach { k ->
                val placed = k.single && items.any { it.kind == k }
                Choice((if (placed) "✓ " else "+ ") + stringResource(fieldLabel(k)), placed) { if (!placed) add(k) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Choice(stringResource(R.string.finished), finished, Modifier.weight(1f)) { finished = true }
            Choice(stringResource(R.string.unfinished), !finished, Modifier.weight(1f)) { finished = false }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExportFormat.entries.take(3).forEach { f -> Choice(f.ext, format == f, Modifier.weight(1f), singleLine = true) { format = f } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportFormat.entries.drop(3).forEach { f -> Choice(f.ext, format == f, Modifier.weight(1f), singleLine = true) { format = f } }
        }
        fun export(after: (List<Uri>) -> Unit) {
            val pg = pages ?: return
            busy = true
            scope.launch {
                val out = runCatching {
                    withContext(Dispatchers.IO) { DocExporter(ctx).export(pg, items.toList(), record, company, baseName, format, finished) }
                }
                busy = false
                out.onSuccess { statusOk = true; status = ctx.getString(R.string.saved_in, "Download/Uhmolah/${record.serial.caseFolderName}/"); after(it) }
                    .onFailure { statusOk = false; status = ctx.getString(R.string.export_failed, it.message ?: "") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            se.snc.uhmolah.ui.GoldOutlineButton(stringResource(R.string.save), Modifier.weight(1f)) { export { } }
            GoldButton(stringResource(R.string.share), Modifier.weight(1f), enabled = !busy && pages != null) {
                export { uris -> if (uris.isNotEmpty()) Sharer.share(ctx, uris, if (uris.size == 1) CaseStorage.mimeFor(format.ext) else "*/*", name) }
            }
        }
        if (busy) Label(stringResource(R.string.working))
        if (status.isNotEmpty()) {
            Text((if (statusOk) "✓ " else "✗ ") + status, color = if (statusOk) c.ok else c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PageWithItems(
    pages: Pages, index: Int, selected: Boolean, items: List<Placed>,
    record: se.snc.uhmolah.domain.CaseRecord, companyName: String, ceo: String,
    sig: Bitmap?, seal: Bitmap,
    onSelect: () -> Unit, onMove: (Long, Float, Float) -> Unit, onMoveEnd: () -> Unit, onRemove: (Long) -> Unit,
) {
    val c = LocalUhm.current
    val ratio = pages.widthPt(index) / pages.heightPt(index)
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(ratio)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.gold else c.line)
            .clickable { onSelect() }
    ) {
        val wPx = constraints.maxWidth; val hPx = constraints.maxHeight
        val bmp by produceState<Bitmap?>(null, index, wPx) {
            value = withContext(Dispatchers.IO) { runCatching { pages.render(index, wPx.coerceAtLeast(200)) }.getOrNull() }
        }
        bmp?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) }
        val density = LocalDensity.current
        val company = se.snc.uhmolah.contract.Company(ceoName = ceo, name = companyName)
        items.forEach { p ->
            val itemW = p.w * wPx
            val itemH = when (p.kind) {
                FieldKind.SIGNATURE -> sig?.let { itemW * it.height / it.width } ?: (itemW * 0.35f)
                FieldKind.SEAL -> itemW
                else -> wPx * 0.035f
            }
            var x by remember(p.id) { mutableStateOf(p.x) }
            var y by remember(p.id) { mutableStateOf(p.y) }
            Box(
                Modifier
                    .offset { IntOffset((x * wPx - itemW / 2).roundToInt(), (y * hPx - itemH / 2).roundToInt()) }
                    .size(with(density) { itemW.toDp() }, with(density) { itemH.toDp() })
                    .border(1.dp, c.gold, RoundedCornerShape(4.dp))
                    .pointerInput(p.id) {
                        detectDragGestures(onDragEnd = onMoveEnd) { change, drag ->
                            change.consume()
                            x += drag.x / wPx; y += drag.y / hPx
                            onMove(p.id, x, y)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                when (p.kind) {
                    FieldKind.SIGNATURE -> if (sig != null) Image(sig.asImageBitmap(), null, Modifier.fillMaxSize())
                        else Text(stringResource(R.string.signature), fontSize = 10.sp, color = c.paperInk)
                    FieldKind.SEAL -> Image(seal.asImageBitmap(), null, Modifier.fillMaxSize())
                    else -> Text(p.kind.value(record, company), fontSize = with(density) { (itemH * 0.62f).toSp() }, color = c.paperInk, maxLines = 1)
                }
                Box(
                    Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp).size(18.dp).background(c.warn, CircleShape)
                        .clickable { onRemove(p.id) },
                    contentAlignment = Alignment.Center,
                ) { Text("✕", fontSize = 10.sp, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold) }
            }
        }
        if (selected) Text(
            "${index + 1}", color = c.onGold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(4.dp).background(c.gold, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

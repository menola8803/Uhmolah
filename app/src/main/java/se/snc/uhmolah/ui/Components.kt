package se.snc.uhmolah.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.snc.uhmolah.ui.theme.LocalUhm
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Logotypens sinusvågor: fyra vågor, stora och små, starkast i mitten. */
@Composable
fun SineWaves(modifier: Modifier, color: Color, strokeScale: Float = 1f) {
    val waves = listOf(
        floatArrayOf(1f, 2.5f, 0f, 1f, 2.4f), floatArrayOf(0.72f, 4f, 1.1f, 0.75f, 1.7f),
        floatArrayOf(0.48f, 6.5f, 2.3f, 0.55f, 1.3f), floatArrayOf(0.3f, 9f, 0.7f, 0.4f, 1f),
    )
    Canvas(modifier) {
        val cy = size.height / 2
        for (w in waves) {
            val path = Path()
            for (i in 0..160) {
                val t = i / 160f
                val env = sin(PI * t).pow(1.6).toFloat()
                val y = cy + (size.height / 2 - 2f) * w[0] * env * sin(2 * PI * w[1] * t + w[2]).toFloat()
                if (i == 0) path.moveTo(0f, y) else path.lineTo(size.width * t, y)
            }
            drawPath(path, color.copy(alpha = w[3]), style = Stroke(width = w[4] * strokeScale * density, cap = StrokeCap.Round))
        }
    }
}

/** Öppnar ett dokument (PDF, DOCX, ODT) i appens egen visare. Sätts i MainActivity. */
val LocalDocViewer = androidx.compose.runtime.staticCompositionLocalOf<((android.net.Uri, String) -> Unit)?> { null }

fun isDocument(name: String) = name.substringAfterLast('.').lowercase() in setOf("pdf", "docx", "odt")

/** Dokument öppnas i appen; andra filer (ljud, video, bild) i telefonens app. */
fun openFile(ctx: android.content.Context, viewer: ((android.net.Uri, String) -> Unit)?, uri: android.net.Uri, name: String, mime: String) {
    if (viewer != null && isDocument(name)) { viewer(uri, name); return }
    runCatching {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** True inne i en [EqualRow]: rutor och knappar fyller radens höjd, så att alla i raden blir lika höga. */
val LocalFillHeight = androidx.compose.runtime.staticCompositionLocalOf { false }

private fun Modifier.fillRowHeight(on: Boolean) = if (on) this.then(Modifier.fillMaxHeight()) else this

/**
 * Rad med knappar eller rutor bredvid varandra som alltid blir lika höga (den högsta bestämmer),
 * även när en text bryts på två rader.
 */
@Composable
fun EqualRow(spacing: androidx.compose.ui.unit.Dp = 8.dp, modifier: Modifier = Modifier, verticalAlignment: Alignment.Vertical = Alignment.Top,
             content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalFillHeight provides true) {
        Row(modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = verticalAlignment, content = content)
    }
}

@Composable
fun UhmCard(modifier: Modifier = Modifier, highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalUhm.current
    val fill = LocalFillHeight.current
    Column(
        modifier
            .fillRowHeight(fill)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(if (highlight) 1.5.dp else 1.dp, if (highlight) c.gold else c.line, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Innehållet i rutan påverkas inte av raden utanför
        androidx.compose.runtime.CompositionLocalProvider(LocalFillHeight provides false) { content() }
    }
}

@Composable
fun GoldButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    // Alla knappar har samma stil som i Alif: mörk yta, tunn guldkant och guldtext.
    GoldOutlineButton(text, modifier, enabled, onClick)
}

/**
 * Knapp med guldkant: mörk yta, tunn guldram och guldtext (samma stil som i Alif).
 * Alla knappar i appen använder den (GoldButton och PlainButton går hit).
 */
@Composable
fun GoldOutlineButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalUhm.current
    val dark = c.ground.luminance() < 0.5f
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillRowHeight(LocalFillHeight.current).heightIn(min = 52.dp).fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        // Ljust tema: mörkare guldkant så att knappen syns på ljus bakgrund
        border = BorderStroke(1.5.dp, (if (dark) c.gold else c.accentInk).copy(alpha = if (enabled) (if (dark) 0.7f else 0.6f) else 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (dark) c.surface else c.gold.copy(alpha = 0.08f),
            contentColor = if (dark) c.gold else c.accentInk,
        ),
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
}

/**
 * Spara-knapp för en meny: ändringar sparas först när man trycker Spara.
 * Under knappen: "✓ Sparat" efter sparning, eller "● Ändringarna är inte sparade" när något har ändrats.
 */
@Composable
fun SaveBar(dirty: Boolean, savedText: String?, label: String = androidx.compose.ui.res.stringResource(se.snc.uhmolah.R.string.save), onSave: () -> Unit) {
    val c = LocalUhm.current
    // Beskedet står ovanför knappen (syns utan att scrolla) och visas dessutom som ett kort meddelande nere på skärmen
    when {
        dirty -> Text("● " + androidx.compose.ui.res.stringResource(se.snc.uhmolah.R.string.not_saved_yet), color = c.warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        savedText != null -> Text("✓ $savedText", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
    GoldOutlineButton(label, onClick = onSave)
    StatusToast(savedText?.let { "✓ $it" })
}

/** Visar [text] som ett kort meddelande (Toast) varje gång den ändras, så att beskedet syns var man än har scrollat. */
@Composable
fun StatusToast(text: String?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(text) {
        if (!text.isNullOrBlank()) android.widget.Toast.makeText(ctx, text, android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun PlainButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // Samma stil som övriga knappar (Alif-temat).
    GoldOutlineButton(text, modifier, true, onClick)
}

/** Ett dokument i en lista: tryck på namnet för att öppna, ↗ Dela till höger. */
@Composable
fun DocRow(name: String, shareText: String, onOpen: () -> Unit, onShare: () -> Unit) {
    val c = LocalUhm.current
    // Namnet på en rad (utan ändelse) och formatet som en egen bricka, så att t.ex. "docx" aldrig bryts mitt i
    val ext = name.substringAfterLast('.', "").uppercase()
    val base = if (ext.isEmpty()) name else name.substringBeforeLast('.')
    EqualRow(8.dp, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.OutlinedButton(
            onClick = onOpen, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, (if (c.ground.luminance() < 0.5f) c.gold else c.accentInk).copy(alpha = 0.6f)),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.surface, contentColor = c.accentInk),
        ) {
            // Bryts bara efter "_" (t.ex. "Booking_" / "BKG-2026-000001"), aldrig inne i numret: bindestreck görs icke-brytande
            Text(base.replace("-", "\u2011").replace("_", "_\u200B"), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2,
                lineHeight = 16.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (ext.isNotEmpty()) Text(ext, color = c.onGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 6.dp).background(c.gold, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        GoldOutlineButton("↗", Modifier.width(56.dp), true, onShare)
    }
}

/**
 * Av/på-knapp som syns tydligt i båda lägena: På = guldspår och mörk knopp, Av = ljus knopp på mörkt spår med
 * guldkant. Texten "På"/"Av" står bredvid.
 */
@Composable
fun GoldSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalUhm.current
    val en = se.snc.uhmolah.AppSettings(androidx.compose.ui.platform.LocalContext.current).language == "en"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (checked) (if (en) "On" else "På") else (if (en) "Off" else "Av"), color = if (checked) c.accentInk else c.mute,
            fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
        androidx.compose.material3.Switch(
            checked = checked, onCheckedChange = onCheckedChange,
            colors = if (c.ground.luminance() < 0.5f) androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = c.onGold, checkedTrackColor = c.gold, checkedBorderColor = c.gold,
                uncheckedThumbColor = c.ink.copy(alpha = 0.85f), uncheckedTrackColor = c.surface, uncheckedBorderColor = c.gold.copy(alpha = 0.7f),
            ) else androidx.compose.material3.SwitchDefaults.colors(
                // Ljust tema: på = mörkare guld med vit knopp, av = grå knopp på ljust spår med mörkare guldkant
                checkedThumbColor = androidx.compose.ui.graphics.Color.White, checkedTrackColor = c.accentInk, checkedBorderColor = c.accentInk,
                uncheckedThumbColor = c.mute, uncheckedTrackColor = c.subtle, uncheckedBorderColor = c.accentInk.copy(alpha = 0.8f),
            ),
        )
    }
}

/** Reglage i guld med tydligt spår även till höger om knoppen. */
@Composable
fun goldSliderColors() = LocalUhm.current.let { c ->
    // Ljust tema: mörkare guld (syns på vitt)
    val g = if (c.ground.luminance() < 0.5f) c.gold else c.accentInk
    androidx.compose.material3.SliderDefaults.colors(
        thumbColor = g, activeTrackColor = g, inactiveTrackColor = c.mute.copy(alpha = 0.45f),
        activeTickColor = c.onGold, inactiveTickColor = c.ink.copy(alpha = 0.6f),
    )
}

/** Kryssruta: guld när ikryssad, tydlig ram när inte. */
@Composable
fun goldCheckboxColors() = LocalUhm.current.let { c ->
    val g = if (c.ground.luminance() < 0.5f) c.gold else c.accentInk
    androidx.compose.material3.CheckboxDefaults.colors(checkedColor = g, checkmarkColor = if (g == c.gold) c.onGold else androidx.compose.ui.graphics.Color.White, uncheckedColor = g.copy(alpha = 0.85f))
}

/** Valbar ruta (källa, tema, språk, format). */
@Composable
fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, singleLine: Boolean = false, icon: SourceIcon? = null, onClick: () -> Unit) {
    val c = LocalUhm.current
    OutlinedButton(
        onClick = onClick, modifier = modifier.fillRowHeight(LocalFillHeight.current).heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp,
            if (c.ground.luminance() < 0.5f) (if (selected) c.gold.copy(alpha = 0.7f) else c.line)
            else (if (selected) c.accentInk.copy(alpha = 0.7f) else c.mute.copy(alpha = 0.35f))),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) c.gold.copy(alpha = 0.10f) else c.surface,
            contentColor = if (selected) (if (c.ground.luminance() < 0.5f) c.gold else c.accentInk) else c.mute,
        ),
    ) {
        // Alif-stil: valt alternativ i guld med ett kort streck under texten.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) SourceIconView(icon, androidx.compose.material3.LocalContentColor.current, Modifier.padding(bottom = 4.dp).size(26.dp))
            // En rad, centrerad (t.ex. filändelserna docx, odt, pdf … får inte brytas mitt i ordet)
            Text(text, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 13.sp,
                maxLines = if (singleLine) 1 else 2, softWrap = !singleLine, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (selected) androidx.compose.foundation.layout.Box(
                Modifier.padding(top = 4.dp).size(width = 18.dp, height = 3.dp)
                    .background(if (c.ground.luminance() < 0.5f) c.gold else c.accentInk, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
fun Header(title: String, crumb: String? = null, onBack: (() -> Unit)? = null) {
    val c = LocalUhm.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onBack != null) OutlinedButton(
            onClick = onBack, modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, c.gold.copy(alpha = 0.6f)),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.gold.copy(alpha = 0.08f),
                contentColor = if (c.ground.luminance() < 0.5f) c.gold else c.accentInk),
        ) { Text("‹", fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        Column {
            crumb?.let { Text(it, color = c.mute, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            Text(title, color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun Label(text: String) = Text(text, color = LocalUhm.current.mute, fontSize = 12.sp)

@Composable
fun RowKV(k: String, v: String, bold: Boolean = false) {
    val c = LocalUhm.current
    Row(Modifier.fillMaxWidth()) {
        Text(k, color = if (bold) c.ink else c.mute, fontSize = 13.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal)
        Spacer(Modifier.weight(1f).width(8.dp))
        Text(v, color = if (bold) c.accentInk else c.ink, fontSize = 13.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal)
    }
}


/**
 * Signaturraden som den ser ut i avtalet: signaturen med sigillet ovanpå, linje och namn.
 * Läses om när man kommer tillbaka till skärmen (t.ex. efter att ha signerat).
 */
@Composable
fun SignatureBlock(
    caption: String, counterpartCaption: String? = null,
    /** Förhandsvisning av osparade inställningar (sigill och vald signatur) i Inställningar › Signatur. */
    previewSettings: se.snc.uhmolah.contract.SignatureSealSettings? = null, previewSlot: Int? = null,
) {
    val c = LocalUhm.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val repo = androidx.compose.runtime.remember { se.snc.uhmolah.contract.SignatureSealRepository(ctx) }
    var key by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { key++; onPauseOrDispose { } }
    val sig = androidx.compose.runtime.remember(key, previewSlot) { previewSlot?.let { repo.signatureBitmap(it) } ?: repo.signatureBitmap() }
    val settings = androidx.compose.runtime.remember(key, previewSettings) { previewSettings ?: repo.load() }
    val seal = androidx.compose.runtime.remember(key) {
        repo.sealImage(settings).let { android.graphics.BitmapFactory.decodeByteArray(it.png, 0, it.png.size) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().heightIn(min = 70.dp)) {
                if (sig != null) androidx.compose.foundation.Image(
                    sig.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.fillMaxWidth(0.9f).heightIn(max = 70.dp).align(Alignment.BottomStart),
                ) else Text("[signatur]", color = c.mute, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart))
                val sealDp = (settings.sealSizePx * 0.7f).dp
                androidx.compose.foundation.Image(
                    seal.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.size(sealDp).align(if (settings.sealOverSignature) Alignment.Center else Alignment.BottomEnd),
                )
            }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(top = 2.dp).background(c.paperInk).heightIn(min = 1.dp, max = 1.dp))
            Text(caption, color = c.paperInk, fontSize = 10.sp)
        }
        if (counterpartCaption != null) Column(Modifier.weight(1f)) {
            Spacer(Modifier.heightIn(min = 70.dp))
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(top = 2.dp).background(c.paperInk).heightIn(min = 1.dp, max = 1.dp))
            Text(counterpartCaption, color = c.paperInk, fontSize = 10.sp)
        }
    }
}

/**
 * Scrollist på sidan av en ruta som scrollas: ett spår och ett handtag som visar var i texten man är.
 * Ritas bara när innehållet är högre än rutan.
 */
fun androidx.compose.ui.Modifier.sideScrollbar(
    state: androidx.compose.foundation.ScrollState,
    thumb: androidx.compose.ui.graphics.Color,
    track: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.Modifier = this.then(androidx.compose.ui.Modifier.drawWithContent {
    drawContent()
    val max = state.maxValue
    if (max <= 0 || max == Int.MAX_VALUE) return@drawWithContent
    val w = 4.dp.toPx(); val inset = 3.dp.toPx()
    val x = size.width - w - inset
    val trackH = size.height - inset * 2
    val total = size.height + max
    val thumbH = (trackH * size.height / total).coerceAtLeast(24.dp.toPx())
    val y = inset + (trackH - thumbH) * state.value / max
    val r = androidx.compose.ui.geometry.CornerRadius(w / 2, w / 2)
    drawRoundRect(track, androidx.compose.ui.geometry.Offset(x, inset), androidx.compose.ui.geometry.Size(w, trackH), r)
    drawRoundRect(thumb, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Size(w, thumbH), r)
})

/** Små linjeikoner för inspelningssätten (ritas i knappens textfärg). */
enum class SourceIcon { MIC, VIDEO, SCREEN, CALENDAR }

@Composable
fun SourceIconView(icon: SourceIcon, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier.size(26.dp)) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width; val h = size.height
        val sw = 2.dp.toPx()
        val st = androidx.compose.ui.graphics.drawscope.Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, androidx.compose.ui.geometry.Offset(x1 * w, y1 * h), androidx.compose.ui.geometry.Offset(x2 * w, y2 * h), sw, androidx.compose.ui.graphics.StrokeCap.Round)
        when (icon) {
            SourceIcon.MIC -> {
                // Mikrofon: kapsel, båge, fot
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(0.36f * w, 0.06f * h), androidx.compose.ui.geometry.Size(0.28f * w, 0.50f * h),
                    androidx.compose.ui.geometry.CornerRadius(0.14f * w), style = st)
                drawArc(color, 0f, 180f, false, androidx.compose.ui.geometry.Offset(0.22f * w, 0.24f * h), androidx.compose.ui.geometry.Size(0.56f * w, 0.48f * h), style = st)
                line(0.5f, 0.72f, 0.5f, 0.90f); line(0.34f, 0.92f, 0.66f, 0.92f)
            }
            SourceIcon.VIDEO -> {
                // Videokamera: hus och objektiv
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(0.06f * w, 0.26f * h), androidx.compose.ui.geometry.Size(0.60f * w, 0.48f * h),
                    androidx.compose.ui.geometry.CornerRadius(0.08f * w), style = st)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0.66f * w, 0.44f * h); lineTo(0.94f * w, 0.28f * h); lineTo(0.94f * w, 0.72f * h); lineTo(0.66f * w, 0.56f * h)
                }
                drawPath(p, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawCircle(color, 0.035f * w, androidx.compose.ui.geometry.Offset(0.18f * w, 0.38f * h))
            }
            SourceIcon.SCREEN -> {
                // Mobilskärm med spela-triangel och ljudvåg
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(0.24f * w, 0.04f * h), androidx.compose.ui.geometry.Size(0.46f * w, 0.92f * h),
                    androidx.compose.ui.geometry.CornerRadius(0.08f * w), style = st)
                line(0.42f, 0.86f, 0.52f, 0.86f)
                val tri = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0.40f * w, 0.34f * h); lineTo(0.56f * w, 0.45f * h); lineTo(0.40f * w, 0.56f * h); close()
                }
                drawPath(tri, color)
                drawArc(color, -50f, 100f, false, androidx.compose.ui.geometry.Offset(0.66f * w, 0.32f * h), androidx.compose.ui.geometry.Size(0.22f * w, 0.26f * h), style = st)
            }
            SourceIcon.CALENDAR -> {
                // Kalender: blad, ringar, rubrikrad och en markerad dag
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(0.10f * w, 0.18f * h), androidx.compose.ui.geometry.Size(0.80f * w, 0.74f * h),
                    androidx.compose.ui.geometry.CornerRadius(0.08f * w), style = st)
                line(0.10f, 0.40f, 0.90f, 0.40f)
                line(0.32f, 0.08f, 0.32f, 0.26f); line(0.68f, 0.08f, 0.68f, 0.26f)
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(0.56f * w, 0.56f * h), androidx.compose.ui.geometry.Size(0.20f * w, 0.20f * h),
                    androidx.compose.ui.geometry.CornerRadius(0.03f * w))
            }
        }
    }
}

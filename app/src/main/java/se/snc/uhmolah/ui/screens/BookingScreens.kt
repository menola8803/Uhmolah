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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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

/** Samma som tr, men utanför @Composable (i knapptryck och coroutines). */
private fun trc(ctx: android.content.Context, sv: String, en: String): String = if (AppSettings(ctx).language == "en") en else sv

private fun isEn(c: android.content.Context) = AppSettings(c).language == "en"
private fun locale(c: android.content.Context) = if (isEn(c)) Locale.ENGLISH else Locale.forLanguageTag("sv")

private fun open(c: android.content.Context, uri: Uri, mime: String) {
    runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

// ============================================================ Kalender

/** Förslag till ny bokning från kalendern: dag(ar) och tid, eller hela dagen/dagarna. */
data class BookingDraft(val date: LocalDate, val endDate: LocalDate = date, val from: LocalTime = LocalTime.of(10, 0),
                        val to: LocalTime = LocalTime.of(11, 0), val allDay: Boolean = false)

private enum class CalView { DAY, WEEK, MONTH }

/**
 * Bokningar: vyerna Dag, Vecka och Månad.
 *  - Dag: tryck en gång = 1 timme från den tiden. Håll in och dra från starttid till sluttid, släpp = den tiden.
 *  - Vecka och Månad: tryck på en dag = dagens vy. Håll in på startdagen, dra till slutdagen, släpp = hela dagarna.
 *  - Knappar: Boka hela dagen, hela veckan, hela månaden.
 */
@Composable
fun BookingsScreen(onBack: () -> Unit, onNew: (BookingDraft) -> Unit, onOpen: (String) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val store = remember { BookingStore(ctx) }
    var view by remember { mutableStateOf(CalView.MONTH) }
    var focus by remember { mutableStateOf(LocalDate.now()) }
    // Räknas upp när en timer stoppas med dubbeltryck, så att listan läses om
    var stopped by remember { mutableIntStateOf(0) }
    val bookings = store.all().also { stopped }
    val loc = locale(ctx)
    val today = LocalDate.now()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(tr("Bokningar", "Bookings"), crumb = tr("Hem", "Home"), onBack = onBack)
        se.snc.uhmolah.ui.EqualRow(8.dp) {
            Choice(tr("Dag", "Day"), view == CalView.DAY, Modifier.weight(1f), singleLine = true) { view = CalView.DAY }
            Choice(tr("Vecka", "Week"), view == CalView.WEEK, Modifier.weight(1f), singleLine = true) { view = CalView.WEEK }
            Choice(tr("Månad", "Month"), view == CalView.MONTH, Modifier.weight(1f), singleLine = true) { view = CalView.MONTH }
        }
        // Rubrik med bläddring
        val weekStart = focus.minusDays((focus.dayOfWeek.value - 1).toLong())
        val title = when (view) {
            CalView.DAY -> focus.dayOfWeek.getDisplayName(TextStyle.FULL, loc).replaceFirstChar { it.uppercase() } + " " + focus.dayOfMonth + " " + focus.month.getDisplayName(TextStyle.FULL, loc)
            CalView.WEEK -> tr("Vecka ", "Week ") + weekStart.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR) + " · " + weekStart.dayOfMonth + "/" + weekStart.monthValue + "–" + weekStart.plusDays(6).dayOfMonth + "/" + weekStart.plusDays(6).monthValue
            CalView.MONTH -> focus.month.getDisplayName(TextStyle.FULL_STANDALONE, loc).replaceFirstChar { it.uppercase() } + " " + focus.year
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton("‹", Modifier.size(56.dp, 48.dp)) {
                focus = when (view) { CalView.DAY -> focus.minusDays(1); CalView.WEEK -> focus.minusWeeks(1); CalView.MONTH -> focus.minusMonths(1) }
            }
            Text(title, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            PlainButton("›", Modifier.size(56.dp, 48.dp)) {
                focus = when (view) { CalView.DAY -> focus.plusDays(1); CalView.WEEK -> focus.plusWeeks(1); CalView.MONTH -> focus.plusMonths(1) }
            }
        }
        when (view) {
            CalView.DAY -> {
                Label(tr("Tryck = 1 timme. Håll in och dra från start till slut, släpp = den tiden.",
                    "Tap = 1 hour. Hold and drag from start to end, release = that time."))
                DayTimeline(focus, bookings.filter { it.covers(focus) }, onOpen) { from, to -> onNew(BookingDraft(focus, focus, from, to)) }
                PlainButton(tr("Boka hela dagen", "Book the whole day")) { onNew(BookingDraft(focus, focus, LocalTime.MIDNIGHT, LocalTime.of(23, 59), true)) }
            }
            CalView.WEEK -> {
                Label(tr("Tryck på en dag = dagens vy. Håll in och dra över dagarna, släpp = hela dagarna.",
                    "Tap a day = its day view. Hold and drag across the days, release = whole days."))
                val days = (0..6).map { weekStart.plusDays(it.toLong()) }
                DayRangeGrid(days, columns = 1, cellHeight = 64, bookings, today, loc,
                    onTap = { d -> focus = d; view = CalView.DAY }) { a, b -> onNew(BookingDraft(a, b, LocalTime.MIDNIGHT, LocalTime.of(23, 59), true)) }
                PlainButton(tr("Boka hela veckan", "Book the whole week")) {
                    onNew(BookingDraft(weekStart, weekStart.plusDays(6), LocalTime.MIDNIGHT, LocalTime.of(23, 59), true))
                }
            }
            CalView.MONTH -> {
                Label(tr("Tryck på en dag = dagens vy. Håll in på startdagen, dra till slutdagen och släpp.",
                    "Tap a day = its day view. Hold on the start day, drag to the end day and release."))
                val names = (1..7).map { java.time.DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, loc) }
                Row { names.forEach { Text(it, color = c.mute, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) } }
                val first = focus.withDayOfMonth(1)
                val gridStart = first.minusDays((first.dayOfWeek.value - 1).toLong())
                val weeks = ((first.dayOfWeek.value - 1 + first.lengthOfMonth()) + 6) / 7
                val days = (0 until weeks * 7).map { gridStart.plusDays(it.toLong()) }
                DayRangeGrid(days, columns = 7, cellHeight = 46, bookings, today, loc, month = focus.monthValue,
                    onTap = { d -> focus = d; view = CalView.DAY }) { a, b -> onNew(BookingDraft(a, b, LocalTime.MIDNIGHT, LocalTime.of(23, 59), true)) }
                PlainButton(tr("Boka hela månaden", "Book the whole month")) {
                    onNew(BookingDraft(first, first.withDayOfMonth(first.lengthOfMonth()), LocalTime.MIDNIGHT, LocalTime.of(23, 59), true))
                }
            }
        }
        GoldButton(tr("+ Ny bokning", "+ New booking")) { onNew(BookingDraft(focus)) }
        val list = when (view) {
            CalView.DAY -> bookings.filter { it.covers(focus) }
            CalView.WEEK -> bookings.filter { b -> (0..6).any { b.covers(weekStart.plusDays(it.toLong())) } }
            CalView.MONTH -> bookings.filter { b -> !b.endDate.isBefore(focus.withDayOfMonth(1)) && !b.date.isAfter(focus.withDayOfMonth(focus.lengthOfMonth())) }
        }
        Label(tr("Bokningar i vyn", "Bookings in view"))
        if (list.isEmpty()) Label(tr("Inga bokningar.", "No bookings."))
        list.forEach { b -> BookingCard(b, onStop = { stopBookingNow(ctx, b.id); stopped++ },
            onDelete = { files -> deleteBookingNow(ctx, b.id, files); stopped++ },
            onToggle = { toggleBookingNow(ctx, b.id); stopped++ }, onRefresh = { stopped++ }) { onOpen(b.id) } }
        // Hela kalendern som CSV med eget nummer: Download/Uhmolah/Booking/CAL-…/CAL-…-Bookings.csv
        var lastCsv by remember { mutableStateOf<String?>(null) }
        PlainButton(tr("Spara kalendern som CSV", "Save the calendar as CSV")) {
            val r = store.exportCsv()
            if (r == null) {
                android.widget.Toast.makeText(ctx, trc(ctx, "Kunde inte spara CSV", "Could not save CSV"), android.widget.Toast.LENGTH_LONG).show()
            } else {
                lastCsv = r.first
                android.widget.Toast.makeText(ctx, trc(ctx, "Sparat: ", "Saved: ") + BookingStore.csvName(r.first), android.widget.Toast.LENGTH_LONG).show()
                Sharer.share(ctx, listOf(r.second), "text/csv", BookingStore.csvName(r.first))
            }
        }
        lastCsv?.let { Label(tr("✓ Sparat i Download/Uhmolah/Booking/$it/", "✓ Saved in Download/Uhmolah/Booking/$it/")) }
        Label(tr("Varje export får ett eget nummer (CAL-…) och en egen mapp under Booking, så inget skrivs över.",
            "Each export gets its own number (CAL-…) and its own folder under Booking, so nothing is overwritten."))
        // Demobokningarna (dag, timmar, hela dagen, vecka, månad; olika valutor) bakåt i tiden
        PlainButton(tr("Skapa demobokningarna igen", "Create the demo bookings again")) {
            val app = ctx.applicationContext
            val demos = store.createDemos(force = true)
            kotlin.concurrent.thread { demos.forEach { b -> runCatching { BookingDocs(app).writeAgreement(b) } } }
            stopped++
            android.widget.Toast.makeText(ctx, trc(ctx, "${demos.size} demobokningar skapade (BKG-DEMO-…)", "${demos.size} demo bookings created (BKG-DEMO-…)"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Dagens tidslinje 00–24 (15 minuter per steg). Tryck = 1 timme från den tiden.
 * Håll in och dra = från starttid till sluttid (markeras i guld), släpp = ny bokning.
 */
@Composable
private fun DayTimeline(day: LocalDate, bookings: List<Booking>, onOpen: (String) -> Unit, onPick: (LocalTime, LocalTime) -> Unit) {
    val c = LocalUhm.current
    val hourDp = 52
    val density = androidx.compose.ui.platform.LocalDensity.current
    val hourPx = with(density) { hourDp.dp.toPx() }
    var selA by remember(day) { mutableStateOf<Int?>(null) }   // kvartar från midnatt
    var selB by remember(day) { mutableStateOf<Int?>(null) }
    fun quarter(y: Float) = (y / (hourPx / 4)).toInt().coerceIn(0, 95)
    fun time(q: Int) = if (q >= 96) LocalTime.of(23, 59) else LocalTime.of(q / 4, (q % 4) * 15)
    val inner = rememberScrollState(initial = with(density) { (7 * hourDp).dp.roundToPx() })
    fun qFrom(b: Booking) = if (b.allDay || b.date.isBefore(day)) 0 else b.from.hour * 4 + b.from.minute / 15
    fun qTo(b: Booking) = if (b.allDay || b.endDate.isAfter(day)) 96 else (b.to.hour * 4 + (b.to.minute + 14) / 15).coerceAtLeast(qFrom(b) + 1)
    // Hela dagen (eller flera dagar som täcker hela denna dag) visas som rader överst, inte som ett block över alla timmar,
    // så att det går att boka fler uppdrag samma dag.
    val wholeDay = bookings.filter { qFrom(it) == 0 && qTo(it) == 96 }
    val timed = bookings.filter { it !in wholeDay }.sortedWith(compareBy({ qFrom(it) }, { qTo(it) }))
    // Överlappande uppdrag läggs bredvid varandra (spår), så att alla syns
    val lane = HashMap<String, Int>(); val lanes = HashMap<String, Int>()
    run {
        var cluster = mutableListOf<Booking>(); var clusterEnd = -1
        val ends = mutableListOf<Int>()
        fun close() { val n = (cluster.maxOfOrNull { lane[it.id] ?: 0 } ?: 0) + 1; cluster.forEach { lanes[it.id] = n }; cluster = mutableListOf(); ends.clear() }
        for (b in timed) {
            if (qFrom(b) >= clusterEnd && cluster.isNotEmpty()) close()
            val free = ends.indexOfFirst { it <= qFrom(b) }
            val l = if (free >= 0) free else ends.size
            if (l == ends.size) ends.add(qTo(b)) else ends[l] = qTo(b)
            lane[b.id] = l; cluster.add(b); clusterEnd = maxOf(clusterEnd, qTo(b))
        }
        if (cluster.isNotEmpty()) close()
    }

    if (wholeDay.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        wholeDay.forEach { b ->
            Row(
                Modifier.fillMaxWidth().background(c.gold.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                    .border(1.dp, c.gold, RoundedCornerShape(10.dp)).clickable { onOpen(b.id) }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tr("Hela dagen · ", "All day · ") + b.name.ifBlank { b.company }, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StatusBadge(b.status)
            }
        }
    }

    Box(Modifier.fillMaxWidth().height(420.dp).border(1.dp, c.line, RoundedCornerShape(14.dp))) {
        Box(Modifier.fillMaxWidth().verticalScroll(inner)) {
            Box(
                Modifier.fillMaxWidth().height((24 * hourDp).dp)
                    .pointerInput(day) {
                        detectTapGestures { pos ->
                            val q = (quarter(pos.y) / 4) * 4          // hel timme vid tryck
                            onPick(time(q), time((q + 4).coerceAtMost(96)))
                        }
                    }
                    .pointerInput(day) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { pos -> selA = quarter(pos.y); selB = selA },
                            onDrag = { ch, _ -> selB = quarter(ch.position.y) },
                            onDragEnd = {
                                val a = selA; val b = selB
                                if (a != null && b != null) { val lo = minOf(a, b); val hi = maxOf(a, b) + 1; onPick(time(lo), time(hi)) }
                                selA = null; selB = null
                            },
                            onDragCancel = { selA = null; selB = null },
                        )
                    },
            ) {
                // Timrader
                for (h in 0 until 24) {
                    Row(Modifier.fillMaxWidth().height(hourDp.dp).offsetY((h * hourDp).dp)) {
                        Text("%02d:00".format(h), color = c.mute, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp, top = 2.dp).size(44.dp, 16.dp))
                        Box(Modifier.weight(1f).height(1.dp).background(c.line))
                    }
                }
                // Befintliga bokningar: bredvid varandra när de överlappar. Högerkanten (36 dp) lämnas fri, så att man
                // alltid kan trycka eller dra där för att boka ett nytt uppdrag på samma tid.
                BoxWithConstraints(Modifier.fillMaxWidth().height((24 * hourDp).dp)) {
                    val area = maxWidth - 56.dp - 36.dp
                    timed.forEach { b ->
                        val fromQ = qFrom(b); val toQ = qTo(b)
                        val n = lanes[b.id] ?: 1; val l = lane[b.id] ?: 0
                        val w = area / n
                        val col = when (b.status) { Booking.Status.RUNNING -> c.ok; Booking.Status.PAUSED -> c.gold; else -> c.gold }
                        Box(
                            Modifier.offset(x = 56.dp + w * l, y = (fromQ * hourDp / 4f).dp).width(w - 3.dp).height(((toQ - fromQ) * hourDp / 4f).dp)
                                .background(col.copy(alpha = if (b.status == Booking.Status.DONE) 0.10f else 0.22f), RoundedCornerShape(8.dp))
                                .border(1.dp, col, RoundedCornerShape(8.dp))
                                .clickable { onOpen(b.id) }.padding(5.dp),
                        ) {
                            Text(when (b.status) { Booking.Status.RUNNING -> "▶ "; Booking.Status.PAUSED -> "⏸ "; Booking.Status.DONE -> "■ "; else -> "" } +
                                "${b.from}–${b.to} " + b.name.ifBlank { b.company }, color = c.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                    // Fri kant med "+" för att boka
                    Box(Modifier.offset(x = maxWidth - 34.dp).width(30.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        Text("+", color = c.mute, fontSize = 16.sp, modifier = Modifier.padding(top = (7 * hourDp).dp))
                    }
                }
                // Markering medan man drar
                val a = selA; val b = selB
                if (a != null && b != null) {
                    val lo = minOf(a, b); val hi = maxOf(a, b) + 1
                    Box(
                        Modifier.padding(start = 56.dp, end = 8.dp).fillMaxWidth()
                            .offsetY((lo * hourDp / 4f).dp).height(((hi - lo) * hourDp / 4f).dp)
                            .background(c.gold.copy(alpha = 0.45f), RoundedCornerShape(8.dp)).padding(6.dp),
                    ) { Text("${time(lo)}–${time(hi)}", color = c.onGold, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                }
            }
        }
    }
}

private fun Modifier.offsetY(y: androidx.compose.ui.unit.Dp) = this.then(Modifier.offset(y = y))

/** "tis 15 dec 13:00" – när bokningen stannar av sig själv. */
private fun endText(b: Booking, loc: Locale) = b.scheduledEnd.toLocalDate().let {
    it.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + it.dayOfMonth + " " + it.month.getDisplayName(TextStyle.SHORT, loc)
} + " " + b.scheduledEnd.toLocalTime()

private fun sym(s: Booking.Status) = when (s) { Booking.Status.RUNNING -> "▶ "; Booking.Status.PAUSED -> "⏸ "; Booking.Status.DONE -> "■ "; else -> "○ " }

/**
 * Dagar i ett rutnät (vecka: en kolumn, månad: sju). Tryck = dagens vy.
 * Håll in på en dag och dra till en annan, släpp = hela dagarna från första till sista.
 */
@Composable
private fun DayRangeGrid(
    days: List<LocalDate>, columns: Int, cellHeight: Int, bookings: List<Booking>, today: LocalDate, loc: Locale,
    month: Int? = null, onTap: (LocalDate) -> Unit, onRange: (LocalDate, LocalDate) -> Unit,
) {
    val c = LocalUhm.current
    val gap = 4
    val density = androidx.compose.ui.platform.LocalDensity.current
    var selA by remember { mutableStateOf<Int?>(null) }
    var selB by remember { mutableStateOf<Int?>(null) }
    var widthPx by remember { mutableIntStateOf(1) }
    val rows = (days.size + columns - 1) / columns
    fun index(x: Float, y: Float): Int {
        val cellW = widthPx.toFloat() / columns
        val rowH = with(density) { (cellHeight + gap).dp.toPx() }
        val col = (x / cellW).toInt().coerceIn(0, columns - 1)
        val row = (y / rowH).toInt().coerceIn(0, rows - 1)
        return (row * columns + col).coerceIn(0, days.size - 1)
    }
    val lo = selA?.let { a -> minOf(a, selB ?: a) }
    val hi = selA?.let { a -> maxOf(a, selB ?: a) }
    Column(
        Modifier.fillMaxWidth()
            .onSizeChanged { widthPx = it.width }
            .pointerInput(days.first()) { detectTapGestures { pos -> onTap(days[index(pos.x, pos.y)]) } }
            .pointerInput(days.first()) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { pos -> selA = index(pos.x, pos.y); selB = selA },
                    onDrag = { ch, _ -> selB = index(ch.position.x, ch.position.y) },
                    onDragEnd = {
                        val a = selA; val b = selB
                        if (a != null && b != null) onRange(days[minOf(a, b)], days[maxOf(a, b)])
                        selA = null; selB = null
                    },
                    onDragCancel = { selA = null; selB = null },
                )
            },
        verticalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                for (col in 0 until columns) {
                    val i = r * columns + col
                    if (i >= days.size) { Spacer(Modifier.weight(1f)); continue }
                    val d = days[i]
                    val inRange = lo != null && hi != null && i in lo..hi
                    val booked = bookings.filter { it.covers(d) }
                    val dim = month != null && d.monthValue != month
                    Box(
                        Modifier.weight(1f).height(cellHeight.dp)
                            .background(if (inRange) c.gold.copy(alpha = 0.40f) else c.surface, RoundedCornerShape(10.dp))
                            .border(if (d == today) 1.5.dp else 0.dp, if (d == today) c.gold else c.surface, RoundedCornerShape(10.dp)),
                        contentAlignment = if (columns == 1) Alignment.CenterStart else Alignment.Center,
                    ) {
                        if (columns == 1) {
                            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + d.dayOfMonth, color = c.ink, fontWeight = FontWeight.ExtraBold, modifier = Modifier.size(64.dp, 20.dp))
                                Text(booked.joinToString(" · ") { sym(it.status) + (if (it.allDay) "" else "${it.from} ") + it.name.ifBlank { it.company } }.ifBlank { "–" },
                                    color = if (booked.isEmpty()) c.mute else c.ink, fontSize = 12.sp, maxLines = 3,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (booked.size > 1) Text("${booked.size}", color = c.onGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.background(c.gold, CircleShape).padding(horizontal = 7.dp, vertical = 2.dp))
                            }
                        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.dayOfMonth.toString(), color = if (dim) c.mute.copy(alpha = 0.5f) else c.ink, fontSize = 13.sp)
                            // En prick per uppdrag (högst 3, sedan +n): grön igång, guld pausad/bokad, grå klar
                            if (booked.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                booked.take(3).forEach { bb ->
                                    Box(Modifier.size(5.dp).background(when (bb.status) {
                                        Booking.Status.RUNNING -> c.ok; Booking.Status.DONE -> c.mute; else -> c.gold }, CircleShape))
                                }
                                if (booked.size > 3) Text("+${booked.size - 3}", color = c.accentInk, fontSize = 8.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Stoppar en pågående boknings timer utan att öppna den (dubbeltryck på kortet): sparar stopptiden och
 * skapar rapport, faktura och anteckningar (PDF och DOCX) i bakgrunden. Null om bokningen inte pågick.
 */
fun stopBookingNow(ctx: android.content.Context, id: String): Booking? {
    val store = BookingStore(ctx)
    val b = store.get(id)?.takeIf { it.active } ?: return null
    val done = b.stopped()
    store.save(done)
    se.snc.uhmolah.service.BookingAlarms.notify(ctx, done)
    val app = ctx.applicationContext
    kotlin.concurrent.thread { runCatching { BookingDocs(app).writeFinal(done) } }
    android.widget.Toast.makeText(ctx, "■ " + trc(ctx, "Timern stoppad: ", "Timer stopped: ") + done.id + " · " +
        done.durationText() + " · " + done.money(done.total()) + trc(ctx, " inkl. moms", " incl. VAT"), android.widget.Toast.LENGTH_LONG).show()
    return done
}

/** Ett tryck på kortet: starta, pausa eller fortsätta timern. */
fun toggleBookingNow(ctx: android.content.Context, id: String): Booking? {
    val store = BookingStore(ctx)
    // Bara igång eller pausad: en bokning som inte har börjat kan inte startas för hand (den startar på bokad tid)
    val b = store.get(id)?.takeIf { it.active } ?: return null
    val n = b.toggled(); store.save(n)
    se.snc.uhmolah.service.BookingAlarms.notify(ctx, n)
    android.widget.Toast.makeText(ctx, when (n.status) {
        Booking.Status.RUNNING -> if (b.status == Booking.Status.PAUSED) trc(ctx, "▶ Fortsätter: ", "▶ Resumed: ") else trc(ctx, "▶ Startad: ", "▶ Started: ")
        Booking.Status.PAUSED -> trc(ctx, "⏸ Pausad: ", "⏸ Paused: ")
        else -> ""
    } + n.id, android.widget.Toast.LENGTH_SHORT).show()
    return n
}

/** Symbol i hörnet: ○ bokad · ▶ igång · ⏸ pausad · ■ stoppad. Ger en snabb överblick över flera uppdrag. */
@Composable
fun StatusBadge(status: Booking.Status) {
    val c = LocalUhm.current
    val (sym, text, col) = when (status) {
        Booking.Status.BOOKED -> Triple("○", tr("Bokad", "Booked"), c.mute)
        Booking.Status.RUNNING -> Triple("▶", tr("Igång", "Running"), c.ok)
        Booking.Status.PAUSED -> Triple("⏸", tr("Pausad", "Paused"), c.accentInk)
        Booking.Status.DONE -> Triple("■", tr("Stoppad", "Stopped"), c.mute)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, color = col, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        Text(sym, color = col, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
    }
}

/**
 * Bokningskort. Pågår uppdraget tickar tiden och beloppet på kortet; tryck öppnar, dubbeltryck stoppar timern
 * ([onStop]) utan att man behöver öppna bokningen.
 */
/**
 * Bekräftelse innan något tas bort (håll in på ett kort). Raden tas bort ur listan; filerna i mappen finns kvar
 * om man inte kryssar i "Ta även bort filerna".
 */
@Composable
fun DeleteDialog(title: String, folder: String, fileCount: Int, deleteFilesDefault: Boolean = false, onDismiss: () -> Unit, onConfirm: (deleteFiles: Boolean) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    var withFiles by remember { mutableStateOf(deleteFilesDefault) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(trc(ctx, "Ta bort ", "Delete ") + title + "?", color = c.ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(trc(ctx, "Den tas bort ur listan. Det går inte att ångra.", "It is removed from the list. This cannot be undone."), color = c.ink, fontSize = 14.sp)
                if (fileCount > 0) Row(Modifier.fillMaxWidth().clickable { withFiles = !withFiles }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(withFiles, null,
                        colors = se.snc.uhmolah.ui.goldCheckboxColors())
                    Text(trc(ctx, "Ta även bort filerna ($fileCount) i $folder", "Also delete the files ($fileCount) in $folder"), color = c.ink, fontSize = 13.sp)
                }
                if (fileCount > 0 && !withFiles) Text(trc(ctx, "Filerna finns kvar i mappen.", "The files stay in the folder."), color = c.mute, fontSize = 12.sp)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onConfirm(withFiles) }) {
            Text(trc(ctx, "Ta bort", "Delete"), color = c.warn, fontWeight = FontWeight.ExtraBold) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(trc(ctx, "Avbryt", "Cancel"), color = c.ink) } },
    )
}

/** Tar bort en bokning ur listan (och, om man vill, filerna i dess mapp). En pågående timer stoppas inte – den försvinner. */
fun deleteBookingNow(ctx: android.content.Context, id: String, deleteFiles: Boolean) {
    BookingStore(ctx).remove(id)
    se.snc.uhmolah.service.BookingAlarms.cancel(ctx, id)
    if (deleteFiles) CaseStorage(ctx).let { st -> st.listBookingFiles(id).forEach { st.delete(it.uri) } }
    android.widget.Toast.makeText(ctx, trc(ctx, "Borttagen: ", "Deleted: ") + id, android.widget.Toast.LENGTH_SHORT).show()
}

@Composable
fun BookingCard(b: Booking, docs: Int? = null, onStop: (() -> Unit)? = null, onDelete: ((Boolean) -> Unit)? = null,
                onToggle: (() -> Unit)? = null, onRefresh: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val loc = locale(ctx)
    val running = b.status == Booking.Status.RUNNING
    val active = b.active
    var tick by remember(b.id) { mutableIntStateOf(0) }
    LaunchedEffect(b.id, running) { while (running) { delay(1000); tick++ } }
    var askDelete by remember(b.id) { mutableStateOf(false) }
    // Inte börjad: startar av sig själv på bokad tid (listan läses om då)
    if (b.status == Booking.Status.BOOKED && onRefresh != null) LaunchedEffect(b.id, b.scheduledStart) {
        val ms = java.time.Duration.between(LocalDateTime.now(), b.scheduledStart).toMillis()
        if (ms in 0..86_400_000L) { delay(ms + 500); onRefresh() }
    }
    // Igång/pausad: stannar av sig själv på bokad sluttid (listan läses om då)
    if (b.active && onRefresh != null) LaunchedEffect(b.id, b.scheduledEnd, b.status) {
        val ms = java.time.Duration.between(LocalDateTime.now(), b.scheduledEnd).toMillis()
        if (ms in 0..86_400_000L) { delay(ms + 500); onRefresh() }
    }
    // Igång/pausad: ett tryck pausar eller fortsätter, dubbeltryck stoppar, håll in tar bort allt.
    // Inte börjad: bara håll in (ta bort). Klar: tryck öppnar, håll in tar bort.
    val canToggle = onToggle != null && active
    val tap = Modifier.pointerInput(b.id, b.status) {
        detectTapGestures(
            onTap = { if (canToggle) onToggle!!() else if (b.status == Booking.Status.DONE || onToggle == null) onClick() },
            onDoubleTap = if (active && onStop != null) ({ _: androidx.compose.ui.geometry.Offset -> onStop() }) else null,
            onLongPress = if (onDelete != null) ({ _: androidx.compose.ui.geometry.Offset -> askDelete = true }) else null,
        )
    }
    if (askDelete && onDelete != null) {
        val n = remember(b.id) { runCatching { CaseStorage(ctx).listBookingFiles(b.id).size }.getOrDefault(0) }
        DeleteDialog(b.id, "Booking/${b.id}/", n, deleteFilesDefault = true, onDismiss = { askDelete = false }) { files -> askDelete = false; onDelete(files) }
    }
    UhmCard(tap, highlight = active) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.date.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + b.date.dayOfMonth + " " +
                b.date.month.getDisplayName(TextStyle.SHORT, loc) + when {
                    b.endDate != b.date -> " – " + b.endDate.dayOfMonth + " " + b.endDate.month.getDisplayName(TextStyle.SHORT, loc)
                    b.allDay -> ""
                    else -> " · ${b.from}–${b.to}"
                } + if (b.allDay) tr(" · hela dagen", " · all day") else "",
                color = c.ink, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            StatusBadge(b.status)
        }
        Label(listOf(b.name, b.company + (if (b.orgNo.isNotBlank()) " (${b.orgNo})" else "")).filter { it.isNotBlank() }.joinToString(" · "))
        Label(listOf(b.place, b.assignment, if (b.ratePerHour > 0) b.money(b.ratePerHour) + "/" + b.unitShort() else "").filter { it.isNotBlank() }.joinToString(" · "))
        // Startad: tiden och priset räknas upp på kortet (stoppad: slutbeloppet)
        if (b.status != Booking.Status.BOOKED) {
            val now = LocalDateTime.now().also { tick }
            val s = b.seconds(now)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (running) "● " else if (b.status == Booking.Status.PAUSED) "⏸ " else "") + "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60),
                    color = if (running) c.record else if (active) c.accentInk else c.mute, fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(b.money(b.total(now)), color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    Text(tr("inkl. moms", "incl. VAT"), color = c.mute, fontSize = 11.sp)
                }
            }
            Label("${b.startedHours(now)} × " + b.money(b.ratePerHour) + "/" + b.unitShort() + " = " +
                b.money(b.amount(now)) + tr(" exkl. moms", " excl. VAT"))
        }
        // Vad ett tryck gör just nu
        if (onToggle != null) Text(when (b.status) {
            Booking.Status.BOOKED -> tr("Startar automatiskt ", "Starts automatically ") + b.scheduledStart.toLocalDate().let {
                it.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + it.dayOfMonth + " " + it.month.getDisplayName(TextStyle.SHORT, loc)
            } + " " + b.scheduledStart.toLocalTime() + tr(" · håll in: ta bort", " · hold: delete")
            Booking.Status.RUNNING -> tr("Tryck: pausa · dubbeltryck: stoppa · håll in: ta bort", "Tap: pause · double-tap: stop · hold: delete") +
                tr(" · stannar ", " · stops ") + endText(b, loc)
            Booking.Status.PAUSED -> tr("Tryck: fortsätt · dubbeltryck: stoppa · håll in: ta bort", "Tap: resume · double-tap: stop · hold: delete") +
                tr(" · stannar ", " · stops ") + endText(b, loc)
            Booking.Status.DONE -> tr("Tryck: öppna · håll in: ta bort", "Tap: open · hold: delete")
        }, color = c.accentInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (b.demo) Text("DEMO ", color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            Text(b.id + (docs?.let { " · " + tr("$it dokument", "$it documents") } ?: ""), color = c.mute, fontFamily = FontFamily.Monospace,
                fontSize = 11.sp, modifier = Modifier.weight(1f))
            // Öppna bokningen (foto, video, röst, anteckningar, dokument)
            if (onToggle != null) androidx.compose.material3.TextButton(onClick = onClick) {
                Text(tr("Öppna ›", "Open ›"), color = c.accentInk, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

// ============================================================ Ny / ändra bokning

/** En sida: när, vem, uppdrag, utrustning och timpris. Bara datum, tid och namn krävs. */
@Composable
fun BookingEditScreen(id: String?, draft: BookingDraft, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val store = remember { BookingStore(ctx) }
    val existing = remember(id) { id?.let { store.get(it) } }
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf(existing?.date ?: draft.date) }
    var endD by remember { mutableStateOf(existing?.endDate ?: draft.endDate) }
    var allDay by remember { mutableStateOf(existing?.allDay ?: draft.allDay) }
    var from by remember { mutableStateOf(existing?.from ?: draft.from) }
    var to by remember { mutableStateOf(existing?.to ?: draft.to) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var company by remember { mutableStateOf(existing?.company ?: "") }
    var orgNo by remember { mutableStateOf(existing?.orgNo ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var place by remember { mutableStateOf(existing?.place ?: "") }
    var assignment by remember { mutableStateOf(existing?.assignment ?: "") }
    // Utrustning skrivs fritt (äldre bokningars val följer med som text)
    var equipmentText by remember { mutableStateOf(existing?.equipmentText(isEn(ctx)) ?: "") }
    var rate by remember { mutableStateOf(existing?.ratePerHour?.takeIf { it > 0 }?.toString() ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: Booking.RateUnit.HOUR) }
    // Valuta för just den här bokningen (standard: valutan i Inställningar)
    var bookingCur by remember { mutableStateOf(existing?.cur ?: Billing.currency) }
    var pickCur by remember { mutableStateOf(false) }
    // Momssats för just den här bokningen (standard: momsen i Inställningar)
    var bookingVat by remember { mutableStateOf((existing?.vatPercent ?: Billing.vatPercent).toString()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val loc = locale(ctx)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(if (existing == null) tr("Ny bokning", "New booking") else existing.id, crumb = tr("Bokningar", "Bookings"), onBack = onBack)
        UhmCard {
            Label(tr("När", "When"))
            fun dayText(x: LocalDate) = x.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + x.dayOfMonth + " " + x.month.getDisplayName(TextStyle.SHORT, loc) + " " + x.year
            se.snc.uhmolah.ui.EqualRow(8.dp) {
                PlainButton(dayText(d), Modifier.weight(1f)) {
                    android.app.DatePickerDialog(ctx, { _, y, m, day -> d = LocalDate.of(y, m + 1, day); if (endD.isBefore(d)) endD = d }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                }
                if (endD != d || allDay) PlainButton("– " + dayText(endD), Modifier.weight(1f)) {
                    android.app.DatePickerDialog(ctx, { _, y, m, day -> endD = LocalDate.of(y, m + 1, day).let { if (it.isBefore(d)) d else it } }, endD.year, endD.monthValue - 1, endD.dayOfMonth).show()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Hela dagen/dagarna", "All day / days"), color = c.ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                se.snc.uhmolah.ui.GoldSwitch(allDay, { allDay = it })
            }
            if (!allDay) se.snc.uhmolah.ui.EqualRow(8.dp) {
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
            // Kundens kontaktuppgifter (står i avtalet)
            OutlinedTextField(phone, { phone = it }, label = { Text(tr("Telefon", "Phone")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(email, { email = it }, label = { Text(tr("E-post", "Email")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            OutlinedTextField(address, { address = it }, label = { Text(tr("Adress", "Address")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(place, { place = it }, label = { Text(tr("Plats", "Place")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        UhmCard {
            Label(tr("Uppdrag", "Assignment"))
            OutlinedTextField(assignment, { assignment = it }, label = { Text(tr("Beskrivning", "Description")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(equipmentText, { equipmentText = it }, label = { Text(tr("Utrustning", "Equipment")) },
                placeholder = { Text(tr("T.ex. mobil, kamera, dator", "E.g. mobile phone, camera, computer")) },
                minLines = 2, modifier = Modifier.fillMaxWidth())
        }
        UhmCard {
            Label(tr("Pris", "Rate"))
            // Pris per timme eller per minut, i valutan från Inställningar › Debitering
            se.snc.uhmolah.ui.EqualRow(8.dp) {
                Choice(tr("Per timme", "Per hour"), unit == Booking.RateUnit.HOUR, Modifier.weight(1f), singleLine = true) { unit = Booking.RateUnit.HOUR }
                Choice(tr("Per minut", "Per minute"), unit == Booking.RateUnit.MINUTE, Modifier.weight(1f), singleLine = true) { unit = Booking.RateUnit.MINUTE }
            }
            val cur = Billing.unit(cur = bookingCur)
            OutlinedTextField(rate, { v -> rate = v.filter(Char::isDigit).take(7) },
                label = { Text(if (unit == Booking.RateUnit.HOUR) tr("Pris per timme ($cur)", "Price per hour ($cur)") else tr("Pris per minut ($cur)", "Price per minute ($cur)")) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            Label(if (unit == Booking.RateUnit.HOUR)
                tr("Exklusive moms ${bookingVat.ifBlank { "0" }} %. Varje påbörjad timme debiteras (1 h 10 min = 2 timmar).", "Excluding ${bookingVat.ifBlank { "0" }} % VAT. Every commenced hour is charged (1 h 10 min = 2 hours).")
            else tr("Exklusive moms ${bookingVat.ifBlank { "0" }} %. Varje påbörjad minut debiteras (10 min 5 s = 11 minuter).", "Excluding ${bookingVat.ifBlank { "0" }} % VAT. Every commenced minute is charged (10 min 5 s = 11 minutes)."))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(tr("Valuta för bokningen: ", "Currency of the booking: ") + bookingCur)
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = { pickCur = !pickCur }) {
                    Text(if (pickCur) tr("Klar", "Done") else tr("Ändra", "Change"), color = c.accentInk, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        if (pickCur) CurrencyPicker(bookingCur, isEn(ctx)) { bookingCur = it; pickCur = false }
        UhmCard {
            Label(tr("Moms för bokningen", "VAT for the booking"))
            se.snc.uhmolah.ui.EqualRow(8.dp) {
                listOf("25", "12", "6", "0").forEach { p -> Choice("$p %", bookingVat == p, Modifier.weight(1f), singleLine = true) { bookingVat = p } }
            }
            OutlinedTextField(bookingVat, { v -> bookingVat = v.filter(Char::isDigit).take(2) }, label = { Text(tr("Moms %", "VAT %")) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        }
        GoldButton(tr("Spara bokning", "Save booking"), enabled = !busy && name.isNotBlank()) {
            busy = true
            scope.launch {
                val b = withContext(Dispatchers.IO) {
                    val bid = existing?.id ?: store.takeNextId(d)
                    val b = (existing ?: Booking(bid, d, from, to)).copy(
                        date = d, endDate = if (endD.isBefore(d)) d else endD, allDay = allDay,
                        from = if (allDay) LocalTime.MIDNIGHT else from, to = if (allDay) LocalTime.of(23, 59) else to, name = name.trim(), company = company.trim(), orgNo = orgNo.trim(),
                        phone = phone.trim(), email = email.trim(), address = address.trim(),
                        place = place.trim(), assignment = assignment.trim(), equipment = emptyList(), equipmentNote = equipmentText.trim(),
                        ratePerHour = rate.toLongOrNull() ?: 0, unit = unit, currency = bookingCur,
                        vatPercent = bookingVat.toLongOrNull()?.coerceIn(0, 99) ?: Billing.vatPercent)
                    store.save(b)
                    se.snc.uhmolah.service.BookingAlarms.cancel(ctx, b.id)
                    se.snc.uhmolah.service.BookingAlarms.schedule(ctx, b)
                    runCatching { BookingDocs(ctx).writeConfirmation(b) }
                    b
                }
                busy = false
                status = (if (isEn(ctx)) "${b.id} booked · saved in Booking/" else "${b.id} bokad · sparad i Booking/")
                onSaved(b.id)
            }
        }
        if (name.isBlank()) Label(tr("Fyll i namn för att spara.", "Enter a name to save."))
        status?.let { Text("✓ $it", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        se.snc.uhmolah.ui.StatusToast(status?.let { "✓ $it" })
    }
}

// ============================================================ Uppdraget

/** Uppdraget: timer, foto, video, röst, anteckningar per fil och avsluta med rapport och faktura. */
@Composable
fun BookingDetailScreen(id: String, onBack: () -> Unit, onOpenPdf: (Uri, String) -> Unit = { _, _ -> }, onEdit: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val store = remember { BookingStore(ctx) }
    val storage = remember { CaseStorage(ctx) }
    val docs = remember { BookingDocs(ctx) }
    var pickCurrency by remember { mutableStateOf(false) }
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

    // DOCX styr: är avtalets DOCX sparad (t.ex. ändrad i Word) efter PDF:en görs PDF:en om från den
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var resumed by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumed++ }
        lifecycle.lifecycle.addObserver(obs); onDispose { lifecycle.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumed) {
        val act = ctx.findActivity() ?: return@LaunchedEffect
        // Äldre bokning med flera dokument (bekräftelse, rapport, faktura, anteckningar): ersätts av ett avtal
        val before = withContext(Dispatchers.IO) { storage.listBookingFiles(id) }
        val oldDocs = listOf("Booking_", "Report_", "Invoice_", "Faktura_", "Notes_").any { p -> before.any { it.name.startsWith(p + id + ".") } }
        if (oldDocs) b?.let { cur ->
            withContext(Dispatchers.IO) { runCatching { docs.writeAgreement(cur) } }
            status = trc(ctx, "De gamla dokumenten är ersatta av ett avtal (DOCX och PDF)", "The old documents are replaced by one agreement (DOCX and PDF)")
        }
        val fresh = withContext(Dispatchers.IO) { storage.listBookingFiles(id) }
        val n = se.snc.uhmolah.docs.DocSync.syncPdfs(act, storage, fresh)
        files = withContext(Dispatchers.IO) { storage.listBookingFiles(id) }
        if (n > 0) status = trc(ctx, "PDF uppdaterad från den sparade DOCX-filen", "PDF updated from the saved DOCX file")
    }
    fun update(f: (Booking) -> Booking) { b?.let { val n = f(it); store.save(n); b = n; if (n.status != it.status) se.snc.uhmolah.service.BookingAlarms.notify(ctx, n) } }

    LaunchedEffect(b?.status) {
        while (b?.status == Booking.Status.RUNNING) {
            delay(1000); tick++
            // Bokad sluttid: timern har stannat av sig själv
            if (b?.let { !LocalDateTime.now().isBefore(it.scheduledEnd) } == true) { b = store.get(id); refreshFiles() }
        }
    }
    // Öppen när bokad tid börjar: läs om, så att timern syns igång
    LaunchedEffect(b?.status, b?.scheduledStart) {
        val bb = b
        if (bb?.status == Booking.Status.BOOKED) {
            val ms = java.time.Duration.between(LocalDateTime.now(), bb.scheduledStart).toMillis()
            if (ms in 0..86_400_000L) { delay(ms + 500); b = store.get(id) }
        }
    }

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
        UhmCard(highlight = booking.active) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(tr("Status", "Status"))
                Spacer(Modifier.weight(1f))
                StatusBadge(booking.status)
            }
            Label(booking.whenText(en) + (if (booking.place.isNotBlank()) " · ${booking.place}" else ""))
            RowKV(tr("Kund", "Client"), listOf(booking.name, booking.company, booking.orgNo).filter { it.isNotBlank() }.joinToString(", "))
            listOf(booking.phone, booking.email, booking.address).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let {
                RowKV(tr("Kontakt", "Contact"), it.joinToString("\n"))
            }
            if (booking.assignment.isNotBlank()) RowKV(tr("Uppdrag", "Assignment"), booking.assignment)
            if (booking.equipmentText(en).isNotBlank()) RowKV(tr("Utrustning", "Equipment"), booking.equipmentText(en))
            RowKV(tr("Pris", "Rate"), booking.money(booking.ratePerHour) + "/" + booking.unitShort() + tr(" exkl. moms", " excl. VAT"))
            // Valuta kan bytas när som helst (bokad, igång, pausad eller klar): beloppet räknas från tiden, avtalet sparas
            // som DOCX och PDF:en uppdateras
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(tr("Valuta: ", "Currency: ") + booking.cur)
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = { pickCurrency = !pickCurrency }) {
                    Text(if (pickCurrency) tr("Klar", "Done") else tr("Byt valuta", "Change currency"), color = c.accentInk, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (booking.status != Booking.Status.BOOKED) {
                val s = booking.seconds(now)
                Text("%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60), color = c.ink, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Label(booking.hoursText(en, now) + " · " + booking.money(booking.amount(now)) + tr(" exkl. moms", " excl. VAT") +
                    " · " + booking.money(booking.total(now)) + tr(" inkl. moms", " incl. VAT"))
                if (booking.active) Label("■ " + tr("Stannar automatiskt ", "Stops automatically ") + endText(booking, locale(ctx)))
                Billing.tax(booking.amount(now))?.let { Label(tr("Skatt att avsätta (${Billing.taxPercent} %): ", "Tax to set aside (${Billing.taxPercent} %): ") + booking.money(it)) }
                val p = booking.pauseSeconds(now)
                if (p > 0) Label(tr("Pauser: ", "Pauses: ") + "${p / 3600} h ${(p / 60) % 60} min" + tr(" (räknas inte)", " (not charged)"))
            }
        }
        if (pickCurrency) CurrencyPicker(booking.cur, en) { code ->
            pickCurrency = false
            update { it.copy(currency = code) }
            busy = true
            scope.launch {
                val cur = b!!
                withContext(Dispatchers.IO) { runCatching { docs.writeAgreement(cur) } }
                busy = false; refreshFiles()
                status = trc(ctx, "Valutan är $code – avtalet är sparat som DOCX och PDF:en uppdaterad", "The currency is $code – the agreement is saved as DOCX and the PDF updated")
            }
        }
        when (booking.status) {
            Booking.Status.BOOKED -> {
                // Kan inte startas före bokad tid: timern startar automatiskt då
                UhmCard {
                    Text("○ " + tr("Startar automatiskt ", "Starts automatically ") + booking.scheduledStart.toLocalDate() + " " + booking.scheduledStart.toLocalTime(),
                        color = c.accentInk, fontWeight = FontWeight.ExtraBold)
                    Label(tr("Före starttiden kan bokningen bara ändras eller tas bort.", "Before the start time the booking can only be changed or deleted."))
                }
                PlainButton(tr("Ändra bokningen", "Change the booking"), onClick = onEdit)
            }
            // Direkt under timern: Pausa/Fortsätt och Stoppa (stopp skapar rapport, faktura och anteckningar som PDF och DOCX)
            Booking.Status.RUNNING, Booking.Status.PAUSED -> se.snc.uhmolah.ui.EqualRow(8.dp) {
                PlainButton(if (booking.status == Booking.Status.RUNNING) tr("⏸ Pausa", "⏸ Pause") else tr("▶ Fortsätt", "▶ Resume"), Modifier.weight(1f)) {
                    update { it.toggled() }
                }
                GoldButton(tr("■ Stoppa och avsluta", "■ Stop and finish"), Modifier.weight(1f), enabled = !busy) {
                    if (recorder != null) stopVoice()
                    busy = true
                    update { it.stopped() }
                    scope.launch {
                        val done = b!!
                        withContext(Dispatchers.IO) { runCatching { docs.writeFinal(done) } }
                        busy = false; refreshFiles()
                        status = trc(ctx, "Timern är stoppad. Avtalet är uppdaterat med tid, belopp och filer (DOCX och PDF).", "The timer is stopped. The agreement is updated with time, amount and files (DOCX and PDF).")
                    }
                }
            }
            Booking.Status.DONE -> Text("✓ " + tr("Uppdraget är avslutat. Avtalet med tid, belopp och filer finns under Dokument.", "The assignment is finished. The agreement with time, amount and files is under Documents."),
                color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        // Foto, video och röst får bokningens nummer i filnamnet.
        se.snc.uhmolah.ui.EqualRow(8.dp) {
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
                }.onFailure { status = trc(ctx, "Röstinspelningen kunde inte starta.", "The voice recording could not start.") }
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

        // Dokumenten i mappen
        // Varje dokument finns som PDF (öppnas i appen) och DOCX (Word, öppnas i annan app)
        val docFiles = files.filter { it.name.endsWith(".pdf") || it.name.endsWith(".docx") }.sortedBy { it.name }
        if (docFiles.isNotEmpty()) UhmCard {
            Label(tr("Dokument · PDF och DOCX", "Documents · PDF and DOCX"))
            var editBank by remember { mutableStateOf(false) }
            docFiles.forEach { f ->
                se.snc.uhmolah.ui.DocRow(f.name, tr("Dela", "Share"), { onOpenPdf(f.uri, f.name) }) {
                    Sharer.share(ctx, listOf(f.uri), f.mime, f.name)
                }
                // ✎ under varje dokument: fyll i IBAN och bank i efterhand, dokumenten skapas igen
                androidx.compose.material3.TextButton(onClick = { editBank = true }) {
                    Text("✎ " + tr("IBAN och bank", "IBAN and bank"), color = c.accentInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (editBank) se.snc.uhmolah.ui.BankEditDialog(onDismiss = { editBank = false }) {
                editBank = false; busy = true
                scope.launch {
                    val cur = b!!
                    withContext(Dispatchers.IO) {
                        runCatching { docs.writeConfirmation(cur) }
                        if (cur.status == Booking.Status.DONE) runCatching { docs.writeFinal(cur) }
                    }
                    busy = false; refreshFiles()
                    status = trc(ctx, "Bankuppgifterna sparade och dokumenten uppdaterade", "Bank details saved and the documents updated")
                }
            }
            GoldButton(tr("Dela alla dokument · PDF + DOCX", "Share all documents · PDF + DOCX"), Modifier.fillMaxWidth()) {
                Sharer.share(ctx, docFiles.map { it.uri }, "*/*", booking.id)
            }
        }
        // Gör om avtalet (DOCX och PDF) från bokningens uppgifter; ändringar gjorda i DOCX-filen skrivs över
        PlainButton(tr("Skapa avtalet igen", "Create the agreement again"), Modifier.fillMaxWidth()) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { docs.writeFinal(b!!) } }
                busy = false; refreshFiles(); status = trc(ctx, "Dokumenten har skapats igen", "The documents have been created again")
            }
        }
        // Alla filer i bokningens mapp: dela en och en, valda eller alla tillsammans
        se.snc.uhmolah.ui.FileShareList(files.sortedBy { it.name }, id) { f ->
            if (se.snc.uhmolah.ui.isDocument(f.name)) onOpenPdf(f.uri, f.name) else open(ctx, f.uri, f.mime)
        }
        status?.let { Text("✓ $it", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        se.snc.uhmolah.ui.StatusToast(status?.let { "✓ $it" })
        Label("Download/Uhmolah/Booking/$id/")
        var askDelete by remember { mutableStateOf(false) }
        PlainButton(tr("Ta bort bokningen", "Delete the booking")) { askDelete = true }
        if (askDelete) DeleteDialog(id, "Booking/$id/", files.size, deleteFilesDefault = true, onDismiss = { askDelete = false }) { withFiles ->
            if (recorder != null) stopVoice()
            askDelete = false; deleteBookingNow(ctx, id, withFiles); onBack()
        }
    }
}

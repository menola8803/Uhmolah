package se.snc.uhmolah.storage

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import se.snc.uhmolah.domain.Booking
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Bokningarna sparas i appen (bookings.json) och varje bokning har en egen mapp
 * Download/Uhmolah/Booking/BKG-ÅÅÅÅ-NNNNNN/ för dokument och filer. Nummerserien BKG är skild från UHM.
 */
class BookingStore(private val context: Context) {
    private val file get() = File(context.filesDir, "bookings.json")
    private val prefs = context.getSharedPreferences("booking_serial", Context.MODE_PRIVATE)

    fun peekNextId(today: LocalDate = LocalDate.now()): String {
        val year = prefs.getInt("year", 0); val seq = prefs.getInt("seq", 0)
        val next = if (year != today.year) 1 else seq + 1
        return "BKG-${today.year}-${next.toString().padStart(6, '0')}"
    }

    @Synchronized
    fun takeNextId(today: LocalDate = LocalDate.now()): String {
        val id = peekNextId(today)
        val m = Booking.PATTERN.matchEntire(id)!!
        prefs.edit().putInt("year", m.groupValues[1].toInt()).putInt("seq", m.groupValues[2].toInt()).apply()
        return id
    }

    /**
     * Demobokningar (finns från start): dag, timmar, hela dagen, vecka och månad, i olika valutor (SEK, EUR, USD,
     * NOK, AED, GBP) och med pris per timme eller minut. Alla ligger bakåt i tiden och är klara, så att de aldrig
     * krockar med nya bokningar. Egna nummer BKG-DEMO-01 … (inte i nummerserien). Skapas en gång; [force] skapar om dem.
     * Returnerar de nya demobokningarna (dokumenten skapas av anroparen).
     */
    @Synchronized
    fun createDemos(force: Boolean = false, today: LocalDate = LocalDate.now()): List<Booking> {
        if (!force && prefs.getBoolean("demos_created", false)) return emptyList()
        fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m)
        val d1 = today.minusDays(3); val d2 = today.minusDays(5); val d3 = today.minusDays(9)
        val d4 = today.minusDays(14); val w0 = today.minusDays(21); val w1 = today.minusDays(17)
        val m0 = today.minusMonths(1).withDayOfMonth(3); val m1 = m0.withDayOfMonth(7)
        val h = 3600L
        val demos = listOf(
            Booking("BKG-DEMO-01", d1, LocalTime.of(10, 0), LocalTime.of(13, 0), name = "Exempel Exempelsson", company = "Exempelföretaget AB",
                orgNo = "556000-0000", place = "Stockholm", assignment = "Dag: rådgivning inför avtal", equipmentNote = "Mobil, dator",
                ratePerHour = 1200, unit = Booking.RateUnit.HOUR, currency = "SEK",
                startedAt = at(d1, 10), stoppedAt = at(d1, 12, 40), pausedSeconds = 15 * 60, status = Booking.Status.DONE,
                notes = "Demo: 2 h 40 min med 15 min paus = 3 påbörjade timmar.", demo = true),
            Booking("BKG-DEMO-02", d2, LocalTime.of(14, 0), LocalTime.of(15, 30), name = "Example Person", company = "Example GmbH",
                place = "Berlin", assignment = "Timmar: videomöte, debiteras per minut", equipmentNote = "Mobil",
                ratePerHour = 45, unit = Booking.RateUnit.MINUTE, currency = "EUR",
                startedAt = at(d2, 14), stoppedAt = at(d2, 14, 37).plusSeconds(20), status = Booking.Status.DONE,
                notes = "Demo: 37 min 20 s = 38 påbörjade minuter.", demo = true),
            Booking("BKG-DEMO-03", d3, LocalTime.MIDNIGHT, LocalTime.of(23, 59), allDay = true, name = "Example Buyer", company = "Example Inc.",
                place = "New York", assignment = "Hela dagen: dokumentation på plats", equipmentNote = "Kamera, mobil, dator",
                ratePerHour = 150, unit = Booking.RateUnit.HOUR, currency = "USD",
                startedAt = at(d3, 0), stoppedAt = at(d3, 17, 30), pausedSeconds = 8 * h + 45 * 60, status = Booking.Status.DONE,
                notes = "Demo: hela dagen, 8 h 45 min arbete efter pauser = 9 påbörjade timmar.", demo = true),
            Booking("BKG-DEMO-04", d4, LocalTime.of(18, 0), LocalTime.of(19, 0), name = "Exempel Kund", company = "Example Trading LLC",
                place = "Dubai", assignment = "Kritiskt samtal, per minut", equipmentNote = "Mobil",
                ratePerHour = 25, unit = Booking.RateUnit.MINUTE, currency = "AED",
                startedAt = at(d4, 18), stoppedAt = at(d4, 18, 52), status = Booking.Status.DONE,
                notes = "Demo: 52 minuter i AED.", demo = true),
            Booking("BKG-DEMO-05", w0, LocalTime.MIDNIGHT, LocalTime.of(23, 59), endDate = w1, allDay = true, name = "Example Client", company = "Example Ltd",
                place = "London", assignment = "Vecka: projektledning, fem dagar", equipmentNote = "Dator, mobil",
                ratePerHour = 90, unit = Booking.RateUnit.HOUR, currency = "GBP",
                startedAt = at(w0, 8), stoppedAt = at(w1, 16), pausedSeconds = (4 * 24 + 8) * h - 38 * h, status = Booking.Status.DONE,
                notes = "Demo: fem dagar, 38 timmar arbete efter pauser.", demo = true),
            Booking("BKG-DEMO-06", m0, LocalTime.MIDNIGHT, LocalTime.of(23, 59), endDate = m1, allDay = true, name = "Eksempel Kunde", company = "Eksempel AS",
                orgNo = "999 999 999", place = "Oslo", assignment = "Månad: uppdrag över flera dagar", equipmentNote = "Kamera bild och video, drönare",
                ratePerHour = 1100, unit = Booking.RateUnit.HOUR, currency = "NOK",
                startedAt = at(m0, 9), stoppedAt = at(m1, 17), pausedSeconds = (4 * 24 + 8) * h - 40 * h, status = Booking.Status.DONE,
                notes = "Demo: 3–7 i förra månaden, 40 timmar arbete.", demo = true),
        )
        val keep = readRaw().filter { !it.demo }
        val arr = JSONArray(); (keep + demos).forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
        prefs.edit().putBoolean("demos_created", true).apply()
        return demos
    }

    private fun readRaw(): List<Booking> = runCatching {
        val arr = JSONArray(file.takeIf { it.exists() }?.readText() ?: "[]")
        (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    /** Alla bokningar. Bokningar vars starttid har passerats startas automatiskt (och sparas så). */
    @Synchronized
    fun all(): List<Booking> = runCatching {
        val arr = JSONArray(file.takeIf { it.exists() }?.readText() ?: "[]")
        val raw = (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        val now = LocalDateTime.now()
        // Bokad tid: startar vid starttiden och stannar vid sluttiden
        val list = raw.map { it.autoStarted(now).autoStopped(now) }
        if (list != raw) {
            val out = JSONArray(); list.forEach { out.put(toJson(it)) }
            file.writeText(out.toString())
            // Nyss stoppade på sluttiden: rapport, faktura och anteckningar skapas, notisen tas bort
            val ended = list.filter { b -> b.status == Booking.Status.DONE && raw.firstOrNull { it.id == b.id }?.status != Booking.Status.DONE }
            if (ended.isNotEmpty()) {
                val app = context.applicationContext
                kotlin.concurrent.thread {
                    ended.forEach { b ->
                        runCatching { se.snc.uhmolah.service.BookingAlarms.notify(app, b) }
                        runCatching { se.snc.uhmolah.contract.BookingDocs(app).writeFinal(b) }
                    }
                }
            }
        }
        list
    }.getOrDefault(emptyList()).sortedWith(compareBy({ it.date }, { it.from }))

    fun get(id: String): Booking? = all().firstOrNull { it.id == id }

    @Synchronized
    fun save(b: Booking) {
        val list = all().filter { it.id != b.id } + b
        val arr = JSONArray(); list.forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
    }

    /**
     * Kalendern som CSV (öppnas i Excel, Google Kalkylark, LibreOffice). Varje export får ett eget nummer i
     * serien CAL-ÅÅÅÅ-NNNNNN och en egen mapp, så att inget skrivs över:
     * Download/Uhmolah/Booking/CAL-…/CAL-…-Bookings.csv. Semikolon som avgränsare, UTF-8 med BOM.
     * Returnerar (nummer, uri) eller null vid fel.
     */
    fun exportCsv(): Pair<String, android.net.Uri>? = runCatching {
        val calId = takeNextCalId()
        fun q(v: String) = "\"" + v.replace("\"", "\"\"") + "\""
        val rows = all().map { b ->
            listOf(b.id, b.date.toString(), b.endDate.toString(), if (b.allDay) "" else b.from.toString(), if (b.allDay) "" else b.to.toString(),
                if (b.allDay) "1" else "0", b.name, b.company, b.orgNo, b.place, b.assignment, b.equipmentText(false),
                b.ratePerHour.toString(), b.unitShort(), b.cur, b.status.name, b.startedAt?.withNano(0)?.toString() ?: "", b.stoppedAt?.withNano(0)?.toString() ?: "", (b.pauseSeconds() / 60).toString(),
                b.startedHours().toString(), b.amount().toString(), b.total().toString(),
                "Download/Uhmolah/Booking/${b.id}/").joinToString(";") { q(it) }
        }
        val header = listOf("Booking no.", "Date", "End date", "From", "To", "All day", "Name", "Company", "Reg. no.", "Place",
            "Assignment", "Equipment", "Rate", "Per", "Currency", "Status", "Started", "Stopped", "Paused (min)", "Commenced units", "Amount excl. VAT", "Total incl. VAT", "Folder")
            .joinToString(";") { q(it) }
        val text = "\uFEFF" + (listOf(header) + rows).joinToString("\r\n") + "\r\n"
        val st = CaseStorage(context)
        val name = csvName(calId)
        val uri = st.createIn(st.bookingPath(calId), name, "text/csv")
        st.write(uri) { it.write(text.toByteArray(Charsets.UTF_8)) }
        calId to uri
    }.getOrNull()

    /** Egen nummerserie för kalenderexporter: CAL-ÅÅÅÅ-NNNNNN, börjar om på 1 varje år. */
    private fun takeNextCalId(today: LocalDate = LocalDate.now()): String {
        val year = prefs.getInt("cal_year", 0); val seq = prefs.getInt("cal_seq", 0)
        val next = if (year == today.year) seq + 1 else 1
        prefs.edit().putInt("cal_year", today.year).putInt("cal_seq", next).apply()
        return "CAL-${today.year}-${next.toString().padStart(6, '0')}"
    }

    companion object { fun csvName(calId: String) = "$calId-Bookings.csv" }

    @Synchronized
    fun remove(id: String) {
        val arr = JSONArray(); all().filter { it.id != id }.forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
    }

    private fun toJson(b: Booking) = JSONObject().apply {
        put("id", b.id); put("date", b.date.toString()); put("from", b.from.toString()); put("to", b.to.toString())
        put("name", b.name); put("company", b.company); put("orgNo", b.orgNo); put("place", b.place)
        put("assignment", b.assignment); put("equipment", JSONArray(b.equipment)); put("rate", b.ratePerHour)
        put("notes", b.notes); put("fileNotes", JSONObject(b.fileNotes as Map<*, *>))
        put("startedAt", b.startedAt?.toString() ?: ""); put("stoppedAt", b.stoppedAt?.toString() ?: ""); put("status", b.status.name)
        put("endDate", b.endDate.toString()); put("allDay", b.allDay)
        put("equipmentNote", b.equipmentNote); put("unit", b.unit.name)
        put("pausedAt", b.pausedAt?.toString() ?: ""); put("pausedSeconds", b.pausedSeconds)
        put("currency", b.currency); put("demo", b.demo); put("vat", b.vatPercent)
    }

    private fun fromJson(o: JSONObject): Booking {
        val eq = o.optJSONArray("equipment") ?: JSONArray()
        val fn = o.optJSONObject("fileNotes") ?: JSONObject()
        return Booking(
            id = o.getString("id"), date = LocalDate.parse(o.getString("date")),
            from = LocalTime.parse(o.getString("from")), to = LocalTime.parse(o.getString("to")),
            name = o.optString("name"), company = o.optString("company"), orgNo = o.optString("orgNo"), place = o.optString("place"),
            assignment = o.optString("assignment"), equipment = (0 until eq.length()).map { eq.getString(it) },
            ratePerHour = o.optLong("rate"), notes = o.optString("notes"),
            fileNotes = fn.keys().asSequence().associateWith { fn.getString(it) },
            startedAt = o.optString("startedAt").takeIf { it.isNotBlank() }?.let(LocalDateTime::parse),
            stoppedAt = o.optString("stoppedAt").takeIf { it.isNotBlank() }?.let(LocalDateTime::parse),
            status = runCatching { Booking.Status.valueOf(o.optString("status")) }.getOrDefault(Booking.Status.BOOKED),
            endDate = o.optString("endDate").takeIf { it.isNotBlank() }?.let(LocalDate::parse) ?: LocalDate.parse(o.getString("date")),
            allDay = o.optBoolean("allDay", false),
            equipmentNote = o.optString("equipmentNote"),
            unit = runCatching { Booking.RateUnit.valueOf(o.optString("unit")) }.getOrDefault(Booking.RateUnit.HOUR),
            pausedAt = o.optString("pausedAt").takeIf { it.isNotBlank() }?.let(LocalDateTime::parse),
            pausedSeconds = o.optLong("pausedSeconds", 0),
            currency = o.optString("currency"), demo = o.optBoolean("demo", false), vatPercent = o.optLong("vat", 25),
        )
    }
}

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
     * Tre demobokningar (finns från start): en dag (SEK per timme), en vecka (EUR per timme) och en månad
     * (USD per minut). Alla ligger bakåt i tiden och är klara, så att de aldrig krockar med nya bokningar.
     * Egna nummer BKG-DEMO-01 … 03 (inte i nummerserien). Skapas en gång (och en gång till när demon ändras,
     * [DEMO_VERSION]); [force] skapar om dem. Äldre demobokningar och deras filer tas bort.
     * Returnerar de nya demobokningarna (avtalet skapas av anroparen).
     */
    @Synchronized
    fun createDemos(force: Boolean = false, today: LocalDate = LocalDate.now()): List<Booking> {
        if (!force && prefs.getInt("demos_version", if (prefs.getBoolean("demos_created", false)) 1 else 0) >= DEMO_VERSION) return emptyList()
        fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m)
        val h = 3600L
        val day = today.minusDays(3)
        val w0 = today.minusWeeks(2).with(java.time.DayOfWeek.MONDAY); val w1 = w0.plusDays(4)
        val m0 = today.minusMonths(1).withDayOfMonth(1); val m1 = m0.withDayOfMonth(m0.lengthOfMonth())
        val demos = listOf(
            Booking("BKG-DEMO-01", day, LocalTime.of(10, 0), LocalTime.of(13, 0),
                name = "Anna Exempelsson", company = "Exempelföretaget AB", orgNo = "556000-0000",
                phone = "+46 70 000 00 01", email = "anna@exempelforetaget.se", address = "Exempelgatan 1, 111 22 Stockholm",
                place = "Exempelföretaget AB, Exempelgatan 1, Stockholm",
                assignment = "Project North Star – advice before a framework agreement: review of the draft agreement, pricing model and risks, with recommendations for the negotiation.",
                equipmentNote = "Mobile phone (calls and voice notes), laptop with presentation, camera for photos of the whiteboard",
                ratePerHour = 1200, unit = Booking.RateUnit.HOUR, currency = "SEK", vatPercent = 25,
                startedAt = at(day, 10), stoppedAt = at(day, 12, 40), pausedSeconds = 15 * 60, status = Booking.Status.DONE,
                notes = "Demo day: 2 h 40 min with a 15 min pause = 3 commenced hours. Next step: send the revised draft agreement.", demo = true),
            Booking("BKG-DEMO-02", w0, LocalTime.MIDNIGHT, LocalTime.of(23, 59), endDate = w1, allDay = true,
                name = "Jonas Beispiel", company = "Beispiel Handel GmbH", orgNo = "HRB 000000 B",
                phone = "+49 30 0000000", email = "jonas.beispiel@beispiel-handel.de", address = "Beispielstraße 2, 10115 Berlin",
                place = "Beispiel Handel GmbH, Berlin",
                assignment = "Project Bridge – project management Monday–Friday: kick-off, supplier meetings, schedule and weekly report to the management team.",
                equipmentNote = "Laptop, mobile phone, projector",
                ratePerHour = 95, unit = Booking.RateUnit.HOUR, currency = "EUR", vatPercent = 0,
                startedAt = at(w0, 8), stoppedAt = at(w1, 16), pausedSeconds = (4 * 24 + 8) * h - 38 * h, status = Booking.Status.DONE,
                notes = "Demo week: five days, 38 hours of work after pauses. VAT 0 % (buyer in another EU country, reverse charge – example).", demo = true),
            Booking("BKG-DEMO-03", m0, LocalTime.MIDNIGHT, LocalTime.of(23, 59), endDate = m1, allDay = true,
                name = "Mary Example", company = "Example Trading Inc.", orgNo = "EIN 00-0000000",
                phone = "+1 212 000 0000", email = "mary.example@example-trading.com", address = "1 Example Avenue, New York, NY 10001",
                place = "Example Trading Inc., New York (remote by phone and video)",
                assignment = "Project Atlantic – advice for the whole month: weekly calls, market analysis and support for establishing in the Nordics, charged per minute.",
                equipmentNote = "Mobile phone (calls), camera for video, laptop",
                ratePerHour = 3, unit = Booking.RateUnit.MINUTE, currency = "USD", vatPercent = 0,
                startedAt = at(m0, 9), stoppedAt = at(m1, 17),
                pausedSeconds = java.time.Duration.between(at(m0, 9), at(m1, 17)).seconds - 120 * h - 20 * 60, status = Booking.Status.DONE,
                notes = "Demo month: 120 h 20 min of work after pauses = 7 220 commenced minutes. VAT 0 % (export of services – example).", demo = true),
        )
        // Äldre demobokningar och deras filer tas bort
        val raw = readRaw()
        val st = CaseStorage(context)
        raw.filter { it.demo && demos.none { d -> d.id == it.id } }.forEach { old ->
            runCatching { st.listBookingFiles(old.id).forEach { f -> st.delete(f.uri) } }
        }
        val keep = raw.filter { !it.demo }
        val arr = JSONArray(); (keep + demos).forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
        prefs.edit().putInt("demos_version", DEMO_VERSION).apply()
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
            // Nyss startade på starttiden: avtalet skrivs om med starttid ("Stopped: ongoing"), som för samtal
            val begun = list.filter { b -> b.status == Booking.Status.RUNNING && raw.firstOrNull { it.id == b.id }?.status == Booking.Status.BOOKED }
            if (begun.isNotEmpty()) {
                val app = context.applicationContext
                kotlin.concurrent.thread { begun.forEach { b -> runCatching { se.snc.uhmolah.contract.BookingDocs(app).writeAgreement(b) } } }
            }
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

    companion object {
        fun csvName(calId: String) = "$calId-Bookings.csv"
        /** Höjs när demobokningarna ändras, så att de skapas om en gång. */
        const val DEMO_VERSION = 4
    }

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
        put("phone", b.phone); put("email", b.email); put("address", b.address)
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
            phone = o.optString("phone"), email = o.optString("email"), address = o.optString("address"),
        )
    }
}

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

    /** Alla bokningar. Bokningar vars starttid har passerats startas automatiskt (och sparas så). */
    @Synchronized
    fun all(): List<Booking> = runCatching {
        val arr = JSONArray(file.takeIf { it.exists() }?.readText() ?: "[]")
        val raw = (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        val now = LocalDateTime.now()
        val list = raw.map { it.autoStarted(now) }
        if (list != raw) {
            val out = JSONArray(); list.forEach { out.put(toJson(it)) }
            file.writeText(out.toString())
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
                b.ratePerHour.toString(), b.unitShort(), se.snc.uhmolah.domain.Billing.currency, b.status.name, b.startedAt?.withNano(0)?.toString() ?: "", b.stoppedAt?.withNano(0)?.toString() ?: "", (b.pauseSeconds() / 60).toString(),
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
        )
    }
}

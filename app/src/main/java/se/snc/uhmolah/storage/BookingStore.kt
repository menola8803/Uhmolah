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

    @Synchronized
    fun all(): List<Booking> = runCatching {
        val arr = JSONArray(file.takeIf { it.exists() }?.readText() ?: "[]")
        (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList()).sortedWith(compareBy({ it.date }, { it.from }))

    fun get(id: String): Booking? = all().firstOrNull { it.id == id }

    @Synchronized
    fun save(b: Booking) {
        val list = all().filter { it.id != b.id } + b
        val arr = JSONArray(); list.forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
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
        )
    }
}

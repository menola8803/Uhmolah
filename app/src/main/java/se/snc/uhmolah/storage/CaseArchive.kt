package se.snc.uhmolah.storage

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.SerialNumber
import se.snc.uhmolah.domain.Source
import java.io.File
import java.time.LocalDateTime

/** Alla slutförda ärenden, sparade i appen så att de finns kvar efter omstart. Nyast först. */
class CaseArchive(context: Context) {
    private val file = File(context.filesDir, "cases.json")

    @Synchronized
    fun all(): List<CaseRecord> = runCatching {
        val arr = JSONArray(file.readText())
        (0 until arr.length()).mapNotNull { fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList()).sortedByDescending { it.start }

    fun get(serial: String): CaseRecord? = all().firstOrNull { it.serial.toString() == serial }

    /** Lägger till eller ersätter ärendet med samma serienummer. */
    @Synchronized
    fun save(record: CaseRecord) {
        val list = all().filterNot { it.serial == record.serial } + record
        file.writeText(JSONArray(list.map(::toJson)).toString())
    }

    @Synchronized
    fun delete(serial: SerialNumber) {
        file.writeText(JSONArray(all().filterNot { it.serial == serial }.map(::toJson)).toString())
    }

    private fun toJson(r: CaseRecord) = JSONObject()
        .put("serial", r.serial.toString()).put("source", r.source.name)
        .put("start", r.start.toString()).put("stop", r.stop?.toString())
        .put("place", r.place).put("phone", r.phoneNumber)
        .put("name", r.counterpartName).put("org", r.organisation).put("orgNo", r.orgNumber)
        .put("finished", r.finished)
        .put("info", r.infoSeconds).put("rate", r.rate.name).put("rateChosen", r.rateChosen).put("manualPrice", r.manualPrice).put("currency", r.currency).put("vat", r.vatPercent).put("channel", r.channel.name)
        .put("files", JSONArray(r.files))

    private fun fromJson(o: JSONObject): CaseRecord? {
        val serial = SerialNumber.parse(o.optString("serial")) ?: return null
        val files = o.optJSONArray("files")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        return CaseRecord(
            serial = serial,
            source = runCatching { Source.valueOf(o.getString("source")) }.getOrDefault(Source.MICROPHONE),
            start = LocalDateTime.parse(o.getString("start")),
            stop = o.optString("stop").takeIf { it.isNotBlank() && it != "null" }?.let(LocalDateTime::parse),
            place = o.optString("place"),
            phoneNumber = o.optString("phone").takeIf { it.isNotBlank() && it != "null" },
            counterpartName = o.optString("name"),
            organisation = o.optString("org"),
            orgNumber = o.optString("orgNo"),
            finished = o.optBoolean("finished", true),
            infoSeconds = o.optInt("info", 60),
            rate = runCatching { se.snc.uhmolah.domain.Rate.valueOf(o.getString("rate")) }.getOrDefault(se.snc.uhmolah.domain.Rate.STANDARD),
            rateChosen = o.optBoolean("rateChosen", false),
            manualPrice = o.optLong("manualPrice", 0),
            currency = o.optString("currency").ifBlank { "SEK" },   // ärenden från före valutavalet var i SEK
            vatPercent = o.optLong("vat", 25),
            channel = runCatching { se.snc.uhmolah.domain.Channel.valueOf(o.getString("channel")) }
                .getOrElse { se.snc.uhmolah.domain.Channel.fromSource(runCatching { Source.valueOf(o.getString("source")) }.getOrDefault(Source.MICROPHONE)) },
            files = files,
        )
    }
}

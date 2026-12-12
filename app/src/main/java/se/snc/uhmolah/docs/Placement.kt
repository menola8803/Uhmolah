package se.snc.uhmolah.docs

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import se.snc.uhmolah.contract.Company
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.FileKind
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/** Fält som kan placeras i ett dokument. Signatur och sigill får finnas en gång per dokument. */
enum class FieldKind(val single: Boolean = false) {
    SERIAL, PHONE, PHOTO_NO, VIDEO_NO, VOICE_NO, NAME, ORGANISATION, ORG_NO, DATE, PLACE,
    SIGNATURE(single = true), SEAL(single = true);

    val isImage get() = this == SIGNATURE || this == SEAL

    fun value(r: CaseRecord, company: Company, today: LocalDate = LocalDate.now()): String {
        fun or(v: String?, ph: String) = v?.takeIf { it.isNotBlank() } ?: ph
        return when (this) {
            SERIAL -> r.serial.toString()
            PHONE -> or(r.phoneNumber, "[TELEFON]")
            PHOTO_NO -> r.serial.fileId(FileKind.PHOTO, 1)
            VIDEO_NO -> r.serial.fileId(FileKind.VIDEO, 1)
            VOICE_NO -> r.serial.fileId(FileKind.VOICE, 1)
            NAME -> or(r.counterpartName, "[NAMN]")
            ORGANISATION -> or(r.organisation, "[FÖRETAG/INSTITUTION]")
            ORG_NO -> or(r.orgNumber, "[ORG.NR]")
            DATE -> today.toString()
            PLACE -> or(r.place, "[PLATS]")
            SIGNATURE -> company.ceoName
            SEAL -> company.name
        }
    }
}

/**
 * Ett placerat fält. Läge (mitten) och bredd anges som andel av sidan (0–1),
 * så att placeringen stämmer oavsett skärmstorlek och exportupplösning.
 */
data class Placed(val id: Long, val kind: FieldKind, val page: Int, val x: Float, val y: Float, val w: Float)

/** Sparar placeringarna per dokument, så att man slipper göra om dem nästa gång. */
class PlacementStore(context: Context) {
    private val dir = File(context.filesDir, "placements").apply { mkdirs() }

    private fun file(docKey: String) = File(dir, sha1(docKey) + ".json")

    fun load(docKey: String): List<Placed> = runCatching {
        val arr = JSONArray(file(docKey).readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Placed(o.getLong("id"), FieldKind.valueOf(o.getString("kind")), o.getInt("page"),
                o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getDouble("w").toFloat())
        }
    }.getOrDefault(emptyList())

    fun save(docKey: String, items: List<Placed>) {
        file(docKey).writeText(JSONArray(items.map {
            JSONObject().put("id", it.id).put("kind", it.kind.name).put("page", it.page)
                .put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("w", it.w.toDouble())
        }).toString())
    }

    fun delete(docKey: String) { file(docKey).delete() }

    companion object {
        fun sha1(s: String): String =
            MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

        /** Standardbredd som andel av sidbredden. */
        fun defaultWidth(kind: FieldKind) = when (kind) {
            FieldKind.SIGNATURE -> 0.32f
            FieldKind.SEAL -> 0.18f
            else -> 0.30f
        }
    }
}

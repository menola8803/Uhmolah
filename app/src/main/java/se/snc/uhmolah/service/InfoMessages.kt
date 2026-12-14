package se.snc.uhmolah.service

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import se.snc.uhmolah.R
import java.io.File
import java.util.UUID

/**
 * Informationsmeddelanden (Inställningar › Debitering): det inbyggda engelska meddelandet och egna
 * meddelanden på andra språk, var och en med en ljudfil och en text. Ett meddelande är valt och spelas
 * under informationstiden. Texten kan ändras för alla; egna meddelanden kan tas bort.
 */
data class InfoMessage(
    val id: String,
    val name: String,
    val text: String,
    /** null = inbyggd ljudfil (.ogg/.mp3 enligt inställningen), annars sökväg till en egen fil i appen. */
    val file: String? = null,
    /** Språk: "en", "sv" eller "other". Med Följ appens språk spelas meddelandet på appens språk. */
    val lang: String = "en",
) {
    val builtIn: Boolean get() = file == null
}

object InfoMessages {
    const val BUILT_IN_ID = "builtin-en"

    private fun prefs(c: Context) = c.getSharedPreferences("info_messages", Context.MODE_PRIVATE)

    private fun builtIn(c: Context) = InfoMessage(BUILT_IN_ID, c.getString(R.string.info_message_builtin_name),
        c.getString(R.string.info_message_text).trim('“', '”', '"'), null, "en")

    fun all(c: Context): List<InfoMessage> {
        val stored = runCatching { JSONArray(prefs(c).getString("list", "[]")) }.getOrDefault(JSONArray())
        val list = (0 until stored.length()).map { i ->
            val o = stored.getJSONObject(i)
            InfoMessage(o.getString("id"), o.getString("name"), o.getString("text"), o.optString("file").ifBlank { null }, o.optString("lang", "other"))
        }
        // Standardmeddelandet finns alltid överst och är låst (kan inte ändras eller tas bort).
        return listOf(builtIn(c)) + list.filter { it.id != BUILT_IN_ID }
    }

    private fun saveAll(c: Context, list: List<InfoMessage>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("name", m.name).put("text", m.text).put("file", m.file ?: "").put("lang", m.lang))
        }
        prefs(c).edit().putString("list", arr.toString()).apply()
    }

    var Context.activeInfoMessageId: String
        get() = prefs(this).getString("active", BUILT_IN_ID) ?: BUILT_IN_ID
        set(v) { prefs(this).edit().putString("active", v).apply() }

    /** Följ appens språk (standard): meddelandet på appens språk, annars standardmeddelandet. */
    var Context.followAppLanguage: Boolean
        get() = prefs(this).getBoolean("followLanguage", true)
        set(v) { prefs(this).edit().putBoolean("followLanguage", v).apply() }

    fun active(c: Context): InfoMessage = all(c).let { l ->
        if (c.followAppLanguage) {
            val lang = if (se.snc.uhmolah.AppSettings(c).language == "en") "en" else "sv"
            l.firstOrNull { it.lang == lang } ?: l.first()
        } else l.firstOrNull { it.id == c.activeInfoMessageId } ?: l.first()
    }

    fun setActive(c: Context, id: String) { c.activeInfoMessageId = id }

    /** Sparar ett eget meddelande (nytt eller ändrat). Standardmeddelandet ändras aldrig. */
    fun save(c: Context, m: InfoMessage) {
        if (m.builtIn) return
        val others = all(c).filter { !it.builtIn }
        saveAll(c, if (others.any { it.id == m.id }) others.map { if (it.id == m.id) m else it } else others + m)
    }

    /** Kopierar en vald ljudfil in i appen och ger sökvägen. */
    fun importAudio(c: Context, audio: Uri): String? {
        val ext = c.contentResolver.getType(audio)?.substringAfter('/')?.let {
            when (it) { "mpeg" -> "mp3"; "ogg", "opus" -> "ogg"; "mp4", "x-m4a", "aac" -> "m4a"; "wav", "x-wav" -> "wav"; else -> it }
        } ?: "audio"
        val f = File(File(c.filesDir, "info_messages").apply { mkdirs() }, "${UUID.randomUUID()}.$ext")
        return runCatching { c.contentResolver.openInputStream(audio)?.use { i -> f.outputStream().use { i.copyTo(it) } }; f.path }.getOrNull()
    }

    /** En ny fil för inspelning med mikrofonen (.ogg, Opus). */
    fun newRecordingFile(c: Context): File = File(File(c.filesDir, "info_messages").apply { mkdirs() }, "${UUID.randomUUID()}.ogg")

    fun remove(c: Context, id: String) {
        if (id == BUILT_IN_ID) return
        all(c).firstOrNull { it.id == id }?.file?.let { File(it).delete() }
        saveAll(c, all(c).filter { it.id != id && !it.builtIn })
        if (c.activeInfoMessageId == id) c.activeInfoMessageId = BUILT_IN_ID
    }
}

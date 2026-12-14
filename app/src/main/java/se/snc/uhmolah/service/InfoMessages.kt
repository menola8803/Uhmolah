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
) {
    val builtIn: Boolean get() = file == null
}

object InfoMessages {
    const val BUILT_IN_ID = "builtin-en"

    private fun prefs(c: Context) = c.getSharedPreferences("info_messages", Context.MODE_PRIVATE)

    private fun builtIn(c: Context) = InfoMessage(BUILT_IN_ID, c.getString(R.string.info_message_builtin_name),
        c.getString(R.string.info_message_text).trim('“', '”', '"'))

    fun all(c: Context): List<InfoMessage> {
        val stored = runCatching { JSONArray(prefs(c).getString("list", "[]")) }.getOrDefault(JSONArray())
        val list = (0 until stored.length()).map { i ->
            val o = stored.getJSONObject(i)
            InfoMessage(o.getString("id"), o.getString("name"), o.getString("text"), o.optString("file").ifBlank { null })
        }
        // Det inbyggda meddelandet finns alltid; en sparad ändrad text ersätter standardtexten.
        val base = builtIn(c)
        val custom = list.firstOrNull { it.id == BUILT_IN_ID }
        return listOf(if (custom != null) base.copy(text = custom.text) else base) + list.filter { it.id != BUILT_IN_ID }
    }

    private fun saveAll(c: Context, list: List<InfoMessage>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("name", m.name).put("text", m.text).put("file", m.file ?: ""))
        }
        prefs(c).edit().putString("list", arr.toString()).apply()
    }

    var Context.activeInfoMessageId: String
        get() = prefs(this).getString("active", BUILT_IN_ID) ?: BUILT_IN_ID
        set(v) { prefs(this).edit().putString("active", v).apply() }

    fun active(c: Context): InfoMessage = all(c).let { l -> l.firstOrNull { it.id == c.activeInfoMessageId } ?: l.first() }

    fun setActive(c: Context, id: String) { c.activeInfoMessageId = id }

    /** Sparar en ändrad text (eller namn för egna meddelanden). */
    fun update(c: Context, m: InfoMessage) {
        val list = all(c).map { if (it.id == m.id) m else it }
        saveAll(c, list)
    }

    /** Återställer det inbyggda meddelandets text. */
    fun resetBuiltInText(c: Context) = saveAll(c, all(c).filter { it.id != BUILT_IN_ID })

    /** Lägger till ett eget meddelande: ljudfilen kopieras in i appen. */
    fun add(c: Context, name: String, text: String, audio: Uri): InfoMessage? {
        val ext = c.contentResolver.getType(audio)?.substringAfter('/')?.let {
            when (it) { "mpeg" -> "mp3"; "ogg", "opus" -> "ogg"; "mp4", "x-m4a", "aac" -> "m4a"; "wav", "x-wav" -> "wav"; else -> it }
        } ?: "audio"
        val dir = File(c.filesDir, "info_messages").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val f = File(dir, "$id.$ext")
        runCatching { c.contentResolver.openInputStream(audio)?.use { i -> f.outputStream().use { i.copyTo(it) } } }.getOrNull() ?: return null
        val m = InfoMessage(id, name.ifBlank { c.getString(R.string.info_message_custom_name) }, text, f.path)
        saveAll(c, all(c) + m)
        return m
    }

    fun remove(c: Context, id: String) {
        if (id == BUILT_IN_ID) return
        all(c).firstOrNull { it.id == id }?.file?.let { File(it).delete() }
        saveAll(c, all(c).filter { it.id != id })
        if (c.activeInfoMessageId == id) c.activeInfoMessageId = BUILT_IN_ID
    }
}

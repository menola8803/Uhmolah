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
 * under informationstiden. Standardmeddelandet är låst; egna meddelanden kan ändras och tas bort.
 * Alla meddelanden (ljudfil och text) läggs också i Download/Uhmolah/Default/.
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

    /** Standardmeddelandets ursprungliga text (låst; den finns alltid i Info_Default_en.txt). */
    fun originalBuiltInText(c: Context) = c.getString(R.string.info_message_text).trim('“', '”', '"')

    /** Standardmeddelandet: ljudet är låst, texten kan ändras och återställas. */
    private fun builtIn(c: Context) = InfoMessage(BUILT_IN_ID, c.getString(R.string.info_message_builtin_name),
        prefs(c).getString("builtin_text", null) ?: originalBuiltInText(c), null, "en")

    fun isBuiltInTextEdited(c: Context) = prefs(c).getString("builtin_text", null) != null

    /** Sparar en ändrad text för ett meddelande (standard eller eget). */
    fun setText(c: Context, id: String, text: String) {
        if (id == BUILT_IN_ID) {
            if (text.trim() == originalBuiltInText(c).trim()) prefs(c).edit().remove("builtin_text").apply()
            else prefs(c).edit().putString("builtin_text", text).apply()
        } else all(c).firstOrNull { it.id == id }?.let { save(c, it.copy(text = text)) }
    }

    /** Standardmeddelandet tillbaka till originaltexten. */
    fun resetBuiltInText(c: Context) { prefs(c).edit().remove("builtin_text").apply() }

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
        others.firstOrNull { it.id == m.id }?.let { old -> if (exportBase(old) != exportBase(m) || old.file != m.file) unexport(c, old) }
        saveAll(c, if (others.any { it.id == m.id }) others.map { if (it.id == m.id) m else it } else others + m)
        export(c, m)
    }

    // ---- Download/Uhmolah/Default ----

    /** Filnamn utan ändelse i Default-mappen, t.ex. Info_Svenska_sv. */
    fun exportBase(m: InfoMessage): String =
        if (m.builtIn) "Info_Default_en"
        else "Info_" + m.name.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "").replace(' ', '_').ifBlank { m.id.take(8) } + "_" + m.lang

    /** Lägger meddelandets ljudfil och text i Download/Uhmolah/Default/. */
    fun export(c: Context, m: InfoMessage) {
        val st = se.snc.uhmolah.storage.CaseStorage(c)
        val base = exportBase(m)
        if (m.builtIn) {
            st.writeDefault("$base.ogg") { o -> c.resources.openRawResource(R.raw.info_message_ogg).use { it.copyTo(o) } }
            st.writeDefault("$base.mp3") { o -> c.resources.openRawResource(R.raw.info_message_mp3).use { it.copyTo(o) } }
        } else {
            val f = File(m.file ?: return)
            if (f.exists()) st.writeDefault("$base.${f.extension}") { o -> f.inputStream().use { it.copyTo(o) } }
        }
        st.writeDefault("$base.txt") { it.write(m.text.toByteArray()) }
    }

    private fun unexport(c: Context, m: InfoMessage) {
        if (m.builtIn) return // originalfilerna tas aldrig bort
        val st = se.snc.uhmolah.storage.CaseStorage(c)
        val base = exportBase(m)
        listOf("ogg", "mp3", "m4a", "wav", "txt", m.file?.let { File(it).extension } ?: "").filter { it.isNotBlank() }.distinct()
            .forEach { st.deleteDefault("$base.$it") }
    }

    /**
     * Originalfilerna (Info_Default_en .ogg, .mp3 och .txt) ska alltid finnas i Default-mappen.
     * Saknas en fil, eller har den ändrats (annan storlek), skrivs originalet tillbaka.
     * Körs vid start, när appen visas igen, när inställningarna öppnas och innan meddelandet spelas.
     */
    fun ensureOriginals(c: Context) {
        val st = se.snc.uhmolah.storage.CaseStorage(c)
        val base = exportBase(builtIn(c))
        fun raw(id: Int) = c.resources.openRawResource(id)
        val text = originalBuiltInText(c).toByteArray()
        val files = listOf(
            Triple("$base.ogg", { c.resources.openRawResourceFd(R.raw.info_message_ogg).use { it.length } }, { o: java.io.OutputStream -> raw(R.raw.info_message_ogg).use { it.copyTo(o) }; Unit }),
            Triple("$base.mp3", { c.resources.openRawResourceFd(R.raw.info_message_mp3).use { it.length } }, { o: java.io.OutputStream -> raw(R.raw.info_message_mp3).use { it.copyTo(o) }; Unit }),
            Triple("$base.txt", { text.size.toLong() }, { o: java.io.OutputStream -> o.write(text) }),
        )
        for ((name, size, write) in files) runCatching {
            if (st.defaultSize(name) != size()) st.writeDefault(name, write)
        }
    }

    /** Originalfilerna och alla egna meddelanden i Default-mappen. */
    fun exportAll(c: Context) {
        ensureOriginals(c)
        all(c).filter { !it.builtIn }.forEach { m ->
            if (se.snc.uhmolah.storage.CaseStorage(c).findDefault("${exportBase(m)}.txt") == null) runCatching { export(c, m) }
        }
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
        all(c).firstOrNull { it.id == id }?.let { m -> unexport(c, m); m.file?.let { File(it).delete() } }
        saveAll(c, all(c).filter { it.id != id && !it.builtIn })
        if (c.activeInfoMessageId == id) c.activeInfoMessageId = BUILT_IN_ID
    }
}

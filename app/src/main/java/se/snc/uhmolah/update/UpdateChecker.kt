package se.snc.uhmolah.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Manuell uppdatering (som i Alif): söker bara när användaren trycker på knappen.
 * Hämtar senaste release från GitHub och laddar ner tillgången "Uhmolah.apk".
 * Android kontrollerar att den nya APK:n är signerad med samma nyckel (giltig till 2050).
 */
class UpdateChecker(private val context: Context) {
    /** Releasetexten visas på appens språk. */
    private val lang get() = if (se.snc.uhmolah.AppSettings(context).language == "en") "en" else "sv"


    data class Release(val version: String, val notes: String, val apkUrl: String, val sizeBytes: Long)

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val conn = URL(LATEST_URL).openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 10_000; conn.readTimeout = 10_000
        try {
            if (conn.responseCode != 200) return@withContext null
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val assets = json.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name") == APK_NAME) {
                    return@withContext Release(
                        version = json.getString("tag_name").removePrefix("v"),
                        notes = cleanNotes(json.optString("body"), lang),
                        apkUrl = a.getString("browser_download_url"),
                        sizeBytes = a.optLong("size"),
                    )
                }
            }
            null
        } finally { conn.disconnect() }
    }

    /** Versionshistorik: versionsnummer och vad som har förbättrats, nyast först. */
    suspend fun history(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val conn = URL(LIST_URL).openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 10_000; conn.readTimeout = 10_000
        try {
            if (conn.responseCode != 200) return@withContext emptyList()
            val arr = org.json.JSONArray(conn.inputStream.bufferedReader().readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { !it.optBoolean("draft") && !it.optBoolean("prerelease") }
                .map { it.getString("tag_name").removePrefix("v") to cleanNotes(it.optString("body"), lang) }
        } finally { conn.disconnect() }
    }

    fun isNewer(remote: String, installed: String): Boolean {
        fun parts(v: String) = v.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(remote); val b = parts(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Laddar ner APK:n och rapporterar förloppet (0–1). */
    suspend fun download(release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val target = File(context.cacheDir, "updates/$APK_NAME").apply { parentFile?.mkdirs() }
        val conn = URL(release.apkUrl).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.inputStream.use { input ->
            target.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L; var n: Int
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
                while (input.read(buf).also { n = it } >= 0) {
                    out.write(buf, 0, n); done += n
                    if (total > 0) onProgress(done.toFloat() / total)
                }
            }
        }
        target
    }

    /** Öppnar Androids installationsruta. Det sista trycket ("Uppdatera") gör användaren. */
    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    companion object {
        /**
         * Visar bara vad som är nytt för användaren: punktlistan ur ändringsloggen.
         * Länkar, filnamn och annan teknisk information tas bort.
         */
        /**
         * Releasetexten har svenska först och sedan rubriken "### English". Engelska väljs när appen är på
         * engelska (saknas engelsk text visas den svenska). Länkar, filnamn och git-information tas bort.
         */
        fun cleanNotes(body: String, lang: String = "sv"): String {
            val lines = body.lines()
            val split = lines.indexOfFirst { Regex("""^#+\s*English\s*$""", RegexOption.IGNORE_CASE).matches(it.trim()) }
            val part = when {
                split < 0 -> lines
                lang == "en" -> lines.drop(split + 1)
                else -> lines.take(split)
            }
            return clean(part.joinToString("\n"))
        }

        private fun clean(body: String): String = body.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .filterNot { l -> listOf("http", "github", ".apk", ".zip", "commit", "magisk").any { l.contains(it, ignoreCase = true) } }
            .joinToString("\n") { "• " + it.removePrefix("- ").removePrefix("* ") }

        const val LIST_URL = "https://api.github.com/repos/menola8803/Uhmolah/releases?per_page=20"
        const val APK_NAME = "Uhmolah.apk"
        const val LATEST_URL = "https://api.github.com/repos/menola8803/Uhmolah/releases/latest"
    }
}

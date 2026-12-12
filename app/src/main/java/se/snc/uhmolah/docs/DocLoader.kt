package se.snc.uhmolah.docs

import android.app.Activity
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipFile

/** Läser in ett hämtat dokument till sidor: PDF, Word (.docx), OpenDocument (.odt) eller bild. */
object DocLoader {
    enum class Kind { PDF, DOCX, ODT, IMAGE }

    fun displayName(context: Context, uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "dokument"

    /** Kopierar dokumentet till appens cache så att det kan läsas flera gånger. */
    suspend fun copy(context: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "docs").apply { mkdirs() }
        val f = File(dir, PlacementStore.sha1(uri.toString()))
        context.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } }
            ?: error("Kunde inte läsa dokumentet")
        f
    }

    /** Formatet känns igen på innehållet, inte på filändelsen (som i Sign). */
    fun detect(file: File): Kind? {
        val head = ByteArray(8)
        val n = FileInputStream(file).use { it.read(head) }
        if (n >= 5 && String(head, 0, 5, Charsets.ISO_8859_1) == "%PDF-") return Kind.PDF
        if (n >= 4 && head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte()) return Kind.IMAGE
        if (n >= 3 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte()) return Kind.IMAGE
        if (n >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()) {
            return runCatching {
                ZipFile(file).use { z ->
                    when {
                        z.getEntry("word/document.xml") != null -> Kind.DOCX
                        z.getEntry("content.xml") != null -> Kind.ODT
                        else -> null
                    }
                }
            }.getOrNull()
        }
        return null
    }

    suspend fun open(activity: Activity, file: File, onProgress: (Int, Int) -> Unit): Pages {
        val kind = detect(file) ?: error("Okänt format")
        return when (kind) {
            Kind.PDF -> withContext(Dispatchers.IO) { PdfPages(file) }
            Kind.IMAGE -> withContext(Dispatchers.IO) {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, o)
                ImagePages(listOf(file), listOf(o.outWidth * 0.75f to o.outHeight * 0.75f), listOf(0))
            }
            Kind.DOCX, Kind.ODT -> withContext(Dispatchers.Main) {
                DocxRenderer(activity).render(
                    file, File(activity.cacheDir, "render/${file.name}"), onProgress,
                    mode = if (kind == Kind.DOCX) "docx" else "odt",
                )
            }
        }
    }
}

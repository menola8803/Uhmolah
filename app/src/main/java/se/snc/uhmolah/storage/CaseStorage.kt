package se.snc.uhmolah.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import se.snc.uhmolah.domain.SerialNumber
import java.io.OutputStream

/**
 * Sparar ärendets filer i Download/Uhmolah/<serienummer>/ (t.ex. UHM-2026-000004) och demo i Download/Demo/.
 * Mappar från version 1.0.x (Case-<serienummer>) läses fortfarande.
 * Använder MediaStore (Android 10+), så ingen lagringsbehörighet behövs.
 */
class CaseStorage(private val context: Context) {

    fun casePath(serial: SerialNumber): String =
        "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER/${serial.caseFolderName}/"

    val demoPath: String get() = "${Environment.DIRECTORY_DOWNLOADS}/$DEMO_FOLDER/"

    /**
     * Skapar en fil i ärendemappen, eller återanvänder en befintlig fil med samma namn
     * (så att avtal och faktura skrivs över i stället för att bli kopior). Mappen skapas automatiskt.
     */
    fun createFile(serial: SerialNumber, fileName: String, mimeType: String): Uri =
        find(serial, fileName) ?: createIn(casePath(serial), fileName, mimeType)

    /** Hittar en fil i ärendemappen. */
    fun find(serial: SerialNumber, fileName: String): Uri? =
        findIn(casePath(serial), fileName) ?: findIn(legacyPath(serial), fileName)

    private fun legacyPath(serial: SerialNumber) =
        "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER/${serial.legacyFolderName}/"

    /** [modified] = senast ändrad, sekunder sedan 1970 (MediaStore DATE_MODIFIED). */
    data class CaseFile(val uri: Uri, val name: String, val mime: String, val sizeBytes: Long = 0, val modified: Long = 0)

    /** Alla filer i ärendemappen (avtal, faktura, ljud, video, bilder). */
    /** Tar bort ärendets filer (obesvarat samtal). */
    fun deleteCase(serial: SerialNumber) {
        listCaseFiles(serial).forEach { runCatching { context.contentResolver.delete(it.uri, null, null) } }
    }

    // ---- Bokningar: Download/Uhmolah/Booking/BKG-ÅÅÅÅ-NNNNNN/ ----

    fun bookingPath(id: String): String = "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER/$BOOKING_FOLDER/$id/"

    /** Skapar (eller återanvänder) en fil i bokningens mapp. [pending] = false för kameran, som skriver själv. */
    fun createBookingFile(id: String, fileName: String, mimeType: String, pending: Boolean = true): Uri =
        findIn(bookingPath(id), fileName) ?: createIn(bookingPath(id), fileName, mimeType, pending)

    fun listBookingFiles(id: String): List<CaseFile> = listIn(arrayOf(bookingPath(id)))

    fun delete(uri: Uri) { runCatching { context.contentResolver.delete(uri, null, null) } }

    private fun listIn(paths: Array<String>): List<CaseFile> {
        val proj = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED)
        val sel = "${MediaStore.MediaColumns.RELATIVE_PATH} IN (${paths.joinToString(",") { "?" }})"
        val out = mutableListOf<CaseFile>()
        context.contentResolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj, sel, paths, MediaStore.MediaColumns.DISPLAY_NAME)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1)
                out += CaseFile(android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0)),
                    name, c.getString(2) ?: mimeFor(name.substringAfterLast('.')), c.getLong(3), c.getLong(4))
            }
        }
        return out.distinctBy { it.name }
    }

    fun listCaseFiles(serial: SerialNumber): List<CaseFile> {
        val proj = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED)
        val sel = "${MediaStore.MediaColumns.RELATIVE_PATH} IN (?, ?)"
        val out = mutableListOf<CaseFile>()
        context.contentResolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj, sel,
            arrayOf(casePath(serial), legacyPath(serial)), MediaStore.MediaColumns.DISPLAY_NAME)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1)
                out += CaseFile(
                    android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0)),
                    name, c.getString(2) ?: mimeFor(name.substringAfterLast('.')), c.getLong(3), c.getLong(4),
                )
            }
        }
        return out.distinctBy { it.name }
    }

    /**
     * Inspelade filer (röst, video, skärmbilder, foton) med typ, storlek och längd, för avtalet.
     * Avtal och faktura räknas inte med.
     */
    fun mediaInfo(serial: SerialNumber): List<se.snc.uhmolah.domain.MediaFileInfo> =
        listCaseFiles(serial).mapNotNull { f ->
            val kind = se.snc.uhmolah.domain.MediaKind.of(f.name) ?: return@mapNotNull null
            val seconds = if (kind.timed) runCatching {
                android.media.MediaMetadataRetriever().use { m ->
                    m.setDataSource(context, f.uri)
                    m.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()?.div(1000)
                }
            }.getOrNull() else null
            se.snc.uhmolah.domain.MediaFileInfo(f.name, kind, f.sizeBytes, seconds)
        }

    /**
     * Kopierar hela ärendemappen till en mapp som användaren valt (t.ex. på SD-kort, i Nextcloud
     * eller en annan katalog). En undermapp med serienumrets namn skapas där. Returnerar antal filer.
     */
    fun copyCaseTo(serial: SerialNumber, tree: Uri): Int {
        val root = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, tree) ?: return 0
        val dir = root.findFile(serial.caseFolderName) ?: root.createDirectory(serial.caseFolderName) ?: return 0
        var n = 0
        for (f in listCaseFiles(serial)) {
            dir.findFile(f.name)?.delete()
            val target = dir.createFile(f.mime, f.name) ?: continue
            context.contentResolver.openInputStream(f.uri)?.use { input ->
                context.contentResolver.openOutputStream(target.uri, "wt")?.use { input.copyTo(it) }
            }
            n++
        }
        return n
    }

    fun findDemo(fileName: String): Uri? = findIn(demoPath, fileName)

    /** Download/Uhmolah/Default/: informationsmeddelandena (standard och egna) med ljudfil och text. */
    val defaultPath: String get() = "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER/$DEFAULT_FOLDER/"

    fun findDefault(fileName: String): Uri? = findIn(defaultPath, fileName)

    /** Storleken på en fil i Default-mappen, eller null om den saknas. */
    fun defaultSize(fileName: String): Long? {
        val proj = arrayOf(MediaStore.MediaColumns.SIZE)
        val sel = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        return context.contentResolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj, sel, arrayOf(fileName, defaultPath), null)
            ?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
    }

    /** Skriver (eller skriver över) en fil i Default-mappen. */
    fun writeDefault(fileName: String, block: (OutputStream) -> Unit): Uri? = runCatching {
        val uri = findDefault(fileName) ?: createIn(defaultPath, fileName, mimeFor(fileName.substringAfterLast('.')))
        write(uri, block); uri
    }.getOrNull()

    fun deleteDefault(fileName: String) {
        findDefault(fileName)?.let { runCatching { context.contentResolver.delete(it, null, null) } }
    }

    /**
     * Hittar en fil i en mapp – även en som håller på att skrivas (IS_PENDING). Annars kunde två skrivningar samtidigt
     * skapa en dubblett ("Agreement_… (1).pdf").
     */
    internal fun findIn(relativePath: String, fileName: String): Uri? {
        val proj = arrayOf(MediaStore.MediaColumns._ID)
        val args = android.os.Bundle().apply {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?")
            putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(fileName, relativePath))
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
        }
        return context.contentResolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj, args, null)
            ?.use { c -> if (c.moveToFirst()) android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0)) else null }
    }

    /** Tar bort dubbletter som "Namn (1).pdf", "Namn (2).docx" av [base] i en lista med filer. */
    fun deleteDuplicates(files: List<CaseFile>, base: String) {
        val dup = Regex("^" + Regex.escape(base) + " \\(\\d+\\)\\.(docx|pdf)$")
        files.filter { dup.matches(it.name) }.forEach { delete(it.uri) }
    }


    fun createDemoFile(fileName: String, mimeType: String): Uri = findDemo(fileName) ?: createIn(demoPath, fileName, mimeType)

    fun write(uri: Uri, block: (OutputStream) -> Unit) {
        val resolver = context.contentResolver
        resolver.openOutputStream(uri, "wt")?.use(block) ?: error("Kunde inte öppna $uri")
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }

    /** För inspelare som skriver direkt till en filbeskrivare (MediaRecorder, CameraX). */
    fun openForWrite(uri: Uri): android.os.ParcelFileDescriptor =
        context.contentResolver.openFileDescriptor(uri, "wt") ?: error("Kunde inte öppna $uri")

    /** Gör filen synlig för andra appar när den är klar. */
    fun publish(uri: Uri) {
        context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }

    internal fun createIn(relativePath: String, fileName: String, mimeType: String, pending: Boolean = true): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, if (pending) 1 else 0)
        }
        return context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Kunde inte skapa $relativePath$fileName")
    }

    companion object {
        /** Ett dokument skrivs i taget (bakgrundstrådar, notisen och skärmarna kan annars skriva samtidigt). */
        val WRITE = Any()

        const val APP_FOLDER = "Uhmolah"
        const val DEMO_FOLDER = "Demo"
        const val DEFAULT_FOLDER = "Default"
        const val BOOKING_FOLDER = "Booking"

        fun mimeFor(extension: String): String = when (extension.lowercase()) {
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "pdf" -> "application/pdf"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "mp4" -> "video/mp4"
            "m4a" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}

package se.snc.uhmolah.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import se.snc.uhmolah.domain.SerialNumber
import java.io.OutputStream

/**
 * Sparar ärendets filer i Download/Uhmolah/Case-<serienummer>/ och demo i Download/Demo/.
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
    fun find(serial: SerialNumber, fileName: String): Uri? = findIn(casePath(serial), fileName)

    fun findDemo(fileName: String): Uri? = findIn(demoPath, fileName)

    private fun findIn(relativePath: String, fileName: String): Uri? {
        val proj = arrayOf(MediaStore.MediaColumns._ID)
        val sel = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        return context.contentResolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj, sel, arrayOf(fileName, relativePath), null)
            ?.use { c -> if (c.moveToFirst()) android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0)) else null }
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

    private fun createIn(relativePath: String, fileName: String, mimeType: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Kunde inte skapa $relativePath$fileName")
    }

    companion object {
        const val APP_FOLDER = "Uhmolah"
        const val DEMO_FOLDER = "Demo"

        fun mimeFor(extension: String): String = when (extension.lowercase()) {
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "pdf" -> "application/pdf"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "mp4" -> "video/mp4"
            "m4a" -> "audio/mp4"
            else -> "application/octet-stream"
        }
    }
}

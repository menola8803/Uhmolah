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

    /** Skapar en ny fil i ärendemappen. Mappen skapas automatiskt med den första filen. */
    fun createFile(serial: SerialNumber, fileName: String, mimeType: String): Uri =
        createIn(casePath(serial), fileName, mimeType)

    fun createDemoFile(fileName: String, mimeType: String): Uri = createIn(demoPath, fileName, mimeType)

    fun write(uri: Uri, block: (OutputStream) -> Unit) {
        val resolver = context.contentResolver
        resolver.openOutputStream(uri)?.use(block) ?: error("Kunde inte öppna $uri")
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }

    /** För inspelare som skriver direkt till en filbeskrivare (MediaRecorder, CameraX). */
    fun openForWrite(uri: Uri): android.os.ParcelFileDescriptor =
        context.contentResolver.openFileDescriptor(uri, "w") ?: error("Kunde inte öppna $uri")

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

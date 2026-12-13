package se.snc.uhmolah.contract

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.ByteArrayOutputStream
import java.io.File

/** Inställningar för signaturerna och sigillet (Inställningar › Signatur och sigill). Ett dokument får en signatur och ett sigill. */
data class SignatureSealSettings(
    val strokeWidthPx: Float = 2f,
    val inkColor: Int = INK_BLUE,
    val sealSizePx: Int = 96,
    val sealOpacity: Float = 0.5f,
    val sealRotationDeg: Float = -8f,
    val sealOverSignature: Boolean = true,
)

class SignatureSealRepository(private val context: Context) {
    companion object { const val SLOTS = 3 }

    private val prefs = context.getSharedPreferences("signature_seal", Context.MODE_PRIVATE)
    private val sealFile get() = File(context.filesDir, "seal_source.png")

    // ---- Tre signaturer: plats 1–3, en av dem är vald och används i dokumenten ----

    /** Vald signatur (1–3), väljs under Inställningar › Signatur och sigill. */
    var activeSlot: Int
        get() = prefs.getInt("activeSlot", 1).coerceIn(1, SLOTS)
        set(v) = prefs.edit().putInt("activeSlot", v.coerceIn(1, SLOTS)).apply()

    fun signatureFile(slot: Int) = File(context.filesDir, "signature_$slot.png")

    /** Dragen i en sparad signatur, så att den kan öppnas och ändras igen (som i Sign). */
    fun strokesFile(slot: Int) = File(context.filesDir, "signature_$slot.json")

    /** Dragen i den valda signaturen. */
    val strokesFile get() = strokesFile(activeSlot)

    fun hasSignature(slot: Int) = signatureFile(slot).exists()

    fun signatureBitmap(slot: Int): Bitmap? = signatureFile(slot).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Den valda signaturen (den som läggs på dokumenten). */
    fun signatureBitmap(): Bitmap? = signatureBitmap(activeSlot)

    fun deleteSignature(slot: Int = activeSlot) { signatureFile(slot).delete(); strokesFile(slot).delete() }

    init {
        // Version 1.0.x hade en enda signatur: flytta den till plats 1.
        val old = File(context.filesDir, "signature.png")
        if (old.exists() && !signatureFile(1).exists()) {
            old.renameTo(signatureFile(1))
            File(context.filesDir, "signature.json").takeIf { it.exists() }?.renameTo(strokesFile(1))
        }
    }

    fun load() = SignatureSealSettings(
        strokeWidthPx = prefs.getFloat("stroke", 2f),
        inkColor = prefs.getInt("ink", INK_BLUE),
        sealSizePx = prefs.getInt("sealSize", 96),
        sealOpacity = prefs.getFloat("sealOpacity", 0.5f),
        sealRotationDeg = prefs.getFloat("sealRotation", -8f),
        sealOverSignature = prefs.getBoolean("sealOver", true),
    )

    fun save(s: SignatureSealSettings) = prefs.edit()
        .putFloat("stroke", s.strokeWidthPx).putInt("ink", s.inkColor)
        .putInt("sealSize", s.sealSizePx).putFloat("sealOpacity", s.sealOpacity)
        .putFloat("sealRotation", s.sealRotationDeg).putBoolean("sealOver", s.sealOverSignature)
        .apply()

    /** Sparar en ritad signatur (bitmap med genomskinlig bakgrund) på plats [slot]. */
    fun saveSignature(bitmap: Bitmap, slot: Int = activeSlot) =
        signatureFile(slot).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    /** Sparar ett uppladdat sigill (PNG med transparens, som i Sign). Ersätter det tidigare. */
    fun saveSealSource(png: ByteArray) = sealFile.writeBytes(png)

    fun signatureImage(): DocxWriter.Image? =
        signatureFile(activeSlot).takeIf { it.exists() }?.let { f ->
            val bmp = BitmapFactory.decodeFile(f.path) ?: return null
            DocxWriter.Image(f.readBytes(), 200, (200f * bmp.height / bmp.width).toInt().coerceAtLeast(1))
        }

    /** Sigillet färdigt för dokumentet: storlek, rotation och genomskinlighet är inbakade i PNG:en. */
    fun sealImage(settings: SignatureSealSettings = load()): DocxWriter.Image {
        val source = sealFile.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } ?: SealRenderer.defaultSeal(512)
        val png = SealRenderer.render(source, settings.sealSizePx * 2, settings.sealOpacity, settings.sealRotationDeg)
        return DocxWriter.Image(png, settings.sealSizePx, settings.sealSizePx)
    }
}

object SealRenderer {
    fun render(source: Bitmap, sizePx: Int, opacity: Float, rotationDeg: Float): ByteArray {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = (opacity.coerceIn(0f, 1f) * 255).toInt() }
        c.save()
        c.rotate(rotationDeg, sizePx / 2f, sizePx / 2f)
        c.drawBitmap(source, null, RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), paint)
        c.restore()
        return ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    /** Standardsigill om inget har laddats upp: dubbel ring med företagsnamnet runt om och SNC i mitten. */
    fun defaultSeal(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val gold = Color.rgb(0x85, 0x59, 0x0C)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = gold; strokeWidth = size * 0.02f }
        val cx = size / 2f
        c.drawCircle(cx, cx, size * 0.47f, stroke)
        c.drawCircle(cx, cx, size * 0.27f, stroke.apply { strokeWidth = size * 0.012f })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; textSize = size * 0.085f; isFakeBoldText = true; letterSpacing = 0.08f }
        val arc = Path().apply { addCircle(cx, cx, size * 0.36f, Path.Direction.CW) }
        c.drawTextOnPath("SCANDINAVIAN NEXUM CONSULTING AB ·", arc, 0f, 0f, text)
        val center = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; textSize = size * 0.16f; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
        c.drawText("SNC", cx, cx + size * 0.055f, center)
        return bmp
    }
}

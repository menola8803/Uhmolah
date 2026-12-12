package se.snc.uhmolah.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/**
 * Den flytande widgetens utseende.
 *  Redo:      guldfärgad knapp med en röd inspelningspunkt (dubbeltryck = start).
 *  Spelar in: röd knapp med en vit stoppruta och tiden (ett tryck = stoppa och slutför).
 */
class WidgetBubbleView(context: Context) : View(context) {

    var recording = false
        set(v) { field = v; contentDescription = if (v) "Stoppa och slutför" else "Dubbeltryck för att starta inspelning"; invalidate() }

    /** Visad tid, t.ex. "02:15". */
    var elapsed = ""
        set(v) { field = v; invalidate() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }

    init { recording = false }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2; val cy = h / 2; val r = minOf(w, h) / 2 - 3f
        // Skugga och bakgrund
        fill.color = Color.argb(70, 0, 0, 0)
        canvas.drawCircle(cx, cy + 3f, r, fill)
        fill.color = if (recording) RED else GOLD
        canvas.drawCircle(cx, cy, r, fill)
        ring.color = if (recording) Color.argb(160, 255, 255, 255) else DARK
        ring.strokeWidth = r * 0.07f
        canvas.drawCircle(cx, cy, r * 0.86f, ring)

        if (recording) {
            // Stoppruta och tid
            icon.color = Color.WHITE
            val s = r * 0.42f
            val top = cy - s * 0.85f
            canvas.drawRoundRect(RectF(cx - s / 2, top, cx + s / 2, top + s), s * 0.18f, s * 0.18f, icon)
            text.textSize = r * 0.34f
            canvas.drawText(elapsed, cx, cy + r * 0.55f, text)
        } else {
            // Inspelningspunkt
            icon.color = RED
            canvas.drawCircle(cx, cy, r * 0.36f, icon)
        }
    }

    companion object {
        val GOLD = Color.rgb(0xE8, 0xB0, 0x4A)
        val RED = Color.rgb(0xC8, 0x40, 0x1F)
        val DARK = Color.rgb(0x1A, 0x14, 0x08)
    }
}

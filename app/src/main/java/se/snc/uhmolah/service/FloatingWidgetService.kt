package se.snc.uhmolah.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.ServiceCompat
import se.snc.uhmolah.R
import se.snc.uhmolah.domain.Source

/**
 * Flytande widget ovanpå andra appar.
 *  Dubbeltryck = starta inspelning från vald källa (mikrofon, media, samtal, appsamtal, video).
 *  Enkeltryck  = stoppa och slutför dokumentet.
 *  Dra         = flytta widgeten.
 */
class FloatingWidgetService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var bubble: TextView
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        ServiceCompat.startForeground(
            this, Notifications.ID_WIDGET,
            Notifications.base(this, Notifications.CHANNEL_RECORDING)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.widget_hint))
                .setOngoing(true).build(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )

        wm = getSystemService(WindowManager::class.java)
        val size = (64 * resources.displayMetrics.density).toInt()
        bubble = TextView(this).apply {
            text = "2×"
            setTextColor(Color.rgb(0x1A, 0x14, 0x08))
            textSize = 14f
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.widget_hint)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GOLD) }
        }
        params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 24; y = 400 }

        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!RecordingSession.isRecording) RecorderService.start(this@FloatingWidgetService, selectedSource(this@FloatingWidgetService))
                refresh(true); return true
            }
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (RecordingSession.isRecording) { RecorderService.stop(this@FloatingWidgetService); refresh(false) }
                return true
            }
            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                params.x += dx.toInt(); params.y -= dy.toInt()
                wm.updateViewLayout(bubble, params); return true
            }
        })
        bubble.setOnTouchListener { _, ev -> detector.onTouchEvent(ev) }
        wm.addView(bubble, params)
        refresh(RecordingSession.isRecording)
    }

    private fun refresh(recording: Boolean) {
        (bubble.background as GradientDrawable).setColor(if (recording) RED else GOLD)
        bubble.setTextColor(if (recording) Color.WHITE else Color.rgb(0x1A, 0x14, 0x08))
        bubble.text = if (recording) "■" else "2×"
    }

    override fun onDestroy() {
        runCatching { wm.removeView(bubble) }
        super.onDestroy()
    }

    companion object {
        private val GOLD = Color.rgb(0xE8, 0xB0, 0x4A)
        private val RED = Color.rgb(0xC8, 0x40, 0x1F)

        fun selectedSource(context: Context): Source =
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getString("source", Source.MICROPHONE.name)!!.let { Source.valueOf(it) }
    }
}

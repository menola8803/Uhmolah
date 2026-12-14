package se.snc.uhmolah.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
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
    private lateinit var bubble: WidgetBubbleView
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(RecordingSession.isRecording); ticker.postDelayed(this, 1000) }
    }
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
        bubble = WidgetBubbleView(this)
        params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            // Senast sparade läge, så att widgeten ligger där man flyttade den.
            val pos = getSharedPreferences(POS_PREFS, Context.MODE_PRIVATE)
            x = pos.getInt("x", 24).coerceIn(0, resources.displayMetrics.widthPixels - size)
            y = pos.getInt("y", 400).coerceIn(0, resources.displayMetrics.heightPixels - size)
        }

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
        bubble.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_UP || ev.action == MotionEvent.ACTION_CANCEL)
                getSharedPreferences(POS_PREFS, Context.MODE_PRIVATE).edit().putInt("x", params.x).putInt("y", params.y).apply()
            detector.onTouchEvent(ev)
        }
        wm.addView(bubble, params)
        refresh(RecordingSession.isRecording)
        ticker.post(tick)
    }

    /** Visar rätt ikon även när inspelningen startas eller stoppas inifrån appen. */
    private fun refresh(recording: Boolean) {
        bubble.visibility = if (AppVisibility.inForeground) android.view.View.GONE else android.view.View.VISIBLE
        bubble.recording = recording
        bubble.elapsed = RecordingSession.current.value?.let {
            val sec = java.time.Duration.between(it.start, java.time.LocalDateTime.now()).seconds.coerceAtLeast(0)
            "%02d:%02d".format(sec / 60, sec % 60)
        } ?: ""
    }

    override fun onDestroy() {
        ticker.removeCallbacks(tick)
        runCatching { wm.removeView(bubble) }
        super.onDestroy()
    }

    companion object {
        private const val POS_PREFS = "widget_position"

        fun selectedSource(context: Context): Source =
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getString("source", Source.MICROPHONE.name)!!.let { Source.valueOf(it) }
    }
}

/** Om Uhmolah syns på skärmen. Då döljs den flytande widgeten så att den inte täcker appens knappar. */
object AppVisibility {
    @Volatile var inForeground = false
}

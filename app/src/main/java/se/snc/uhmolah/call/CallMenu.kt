package se.snc.uhmolah.call

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ServiceCompat
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.domain.Source
import se.snc.uhmolah.service.InfoMessagePlayer
import se.snc.uhmolah.service.Notifications
import se.snc.uhmolah.service.RecorderService
import se.snc.uhmolah.service.RecordingSession

/**
 * Samtalsmenyn: en liten panel ovanpå telefonappen när ett samtal ringer eller rings upp.
 *  ● Starta timer   ▶ Informationsmeddelande   ■ Stoppa   – (gör panelen liten)
 * Visas bara med behörigheten Visa över andra appar och när Fråga vid samtal är på (Inställningar › Media).
 * Försvinner när samtalet är slut. Panelen kan dras dit man vill.
 */
object CallMenu {
    private var view: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var number: String? = null
    private var name: String? = null
    private var source: Source = Source.PHONE_CALL
    private var ringing = false
    private var small = false
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { view?.let { refresh(it.context) }; handler.postDelayed(this, 1000) }
    }

    fun canShow(c: Context) = AndroidSettings.canDrawOverlays(c) && AppSettings(c).askOnCalls

    /** Visar (eller uppdaterar) menyn. [ringingIncoming] = det ringer och samtalet är inte besvarat. */
    fun show(context: Context, phone: String?, ringingIncoming: Boolean, callSource: Source = Source.PHONE_CALL, contactName: String? = null) {
        val c = context.applicationContext
        if (!canShow(c)) return
        source = callSource
        if (!phone.isNullOrBlank()) number = phone
        if (!contactName.isNullOrBlank()) name = contactName
        ringing = ringingIncoming
        handler.post {
            if (view == null) runCatching { add(c) }
            refresh(c)
            // Håller appen vid liv under samtalet (panelen syns redan, så tjänsten får starta).
            runCatching { c.startForegroundService(Intent(c, CallMenuService::class.java)) }
        }
    }

    fun hide(context: Context) {
        val c = context.applicationContext
        handler.post {
            handler.removeCallbacks(tick)
            view?.let { v -> runCatching { c.getSystemService(WindowManager::class.java).removeView(v) } }
            view = null; params = null; number = null; name = null; source = Source.PHONE_CALL; ringing = false; small = false
            c.stopService(Intent(c, CallMenuService::class.java))
        }
    }

    private fun dp(c: Context, v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), c.resources.displayMetrics).toInt()

    private const val PREFS = "call_menu"
    private const val KEY_Y = "y"

    private val GOLD = Color.rgb(0xE8, 0xB0, 0x4A)
    private val SURFACE = Color.rgb(0x16, 0x22, 0x24)
    private val INK = Color.rgb(0xE9, 0xEE, 0xEE)
    private val MUTE = Color.rgb(0x8F, 0xA1, 0xA2)

    private fun goldButton(c: Context, text: String, onClick: () -> Unit) = TextView(c).apply {
        this.text = text; setTextColor(GOLD); typeface = Typeface.DEFAULT_BOLD
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); gravity = Gravity.CENTER
        setPadding(dp(c, 10), dp(c, 10), dp(c, 10), dp(c, 10))
        background = GradientDrawable().apply {
            cornerRadius = dp(c, 16).toFloat(); setColor(SURFACE); setStroke(dp(c, 1) * 3 / 2, Color.argb(180, 0xE8, 0xB0, 0x4A))
        }
        setOnClickListener { onClick() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun add(c: Context) {
        val wm = c.getSystemService(WindowManager::class.java)
        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 12))
            background = GradientDrawable().apply {
                cornerRadius = dp(c, 20).toFloat(); setColor(Color.argb(240, 0x0F, 0x17, 0x19)); setStroke(dp(c, 1), Color.argb(160, 0xE8, 0xB0, 0x4A))
            }
            elevation = dp(c, 8).toFloat()
        }
        val title = TextView(c).apply { tag = "title"; setTextColor(INK); typeface = Typeface.DEFAULT_BOLD; setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f) }
        val sub = TextView(c).apply { tag = "sub"; setTextColor(MUTE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f) }
        val head = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; addView(title); addView(sub) }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(goldButton(c, "–") { small = !small; refresh(c) }.apply { tag = "min" }, LinearLayout.LayoutParams(dp(c, 44), dp(c, 40)))
        }
        root.addView(head)
        val row = LinearLayout(c).apply { tag = "row"; orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(c, 8), 0, 0) }
        fun lp() = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(c, 6) }
        row.addView(goldButton(c, c.getString(R.string.call_menu_start)) { CallMenuActionActivity.launch(c, CallMenuActionActivity.START, number, ringing, source, name) }.apply { tag = "start" }, lp())
        row.addView(goldButton(c, c.getString(R.string.call_menu_info)) { CallMenuActionActivity.launch(c, CallMenuActionActivity.INFO, number, ringing, source, name) }.apply { tag = "info" }, lp())
        row.addView(goldButton(c, c.getString(R.string.call_menu_stop)) { RecorderService.stop(c); handler.postDelayed({ refresh(c) }, 300) }.apply { tag = "stop" }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(row)

        // Centrerad med lika marginal på båda sidor (12 dp).
        val panelWidth = c.resources.displayMetrics.widthPixels - dp(c, 24)
        val p = WindowManager.LayoutParams(
            panelWidth, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // Senast sparade läge (där man drog panelen), annars en bit ner från toppen.
            x = 0; y = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_Y, (c.resources.displayMetrics.heightPixels * 0.16f).toInt())
                .coerceIn(0, c.resources.displayMetrics.heightPixels - dp(c, 160))
        }
        // Dra i panelen för att flytta den uppåt eller nedåt.
        var startY = 0; var touchY = 0f
        head.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { startY = p.y; touchY = ev.rawY; true }
                MotionEvent.ACTION_MOVE -> { p.y = (startY + (ev.rawY - touchY)).toInt().coerceAtLeast(0); runCatching { wm.updateViewLayout(root, p) }; true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    // Läget sparas och används nästa gång menyn visas.
                    c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_Y, p.y).apply(); false
                }
                else -> false
            }
        }
        wm.addView(root, p)
        view = root; params = p
        handler.removeCallbacks(tick); handler.post(tick)
    }

    private fun refresh(c: Context) {
        val v = view ?: return
        val r = RecordingSession.current.value
        val recording = r != null
        (v.findViewWithTag<TextView>("title")).text = c.getString(R.string.call_menu_title, (if (source == Source.APP_CALL) "WhatsApp · " else "") + (name ?: number ?: c.getString(R.string.call_unknown_number)))
        (v.findViewWithTag<TextView>("sub")).text = when {
            r == null -> c.getString(if (ringing) R.string.call_menu_ready_incoming else R.string.call_menu_ready)
            r.waitingForAnswer -> c.getString(R.string.call_menu_waiting, r.serial.toString())
            else -> {
                val sec = java.time.Duration.between(r.start, java.time.LocalDateTime.now()).seconds.coerceAtLeast(0)
                c.getString(R.string.call_menu_running, r.serial.toString(), "%02d:%02d".format(sec / 60, sec % 60))
            }
        }
        v.findViewWithTag<View>("row").visibility = if (small) View.GONE else View.VISIBLE
        v.findViewWithTag<TextView>("min").text = if (small) "+" else "–"
        v.findViewWithTag<View>("start").visibility = if (recording) View.GONE else View.VISIBLE
        v.findViewWithTag<View>("stop").visibility = if (recording) View.VISIBLE else View.GONE
        v.findViewWithTag<TextView>("info").text = c.getString(if (InfoMessagePlayer.playing.value) R.string.call_menu_info_stop else R.string.call_menu_info)
    }
}

/** Håller processen igång medan samtalsmenyn visas. */
class CallMenuService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        runCatching {
            ServiceCompat.startForeground(
                this, Notifications.ID_CALL_MENU,
                Notifications.base(this, Notifications.CHANNEL_CALLS)
                    .setContentTitle(getString(R.string.app_name))
                    .setContentText(getString(R.string.call_menu_notif))
                    .setSilent(true).setOngoing(true).build(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        }.onFailure { stopSelf() }
    }
}

/**
 * Osynlig aktivitet som utför knapparna i samtalsmenyn och stänger sig direkt.
 * Inspelningen måste startas från något som syns på skärmen för att få använda mikrofonen.
 */
class CallMenuActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val phone = intent.getStringExtra(EXTRA_PHONE)
        val ringing = intent.getBooleanExtra(EXTRA_RINGING, false)
        val src = Source.valueOf(intent.getStringExtra(EXTRA_SOURCE) ?: Source.PHONE_CALL.name)
        val name = intent.getStringExtra(EXTRA_NAME)
        val notif = getSystemService(android.app.NotificationManager::class.java)
        when (intent.getStringExtra(EXTRA_WHAT)) {
            START -> if (!RecordingSession.isRecording) {
                notif.cancel(Notifications.ID_CALL)
                startForegroundService(
                    if (ringing) RecorderService.armIntent(this, src, phone, name)
                    else RecorderService.startIntent(this, src, phone, name),
                )
            }
            INFO -> {
                // Startar timern också, om den inte redan går (meddelandet hör till informationstiden).
                if (!RecordingSession.isRecording) {
                    notif.cancel(Notifications.ID_CALL)
                    if (ringing) {
                        // Inte besvarat än: timern förbereds; meddelandet spelas när samtalet besvaras om Spela automatiskt är på.
                        startForegroundService(RecorderService.armIntent(this, src, phone, name))
                    } else {
                        startForegroundService(RecorderService.startIntent(this, src, phone, name))
                        Handler(Looper.getMainLooper()).postDelayed({ InfoMessagePlayer.play(applicationContext) }, 400)
                    }
                } else InfoMessagePlayer.toggle(this)
            }
        }
        finish()
        overridePendingTransition(0, 0)
    }

    companion object {
        const val START = "start"
        const val INFO = "info"
        private const val EXTRA_WHAT = "what"
        private const val EXTRA_PHONE = "phone"
        private const val EXTRA_RINGING = "ringing"
        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_NAME = "name"

        fun launch(c: Context, what: String, phone: String?, ringing: Boolean, source: Source, name: String?) {
            c.startActivity(
                Intent(c, CallMenuActionActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NO_HISTORY)
                    .putExtra(EXTRA_WHAT, what).putExtra(EXTRA_PHONE, phone).putExtra(EXTRA_RINGING, ringing)
                    .putExtra(EXTRA_SOURCE, source.name).putExtra(EXTRA_NAME, name),
            )
        }
    }
}

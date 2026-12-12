package se.snc.uhmolah.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import se.snc.uhmolah.MainActivity
import se.snc.uhmolah.R
import se.snc.uhmolah.contract.DocumentExporter
import se.snc.uhmolah.contract.ExportFormat
import se.snc.uhmolah.domain.CaseRecord
import se.snc.uhmolah.domain.FileKind
import se.snc.uhmolah.domain.Source
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.storage.SerialStore
import java.time.LocalDateTime

/**
 * Förgrundstjänst som spelar in och slutför ärendet.
 *  - START: tar nästa serienummer, skapar Download/Uhmolah/Case-<snr>/ och startar inspelningen.
 *  - STOP: stoppar, räknar ut tid och pris och skriver avtalet (.docx) i mappen.
 *  - SCREENSHOT: tar en skärmbild (…-S01.png) efter att användaren godkänt skärminspelning.
 */
class RecorderService : LifecycleService() {

    private lateinit var storage: CaseStorage
    private var recorder: MediaRecorder? = null
    private var recorderFd: ParcelFileDescriptor? = null
    private var recorderUri: Uri? = null
    private var video: VideoRecorder? = null
    private var fgsTypes = 0

    override fun onCreate() {
        super.onCreate()
        storage = CaseStorage(this)
        Notifications.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> start(
                Source.valueOf(intent.getStringExtra(EXTRA_SOURCE) ?: Source.MICROPHONE.name),
                intent.getStringExtra(EXTRA_PHONE),
            )
            ACTION_STOP -> stopAndFinish()
            ACTION_SCREENSHOT -> {
                @Suppress("DEPRECATION")
                val data: Intent? = intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                val code = intent.getIntExtra(EXTRA_PROJECTION_CODE, 0)
                if (data != null) takeScreenshot(code, data)
            }
        }
        return START_NOT_STICKY
    }

    private fun start(source: Source, phone: String?) {
        if (RecordingSession.isRecording) return
        val serial = SerialStore(this).takeNext()
        val record = CaseRecord(serial = serial, source = source, start = LocalDateTime.now(), phoneNumber = phone)
        RecordingSession.start(record)

        val usesCamera = source == Source.DUAL_VIDEO
        goForeground(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                (if (usesCamera) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0),
            getString(R.string.notif_recording, serial.toString()),
        )

        if (usesCamera) {
            video = VideoRecorder(this, this, storage, serial).also { it.start() }
        } else {
            startAudio(record)
        }
    }

    private fun startAudio(record: CaseRecord) {
        val serial = record.serial
        val name = "${serial.fileId(FileKind.VOICE, 1)}.${FileKind.VOICE.extension}"
        val uri = storage.createFile(serial, name, CaseStorage.mimeFor("m4a"))
        val fd = storage.openForWrite(uri)
        // Obs: Android släpper inte samtalsljud från telefon- eller VoIP-appar (WhatsApp, Zoom, Teams)
        // till andra appar. Vi spelar därför in via mikrofonen; med högtalaren på hörs båda parter.
        val rec = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()).apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(fd.fileDescriptor)
            prepare()
            start()
        }
        recorder = rec; recorderFd = fd; recorderUri = uri
        RecordingSession.update { it.copy(files = it.files + name) }
    }

    private fun stopAndFinish() {
        val current = RecordingSession.current.value ?: run { stopSelf(); return }
        runCatching { recorder?.stop() }
        recorder?.release(); recorder = null
        recorderFd?.close(); recorderFd = null
        recorderUri?.let(storage::publish); recorderUri = null
        val videoFiles = video?.stop().orEmpty(); video = null

        val finished = current.copy(stop = LocalDateTime.now(), files = current.files + videoFiles)
        runCatching { DocumentExporter(this).export(finished, ExportFormat.DOCX, finished = true) }
        RecordingSession.finish(finished)

        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_SHOW_FINISHED),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val nm = getSystemService(android.app.NotificationManager::class.java)
        nm.notify(
            Notifications.ID_FINISHED,
            Notifications.base(this, Notifications.CHANNEL_RECORDING)
                .setContentTitle(getString(R.string.notif_finished_title))
                .setContentText(getString(R.string.notif_finished_text, finished.serial.toString()))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun takeScreenshot(resultCode: Int, data: Intent) {
        val record = RecordingSession.current.value ?: return
        // Android 14+: förgrundstypen mediaProjection måste vara aktiv innan projektionen hämtas.
        goForeground(fgsTypes or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION, getString(R.string.notif_recording, record.serial.toString()))
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val projection: MediaProjection = mpm.getMediaProjection(resultCode, data) ?: return
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels; val h = metrics.heightPixels
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        val handler = Handler(Looper.getMainLooper())
        projection.registerCallback(object : MediaProjection.Callback() {}, handler)
        val display = projection.createVirtualDisplay(
            "uhmolah-shot", w, h, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, handler,
        )
        reader.setOnImageAvailableListener({ r ->
            val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            val plane = image.planes[0]
            val rowPadding = plane.rowStride - plane.pixelStride * w
            val bmp = Bitmap.createBitmap(w + rowPadding / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(plane.buffer)
            image.close(); r.setOnImageAvailableListener(null, null)
            display?.release(); projection.stop()
            val shot = Bitmap.createBitmap(bmp, 0, 0, w, h)
            val name = "${record.serial.fileId(FileKind.SCREENSHOT, 1)}.png"
            val uri = storage.createFile(record.serial, name, "image/png")
            storage.write(uri) { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
            RecordingSession.update { it.copy(files = it.files + name) }
        }, handler)
    }

    private fun goForeground(types: Int, text: String) {
        fgsTypes = types
        val stop = PendingIntent.getService(this, 1, stopIntent(this), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notifications.base(this, Notifications.CHANNEL_RECORDING)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .addAction(0, getString(R.string.stop_and_finish), stop)
            .build()
        ServiceCompat.startForeground(this, Notifications.ID_RECORDING, notification, types)
    }

    override fun onDestroy() {
        recorder?.release(); recorderFd?.close()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "se.snc.uhmolah.START"
        const val ACTION_STOP = "se.snc.uhmolah.STOP"
        const val ACTION_SCREENSHOT = "se.snc.uhmolah.SCREENSHOT"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_PHONE = "phone"
        const val EXTRA_PROJECTION_CODE = "code"
        const val EXTRA_PROJECTION_DATA = "data"

        fun startIntent(context: Context, source: Source, phone: String? = null) =
            Intent(context, RecorderService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_SOURCE, source.name).putExtra(EXTRA_PHONE, phone)

        fun stopIntent(context: Context) = Intent(context, RecorderService::class.java).setAction(ACTION_STOP)

        fun start(context: Context, source: Source, phone: String? = null) =
            ContextCompat.startForegroundService(context, startIntent(context, source, phone))

        fun stop(context: Context) = context.startService(stopIntent(context))
    }
}

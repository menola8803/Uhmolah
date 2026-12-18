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
import se.snc.uhmolah.storage.CaseArchive
import se.snc.uhmolah.storage.CaseStorage
import se.snc.uhmolah.storage.SerialStore
import java.time.LocalDateTime

/**
 * Förgrundstjänst som spelar in och slutför ärendet.
 *  - START: tar nästa serienummer, skapar Download/Uhmolah/<serienummer>/ och startar inspelningen.
 *  - STOP: stoppar, räknar ut tid och pris och skriver avtalet (.docx) i mappen.
 *  - SCREENSHOT: tar en skärmbild (…-S01.png) efter att användaren godkänt skärminspelning.
 */
class RecorderService : LifecycleService() {

    private lateinit var storage: CaseStorage
    private var recorder: MediaRecorder? = null
    private var recorderFd: ParcelFileDescriptor? = null
    private var recorderUri: Uri? = null
    private var video: VideoRecorder? = null
    private var mixed: MixedAudioRecorder? = null
    private var fgsTypes = 0

    /** Informationstiden: inspelningen startar först när den har gått (Inställningar › Debitering, 0–60 s). */
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Åtgärder som väntar på att samtalet besvaras (startat medan det ringde). */
    private val pending = mutableListOf<() -> Unit>()

    /** Startar [action] när informationstiden har gått, eller när samtalet besvaras om det fortfarande ringer. */
    private fun schedule(record: CaseRecord, action: () -> Unit) {
        val now = RecordingSession.current.value ?: record
        if (now.waitingForAnswer) pending += action else afterInfo(now, action)
    }

    /** Samtalet besvarades: timern och informationstiden startar nu, sedan inspelningen. */
    private fun answered() {
        val r = RecordingSession.current.value ?: return
        if (!r.waitingForAnswer) return
        RecordingSession.update { it.copy(start = LocalDateTime.now(), waitingForAnswer = false) }
        val updated = RecordingSession.current.value ?: return
        goForeground(fgsTypes, if (updated.infoSeconds > 0) getString(R.string.notif_info_period, updated.infoSeconds)
            else getString(R.string.notif_recording, updated.serial.toString()))
        val actions = pending.toList(); pending.clear()
        actions.forEach { afterInfo(updated, it) }
        autoInfoMessage(updated)
    }

    // ---- Utgående samtal: vänta på svar ----

    private var preciseWatcher: se.snc.uhmolah.call.PreciseCallWatcher? = null

    private fun canWatchPrecise() =
        checkSelfPermission("android.permission.READ_PRECISE_PHONE_STATE") == android.content.pm.PackageManager.PERMISSION_GRANTED

    /**
     * Telefon: exakt samtalsläge (systemapp). "Pågår" (ACTIVE) = besvarat. Kommer inget besked inom 3 s
     * startar timern direkt, som förut, så att inget samtal går förlorat.
     * WhatsApp: notisen visar "ringer upp" tills motparten svarar (WhatsAppCallListener). Har den inte visat
     * det inom 3 s startar timern direkt.
     */
    @Suppress("DEPRECATION")
    private fun watchOutgoingAnswer(source: Source) {
        var heard = false
        if (source == Source.PHONE_CALL) runCatching {
            val tm = getSystemService(android.telephony.TelephonyManager::class.java)
            val w = se.snc.uhmolah.call.PreciseCallWatcher(mainExecutor) { state ->
                heard = true
                if (state == se.snc.uhmolah.call.PreciseCallWatcher.STATE_ACTIVE) { answered(); stopPreciseWatch() }
            }
            tm.listen(w, se.snc.uhmolah.call.PreciseCallWatcher.LISTEN_PRECISE_CALL_STATE)
            preciseWatcher = w
        }
        handler.postDelayed({
            val r = RecordingSession.current.value ?: return@postDelayed
            if (!r.waitingForAnswer) return@postDelayed
            val noSignal = if (source == Source.PHONE_CALL) !heard else !se.snc.uhmolah.call.CallInfo.whatsAppRingingSeen
            if (noSignal) { stopPreciseWatch(); answered() }
        }, 3000)
    }

    @Suppress("DEPRECATION")
    private fun stopPreciseWatch() {
        preciseWatcher?.let { w -> runCatching { getSystemService(android.telephony.TelephonyManager::class.java).listen(w, 0) } }
        preciseWatcher = null
    }

    /** Informationsmeddelandet automatiskt vid telefon- och WhatsApp-samtal (Inställningar › Debitering). */
    private fun autoInfoMessage(r: CaseRecord) {
        if ((r.source == Source.PHONE_CALL || r.source == Source.APP_CALL) && !r.waitingForAnswer &&
            se.snc.uhmolah.AppSettings(this).infoMessageAuto) InfoMessagePlayer.play(this)
    }

    /** Samtalet besvarades inte: inget ärende, inga filer, inga dokument. */
    private fun cancelUnanswered() {
        stopPreciseWatch()
        val r = RecordingSession.current.value ?: run { stopSelf(); return }
        if (!r.waitingForAnswer) return
        handler.removeCallbacksAndMessages(null)
        InfoMessagePlayer.stop(this)
        pending.clear()
        runCatching { mixed?.stop() }; mixed = null
        screen = null; runCatching { screenFd?.close() }; screenFd = null; screenUri = null
        runCatching { storage.deleteCase(r.serial) }
        RecordingSession.clear()
        getSystemService(android.app.NotificationManager::class.java).cancel(Notifications.ID_RECORDING)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Kör [action] när informationstiden för [record] har gått (direkt om den redan har gått). */
    private fun afterInfo(record: CaseRecord, action: () -> Unit) {
        val startsAt = record.start.plusSeconds(record.infoSeconds.toLong())
        val ms = java.time.Duration.between(LocalDateTime.now(), startsAt).toMillis()
        if (ms <= 0) action() else handler.postDelayed({
            if (RecordingSession.current.value?.serial == record.serial) {
                action()
                goForeground(fgsTypes, getString(R.string.notif_recording, record.serial.toString()))
            }
        }, ms)
    }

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
                manual = intent.getBooleanExtra(EXTRA_MANUAL, false),
                armedIn = intent.getBooleanExtra(EXTRA_ARMED, false),
                name = intent.getStringExtra(EXTRA_NAME),
            )
            ACTION_SET_PHONE -> intent.getStringExtra(EXTRA_PHONE)?.takeIf { it.isNotBlank() }?.let { p ->
                RecordingSession.update { if (it.phoneNumber.isNullOrBlank()) it.copy(phoneNumber = p) else it }
            }
            ACTION_ANSWERED -> answered()
            ACTION_INFO_MESSAGE -> InfoMessagePlayer.toggle(this)
            ACTION_CANCEL -> cancelUnanswered()
            ACTION_STOP -> stopAndFinish()
            ACTION_SCREENSHOT -> {
                val data: Intent? = intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                val code = intent.getIntExtra(EXTRA_PROJECTION_CODE, 0)
                when (intent.getStringExtra(EXTRA_MODE)) {
                    MODE_AUDIO -> startMixed(code, data)
                    // Skärminspelning nekad: spela in ljud (mikrofon) i stället.
                    MODE_SCREEN -> if (data != null) startScreen(code, data) else startMixed(code, null)
                    else -> if (data != null) takeScreenshot(code, data)
                }
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun start(source: Source, phone: String?, manual: Boolean = false, armedIn: Boolean = false, name: String? = null) {
        if (RecordingSession.isRecording) return
        // Utgående samtal (telefon och WhatsApp): timern startar först när motparten svarar.
        val outgoing = (source == Source.PHONE_CALL && !armedIn && se.snc.uhmolah.call.CallInfo.phoneIncoming == false) ||
            (source == Source.APP_CALL && !armedIn && se.snc.uhmolah.call.CallInfo.whatsAppIncoming == false)
        val armed = armedIn || (outgoing && (source == Source.APP_CALL || canWatchPrecise()))
        // Notisen kan ta bort sig själv först när tjänsten har tagit över.
        getSystemService(android.app.NotificationManager::class.java).cancel(Notifications.ID_CALL)
        val serial = SerialStore(this).takeNext()
        val record = CaseRecord(serial = serial, source = source, start = LocalDateTime.now(), phoneNumber = phone,
            waitingForAnswer = armed, infoSeconds = se.snc.uhmolah.AppSettings(this).infoSeconds,
            counterpartName = name.orEmpty(),
            incoming = when (source) {
                Source.PHONE_CALL -> if (armedIn) true else se.snc.uhmolah.call.CallInfo.phoneIncoming
                Source.APP_CALL -> if (armedIn) true else se.snc.uhmolah.call.CallInfo.whatsAppIncoming
                else -> null
            })
        RecordingSession.start(record)
        if (outgoing && armed) watchOutgoingAnswer(source)
        autoInfoMessage(record)
        Place.lookup(this) { place -> RecordingSession.update { it.copy(place = place) } }
        // Avtalet (en DOCX och en PDF) skapas direkt när timern startar: ärendenummer, kanal, datum och starttid.
        // När timern stoppas skrivs samma avtal om med telefonnummer, start- och stopptid, datum, belopp och filer.
        val app = applicationContext
        kotlin.concurrent.thread {
            Thread.sleep(3000) // plats och telefonnummer hinner ofta komma först
            // Bara om samma ärende fortfarande pågår (annars har stoppet redan skrivit det slutliga avtalet)
            val now = RecordingSession.current.value
            if (RecordingSession.isRecording && now?.serial == record.serial && now.stop == null) runCatching { writeCaseDocuments(app, now) }
        }

        val usesCamera = source == Source.DUAL_VIDEO
        goForeground(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                (if (usesCamera) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0),
            when {
                armed -> getString(R.string.notif_waiting_answer, serial.toString())
                record.infoSeconds > 0 -> getString(R.string.notif_info_period, record.infoSeconds)
                else -> getString(R.string.notif_recording, serial.toString())
            },
        )

        when {
            // Manuell start i appen: alltid båda kamerorna (sökare på inspelningsskärmen). Widgeten följer Inställningar.
            usesCamera -> schedule(record) { video = VideoRecorder(this, this, storage, serial, forceDual = manual).also { LiveCamera.recorder.value = it; it.start() } }
            // Appsamtal (WhatsApp, Zoom, Teams): skärminspelning med ljud. Media: mikrofon + internt ljud.
            // Användaren godkänner skärm-/ljudfångsten först (Android kräver det varje gång).
            source == Source.MEDIA || source == Source.APP_CALL -> startActivity(
                Intent(this, CaptureActivity::class.java)
                    .putExtra(EXTRA_MODE, if (source == Source.APP_CALL) MODE_SCREEN else MODE_AUDIO)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            else -> schedule(record) { startAudio(RecordingSession.current.value ?: record) }
        }
    }

    private fun startAudio(record: CaseRecord) {
        val serial = record.serial
        val fmt = se.snc.uhmolah.AppSettings(this).audioFormat
        val ogg = fmt == se.snc.uhmolah.AudioFormatChoice.OGG_OPUS
        val name = "${serial.fileId(FileKind.VOICE, 1)}.${fmt.extension}"
        val uri = storage.createFile(serial, name, fmt.mime)
        val fd = storage.openForWrite(uri)
        // Telefonsamtal: som systemapp på LineageOS (Magisk/KernelSU-modulen) får vi CAPTURE_AUDIO_OUTPUT
        // och spelar in samtalets ljudström direkt, båda parter. Annars mikrofon (högtalaren på).
        // VoIP-appar (WhatsApp, Zoom, Teams) går inte via samtalsströmmen och spelas in via mikrofonen.
        val sources = if (record.source == Source.PHONE_CALL) buildList {
            if (CallAudio.canRecordBothSides(this@RecorderService)) add(MediaRecorder.AudioSource.VOICE_CALL)
            add(MediaRecorder.AudioSource.VOICE_COMMUNICATION); add(MediaRecorder.AudioSource.MIC)
        } else listOf(MediaRecorder.AudioSource.MIC)
        // Försök källorna i tur och ordning; misslyckas alla visas ett fel i stället för att appen kraschar.
        var lastError: Throwable? = null
        for (src in sources) {
            val ok = runCatching { recorder = newRecorder(src, ogg, fd); RecordingSession.update { it.copy(audioSource = sourceName(src)) } }
            if (ok.isSuccess) break
            lastError = ok.exceptionOrNull()
        }
        if (recorder == null) {
            runCatching { fd.close() }
            runCatching { contentResolver.delete(uri, null, null) }
            RecordingSession.update { it.copy(audioError = lastError?.message ?: "MediaRecorder") }
            notifyAudioProblem(getString(R.string.audio_failed, lastError?.message ?: ""))
            return
        }
        recorderFd = fd; recorderUri = uri
        RecordingSession.update { it.copy(files = it.files + name) }
        watchLevel()
        // Utan rotmodulen ger Android ofta bara tystnad från mikrofonen under ett telefonsamtal.
        if (record.source == Source.PHONE_CALL && !CallAudio.canRecordBothSides(this))
            notifyAudioProblem(getString(R.string.audio_call_without_module))
    }

    /**
     * Ljudnivån under inspelningen. Är den noll i 10 sekunder får man en varning direkt (tyst inspelning,
     * t.ex. telefonsamtal utan rotmodulen). Högsta nivån sparas i ärendet.
     */
    private var levelPeak = 0
    private var levelChecks = 0
    private val levelTick = object : Runnable {
        override fun run() {
            val rec = recorder ?: return
            val amp = runCatching { rec.maxAmplitude }.getOrDefault(0)
            if (amp > levelPeak) { levelPeak = amp; RecordingSession.update { it.copy(audioPeak = amp) } }
            levelChecks++
            if (levelChecks == 10 && levelPeak == 0) notifyAudioProblem(getString(R.string.audio_silent))
            handler.postDelayed(this, 1000)
        }
    }

    private fun watchLevel() {
        levelPeak = 0; levelChecks = 0
        RecordingSession.update { it.copy(audioPeak = 0) }
        handler.removeCallbacks(levelTick); handler.postDelayed(levelTick, 1000)
    }

    private fun sourceName(src: Int) = when (src) {
        MediaRecorder.AudioSource.VOICE_CALL -> "VOICE_CALL"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
        else -> "MIC"
    }

    private fun notifyAudioProblem(text: String) {
        getSystemService(android.app.NotificationManager::class.java).notify(
            Notifications.ID_AUDIO_PROBLEM,
            Notifications.base(this, Notifications.CHANNEL_RECORDING)
                .setContentTitle(getString(R.string.audio_problem_title))
                .setContentText(text)
                .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true).build(),
        )
    }

    private fun newRecorder(audioSource: Int, ogg: Boolean, fd: android.os.ParcelFileDescriptor): MediaRecorder {
        val rec = MediaRecorder(this)
        try { rec.apply {
            setAudioSource(audioSource)
            // .ogg: Opus 32 kbit/s mono 48 kHz. .m4a: AAC 64 kbit/s mono 44,1 kHz.
            if (ogg) {
                setOutputFormat(MediaRecorder.OutputFormat.OGG)
                setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                setAudioEncodingBitRate(32_000)
                setAudioSamplingRate(48_000)
            } else {
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
            }
            setAudioChannels(1)
            setOutputFile(fd.fileDescriptor)
            prepare()
            start()
        } } catch (e: Throwable) { rec.release(); throw e }
        return rec
    }

    /** Mikrofon + internt ljud mixat till …-R01.ogg (eller .m4a). Utan godkännande (data = null) bara mikrofon. */
    private fun startMixed(resultCode: Int, data: Intent?) {
        val record = RecordingSession.current.value ?: return
        if (mixed != null) return
        val projection = data?.let {
            goForeground(fgsTypes or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION, getString(R.string.notif_recording, record.serial.toString()))
            getSystemService(MediaProjectionManager::class.java).getMediaProjection(resultCode, it)
        }
        val fmt = se.snc.uhmolah.AppSettings(this).audioFormat
        val name = "${record.serial.fileId(FileKind.VOICE, 1)}.${fmt.extension}"
        val uri = storage.createFile(record.serial, name, fmt.mime)
        val fd = storage.openForWrite(uri)
        val voice = checkSelfPermission(CAPTURE_VOICE_OUTPUT) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val mix = MixedAudioRecorder(projection, fd.fileDescriptor, voice, ogg = fmt == se.snc.uhmolah.AudioFormatChoice.OGG_OPUS)
        mixed = mix
        // Godkännandet sker direkt; själva inspelningen startar när informationstiden har gått.
        schedule(record) { if (mixed === mix) mix.start() }
        recorderFd = fd; recorderUri = uri
        RecordingSession.update { it.copy(files = it.files + name) }
    }

    private var screen: ScreenRecorder? = null

    /** Skärminspelning med ljud för appsamtal: …-V01_skarm.mp4. Startar när informationstiden har gått. */
    private fun startScreen(resultCode: Int, data: Intent) {
        val record = RecordingSession.current.value ?: return
        if (screen != null) return
        goForeground(fgsTypes or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION, getString(R.string.notif_recording, record.serial.toString()))
        val projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(resultCode, data) ?: return
        val name = "${record.serial.fileId(FileKind.VIDEO, 1)}_skarm.mp4"
        val uri = storage.createFile(record.serial, name, "video/mp4")
        val fd = storage.openForWrite(uri)
        val metrics = resources.displayMetrics
        val (maxH, hevc, avc) = when (se.snc.uhmolah.AppSettings(this).videoQuality) {
            se.snc.uhmolah.VideoQualityChoice.EFFICIENT_1080 -> Triple(1920, 2_500_000, 4_000_000)
            se.snc.uhmolah.VideoQualityChoice.SAVE_720 -> Triple(1280, 1_200_000, 2_000_000)
            se.snc.uhmolah.VideoQualityChoice.LOW_480 -> Triple(854, 600_000, 1_000_000)
            se.snc.uhmolah.VideoQualityChoice.BEST_1080 -> Triple(1920, 8_000_000, 8_000_000)
        }
        val voice = checkSelfPermission(CAPTURE_VOICE_OUTPUT) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val rec = ScreenRecorder(projection, fd.fileDescriptor, voice, maxH, hevc, avc, metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
        screen = rec; screenFd = fd; screenUri = uri
        schedule(record) {
            if (screen === rec) {
                rec.start()
                RecordingSession.update { it.copy(files = it.files + name) }
            }
        }
    }
    private var screenFd: ParcelFileDescriptor? = null
    private var screenUri: Uri? = null

    private fun stopAndFinish() {
        stopPreciseWatch()
        val current = RecordingSession.current.value ?: run { stopSelf(); return }
        InfoMessagePlayer.stop(this)
        // Telefonnummer som saknas (utgående samtal, eller numret kom för sent): senaste samtalet i samtalsloggen.
        // WhatsApp: numret från telefonens kontakter (WhatsApp visar bara namnet).
        if (current.source == Source.APP_CALL && current.phoneNumber.isNullOrBlank()) {
            se.snc.uhmolah.call.ContactLookup.numberForName(this, current.counterpartName)?.let { n -> RecordingSession.update { it.copy(phoneNumber = n) } }
        }
        if (current.source == Source.PHONE_CALL && current.phoneNumber.isNullOrBlank()) {
            se.snc.uhmolah.call.CallLogLookup.lastNumber(this, since = current.start.minusMinutes(2))?.let { n -> RecordingSession.update { it.copy(phoneNumber = n) } }
        }
        handler.removeCallbacksAndMessages(null)
        runCatching { mixed?.stop() }; mixed = null
        screen?.let { s ->
            val started = RecordingSession.current.value?.files?.any { it.endsWith("_skarm.mp4") } == true
            if (started) runCatching { s.stop() }
            screenFd?.close(); screenFd = null
            screenUri?.let { if (started) storage.publish(it) }; screenUri = null
        }
        screen = null
        runCatching { recorder?.stop() }
        recorder?.release(); recorder = null
        recorderFd?.close(); recorderFd = null
        recorderUri?.let(storage::publish); recorderUri = null
        val videoFiles = video?.stop().orEmpty(); video = null; LiveCamera.recorder.value = null

        val latest = RecordingSession.current.value ?: current
        val finished = latest.copy(stop = LocalDateTime.now(), files = latest.files + videoFiles)
        writeCaseDocuments(this, finished)
        CaseArchive(this).save(finished)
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
        val r = RecordingSession.current.value
        val isCall = r?.source == Source.PHONE_CALL || r?.source == Source.APP_CALL
        val info = PendingIntent.getService(this, 2, Intent(this, RecorderService::class.java).setAction(ACTION_INFO_MESSAGE), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notifications.base(this, Notifications.CHANNEL_RECORDING)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            // Tryck på notisen: inspelningsskärmen (menyn) visas.
            .setContentIntent(se.snc.uhmolah.MainActivity.showRecordingIntent(this))
            .apply { if (isCall) addAction(0, getString(R.string.info_message_play), info) }
            .addAction(0, getString(R.string.stop_and_finish), stop)
            .build()
        ServiceCompat.startForeground(this, Notifications.ID_RECORDING, notification, types)
    }

    override fun onDestroy() {
        recorder?.release(); recorderFd?.close()
        super.onDestroy()
    }

    companion object {
        /**
         * Ett enda dokument per ärende: avtalet (.docx och .pdf) med belopp, moms, att betala och betalningsuppgifter.
         * Ingen separat faktura. Skrivs över när uppgifterna ändras; äldre fakturafiler och dubbletter tas bort.
         */
        fun writeCaseDocuments(context: Context, record: CaseRecord) = synchronized(se.snc.uhmolah.storage.CaseStorage.WRITE) {
            val e = DocumentExporter(context)
            runCatching { e.export(record, ExportFormat.DOCX, finished = true) }
            runCatching { e.export(record, ExportFormat.PDF, finished = true) }
            runCatching { removeExtraDocuments(context, record) }
        }

        /** Tar bort separata fakturor (Invoice_/Faktura_) och dubbletter ("Agreement_… (1).pdf") i ärendemappen. */
        fun removeExtraDocuments(context: Context, record: CaseRecord) {
            val st = se.snc.uhmolah.storage.CaseStorage(context)
            val files = st.listCaseFiles(record.serial)
            val id = record.serial.toString()
            files.filter { f -> (f.name.startsWith("Invoice_$id") || f.name.startsWith("Faktura_$id")) &&
                (f.name.endsWith(".pdf") || f.name.endsWith(".docx")) }.forEach { st.delete(it.uri) }
            st.deleteDuplicates(files, se.snc.uhmolah.contract.ContractText.fileBase(record))
        }

        const val ACTION_START = "se.snc.uhmolah.START"
        const val ACTION_STOP = "se.snc.uhmolah.STOP"
        const val ACTION_SCREENSHOT = "se.snc.uhmolah.SCREENSHOT"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_PHONE = "phone"
        const val EXTRA_NAME = "name"
        const val ACTION_SET_PHONE = "se.snc.uhmolah.SET_PHONE"
        const val EXTRA_PROJECTION_CODE = "code"
        const val EXTRA_PROJECTION_DATA = "data"
        const val EXTRA_MODE = "mode"
        const val EXTRA_MANUAL = "manual"
        const val MODE_AUDIO = "audio"
        const val MODE_SCREEN = "screen"
        const val EXTRA_ARMED = "armed"
        const val ACTION_ANSWERED = "se.snc.uhmolah.ANSWERED"
        const val ACTION_CANCEL = "se.snc.uhmolah.CANCEL_UNANSWERED"
        const val ACTION_INFO_MESSAGE = "se.snc.uhmolah.INFO_MESSAGE"

        /** Startar ett ärende medan samtalet ringer; inspelningen börjar när det besvaras. */
        fun armIntent(context: Context, source: Source, phone: String?, name: String? = null) = startIntent(context, source, phone, name).putExtra(EXTRA_ARMED, true)
        fun answered(context: Context) = context.startService(Intent(context, RecorderService::class.java).setAction(ACTION_ANSWERED))
        fun cancelUnanswered(context: Context) = context.startService(Intent(context, RecorderService::class.java).setAction(ACTION_CANCEL))
        private const val CAPTURE_VOICE_OUTPUT = "android.permission.CAPTURE_VOICE_COMMUNICATION_OUTPUT"

        fun startIntent(context: Context, source: Source, phone: String? = null, name: String? = null) =
            Intent(context, RecorderService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_SOURCE, source.name).putExtra(EXTRA_PHONE, phone).putExtra(EXTRA_NAME, name)

        /** Telefonnumret kom efter att ärendet startades (Android skickar ibland numret i ett andra besked). */
        fun setPhone(context: Context, phone: String) = context.startService(
            Intent(context, RecorderService::class.java).setAction(ACTION_SET_PHONE).putExtra(EXTRA_PHONE, phone))

        fun stopIntent(context: Context) = Intent(context, RecorderService::class.java).setAction(ACTION_STOP)

        fun start(context: Context, source: Source, phone: String? = null, manual: Boolean = false) =
            ContextCompat.startForegroundService(context, startIntent(context, source, phone).putExtra(EXTRA_MANUAL, manual))

        fun stop(context: Context) = context.startService(stopIntent(context))
    }
}

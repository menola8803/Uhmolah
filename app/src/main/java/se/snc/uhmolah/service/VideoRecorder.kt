package se.snc.uhmolah.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import se.snc.uhmolah.service.dual.DualRecorder
import se.snc.uhmolah.service.dual.DualVideoRenderer
import se.snc.uhmolah.service.dual.DualVideoSpec
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileDescriptorOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import se.snc.uhmolah.domain.FileKind
import se.snc.uhmolah.domain.SerialNumber
import se.snc.uhmolah.storage.CaseStorage

/**
 * Videoinspelning enligt Inställningar › Media:
 *  - Båda (standard): fram- och bakkameran samtidigt i EN film, …-V01_dubbel.mp4, med samma metod som
 *    CamOne (OpenGL-rendering av båda kamerorna, halvorna med guldlinje emellan, bilden skalas lika i båda
 *    led). H.265 om telefonen har en sådan kodare. Klarar telefonen inte två kameror: bakkameran.
 *  - Bak: …-V01_bak.mp4. Fram: …-V01_fram.mp4.
 */
class VideoRecorder(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val storage: CaseStorage,
    private val serial: SerialNumber,
    /** Manuell start i appen: båda kamerorna oavsett Inställningar › Media › Kamera. */
    private val forceDual: Boolean = false,
) {
    private val recordings = mutableListOf<Pair<Recording, android.net.Uri>>()
    private val names = mutableListOf<String>()

    private var dualRenderer: DualVideoRenderer? = null
    private var previewBack: Preview? = null
    private var previewFront: Preview? = null

    /** Dubbelvideo är igång (då kan inspelningsskärmen visa sökarna). */
    val isDual: Boolean get() = dualRenderer != null

    /**
     * Visar kamerorna live på inspelningsskärmen (som sökarna i CamOne), eller kopplar bort dem (null) när
     * skärmen stängs. Filmen påverkas inte: den ritas av samma OpenGL-tråd oavsett sökare.
     */
    fun attachViewfinder(surface: Surface?, width: Int, height: Int) {
        dualRenderer?.setViewfinder(surface, width, height)
    }
    private var dualRecorder: DualRecorder? = null
    private var dualUri: android.net.Uri? = null

    @SuppressLint("MissingPermission")
    fun start() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            provider.unbindAll()
            val camera = if (forceDual) se.snc.uhmolah.CameraChoice.BOTH else se.snc.uhmolah.AppSettings(context).cameraChoice
            val canDual = provider.availableConcurrentCameraInfos.isNotEmpty()
            when {
                camera == se.snc.uhmolah.CameraChoice.FRONT -> {
                    val front = videoCapture()
                    provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, front)
                    record(front, 1, "fram", withAudio = true)
                }
                camera == se.snc.uhmolah.CameraChoice.BOTH && canDual && startDual(provider) -> Unit
                else -> {
                    val back = videoCapture()
                    provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, back)
                    record(back, 1, "bak", withAudio = true)
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /** Sökaryta som ingen ser: inspelningen sker från widgeten, men CameraX behöver en yta för förhandsvisningen. */
    private val sinkThread = android.os.HandlerThread("UhmPreviewSink").apply { start() }

    /**
     * Ytan som CameraX ritar sökarbilden i. Ingen visar den, men varje bild hämtas och släpps direkt
     * (ImageReader), så att kön aldrig blir full och kameran aldrig stannar. Sökaren i appen ritas i
     * stället av renderaren, med samma bild som filmen.
     */
    private val hiddenSurface = Preview.SurfaceProvider { request ->
        val reader = android.media.ImageReader.newInstance(
            request.resolution.width, request.resolution.height, android.graphics.ImageFormat.PRIVATE, 3,
            android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE,
        )
        reader.setOnImageAvailableListener({ r -> r.acquireLatestImage()?.close() }, android.os.Handler(sinkThread.looper))
        request.provideSurface(reader.surface, ContextCompat.getMainExecutor(context)) { reader.close() }
    }

    /**
     * Båda kamerorna i en film, som CamOne (CameraViewModel.bindVideo + DualRecorder): bara sökarna (4:3, helst
     * 1440 × 1080), var och en genom den gemensamma OpenGL-tråden som också ritar filmen.
     */
    @SuppressLint("MissingPermission")
    private fun startDual(provider: ProcessCameraProvider): Boolean = try {
        val r = DualVideoRenderer()
        fun preview() = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(Size(1440, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                    .build()
            ).build().also { it.setSurfaceProvider(hiddenSurface) }
        val pb = preview(); val pf = preview()
        previewBack = pb; previewFront = pf
        val groupBack = UseCaseGroup.Builder().addUseCase(pb).addEffect(r.backEffect).build()
        val groupFront = UseCaseGroup.Builder().addUseCase(pf).addEffect(r.frontEffect).build()
        val cc = provider.bindToLifecycle(listOf(
            ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_BACK_CAMERA, groupBack, owner),
            ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_FRONT_CAMERA, groupFront, owner),
        ))
        val back = cc.cameras.getOrNull(0)?.cameraInfo?.sensorRotationDegrees ?: 90
        val front = cc.cameras.getOrNull(1)?.cameraInfo?.sensorRotationDegrees ?: 270
        r.configure(back, front, mirrorFront = true)
        dualRenderer = r

        val name = "${serial.fileId(FileKind.VIDEO, 1)}_dubbel.mp4"
        val uri = storage.createFile(serial, name, "video/mp4")
        val fd = storage.openForWrite(uri)
        val rec = DualRecorder(context, r, fd, dualSpec())
        dualRecorder = rec; dualUri = uri
        names += name
        owner.lifecycleScope.launch {
            if (!rec.start(withAudio = true, orientationHint = 0)) {
                android.util.Log.w("Uhmolah", "Dubbelvideo kunde inte starta")
            }
        }
        true
    } catch (e: Exception) {
        android.util.Log.w("Uhmolah", "Dubbelvideo: bindningen misslyckades, spelar in bakkameran", e)
        runCatching { provider.unbindAll() }
        dualRenderer?.release(); dualRenderer = null
        false
    }

    /** Inställningar › Media → dubbelvideons kodare, storlek och bithastighet (en film med båda kamerorna). */
    private fun dualSpec(): DualVideoSpec = when (se.snc.uhmolah.AppSettings(context).videoQuality) {
        se.snc.uhmolah.VideoQualityChoice.EFFICIENT_1080 -> DualVideoSpec(1440, hevc = true, hevcBitRate = 5_000_000, avcBitRate = 8_000_000)
        se.snc.uhmolah.VideoQualityChoice.SAVE_720 -> DualVideoSpec(960, hevc = true, hevcBitRate = 2_000_000, avcBitRate = 3_500_000)
        se.snc.uhmolah.VideoQualityChoice.LOW_480 -> DualVideoSpec(640, hevc = true, hevcBitRate = 900_000, avcBitRate = 1_500_000)
        se.snc.uhmolah.VideoQualityChoice.BEST_1080 -> DualVideoSpec(1440, hevc = false, hevcBitRate = 14_000_000, avcBitRate = 14_000_000)
    }

    /**
     * Kvalitet enligt Inställningar › Media. Video sparas som .mp4 (H.264 + AAC), som spelas överallt.
     * Bithastigheten styr storleken: effektiv 1080p 6 Mbit/s, sparläge 720p 2,5 Mbit/s.
     */
    private fun videoCapture(): VideoCapture<Recorder> {
        val choice = se.snc.uhmolah.AppSettings(context).videoQuality
        val quality = when (choice) {
            se.snc.uhmolah.VideoQualityChoice.SAVE_720 -> Quality.HD
            se.snc.uhmolah.VideoQualityChoice.LOW_480 -> Quality.SD
            else -> Quality.FHD
        }
        val builder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(quality, androidx.camera.video.FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
        choice.bitRate?.let { builder.setTargetVideoEncodingBitRate(it) }
        return VideoCapture.withOutput(builder.build())
    }

    @SuppressLint("MissingPermission")
    private fun record(capture: VideoCapture<Recorder>, index: Int, label: String, withAudio: Boolean) {
        val name = "${serial.fileId(FileKind.VIDEO, index)}_$label.mp4"
        val uri = storage.createFile(serial, name, "video/mp4")
        val fd = storage.openForWrite(uri)
        val pending = capture.output.prepareRecording(context, FileDescriptorOutputOptions.Builder(fd).build())
        val recording = (if (withAudio) pending.withAudioEnabled() else pending)
            .start(ContextCompat.getMainExecutor(context)) { /* händelser loggas inte */ }
        recordings += recording to uri
        names += name
    }

    /** Stoppar och returnerar filnamnen som sparades. */
    fun stop(): List<String> {
        recordings.forEach { (rec, uri) -> rec.stop(); storage.publish(uri) }
        recordings.clear()
        dualRecorder?.let { rec ->
            // Väntar tills filmen är färdigskriven (högst några sekunder), så att storleken i avtalet blir rätt.
            runBlocking { rec.stop() }
            dualUri?.let(storage::publish)
        }
        dualRecorder = null; dualUri = null; previewBack = null; previewFront = null
        dualRenderer?.release(); dualRenderer = null
        ProcessCameraProvider.getInstance(context).get().unbindAll()
        sinkThread.quitSafely()
        return names.toList()
    }
}

/** Pågående videoinspelning, så att inspelningsskärmen kan visa sökarna. */
object LiveCamera {
    val recorder = kotlinx.coroutines.flow.MutableStateFlow<VideoRecorder?>(null)
}

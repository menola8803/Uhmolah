package se.snc.uhmolah.service

import android.annotation.SuppressLint
import android.content.Context
import androidx.camera.core.CameraSelector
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
 * Videoinspelning. Enligt Inställningar › Media: båda kamerorna samtidigt (standard; …-V01_bak.mp4
 * och …-V01_fram.mp4, samma nummer = samma tagning), bara bakkameran (…-V01_bak.mp4) eller bara framkameran (…-V01_fram.mp4).
 */
class VideoRecorder(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val storage: CaseStorage,
    private val serial: SerialNumber,
) {
    private val recordings = mutableListOf<Pair<Recording, android.net.Uri>>()
    private val names = mutableListOf<String>()

    @SuppressLint("MissingPermission")
    fun start() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            provider.unbindAll()
            val back = videoCapture()
            val front = videoCapture()
            val camera = se.snc.uhmolah.AppSettings(context).cameraChoice
            val dual = camera == se.snc.uhmolah.CameraChoice.BOTH && provider.availableConcurrentCameraInfos.isNotEmpty()
            if (camera == se.snc.uhmolah.CameraChoice.FRONT) {
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, front)
                record(front, 1, "fram", withAudio = true)
            } else if (dual) {
                val configs = listOf(
                    ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_BACK_CAMERA, UseCaseGroup.Builder().addUseCase(back).build(), owner),
                    ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_FRONT_CAMERA, UseCaseGroup.Builder().addUseCase(front).build(), owner),
                )
                provider.bindToLifecycle(configs)
                record(back, 1, "bak", withAudio = true)
                record(front, 1, "fram", withAudio = false)
            } else {
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, back)
                record(back, 1, "bak", withAudio = true)
            }
        }, ContextCompat.getMainExecutor(context))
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
        ProcessCameraProvider.getInstance(context).get().unbindAll()
        return names.toList()
    }
}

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
 * Videoinspelning från widgeten. Spelar in bakkameran (…-V01_bak.mp4) och, om telefonen klarar
 * två kameror samtidigt, även framkameran (…-V02_fram.mp4).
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
            val dual = provider.availableConcurrentCameraInfos.isNotEmpty()
            if (dual) {
                val configs = listOf(
                    ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_BACK_CAMERA, UseCaseGroup.Builder().addUseCase(back).build(), owner),
                    ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_FRONT_CAMERA, UseCaseGroup.Builder().addUseCase(front).build(), owner),
                )
                provider.bindToLifecycle(configs)
                record(back, 1, "bak", withAudio = true)
                record(front, 2, "fram", withAudio = false)
            } else {
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, back)
                record(back, 1, "bak", withAudio = true)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun videoCapture() = VideoCapture.withOutput(
        Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.HD)).build()
    )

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

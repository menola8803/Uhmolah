package se.snc.uhmolah.service

import android.annotation.SuppressLint
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import java.io.FileDescriptor
import kotlin.concurrent.thread

/**
 * Skärminspelning med ljud i en .mp4-fil (…-V01_skarm.mp4), för appsamtal med video (WhatsApp m.fl.).
 *  - Bild: skärmen via MediaProjection, kodad med H.265 om telefonen har det (annars H.264).
 *  - Ljud: mikrofonen mixad med telefonens interna ljud (AAC 64 kbit/s). Som systemapp
 *    (rotmodulen) fångas även appsamtalets röst (USAGE_VOICE_COMMUNICATION), alltså motparten digitalt.
 * Bild och ljud tidsstämplas i samma klocka (System.nanoTime) så att de är synkade.
 */
class ScreenRecorder(
    private val projection: MediaProjection,
    private val output: FileDescriptor,
    private val captureVoiceCalls: Boolean,
    private val maxHeight: Int,
    private val hevcBitRate: Int,
    private val avcBitRate: Int,
    private val displayWidth: Int,
    private val displayHeight: Int,
    private val dpi: Int,
) {
    private val rate = 44_100
    private val frame = 2048
    @Volatile private var running = false
    private val lock = Object()
    private var muxer: MediaMuxer? = null
    private var videoTrack = -1
    private var audioTrack = -1
    private var muxerStarted = false
    private var videoThread: Thread? = null
    private var audioThread: Thread? = null
    private var display: VirtualDisplay? = null
    private var inputSurface: Surface? = null

    private fun even16(v: Int) = (v / 16) * 16

    @SuppressLint("MissingPermission")
    fun start() {
        // Storlek: skärmens format, högst [maxHeight] hög, mått delbara med 16.
        val scale = minOf(1f, maxHeight.toFloat() / displayHeight)
        val w = even16((displayWidth * scale).toInt()); val h = even16((displayHeight * scale).toInt())

        val m = MediaMuxer(output, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = m

        // ---- Bild ----
        var mime = MediaFormat.MIMETYPE_VIDEO_HEVC
        val video = runCatching { MediaCodec.createEncoderByType(mime) }.getOrNull()
            ?: MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also { mime = MediaFormat.MIMETYPE_VIDEO_AVC }
        val vf = MediaFormat.createVideoFormat(mime, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, if (mime == MediaFormat.MIMETYPE_VIDEO_HEVC) hevcBitRate else avcBitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, 30)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            // Skärmen står ofta still: upprepa sista bilden så att filmen inte "fryser" i spelare.
            setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000L)
        }
        video.configure(vf, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = video.createInputSurface()
        inputSurface = surface
        video.start()
        Log.i("Uhmolah", "Skärminspelning: ${video.name} ($mime) ${w}x$h")

        projection.registerCallback(object : MediaProjection.Callback() {}, Handler(Looper.getMainLooper()))
        display = projection.createVirtualDisplay(
            "uhmolah-screen", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null,
        )

        // ---- Ljud ----
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufBytes = maxOf(minBuf, frame * 2) * 2
        val mic = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(format).setBufferSizeInBytes(bufBytes).build()
        val cfg = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .apply { if (captureVoiceCalls) addMatchingUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION) }
            .build()
        val internal = runCatching {
            AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(bufBytes).setAudioPlaybackCaptureConfig(cfg).build()
        }.getOrNull()
        val audio = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, frame * 2 * 2)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }

        running = true
        val startNs = System.nanoTime()
        mic.startRecording(); internal?.startRecording()

        videoThread = thread(name = "uhmolah-screen-video") {
            val info = MediaCodec.BufferInfo()
            var eosSent = false
            while (true) {
                if (!running && !eosSent) { runCatching { video.signalEndOfInputStream() }; eosSent = true }
                val idx = video.dequeueOutputBuffer(info, 10_000)
                if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) addTrack(video.outputFormat, isVideo = true)
                else if (idx >= 0) {
                    val buf = video.getOutputBuffer(idx)!!
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) write(true, buf, info)
                    video.releaseOutputBuffer(idx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            runCatching { video.stop() }; video.release()
        }

        audioThread = thread(name = "uhmolah-screen-audio") {
            val a = ShortArray(frame); val b = ShortArray(frame); val mixed = ByteArray(frame * 2)
            var samples = 0L
            val info = MediaCodec.BufferInfo()
            fun drain(eos: Boolean) {
                while (true) {
                    val idx = audio.dequeueOutputBuffer(info, if (eos) 10_000 else 0)
                    when {
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> addTrack(audio.outputFormat, isVideo = false)
                        idx >= 0 -> {
                            val buf = audio.getOutputBuffer(idx)!!
                            if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) write(false, buf, info)
                            audio.releaseOutputBuffer(idx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                        }
                        else -> if (!eos) return
                    }
                }
            }
            fun feed(bytes: ByteArray, count: Int, eos: Boolean) {
                val inIdx = audio.dequeueInputBuffer(10_000)
                if (inIdx < 0) return
                audio.getInputBuffer(inIdx)!!.apply { clear(); put(bytes, 0, count) }
                // Samma klocka som bilden: start + antal prov.
                val pts = startNs / 1000 + samples * 1_000_000L / rate
                audio.queueInputBuffer(inIdx, 0, count, pts, if (eos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                samples += count / 2
            }
            while (running) {
                val na = mic.read(a, 0, frame)
                val nb = internal?.read(b, 0, frame) ?: 0
                val n = maxOf(na, 0).coerceAtLeast(maxOf(nb, 0))
                if (n <= 0) continue
                for (i in 0 until n) {
                    val v = ((if (i < na) a[i].toInt() else 0) + (if (i < nb) b[i].toInt() else 0))
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    mixed[2 * i] = (v and 0xFF).toByte(); mixed[2 * i + 1] = (v shr 8 and 0xFF).toByte()
                }
                feed(mixed, n * 2, false); drain(false)
            }
            feed(ByteArray(0), 0, true); drain(true)
            runCatching { mic.stop() }; mic.release()
            internal?.let { runCatching { it.stop() }; it.release() }
            runCatching { audio.stop() }; audio.release()
        }
    }

    private fun addTrack(format: MediaFormat, isVideo: Boolean) = synchronized(lock) {
        val m = muxer ?: return
        if (isVideo) videoTrack = m.addTrack(format) else audioTrack = m.addTrack(format)
        if (videoTrack >= 0 && audioTrack >= 0 && !muxerStarted) { m.start(); muxerStarted = true; lock.notifyAll() }
    }

    private fun write(isVideo: Boolean, buf: java.nio.ByteBuffer, info: MediaCodec.BufferInfo) = synchronized(lock) {
        // Väntar kort tills båda spåren finns (muxern startar först då).
        if (!muxerStarted) lock.wait(2_000)
        if (muxerStarted) muxer?.writeSampleData(if (isVideo) videoTrack else audioTrack, buf, info)
    }

    /** Stoppar och skriver klart filmen (väntar högst några sekunder). */
    fun stop() {
        running = false
        audioThread?.join(5_000); videoThread?.join(5_000)
        audioThread = null; videoThread = null
        runCatching { display?.release() }; display = null
        runCatching { inputSurface?.release() }; inputSurface = null
        runCatching { projection.stop() }
        synchronized(lock) {
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            muxer = null; muxerStarted = false
        }
    }
}

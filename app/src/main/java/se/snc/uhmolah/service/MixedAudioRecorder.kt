package se.snc.uhmolah.service

import android.annotation.SuppressLint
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
import java.io.FileDescriptor
import kotlin.concurrent.thread

/**
 * Spelar in mikrofonen OCH telefonens interna ljud samtidigt och mixar dem till en .ogg-fil
 * (Opus 32 kbit/s, 48 kHz) eller .m4a-fil (AAC 64 kbit/s, 44,1 kHz).
 *  - Mikrofon: din röst och det som hörs i rummet.
 *  - Internt ljud: det som spelas upp i telefonen (video, media, appsamtal), via skärminspelningens
 *    ljudfångst. Utan internt ljud (projection = null) spelas bara mikrofonen in.
 * Röst i appsamtal (USAGE_VOICE_COMMUNICATION) fångas bara när appen är systemapp med
 * CAPTURE_VOICE_COMMUNICATION_OUTPUT; annars hörs den andra parten via mikrofonen.
 */
class MixedAudioRecorder(
    private val projection: MediaProjection?,
    private val output: FileDescriptor,
    private val captureVoiceCalls: Boolean,
    private val ogg: Boolean = true,
) {
    private val rate = if (ogg) 48_000 else 44_100
    private val frame = if (ogg) 960 else 2048 // samplingar per läsning (mono, 16 bit); 960 = 20 ms Opus
    @Volatile private var running = false
    private var worker: Thread? = null

    @SuppressLint("MissingPermission")
    fun start() {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufBytes = maxOf(minBuf, frame * 2) * 2

        val mic = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.MIC)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufBytes)
            .build()

        val internal = projection?.let { p ->
            val cfg = AudioPlaybackCaptureConfiguration.Builder(p)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .apply { if (captureVoiceCalls) addMatchingUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION) }
                .build()
            runCatching {
                AudioRecord.Builder()
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufBytes)
                    .setAudioPlaybackCaptureConfig(cfg)
                    .build()
            }.getOrNull()
        }

        val mime = if (ogg) MediaFormat.MIMETYPE_AUDIO_OPUS else MediaFormat.MIMETYPE_AUDIO_AAC
        val codec = MediaCodec.createEncoderByType(mime).apply {
            val f = MediaFormat.createAudioFormat(mime, rate, 1).apply {
                if (!ogg) setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, if (ogg) 32_000 else 64_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, frame * 2 * 2)
            }
            configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
        val muxer = MediaMuxer(output, if (ogg) MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG else MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        mic.startRecording()
        internal?.startRecording()
        running = true

        worker = thread(name = "uhmolah-mix") {
            val a = ShortArray(frame)
            val b = ShortArray(frame)
            val mixed = ByteArray(frame * 2)
            var samples = 0L
            var track = -1
            val info = MediaCodec.BufferInfo()

            fun drain(endOfStream: Boolean) {
                while (true) {
                    val idx = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000 else 0)
                    when {
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            track = muxer.addTrack(codec.outputFormat); muxer.start()
                        }
                        idx >= 0 -> {
                            val buf = codec.getOutputBuffer(idx)!!
                            val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                            if (track >= 0 && info.size > 0 && !isConfig) muxer.writeSampleData(track, buf, info)
                            codec.releaseOutputBuffer(idx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                        }
                        else -> if (!endOfStream) return
                    }
                }
            }

            fun feed(bytes: ByteArray, count: Int, eos: Boolean) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx < 0) return
                val inBuf = codec.getInputBuffer(inIdx)!!
                inBuf.clear(); inBuf.put(bytes, 0, count)
                val pts = samples * 1_000_000L / rate
                codec.queueInputBuffer(inIdx, 0, count, pts, if (eos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                samples += count / 2
            }

            while (running) {
                val na = mic.read(a, 0, frame)
                val nb = internal?.read(b, 0, frame) ?: 0
                val n = maxOf(na, 0).coerceAtLeast(maxOf(nb, 0))
                if (n <= 0) continue
                for (i in 0 until n) {
                    val s = (if (i < na) a[i].toInt() else 0) + (if (i < nb) b[i].toInt() else 0)
                    val v = s.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    mixed[2 * i] = (v and 0xFF).toByte()
                    mixed[2 * i + 1] = (v shr 8 and 0xFF).toByte()
                }
                feed(mixed, n * 2, eos = false)
                drain(endOfStream = false)
            }
            feed(ByteArray(0), 0, eos = true)
            drain(endOfStream = true)

            runCatching { mic.stop() }; mic.release()
            internal?.let { runCatching { it.stop() }; it.release() }
            runCatching { codec.stop() }; codec.release()
            runCatching { if (track >= 0) muxer.stop() }; muxer.release()
            projection?.stop()
        }
    }

    /** Stoppar och skriver klart filen. */
    fun stop() {
        running = false
        worker?.join(5_000)
        worker = null
    }

    val hasInternalAudio: Boolean get() = projection != null
}

package se.snc.uhmolah.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R

/**
 * Informationsmeddelandet ("Hi. Before we continue …", vd:ns direktiv) som spelas under informationstiden.
 * Startas för hand från inspelningsskärmen, eller automatiskt när ett telefon- eller WhatsApp-samtal
 * besvaras (Inställningar › Debitering). Format .ogg eller .mp3 enligt inställningen.
 *
 * Android låter inte appar spela ljud direkt i ett samtal. Därför slås högtalaren på medan meddelandet
 * spelas (kan stängas av), så att motparten hör det via mikrofonen. Högtalaren återställs efteråt.
 */
object InfoMessagePlayer {
    private var player: MediaPlayer? = null
    private var speakerWasSet = false
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    fun toggle(context: Context) = if (_playing.value) stop(context) else play(context)

    fun play(context: Context) {
        stop(context)
        val s = AppSettings(context)
        // Valt meddelande: det inbyggda (.ogg/.mp3 enligt inställningen) eller en egen fil på annat språk.
        val msg = InfoMessages.active(context)
        Thread { runCatching { InfoMessages.ensureOriginals(context.applicationContext) } }.start()
        val res = if (s.infoMessageFormat == "mp3") R.raw.info_message_mp3 else R.raw.info_message_ogg
        val am = context.getSystemService(AudioManager::class.java)
        val inCall = am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION
        if (inCall && s.infoMessageSpeaker) {
            am.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }?.let {
                speakerWasSet = am.setCommunicationDevice(it)
            }
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(if (inCall) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        player = (if (msg.builtIn) MediaPlayer.create(context, res, attrs, am.generateAudioSessionId())
            else runCatching {
                MediaPlayer().apply { setAudioAttributes(attrs); setDataSource(msg.file); prepare() }
            }.getOrNull())?.apply {
            setOnCompletionListener { stop(context) }
            start()
        }
        _playing.value = player != null
    }

    fun stop(context: Context) {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        if (speakerWasSet) {
            context.getSystemService(AudioManager::class.java).clearCommunicationDevice()
            speakerWasSet = false
        }
        _playing.value = false
    }
}

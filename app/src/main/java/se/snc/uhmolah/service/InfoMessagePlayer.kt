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
 * Telefonsamtal: appen är systemapp via rotmodulen (MODIFY_PHONE_STATE) och spelar meddelandet direkt in i
 * samtalet – till telefonins sändning (uplink, enhet TYPE_TELEPHONY) – så att motparten hör det tydligt. Samtidigt
 * spelas det tyst i luren så att man själv hör det.
 *
 * WhatsApp och andra appsamtal (eller om telefonen saknar sändningsvägen): ljudet kan inte läggas in i en annan
 * apps samtal. Då slås högtalaren på (kan stängas av) så att motparten hör det via mikrofonen; samtalets
 * ekosläckning kan dämpa det. Högtalaren återställs efteråt.
 */
object InfoMessagePlayer {
    private var player: MediaPlayer? = null
    /** Samma meddelande i luren medan det spelas in i samtalet, så att man själv hör det. */
    private var monitor: MediaPlayer? = null

    /** Telefonins sändning (uplink) – finns under ett vanligt telefonsamtal på telefoner som stöder det. */
    private fun telephonyTx(am: AudioManager): AudioDeviceInfo? =
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_TELEPHONY }

    /** Sant när meddelandet senast spelades in i samtalet (inte via högtalaren). */
    @Volatile var intoCall: Boolean = false
        private set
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
        // Vanligt telefonsamtal: spela direkt in i samtalet om telefonen har sändningsvägen
        val tx = if (am.mode == AudioManager.MODE_IN_CALL) telephonyTx(am) else null
        intoCall = tx != null
        if (inCall && tx == null && s.infoMessageSpeaker) {
            am.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }?.let {
                speakerWasSet = am.setCommunicationDevice(it)
            }
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(if (inCall) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        fun make(a: AudioAttributes): MediaPlayer? = if (msg.builtIn) MediaPlayer.create(context, res, a, am.generateAudioSessionId())
            else runCatching { MediaPlayer().apply { setAudioAttributes(a); setDataSource(msg.file); prepare() } }.getOrNull()
        if (tx != null) {
            val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            player = make(media)?.apply {
                runCatching { setPreferredDevice(tx) }
                setOnCompletionListener { stop(context) }
            }
            // I luren för en själv (lägre volym)
            monitor = make(attrs)?.apply { setVolume(0.35f, 0.35f) }
            player?.start(); monitor?.start()
        } else {
            player = make(attrs)?.apply {
                setOnCompletionListener { stop(context) }
                start()
            }
        }
        _playing.value = player != null
    }

    fun stop(context: Context) {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        monitor?.let { runCatching { it.stop() }; it.release() }
        monitor = null
        if (speakerWasSet) {
            context.getSystemService(AudioManager::class.java).clearCommunicationDevice()
            speakerWasSet = false
        }
        _playing.value = false
    }
}

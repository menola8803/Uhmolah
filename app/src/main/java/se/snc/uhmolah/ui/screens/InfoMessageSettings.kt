package se.snc.uhmolah.ui.screens

import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.service.InfoMessage
import se.snc.uhmolah.service.InfoMessagePlayer
import se.snc.uhmolah.service.InfoMessages
import se.snc.uhmolah.service.InfoMessages.activeInfoMessageId
import se.snc.uhmolah.service.InfoMessages.followAppLanguage
import se.snc.uhmolah.ui.Choice
import se.snc.uhmolah.ui.GoldButton
import se.snc.uhmolah.ui.Label
import se.snc.uhmolah.ui.PlainButton
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.sideScrollbar
import se.snc.uhmolah.ui.theme.LocalUhm
import java.io.File
import java.util.UUID

/**
 * Inställningar › Debitering › Informationsmeddelanden:
 *  - Standardmeddelandet (engelska, vd:ns direktiv) finns alltid överst och är låst.
 *  - Egna meddelanden: namn, språk, egen textruta och egen ljudfil (vald från telefonen eller inspelad här).
 *  - Följ appens språk (standard): meddelandet på appens språk spelas, annars standardmeddelandet.
 *    Stängs det av väljer man själv med Använd.
 */
/** Osparade val för informationsmeddelandet; skrivs när man trycker Spara i Debitering. */
class InfoMessageDraft(ctx: android.content.Context) {
    private val settings = AppSettings(ctx)
    private val initial = listOf<Any>(ctx.followAppLanguage, ctx.activeInfoMessageId, settings.infoMessageFormat, settings.infoMessageAuto, settings.infoMessageSpeaker)
    var follow by mutableStateOf(ctx.followAppLanguage)
    var activeId by mutableStateOf(ctx.activeInfoMessageId)
    var format by mutableStateOf(settings.infoMessageFormat)
    var auto by mutableStateOf(settings.infoMessageAuto)
    var speaker by mutableStateOf(settings.infoMessageSpeaker)
    private var saved by mutableStateOf(initial)
    val dirty: Boolean get() = listOf<Any>(follow, activeId, format, auto, speaker) != saved
    fun save(ctx: android.content.Context) {
        ctx.followAppLanguage = follow; ctx.activeInfoMessageId = activeId
        settings.infoMessageFormat = format; settings.infoMessageAuto = auto; settings.infoMessageSpeaker = speaker
        saved = listOf(follow, activeId, format, auto, speaker)
    }
}

@Composable
fun InfoMessageSettings(draft: InfoMessageDraft) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var msgs by remember { mutableStateOf(InfoMessages.all(ctx)) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { InfoMessages.exportAll(ctx.applicationContext) } }
    }
    var editing by remember { mutableStateOf<InfoMessage?>(null) }
    // Meddelandet vars text ändras direkt i kortet, och den osparade texten.
    var textEditId by remember { mutableStateOf<String?>(null) }
    var textDraft by remember { mutableStateOf("") }
    var msgStatus by remember { mutableStateOf<String?>(null) }
    val playing by InfoMessagePlayer.playing.collectAsState()
    fun refresh() { msgs = InfoMessages.all(ctx) }
    // Meddelandet som spelas med de (osparade) valen i menyn.
    val activeId = if (draft.follow) {
        val lang = if (settings.language == "en") "en" else "sv"
        (msgs.firstOrNull { it.lang == lang } ?: msgs.first()).id
    } else (msgs.firstOrNull { it.id == draft.activeId } ?: msgs.first()).id

    editing?.let { e ->
        MessageEditor(e, onCancel = { editing = null }, onSave = { m ->
            InfoMessages.save(ctx, m); editing = null; refresh()
            msgStatus = ctx.getString(R.string.info_message_saved, m.name)
        })
        return
    }

    UhmCard {
        Text(stringResource(R.string.info_message), fontWeight = FontWeight.ExtraBold, color = c.ink)
        Label(stringResource(R.string.info_message_sub))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.info_message_follow), color = c.ink, fontWeight = FontWeight.Bold)
                Label(stringResource(R.string.info_message_follow_sub))
            }
            Switch(draft.follow, { draft.follow = it })
        }
    }

    msgs.forEach { m ->
        UhmCard(highlight = m.id == activeId) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f))
                if (m.id == activeId) Text(stringResource(R.string.signature_in_use), color = c.ok, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
            Label(
                (if (m.builtIn) "🔒 " + stringResource(R.string.info_message_locked) else File(m.file ?: "").extension.ifBlank { "audio" }) +
                    " · " + langLabel(m.lang) + durationText(m) +
                    (if (m.builtIn && InfoMessages.isBuiltInTextEdited(ctx)) " · " + stringResource(R.string.info_message_text_edited) else "")
            )
            if (textEditId == m.id) {
                // Ändra texten: Spara, Ångra (tillbaka till sparad text) och för standard Återställ original.
                androidx.compose.material3.OutlinedTextField(textDraft, { textDraft = it },
                    label = { Text(stringResource(R.string.info_message_text_label)) }, minLines = 8, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlainButton(stringResource(R.string.info_message_undo), Modifier.weight(1f)) { textDraft = m.text }
                    se.snc.uhmolah.ui.GoldOutlineButton(stringResource(R.string.save), Modifier.weight(1f)) {
                        InfoMessages.setText(ctx, m.id, textDraft.trim()); textEditId = null; refresh()
                        msgStatus = ctx.getString(R.string.info_message_text_saved, m.name)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlainButton(stringResource(R.string.cancel), Modifier.weight(1f)) { textEditId = null }
                    if (m.builtIn) PlainButton(stringResource(R.string.info_message_restore), Modifier.weight(1f)) {
                        InfoMessages.resetBuiltInText(ctx); textEditId = null; refresh()
                        msgStatus = ctx.getString(R.string.info_message_text_restored)
                    }
                }
                return@UhmCard
            }
            // Hela texten i en ruta som kan scrollas.
            val textScroll = rememberScrollState()
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .border(1.dp, c.line, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .sideScrollbar(textScroll, thumb = c.gold, track = c.line)
                    .verticalScroll(textScroll)
                    .padding(start = 12.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
            ) {
                Text(m.text, color = c.ink, fontSize = 13.sp, lineHeight = 18.sp, fontStyle = FontStyle.Italic)
            }
            if (m.builtIn) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(".ogg (Opus)", draft.format == "ogg", Modifier.weight(1f), singleLine = true) { draft.format = "ogg" }
                Choice(".mp3", draft.format == "mp3", Modifier.weight(1f), singleLine = true) { draft.format = "mp3" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!draft.follow && m.id != activeId) PlainButton(stringResource(R.string.signature_use), Modifier.weight(1f)) {
                    draft.activeId = m.id
                }
                PlainButton(stringResource(R.string.info_message_edit_text), Modifier.weight(1f)) { textEditId = m.id; textDraft = m.text; msgStatus = null }
                if (!m.builtIn) PlainButton(stringResource(R.string.change), Modifier.weight(1f)) { editing = m }
                PlainButton(if (playing && m.id == activeId) "■" else "▶", Modifier.weight(1f)) {
                    // Provlyssna: spela just detta meddelande
                    val prev = ctx.activeInfoMessageId; val prevFollow = ctx.followAppLanguage; val prevFormat = settings.infoMessageFormat
                    ctx.followAppLanguage = false; ctx.activeInfoMessageId = m.id; settings.infoMessageFormat = draft.format
                    InfoMessagePlayer.toggle(ctx)
                    ctx.followAppLanguage = prevFollow; ctx.activeInfoMessageId = prev; settings.infoMessageFormat = prevFormat
                }
            }
            if (!m.builtIn) PlainButton(stringResource(R.string.delete)) {
                InfoMessages.remove(ctx, m.id); if (draft.activeId == m.id) draft.activeId = InfoMessages.BUILT_IN_ID; refresh()
                msgStatus = ctx.getString(R.string.info_message_removed, m.name)
            }
        }
    }
    msgStatus?.let { Text("✓ $it", color = c.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
    GoldButton(stringResource(R.string.info_message_add)) {
        editing = InfoMessage(UUID.randomUUID().toString(), "", "", file = "", lang = if (settings.language == "en") "en" else "sv")
    }

    UhmCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.info_message_auto), color = c.ink, fontWeight = FontWeight.Bold)
                Label(stringResource(R.string.info_message_auto_sub))
            }
            Switch(draft.auto, { draft.auto = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.info_message_speaker), color = c.ink, fontWeight = FontWeight.Bold)
                Label(stringResource(R.string.info_message_speaker_sub))
            }
            Switch(draft.speaker, { draft.speaker = it })
        }
    }
}

@Composable
private fun langLabel(lang: String) = stringResource(
    when (lang) { "en" -> R.string.lang_english; "sv" -> R.string.lang_swedish; else -> R.string.lang_other }
)

private fun durationText(m: InfoMessage): String {
    val f = m.file?.takeIf { it.isNotBlank() } ?: return ""
    val ms = runCatching { MediaMetadataRetriever().use { it.setDataSource(f); it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() } }.getOrNull() ?: return ""
    return " · ${(ms + 500) / 1000} s"
}

/** Nytt eller ändrat eget meddelande: namn, språk, textruta och ljudfil (välj eller spela in). */
@Composable
private fun MessageEditor(start: InfoMessage, onCancel: () -> Unit, onSave: (InfoMessage) -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(start.name) }
    var lang by remember { mutableStateOf(start.lang) }
    var text by remember { mutableStateOf(start.text) }
    var file by remember { mutableStateOf(start.file.orEmpty()) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var error by remember { mutableStateOf("") }
    DisposableEffect(Unit) { onDispose { recorder?.let { runCatching { it.stop() }; it.release() } } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) InfoMessages.importAudio(ctx, uri)?.let { file = it; error = "" }
    }

    UhmCard(highlight = true) {
        Text(stringResource(if (start.name.isBlank()) R.string.info_message_new else R.string.info_message_edit), fontWeight = FontWeight.ExtraBold, color = c.ink)
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.info_message_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Label(stringResource(R.string.info_message_lang))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("sv" to R.string.lang_swedish, "en" to R.string.lang_english, "other" to R.string.lang_other).forEach { (k, l) ->
                Choice(stringResource(l), lang == k, Modifier.weight(1f), singleLine = true) { lang = k }
            }
        }
        OutlinedTextField(text, { text = it }, label = { Text(stringResource(R.string.info_message_text_label)) }, minLines = 6, modifier = Modifier.fillMaxWidth())
        Label(stringResource(R.string.info_message_audio))
        Text(if (file.isBlank()) stringResource(R.string.info_message_no_audio) else "♪ " + File(file).name, color = if (file.isBlank()) c.mute else c.ink, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton(stringResource(R.string.info_message_pick), Modifier.weight(1f)) { pick.launch(arrayOf("audio/*")) }
            PlainButton(stringResource(if (recorder == null) R.string.info_message_record else R.string.info_message_record_stop), Modifier.weight(1f)) {
                val r = recorder
                if (r == null) {
                    // Spela in med mikrofonen (.ogg, Opus 32 kbit/s) medan texten läses upp
                    val f = InfoMessages.newRecordingFile(ctx)
                    recorder = runCatching {
                        MediaRecorder(ctx).apply {
                            setAudioSource(MediaRecorder.AudioSource.MIC)
                            setOutputFormat(MediaRecorder.OutputFormat.OGG); setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                            setAudioEncodingBitRate(32_000); setAudioSamplingRate(48_000); setAudioChannels(1)
                            setOutputFile(f.path); prepare(); start()
                        }
                    }.onSuccess { file = f.path }.getOrNull()
                    if (recorder == null) error = ctx.getString(R.string.info_message_record_failed)
                } else { runCatching { r.stop() }; r.release(); recorder = null }
            }
        }
        if (error.isNotEmpty()) Text(error, color = c.warn, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton(stringResource(R.string.cancel), Modifier.weight(1f), onCancel)
            se.snc.uhmolah.ui.GoldOutlineButton(stringResource(R.string.save), Modifier.weight(1f)) {
                if (file.isBlank()) error = ctx.getString(R.string.info_message_need_audio)
                else onSave(start.copy(name = name.ifBlank { ctx.getString(R.string.info_message_custom_name) }, lang = lang, text = text, file = file))
            }
        }
    }
}

package se.snc.uhmolah.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import se.snc.uhmolah.domain.CaseRecord

/** Pågående och senast slutförda ärende, delat mellan tjänster och skärmar. */
object RecordingSession {
    private val _current = MutableStateFlow<CaseRecord?>(null)
    val current: StateFlow<CaseRecord?> = _current.asStateFlow()

    private val _lastFinished = MutableStateFlow<CaseRecord?>(null)
    val lastFinished: StateFlow<CaseRecord?> = _lastFinished.asStateFlow()

    val isRecording: Boolean get() = _current.value != null

    fun start(record: CaseRecord) { _current.value = record }

    fun update(transform: (CaseRecord) -> CaseRecord) {
        _current.value = _current.value?.let(transform)
    }

    fun finish(record: CaseRecord) {
        _current.value = null
        _lastFinished.value = record
    }

    /** Samtalet besvarades inte: ärendet tas bort. */
    @Volatile var lastCancelled: CaseRecord? = null
        private set

    fun clear() {
        lastCancelled = _current.value
        _current.value = null
    }

    /** Ärendet som visas i Avtal/Dela, t.ex. valt i Arkivet. */
    fun show(record: CaseRecord) { _lastFinished.value = record }
}

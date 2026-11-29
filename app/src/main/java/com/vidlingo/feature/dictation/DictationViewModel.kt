package com.vidlingo.feature.dictation

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ListeningBlindSpotDao
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.mastery.ClipBoundary
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.storage.XpManager
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.feature.analysis.WordInfo
import com.vidlingo.feature.cloze.ClozeGenerator
import com.vidlingo.feature.cloze.ClozeResult
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DictationPhase { IDLE, PLAYING, INPUT, RESULT }
enum class DictationMode { BLANK, FULL }

@HiltViewModel
class DictationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val srsRepository: SrsRepository,
    private val blindSpotDao: ListeningBlindSpotDao,
    private val settingsRepository: SettingsRepository,
    private val masteryProvider: UserMasteryProvider,
    private val dispatchers: DispatcherProvider,
    private val xpManager: XpManager,
) : ViewModel() {
    private val player by lazy { ExoPlayer.Builder(context).build() }

    /** 完美拼写时发一次 +XP 事件，播放页据此弹出正向反馈。 */
    private val _xpGained = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val xpGained: SharedFlow<Int> = _xpGained.asSharedFlow()

    /**
     * v3.5：每轮听写提交后广播本轮错词数量。
     * 播放页据此弹出「数据流向」提示（错词已加入生词本）。
     */
    private val _roundCompleted = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val roundCompleted: SharedFlow<Int> = _roundCompleted.asSharedFlow()

    private val _phase = MutableStateFlow(DictationPhase.IDLE)
    val phase: StateFlow<DictationPhase> = _phase.asStateFlow()

    private val _mode = MutableStateFlow(DictationMode.BLANK)
    val mode: StateFlow<DictationMode> = _mode.asStateFlow()

    private val _passes = MutableStateFlow(2)
    val passes: StateFlow<Int> = _passes.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    private val _cues = MutableStateFlow<List<Cue>>(emptyList())
    val cues: StateFlow<List<Cue>> = _cues.asStateFlow()

    private val _currentCue = MutableStateFlow<Cue?>(null)
    val currentCue: StateFlow<Cue?> = _currentCue.asStateFlow()

    private val _results = MutableStateFlow<List<TokenResult>>(emptyList())
    val results: StateFlow<List<TokenResult>> = _results.asStateFlow()

    private val _blankResult = MutableStateFlow<ClozeResult?>(null)
    val blankResult: StateFlow<ClozeResult?> = _blankResult.asStateFlow()

    private val _includeSentence = MutableStateFlow(false)
    val includeSentence: StateFlow<Boolean> = _includeSentence.asStateFlow()

    private val _streak = MutableStateFlow(0)
    val streak: StateFlow<Int> = _streak.asStateFlow()

    private var mediaItemId = ""
    private var mediaUri = ""

    fun setup(mediaId: String, cueList: List<Cue>) {
        mediaItemId = mediaId
        _cues.value = cueList
        viewModelScope.launch(dispatchers.io) {
            mediaUri = mediaRepository.getById(mediaId)?.uri.orEmpty()
        }
    }

    fun setMode(value: DictationMode) {
        _mode.value = value
    }

    fun setPasses(value: Int) {
        _passes.value = value.coerceIn(1, 3)
    }

    fun setSpeed(value: Float) {
        _speed.value = value.coerceIn(0.75f, 1.5f)
        player.playbackParameters = PlaybackParameters(_speed.value, 1f)
    }

    fun toggleSentenceOption() {
        _includeSentence.value = !_includeSentence.value
    }

    fun onInputChange(value: String) {
        _input.value = value
    }

    fun start(cue: Cue) {
        _currentCue.value = cue
        _input.value = ""
        _results.value = emptyList()
        viewModelScope.launch(dispatchers.io) {
            if (mediaUri.isBlank()) {
                mediaUri = mediaRepository.getById(mediaItemId)?.uri.orEmpty()
            }
            _blankResult.value = ClozeGenerator.generate(cue.en, emptyList(), masteryProvider)
            playCue(cue, slow = false)
        }
    }

    fun replay(slow: Boolean) {
        val cue = _currentCue.value ?: return
        playCue(cue, slow)
    }

    private fun playCue(cue: Cue, slow: Boolean) {
        if (mediaUri.isBlank()) return
        _phase.value = DictationPhase.PLAYING
        viewModelScope.launch(Dispatchers.Main) {
            val speed = if (slow) 0.75f else _speed.value
            player.playbackParameters = PlaybackParameters(speed, 1f)
            player.setMediaItem(androidx.media3.common.MediaItem.fromUri(Uri.parse(mediaUri)))
            player.prepare()
            repeat(_passes.value) { pass ->
                player.seekTo(cue.startMs)
                player.playWhenReady = true
                while (player.isPlaying && player.currentPosition < cue.endMs) delay(20)
                player.pause()
                if (pass < _passes.value - 1) delay(600)
            }
            delay(300)
            _phase.value = DictationPhase.INPUT
        }
    }

    fun playWord(word: String, cue: Cue) {
        if (mediaUri.isBlank()) return
        viewModelScope.launch(Dispatchers.Main) {
            val startIndex = cue.en.indexOf(word, ignoreCase = true).takeIf { it >= 0 } ?: 0
            val range = ClipBoundary.forWord(
                cue.startMs, cue.endMs, cue.en,
                startIndex, (startIndex + word.length).coerceAtMost(cue.en.length),
            )
            player.playbackParameters = PlaybackParameters(1f, 1f)
            player.seekTo(range.startMs)
            player.playWhenReady = true
            while (player.isPlaying && player.currentPosition < range.endMs) delay(20)
            player.pause()
        }
    }

    fun submit() {
        val cue = _currentCue.value ?: return
        val expected = cue.en
        val actual = _input.value
        viewModelScope.launch(dispatchers.io) {
            val scored = DictationScorer.score(expected, actual)
            _results.value = scored

            val now = System.currentTimeMillis()
            val wrongWords = scored
                .filter { it.status != TokenStatus.CORRECT && it.expected.isNotBlank() }
                .map { it.expected }
                .distinct()
            wrongWords.forEach { word ->
                srsRepository.addWordCard(
                    WordInfo(word, "", word, ""),
                    mediaItemId, cue, now, source = "dictation",
                )
            }
            scored.filter { it.status != TokenStatus.CORRECT && it.expected.isNotBlank() }.forEach { token ->
                if (token.status == TokenStatus.PHONETIC && token.note.isNotBlank()) {
                    val type = token.note.substringBefore("：")
                    val startIndex = cue.en.indexOf(token.expected, ignoreCase = true)
                        .takeIf { it >= 0 } ?: 0
                    val range = ClipBoundary.forWord(
                        cue.startMs, cue.endMs, cue.en,
                        startIndex, (startIndex + token.expected.length).coerceAtMost(cue.en.length),
                    )
                    blindSpotDao.upsert(
                        id = "$type:${token.expected.lowercase()}",
                        type = type,
                        wrong = token.actual.orEmpty(),
                        correct = token.expected,
                        now = now,
                        mediaItemId = mediaItemId,
                        contextSentence = cue.en,
                        clipStartMs = range.startMs,
                        clipEndMs = range.endMs,
                    )
                }
            }
            if (_includeSentence.value) {
                srsRepository.addSentenceCard(cue.zh, mediaItemId, cue, now, source = "dictation")
            }

            val allCorrect = scored.all { it.status == TokenStatus.CORRECT }
            val hash = com.vidlingo.feature.analysis.AnalysisJson.hash(expected)
            val nextStreak = if (allCorrect) settingsRepository.dictationStreak(hash) + 1 else 0
            settingsRepository.setDictationStreak(hash, nextStreak)
            _streak.value = nextStreak
            if (allCorrect) {
                xpManager.addXp(XpManager.XP_DICTATION_PERFECT)
                _xpGained.tryEmit(XpManager.XP_DICTATION_PERFECT)
            }
            // v3.5：广播本轮错词数，供播放页提示「错词已加入生词本」。
            _roundCompleted.tryEmit(wrongWords.size)
            _phase.value = DictationPhase.RESULT
        }
    }

    fun next() {
        val cue = _currentCue.value ?: return
        val index = _cues.value.indexOfFirst { it.startMs == cue.startMs }
        val nextCue = _cues.value.drop(index + 1).firstOrNull { candidate ->
            candidate !== cue
        }
        if (nextCue == null) {
            _phase.value = DictationPhase.IDLE
            return
        }
        start(nextCue)
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}

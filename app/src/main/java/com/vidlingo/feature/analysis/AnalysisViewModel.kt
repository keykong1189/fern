package com.vidlingo.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidlingo.core.mastery.QuickGloss
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Loading : AnalysisUiState
    data object Offline : AnalysisUiState
    /** v2.5：离线基础模式，result 有内容但只含 CEFR 词级标注。 */
    data object OfflineBasic : AnalysisUiState
    data class Failed(val reason: String) : AnalysisUiState
    data object Done : AnalysisUiState
}

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    private val repository: AnalysisRepository,
    private val srsRepository: SrsRepository,
    private val quickGlossRepository: QuickGlossRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val state: StateFlow<AnalysisUiState> = _state.asStateFlow()

    private val _result = MutableStateFlow<AnalysisResult?>(null)
    val result: StateFlow<AnalysisResult?> = _result.asStateFlow()

    private val _wordLookup = MutableStateFlow<WordLookup?>(null)
    val wordLookup: StateFlow<WordLookup?> = _wordLookup.asStateFlow()

    /** v3.4.1：字幕点词后的轻量浮层；不触发完整 AI 分析。 */
    private val _quickGloss = MutableStateFlow<QuickGloss?>(null)
    val quickGloss: StateFlow<QuickGloss?> = _quickGloss.asStateFlow()

    private var lastSentence = ""

    fun analyze(sentence: String) {
        if (sentence.isBlank()) return
        lastSentence = sentence
        _state.value = AnalysisUiState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = when (val outcome = repository.analyze(sentence)) {
                is AnalysisOutcome.CacheHit -> {
                    _result.value = outcome.result
                    AnalysisUiState.Done
                }
                is AnalysisOutcome.NetworkHit -> {
                    _result.value = outcome.result
                    AnalysisUiState.Done
                }
                is AnalysisOutcome.LocalFallback -> {
                    _result.value = outcome.result
                    AnalysisUiState.OfflineBasic
                }
                AnalysisOutcome.Offline -> AnalysisUiState.Offline
                is AnalysisOutcome.Failed -> AnalysisUiState.Failed(outcome.reason)
            }
        }
    }

    fun retry() {
        if (lastSentence.isBlank()) return
        val sentence = lastSentence
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = AnalysisUiState.Loading
            when (val outcome = repository.retry(sentence)) {
                is AnalysisOutcome.CacheHit, is AnalysisOutcome.NetworkHit -> {
                    _result.value = when (outcome) {
                        is AnalysisOutcome.CacheHit -> outcome.result
                        is AnalysisOutcome.NetworkHit -> outcome.result
                        else -> null
                    }
                    _state.value = AnalysisUiState.Done
                }
                is AnalysisOutcome.LocalFallback -> {
                    _result.value = outcome.result
                    _state.value = AnalysisUiState.OfflineBasic
                }
                AnalysisOutcome.Offline -> _state.value = AnalysisUiState.Offline
                is AnalysisOutcome.Failed -> _state.value = AnalysisUiState.Failed(outcome.reason)
            }
        }
    }

    fun clearCurrentCache() {
        if (lastSentence.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearCache(lastSentence)
            _result.value = null
            _state.value = AnalysisUiState.Idle
        }
    }

    /** v3.4.1：点词即译，只查本地缓存/词典；结果直接驱动轻量浮层。 */
    fun showQuickGloss(word: String, sentence: String = "", contextZh: String = "") {
        if (word.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _quickGloss.value = quickGlossRepository.resolve(word, sentence, contextZh)
        }
    }

    fun dismissQuickGloss() {
        _quickGloss.value = null
    }

    /** 从轻量浮层进入完整分析：先收起浮层，再复用原有查词链路。 */
    fun openFullLookup(word: String, mediaItemId: String) {
        _quickGloss.value = null
        lookupWord(word, mediaItemId)
    }

    fun lookupWord(word: String, mediaItemId: String) {
        if (word.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _wordLookup.value = repository.lookupWord(word, mediaItemId)
        }
    }

    /**
     * 收藏单词到 SRS（生词本 + 复习队列）。
     * [onSaved] 回传新建的卡片 id，供「数据流向」提示跳转到具体复习卡。
     */
    fun favoriteWord(word: WordInfo, mediaItemId: String, cue: Cue, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = srsRepository.addWordCard(word, mediaItemId, cue, System.currentTimeMillis())
            onSaved(id)
        }
    }

    fun favoriteSentence(
        translation: String,
        mediaItemId: String,
        cue: Cue,
        onSaved: (String) -> Unit = {},
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = srsRepository.addSentenceCard(translation, mediaItemId, cue, System.currentTimeMillis())
            onSaved(id)
        }
    }

    fun dismissWordLookup() {
        _wordLookup.value = null
    }
}

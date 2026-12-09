package com.vidlingo.feature.cloze

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidlingo.core.database.Rating
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.feature.analysis.WordInfo
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ClozeViewModel @Inject constructor(
    private val masteryProvider: UserMasteryProvider,
    private val srsRepository: SrsRepository,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val _result = MutableStateFlow<ClozeResult?>(null)
    val result: StateFlow<ClozeResult?> = _result.asStateFlow()

    private val _mode = MutableStateFlow(ClozeMode.CONTENT)
    val mode: StateFlow<ClozeMode> = _mode.asStateFlow()

    fun setMode(mode: ClozeMode) {
        _mode.value = mode
    }

    fun generate(sentence: String, words: List<WordInfo>) {
        viewModelScope.launch(dispatchers.io) {
            _result.value = ClozeGenerator.generate(sentence, words, masteryProvider, _mode.value)
        }
    }

    fun onRevealed(word: String, mediaItemId: String, cue: Cue) {
        ClozeTelemetry.markRevealed(word)
        viewModelScope.launch(dispatchers.io) {
            srsRepository.recordClozeFailure(word, mediaItemId, cue, System.currentTimeMillis())
        }
    }
}

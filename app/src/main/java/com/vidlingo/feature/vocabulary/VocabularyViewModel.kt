package com.vidlingo.feature.vocabulary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidlingo.core.dispatchers.DispatcherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VocabularyViewModel @Inject constructor(
    private val repository: VocabularyRepository,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val _sort = MutableStateFlow(WordSortMode.RECENT)
    val sort: StateFlow<WordSortMode> = _sort.asStateFlow()

    private val _words = MutableStateFlow<List<VocabularyWordItem>>(emptyList())
    val words: StateFlow<List<VocabularyWordItem>> = _words.asStateFlow()

    private val _summary = MutableStateFlow("")
    val summary: StateFlow<String> = _summary.asStateFlow()

    private val _detail = MutableStateFlow<WordDetailUi?>(null)
    val detail: StateFlow<WordDetailUi?> = _detail.asStateFlow()

    private val _blindTypes = MutableStateFlow<List<BlindSpotTypeUi>>(emptyList())
    val blindTypes: StateFlow<List<BlindSpotTypeUi>> = _blindTypes.asStateFlow()

    private val _headline = MutableStateFlow(BlindSpotInsight.headline(null))
    val headline: StateFlow<String> = _headline.asStateFlow()

    private val _selectedType = MutableStateFlow<String?>(null)
    val selectedType: StateFlow<String?> = _selectedType.asStateFlow()

    private val _blindRecords = MutableStateFlow<List<BlindSpotRecordUi>>(emptyList())
    val blindRecords: StateFlow<List<BlindSpotRecordUi>> = _blindRecords.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(dispatchers.io) { loadWords() }
        viewModelScope.launch(dispatchers.io) { loadBlindSpots() }
    }

    fun setSort(mode: WordSortMode) {
        _sort.value = mode
        viewModelScope.launch(dispatchers.io) { loadWords() }
    }

    fun openWord(word: String) {
        viewModelScope.launch(dispatchers.io) { _detail.value = repository.wordDetail(word) }
    }

    fun closeWord() {
        _detail.value = null
    }

    fun forgetWord(word: String) {
        viewModelScope.launch(dispatchers.io) {
            repository.forgetWord(word, System.currentTimeMillis())
            _detail.value = repository.wordDetail(word)
            loadWords()
        }
    }

    fun selectType(type: String?) {
        _selectedType.value = type
        if (type == null) {
            _blindRecords.value = emptyList()
            return
        }
        viewModelScope.launch(dispatchers.io) { _blindRecords.value = repository.blindSpotRecords(type) }
    }

    private suspend fun loadWords() {
        val items = WordSorter.sort(repository.wordItems(), _sort.value, System.currentTimeMillis())
        _words.value = items
        val covered = repository.coveredMediaCount()
        _summary.value = "收录 ${items.size} 词 · 覆盖 $covered 集"
    }

    private suspend fun loadBlindSpots() {
        val types = repository.blindSpotTypes()
        _blindTypes.value = types
        val top = types.firstOrNull()?.let { type ->
            BlindSpotAggregate(type.type, type.totalCount, type.percent, type.topExample)
        }
        _headline.value = BlindSpotInsight.headline(top)
    }
}

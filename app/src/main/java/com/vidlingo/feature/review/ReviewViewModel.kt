package com.vidlingo.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.XpManager
import com.vidlingo.core.storage.XpState
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val srsRepository: SrsRepository,
    private val mediaRepository: MediaRepository,
    private val dispatchers: DispatcherProvider,
    private val xpManager: XpManager,
) : ViewModel() {
    private val now = MutableStateFlow(System.currentTimeMillis())
    private val _reviewedToday = MutableStateFlow(0)
    val reviewedToday: StateFlow<Int> = _reviewedToday.asStateFlow()

    /**
     * v3.5：玩家点「去复习」时带上目标词，复习页优先展示该词的卡片而不是队列第一张。
     * 同时刷新到期时间基准——刚收藏的卡片 dueAt 就是此刻，不刷新会看不到。
     */
    private val _focusWord = MutableStateFlow<String?>(null)

    fun focusWord(word: String?) {
        _focusWord.value = word
        now.value = System.currentTimeMillis()
    }

    val xpState: StateFlow<XpState> = xpManager.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), XpState())

    val dueCount: StateFlow<Int> = now
        .flatMapLatest { srsRepository.dueCount(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val currentCard: StateFlow<ReviewCard?> = now
        .flatMapLatest { srsRepository.dueCards(it) }
        .combine(_focusWord) { cards, focus ->
            if (focus.isNullOrBlank()) {
                cards.firstOrNull()
            } else {
                // 优先展示目标词对应的卡片；找不到就退回队列第一张，避免空白页。
                cards.firstOrNull { it.front.equals(focus, ignoreCase = true) } ?: cards.firstOrNull()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currentUri: StateFlow<String> = currentCard
        .flatMapLatest { card ->
            flow {
                emit(card?.let { mediaRepository.getById(it.mediaItemId)?.uri }.orEmpty())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun grade(card: ReviewCard, rating: Rating) {
        viewModelScope.launch(dispatchers.io) {
            srsRepository.grade(card.id, rating, System.currentTimeMillis())
            xpManager.addXp(xpForRating(rating))
            _reviewedToday.value += 1
            now.value = System.currentTimeMillis()
        }
    }

    companion object {
        fun xpForRating(rating: Rating): Int = when (rating) {
            Rating.AGAIN -> 1
            Rating.HARD -> 2
            Rating.GOOD -> 4
            Rating.EASY -> 6
        }
    }
}

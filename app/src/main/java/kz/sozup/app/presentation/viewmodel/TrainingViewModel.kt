package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.usecase.GetTrainingWordsUseCase
import kz.sozup.app.domain.usecase.GradeCardUseCase
import kz.sozup.app.domain.usecase.SpacedRepetitionScheduler
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.PronunciationPlayer
import javax.inject.Inject

sealed interface TrainingUiState {
    data object Loading : TrainingUiState
    data class Error(val error: AppError) : TrainingUiState

    /** Повторять нечего. [nextReviewAt] равен null, если словарь пуст. */
    data class Empty(val nextReviewAt: Long?) : TrainingUiState

    data class Card(
        val word: Word,
        val position: Int,
        val total: Int,
        /** Через сколько слово вернётся при каждой оценке. */
        val intervals: Map<ReviewGrade, Long>,
        val isFlipped: Boolean = false,
        val isSaving: Boolean = false,
        val saveError: AppError? = null,
    ) : TrainingUiState

    data class Finished(val answers: Map<ReviewGrade, Int>) : TrainingUiState {
        val total: Int get() = answers.values.sum()
        val successful: Int get() = answers.filterKeys { it.isSuccessful }.values.sum()
        val successPercent: Int get() = if (total == 0) 0 else successful * 100 / total
    }
}

@HiltViewModel
class TrainingViewModel @Inject constructor(
    private val getTrainingWords: GetTrainingWordsUseCase,
    private val gradeCard: GradeCardUseCase,
    private val scheduler: SpacedRepetitionScheduler,
    private val player: PronunciationPlayer,
) : ViewModel() {

    private val _state = MutableStateFlow<TrainingUiState>(TrainingUiState.Loading)
    val state: StateFlow<TrainingUiState> = _state.asStateFlow()
    val playback: StateFlow<PlaybackState> = player.state

    private var words: List<Word> = emptyList()
    private var sessionId: Long? = null
    private val answers = mutableMapOf<ReviewGrade, Int>()

    init {
        start()
    }

    /** Начинает новую тренировку из слов, срок которых подошёл. */
    fun start() {
        _state.value = TrainingUiState.Loading
        sessionId = null
        answers.clear()
        viewModelScope.launch {
            _state.value = when (val result = storageCall { getTrainingWords() }) {
                is DataResult.Failure -> TrainingUiState.Error(result.error)
                is DataResult.Success -> {
                    words = result.data
                    if (words.isEmpty()) emptyState() else cardAt(0)
                }
            }
        }
    }

    fun flip() = updateCard { it.copy(isFlipped = !it.isFlipped) }

    fun grade(grade: ReviewGrade) {
        val card = _state.value as? TrainingUiState.Card ?: return
        // Оценка доступна только после ответа, повторное нажатие не создаёт вторую запись.
        if (!card.isFlipped || card.isSaving) return
        updateCard { it.copy(isSaving = true, saveError = null) }
        player.stop()
        viewModelScope.launch {
            when (val result = storageCall { gradeCard(sessionId, card.word, grade) }) {
                is DataResult.Failure -> updateCard {
                    it.copy(isSaving = false, saveError = result.error)
                }
                is DataResult.Success -> {
                    sessionId = result.data
                    answers[grade] = (answers[grade] ?: 0) + 1
                    val next = card.position
                    _state.value = if (next < words.size) {
                        cardAt(next)
                    } else {
                        TrainingUiState.Finished(answers.toMap())
                    }
                }
            }
        }
    }

    fun playPronunciation() {
        val word = (_state.value as? TrainingUiState.Card)?.word ?: return
        player.play(word.word, word.audioUrl)
    }

    private suspend fun emptyState(): TrainingUiState =
        when (val next = storageCall { getTrainingWords.nextReviewAt() }) {
            is DataResult.Success -> TrainingUiState.Empty(next.data)
            is DataResult.Failure -> TrainingUiState.Error(next.error)
        }

    private fun cardAt(index: Int): TrainingUiState.Card {
        val word = words[index]
        return TrainingUiState.Card(
            word = word,
            position = index + 1,
            total = words.size,
            intervals = ReviewGrade.entries.associateWith {
                scheduler.intervalFor(word.learningStage, it)
            },
        )
    }

    private fun updateCard(transform: (TrainingUiState.Card) -> TrainingUiState.Card) {
        _state.update { if (it is TrainingUiState.Card) transform(it) else it }
    }

    override fun onCleared() = player.release()
}

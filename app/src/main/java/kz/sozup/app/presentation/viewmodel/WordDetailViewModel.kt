package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.domain.usecase.DeleteWordUseCase
import kz.sozup.app.presentation.navigation.WordDetailRoute
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.PronunciationPlayer
import javax.inject.Inject

@HiltViewModel
class WordDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: WordRepository,
    private val deleteWord: DeleteWordUseCase,
    private val player: PronunciationPlayer,
) : ViewModel() {

    private val wordId = savedStateHandle.toRoute<WordDetailRoute>().id
    private val source = RetryableSource()
    private val deletedEvents = Channel<Unit>(Channel.BUFFERED)

    val playback: StateFlow<PlaybackState> = player.state

    /** Сигнал закрыть экран после удаления. */
    val deleted: Flow<Unit> = deletedEvents.receiveAsFlow()

    val state: StateFlow<UiState<Word>> = source.states { repository.observeWord(wordId) }
        .map { state ->
            when (state) {
                is UiState.Success -> state.data?.let { UiState.Success(it) } ?: UiState.Empty
                is UiState.Error -> state
                UiState.Empty -> UiState.Empty
                UiState.Loading -> UiState.Loading
            }
        }
        .stateIn(viewModelScope, WhileUiSubscribed, UiState.Loading)

    fun retry() = source.retry()

    fun toggleFavorite(word: Word) {
        viewModelScope.launch { storageCall { repository.setFavorite(word.id, !word.isFavorite) } }
    }

    fun delete() {
        viewModelScope.launch {
            if (storageCall { deleteWord(wordId) } is DataResult.Success) deletedEvents.send(Unit)
        }
    }

    fun playPronunciation(word: Word) = player.play(word.word, word.audioUrl)

    override fun onCleared() = player.release()
}

package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.model.SaveWordResult
import kz.sozup.app.domain.model.WordDraft
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.domain.usecase.AddWordUseCase
import kz.sozup.app.domain.usecase.UpdateWordUseCase
import kz.sozup.app.presentation.navigation.WordEditRoute
import javax.inject.Inject

data class WordEditUiState(
    val isNew: Boolean,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val draft: WordDraft = WordDraft(word = "", translation = ""),
    val inputErrors: Set<InputError> = emptySet(),
    val duplicateId: Long? = null,
    val error: AppError? = null,
)

@HiltViewModel
class WordEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: WordRepository,
    private val addWord: AddWordUseCase,
    private val updateWord: UpdateWordUseCase,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<WordEditRoute>()
    private val savedEvents = Channel<Unit>(Channel.BUFFERED)
    private val _state = MutableStateFlow(
        WordEditUiState(
            isNew = route.id == null,
            draft = WordDraft(word = route.initialWord, translation = ""),
        ),
    )

    val state: StateFlow<WordEditUiState> = _state.asStateFlow()

    /** Сигнал закрыть экран после сохранения. */
    val saved: Flow<Unit> = savedEvents.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        val id = route.id ?: return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val word = (storageCall { repository.getWord(id) } as? DataResult.Success)?.data
            _state.update {
                if (word == null) {
                    it.copy(isLoading = false, error = AppError.STORAGE)
                } else {
                    it.copy(
                        isLoading = false,
                        draft = WordDraft(
                            word = word.word,
                            translation = word.translation,
                            transcription = word.transcription,
                            definition = word.definition,
                            example = word.example,
                            audioUrl = word.audioUrl,
                            partOfSpeech = word.partOfSpeech,
                        ),
                    )
                }
            }
        }
    }

    fun onDraftChange(draft: WordDraft) = _state.update {
        it.copy(draft = draft, inputErrors = emptySet(), duplicateId = null, error = null)
    }

    fun save() {
        if (_state.value.isSaving) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val draft = _state.value.draft
            val result = storageCall { route.id?.let { updateWord(it, draft) } ?: addWord(draft) }
            _state.update { it.copy(isSaving = false) }
            when (result) {
                is DataResult.Failure -> _state.update { it.copy(error = result.error) }
                is DataResult.Success -> handle(result.data)
            }
        }
    }

    private suspend fun handle(result: SaveWordResult) = when (result) {
        is SaveWordResult.Saved -> savedEvents.send(Unit)
        is SaveWordResult.Duplicate -> _state.update { it.copy(duplicateId = result.existingId) }
        is SaveWordResult.Invalid -> _state.update { it.copy(inputErrors = result.errors) }
        SaveWordResult.NotFound -> _state.update { it.copy(error = AppError.STORAGE) }
    }
}

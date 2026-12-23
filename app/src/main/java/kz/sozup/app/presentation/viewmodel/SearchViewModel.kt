package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.model.SaveWordResult
import kz.sozup.app.domain.model.WordDraft
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.domain.usecase.AddWordUseCase
import kz.sozup.app.domain.usecase.LookupWordUseCase
import kz.sozup.app.domain.usecase.WordValidator
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.PronunciationPlayer
import javax.inject.Inject

sealed interface SearchContent {
    data object Idle : SearchContent
    data object Loading : SearchContent
    data class Failure(val word: String, val error: AppError) : SearchContent
    data class Result(
        val lookup: WordLookup,
        val translation: String,
        val selectedMeaning: Int = 0,
        val isSaving: Boolean = false,
        val translationInputError: InputError? = null,
        val saveError: AppError? = null,
    ) : SearchContent
}

data class SearchUiState(
    val query: String = "",
    val inputError: InputError? = null,
    val content: SearchContent = SearchContent.Idle,
    /** id найденного слова, если оно уже есть в словаре. */
    val savedWordId: Long? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val lookupWord: LookupWordUseCase,
    private val addWord: AddWordUseCase,
    private val validator: WordValidator,
    private val player: PronunciationPlayer,
    wordRepository: WordRepository,
) : ViewModel() {

    private val screen = MutableStateFlow(SearchUiState(query = savedStateHandle[KEY_QUERY] ?: ""))
    private var searchJob: Job? = null

    val playback: StateFlow<PlaybackState> = player.state

    val state: StateFlow<SearchUiState> = combine(
        screen,
        wordRepository.observeWords().catch { emit(emptyList()) },
    ) { state, words ->
        val shownWord = when (val content = state.content) {
            is SearchContent.Result -> content.lookup.word
            is SearchContent.Failure -> content.word
            else -> null
        }
        state.copy(savedWordId = words.find { it.normalizedWord == shownWord }?.id)
    }.stateIn(viewModelScope, WhileUiSubscribed, screen.value)

    fun onQueryChange(query: String) {
        savedStateHandle[KEY_QUERY] = query
        screen.update { it.copy(query = query, inputError = null) }
    }

    fun clearQuery() {
        searchJob?.cancel()
        savedStateHandle[KEY_QUERY] = ""
        screen.value = SearchUiState()
    }

    /** Запрос уходит только по явному действию: так бережём бесплатный лимит API. */
    fun search() {
        val query = screen.value.query
        val inputError = validator.validateWord(query)
        if (inputError != null) {
            screen.update { it.copy(inputError = inputError) }
            return
        }
        searchJob?.cancel()
        player.stop()
        screen.update { it.copy(inputError = null, content = SearchContent.Loading) }
        searchJob = viewModelScope.launch {
            val content = when (val result = storageCall { lookupWord(query) }) {
                is DataResult.Failure -> SearchContent.Failure(validator.normalize(query), result.error)
                is DataResult.Success -> when (val lookup = result.data) {
                    is DataResult.Failure -> SearchContent.Failure(validator.normalize(query), lookup.error)
                    is DataResult.Success -> SearchContent.Result(
                        lookup = lookup.data,
                        translation = lookup.data.translations.firstOrNull().orEmpty(),
                    )
                }
            }
            screen.update { it.copy(content = content) }
        }
    }

    fun onTranslationChange(translation: String) = updateResult {
        it.copy(translation = translation, translationInputError = null, saveError = null)
    }

    fun onMeaningSelect(index: Int) = updateResult { it.copy(selectedMeaning = index) }

    fun save() {
        val result = screen.value.content as? SearchContent.Result ?: return
        if (result.isSaving) return
        val meaning = result.lookup.meanings.getOrNull(result.selectedMeaning)
        val draft = WordDraft(
            word = result.lookup.word,
            translation = result.translation,
            transcription = result.lookup.transcription,
            definition = meaning?.definition,
            example = meaning?.example,
            audioUrl = result.lookup.audioUrl,
            partOfSpeech = meaning?.partOfSpeech,
        )
        updateResult { it.copy(isSaving = true, translationInputError = null, saveError = null) }
        viewModelScope.launch {
            val saved = storageCall { addWord(draft) }
            updateResult {
                it.copy(
                    isSaving = false,
                    translationInputError = ((saved as? DataResult.Success)?.data as? SaveWordResult.Invalid)
                        ?.errors?.firstOrNull(),
                    saveError = (saved as? DataResult.Failure)?.error,
                )
            }
        }
    }

    fun playPronunciation() {
        val lookup = (screen.value.content as? SearchContent.Result)?.lookup ?: return
        player.play(lookup.word, lookup.audioUrl)
    }

    private fun updateResult(transform: (SearchContent.Result) -> SearchContent.Result) {
        screen.update { state ->
            val content = state.content
            if (content is SearchContent.Result) state.copy(content = transform(content)) else state
        }
    }

    override fun onCleared() = player.release()

    private companion object {
        const val KEY_QUERY = "query"
    }
}

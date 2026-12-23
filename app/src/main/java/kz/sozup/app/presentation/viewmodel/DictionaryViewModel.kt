package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.model.WordFilter
import kz.sozup.app.domain.model.WordSort
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.domain.usecase.ObserveDictionaryUseCase
import javax.inject.Inject

data class DictionaryControls(
    val query: String = "",
    val filter: WordFilter = WordFilter.ALL,
    val sort: WordSort = WordSort.NEWEST,
) {
    val isNarrowed: Boolean get() = query.isNotBlank() || filter != WordFilter.ALL
}

@HiltViewModel
class DictionaryViewModel @Inject constructor(
    observeDictionary: ObserveDictionaryUseCase,
    private val repository: WordRepository,
) : ViewModel() {

    private val source = RetryableSource()
    private val _controls = MutableStateFlow(DictionaryControls())
    val controls: StateFlow<DictionaryControls> = _controls.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState<List<Word>>> = source
        .states { _controls.flatMapLatest { observeDictionary(it.query, it.filter, it.sort) } }
        .map { if (it is UiState.Success && it.data.isEmpty()) UiState.Empty else it }
        .stateIn(viewModelScope, WhileUiSubscribed, UiState.Loading)

    fun onQueryChange(query: String) = _controls.update { it.copy(query = query) }
    fun onFilterChange(filter: WordFilter) = _controls.update { it.copy(filter = filter) }
    fun onSortChange(sort: WordSort) = _controls.update { it.copy(sort = sort) }
    fun resetFilters() = _controls.update { DictionaryControls(sort = it.sort) }
    fun retry() = source.retry()

    fun toggleFavorite(word: Word) {
        viewModelScope.launch {
            storageCall { repository.setFavorite(word.id, !word.isFavorite) }
        }
    }
}

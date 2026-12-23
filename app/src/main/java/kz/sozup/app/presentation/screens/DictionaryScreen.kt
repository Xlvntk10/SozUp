package kz.sozup.app.presentation.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.model.WordFilter
import kz.sozup.app.domain.model.WordSort
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.MaxContentWidth
import kz.sozup.app.presentation.components.MessageState
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SecondaryButton
import kz.sozup.app.presentation.components.WordRow
import kz.sozup.app.presentation.viewmodel.DictionaryControls
import kz.sozup.app.presentation.viewmodel.DictionaryViewModel
import kz.sozup.app.presentation.viewmodel.UiState

@Composable
fun DictionaryScreen(
    onOpenWord: (Long) -> Unit,
    onAddManually: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: DictionaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SozUpTopBar("Словарь", actions = { SortMenu(controls.sort, viewModel::onSortChange) })
        },
        floatingActionButton = {
            // В пустом состоянии те же действия предлагает сам экран.
            if (state is UiState.Success) {
                ExtendedFloatingActionButton(
                    onClick = onAddManually,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Своё слово") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DictionaryFilters(controls, viewModel::onQueryChange, viewModel::onFilterChange)
            when (val current = state) {
                UiState.Loading -> LoadingState()
                is UiState.Error -> ScreenColumn(PaddingValues()) { ErrorState(current.error, viewModel::retry) }
                UiState.Empty -> ScreenColumn(PaddingValues()) {
                    EmptyDictionary(controls, onOpenSearch, onAddManually, viewModel::resetFilters)
                }
                is UiState.Success -> WordList(current.data, onOpenWord, viewModel::toggleFavorite)
            }
        }
    }
}

@Composable
private fun DictionaryFilters(
    controls: DictionaryControls,
    onQueryChange: (String) -> Unit,
    onFilterChange: (WordFilter) -> Unit,
) {
    Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
        OutlinedTextField(
            value = controls.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("dictionary_search"),
            placeholder = { Text("Слово или перевод") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (controls.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WordFilter.entries.forEach { filter ->
                FilterChip(
                    selected = filter == controls.filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                )
            }
        }
    }
}

@Composable
private fun WordList(words: List<Word>, onOpenWord: (Long) -> Unit, onToggleFavorite: (Word) -> Unit) {
    LazyColumn(
        modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxSize(),
        // Нижний отступ оставляет последнюю карточку видимой над кнопкой.
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(words, key = { it.id }) { word ->
            WordRow(word, { onOpenWord(word.id) }, { onToggleFavorite(word) }, Modifier.animateItem())
        }
    }
}

@Composable
private fun EmptyDictionary(
    controls: DictionaryControls,
    onOpenSearch: () -> Unit,
    onAddManually: () -> Unit,
    onReset: () -> Unit,
) {
    if (controls.isNarrowed) {
        MessageState(
            Icons.Rounded.SearchOff,
            "Ничего не нашлось",
            "Измените запрос или выберите другой фильтр.",
        ) {
            SecondaryButton("Показать все слова", onReset)
        }
    } else {
        MessageState(
            Icons.AutoMirrored.Rounded.MenuBook,
            "Словарь пока пуст",
            "Найдите первое слово или добавьте своё. Оно сохранится на устройстве и будет доступно без интернета.",
        ) {
            PrimaryButton("Найти слово", onOpenSearch, icon = Icons.Rounded.Search)
            SecondaryButton("Своё слово", onAddManually, icon = Icons.Rounded.Add)
        }
    }
}

@Composable
private fun SortMenu(selected: WordSort, onSelect: (WordSort) -> Unit) {
    var isExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isExpanded = true }) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Сортировка")
        }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            WordSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    onClick = {
                        onSelect(sort)
                        isExpanded = false
                    },
                    trailingIcon = {
                        if (sort == selected) Icon(Icons.Rounded.Check, contentDescription = "Выбрано")
                    },
                )
            }
        }
    }
}

private val WordFilter.label: String
    get() = when (this) {
        WordFilter.ALL -> "Все"
        WordFilter.NEW -> "Новые"
        WordFilter.LEARNING -> "Изучаю"
        WordFilter.LEARNED -> "Выученные"
        WordFilter.FAVORITE -> "Избранное"
    }

private val WordSort.label: String
    get() = when (this) {
        WordSort.NEWEST -> "Сначала новые"
        WordSort.OLDEST -> "Сначала старые"
        WordSort.ALPHABET_ASC -> "От A до Z"
        WordSort.ALPHABET_DESC -> "От Z до A"
    }

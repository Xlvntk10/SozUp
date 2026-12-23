package kz.sozup.app.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.domain.model.Meaning
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.SozUpCard
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.MessageState
import kz.sozup.app.presentation.components.NoticeBox
import kz.sozup.app.presentation.components.PlaybackErrorText
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.PronunciationButton
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SecondaryButton
import kz.sozup.app.presentation.components.toMessage
import kz.sozup.app.presentation.viewmodel.SearchContent
import kz.sozup.app.presentation.viewmodel.SearchUiState
import kz.sozup.app.presentation.viewmodel.SearchViewModel
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.partOfSpeechRu

data class SearchActions(
    val onQueryChange: (String) -> Unit,
    val onClear: () -> Unit,
    val onSearch: () -> Unit,
    val onTranslationChange: (String) -> Unit,
    val onMeaningSelect: (Int) -> Unit,
    val onPlay: () -> Unit,
    val onSave: () -> Unit,
    val onOpenWord: (Long) -> Unit,
    val onAddManually: (String) -> Unit,
)

@Composable
fun SearchScreen(
    onOpenWord: (Long) -> Unit,
    onAddManually: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    SearchContentScreen(
        state = state,
        playback = playback,
        actions = SearchActions(
            onQueryChange = viewModel::onQueryChange,
            onClear = viewModel::clearQuery,
            onSearch = viewModel::search,
            onTranslationChange = viewModel::onTranslationChange,
            onMeaningSelect = viewModel::onMeaningSelect,
            onPlay = viewModel::playPronunciation,
            onSave = viewModel::save,
            onOpenWord = onOpenWord,
            onAddManually = onAddManually,
        ),
    )
}

/** Экран без ViewModel: только состояние и действия, поэтому его легко проверить в тесте. */
@Composable
fun SearchContentScreen(state: SearchUiState, playback: PlaybackState, actions: SearchActions) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SozUpTopBar("Поиск слов") },
    ) { padding ->
        ScreenColumn(padding) {
            SearchField(state, actions)
            AnimatedContent(
                targetState = state.content,
                contentKey = { it::class },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "search",
            ) { content ->
                when (content) {
                    SearchContent.Idle -> MessageState(
                        Icons.Rounded.TravelExplore,
                        "Какое слово ищем?",
                        "Покажем перевод, транскрипцию, определение и пример. Можно вводить и короткие фразы.",
                    ) {
                        SecondaryButton(
                            "Добавить вручную",
                            { actions.onAddManually(state.query) },
                            icon = Icons.Rounded.Edit,
                        )
                    }
                    SearchContent.Loading -> LoadingState()
                    is SearchContent.Failure -> ErrorState(content.error, actions.onSearch) {
                        val savedId = state.savedWordId
                        if (savedId != null) {
                            SecondaryButton(
                                "Открыть в словаре",
                                { actions.onOpenWord(savedId) },
                                Modifier.fillMaxWidth(),
                            )
                        } else {
                            SecondaryButton(
                                "Добавить вручную",
                                { actions.onAddManually(content.word) },
                                Modifier.fillMaxWidth(),
                                icon = Icons.Rounded.Edit,
                            )
                        }
                    }
                    is SearchContent.Result -> ResultContent(content, state.savedWordId, playback, actions)
                }
            }
        }
    }
}

@Composable
private fun SearchField(state: SearchUiState, actions: SearchActions) {
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        actions.onSearch()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = actions.onQueryChange,
            modifier = Modifier.fillMaxWidth().testTag("search_field"),
            label = { Text("Английское слово") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = actions.onClear) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                    }
                }
            },
            isError = state.inputError != null,
            supportingText = state.inputError?.let { error -> { Text(error.toMessage()) } },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
            ),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
        )
        PrimaryButton(
            "Найти",
            submit,
            Modifier.fillMaxWidth().testTag("search_button"),
            enabled = state.content != SearchContent.Loading,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultContent(
    content: SearchContent.Result,
    savedWordId: Long?,
    playback: PlaybackState,
    actions: SearchActions,
) {
    val lookup = content.lookup
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SozUpCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(lookup.word, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            lookup.transcription ?: "Транскрипции нет",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PronunciationButton(playback, actions.onPlay)
                }
                PlaybackErrorText(playback)
                if (lookup.isFromCache) {
                    Text(
                        "Показан сохранённый результат",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                lookup.translationError?.let {
                    NoticeBox("Перевод не загружен. ${it.toMessage().title}. Впишите его сами.")
                }
                if (savedWordId == null) {
                    OutlinedTextField(
                        value = content.translation,
                        onValueChange = actions.onTranslationChange,
                        modifier = Modifier.fillMaxWidth().testTag("translation_field"),
                        label = { Text("Перевод") },
                        isError = content.translationInputError != null,
                        supportingText = content.translationInputError?.let { error ->
                            { Text(error.toMessage()) }
                        },
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        singleLine = true,
                    )
                } else if (lookup.translations.isNotEmpty()) {
                    Text(
                        lookup.translations.first(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (savedWordId == null && lookup.translations.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        lookup.translations.forEach { option ->
                            FilterChip(
                                selected = option == content.translation,
                                onClick = { actions.onTranslationChange(option) },
                                label = { Text(option) },
                            )
                        }
                    }
                }
            }
        }

        if (lookup.meanings.isEmpty()) {
            val reason = lookup.dictionaryError?.toMessage()?.title
            NoticeBox("Определение не загружено." + if (reason != null) " $reason." else "")
        } else {
            SozUpCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Text(
                        if (savedWordId == null) "Выберите значение для карточки" else "Значения",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    lookup.meanings.forEachIndexed { index, meaning ->
                        MeaningRow(
                            meaning = meaning,
                            isSelected = index == content.selectedMeaning,
                            isSelectable = savedWordId == null,
                            onSelect = { actions.onMeaningSelect(index) },
                        )
                    }
                }
            }
        }

        if (lookup.dictionaryError != null || lookup.translationError != null) {
            SecondaryButton("Повторить запрос", actions.onSearch, Modifier.fillMaxWidth())
        }
        content.saveError?.let { NoticeBox(it.toMessage().title, isError = true) }
        if (savedWordId == null) {
            PrimaryButton(
                "Сохранить в словарь",
                actions.onSave,
                Modifier.fillMaxWidth().testTag("save_button"),
                enabled = !content.isSaving,
                icon = Icons.Rounded.BookmarkAdd,
            )
        } else {
            SecondaryButton(
                "Уже в словаре, открыть",
                { actions.onOpenWord(savedWordId) },
                Modifier.fillMaxWidth().testTag("open_saved_button"),
                icon = Icons.Rounded.CheckCircle,
            )
        }
    }
}

@Composable
private fun MeaningRow(meaning: Meaning, isSelected: Boolean, isSelectable: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(isSelected, enabled = isSelectable, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isSelectable) RadioButton(isSelected, onClick = null, Modifier.padding(top = 2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            meaning.partOfSpeech?.let {
                Text(
                    partOfSpeechRu(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(meaning.definition, style = MaterialTheme.typography.bodyMedium)
            meaning.example?.let {
                Text(
                    "«$it»",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

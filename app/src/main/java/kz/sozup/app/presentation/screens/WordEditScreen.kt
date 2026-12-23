package kz.sozup.app.presentation.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.NoticeBox
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SecondaryButton
import kz.sozup.app.presentation.components.toMessage
import kz.sozup.app.presentation.viewmodel.WordEditViewModel

private val WordInputErrors = setOf(
    InputError.EMPTY_WORD,
    InputError.WORD_TOO_LONG,
    InputError.WORD_NOT_ENGLISH,
)

@Composable
fun WordEditScreen(
    onBack: () -> Unit,
    onOpenExisting: (Long) -> Unit,
    viewModel: WordEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(viewModel) { viewModel.saved.collect { currentOnBack() } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SozUpTopBar(if (state.isNew) "Новое слово" else "Изменить слово", onBack) },
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }
        val draft = state.draft
        ScreenColumn(padding) {
            FormField(
                label = "Английское слово",
                value = draft.word,
                onValueChange = { viewModel.onDraftChange(draft.copy(word = it)) },
                error = state.inputErrors.firstOrNull { it in WordInputErrors },
                tag = "word_field",
            )
            FormField(
                label = "Перевод",
                value = draft.translation,
                onValueChange = { viewModel.onDraftChange(draft.copy(translation = it)) },
                error = state.inputErrors.firstOrNull { it !in WordInputErrors },
                tag = "translation_field",
            )
            FormField(
                label = "Транскрипция, необязательно",
                value = draft.transcription.orEmpty(),
                onValueChange = { viewModel.onDraftChange(draft.copy(transcription = it)) },
            )
            FormField(
                label = "Часть речи, необязательно",
                value = draft.partOfSpeech.orEmpty(),
                onValueChange = { viewModel.onDraftChange(draft.copy(partOfSpeech = it)) },
            )
            FormField(
                label = "Определение, необязательно",
                value = draft.definition.orEmpty(),
                onValueChange = { viewModel.onDraftChange(draft.copy(definition = it)) },
                isMultiline = true,
            )
            FormField(
                label = "Пример, необязательно",
                value = draft.example.orEmpty(),
                onValueChange = { viewModel.onDraftChange(draft.copy(example = it)) },
                isMultiline = true,
            )
            state.duplicateId?.let { id ->
                NoticeBox("Такое слово уже есть в словаре.")
                SecondaryButton("Открыть его", { onOpenExisting(id) }, Modifier.fillMaxWidth())
            }
            state.error?.let { NoticeBox("${it.toMessage().title}. ${it.toMessage().text}", isError = true) }
            PrimaryButton(
                "Сохранить",
                viewModel::save,
                Modifier.fillMaxWidth().testTag("save_button"),
                enabled = !state.isSaving,
                icon = Icons.Rounded.Check,
            )
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: InputError? = null,
    isMultiline: Boolean = false,
    tag: String = label,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { inputError -> { Text(inputError.toMessage()) } },
        singleLine = !isMultiline,
        maxLines = if (isMultiline) 5 else 1,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            imeAction = if (isMultiline) ImeAction.Default else ImeAction.Next,
        ),
    )
}

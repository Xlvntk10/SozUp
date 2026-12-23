package kz.sozup.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.domain.model.Word
import kz.sozup.app.presentation.components.ConfirmDialog
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.FavoriteButton
import kz.sozup.app.presentation.components.LabeledText
import kz.sozup.app.presentation.components.SozUpCard
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.MessageState
import kz.sozup.app.presentation.components.PlaybackErrorText
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.PronunciationButton
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.StatusBadge
import kz.sozup.app.presentation.viewmodel.UiState
import kz.sozup.app.presentation.viewmodel.WordDetailViewModel
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.formatDateTime
import kz.sozup.app.utils.formatInterval
import kz.sozup.app.utils.partOfSpeechRu

@Composable
fun WordDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: WordDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    var isConfirmingDelete by rememberSaveable { mutableStateOf(false) }
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(viewModel) { viewModel.deleted.collect { currentOnBack() } }

    val word = (state as? UiState.Success)?.data
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SozUpTopBar("Слово", onBack) {
                if (word != null) {
                    FavoriteButton(word.isFavorite) { viewModel.toggleFavorite(word) }
                    IconButton(onClick = { onEdit(word.id) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Изменить")
                    }
                    IconButton(onClick = { isConfirmingDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Удалить")
                    }
                }
            }
        },
    ) { padding ->
        when (val current = state) {
            UiState.Loading -> LoadingState(Modifier.padding(padding))
            is UiState.Error -> ScreenColumn(padding) { ErrorState(current.error, viewModel::retry) }
            UiState.Empty -> ScreenColumn(padding) {
                MessageState(Icons.Rounded.SearchOff, "Слова больше нет", "Оно было удалено из словаря.") {
                    PrimaryButton("Вернуться", onBack)
                }
            }
            is UiState.Success -> ScreenColumn(padding) {
                WordCard(current.data, playback) { viewModel.playPronunciation(current.data) }
                ProgressCard(current.data)
            }
        }
    }

    if (isConfirmingDelete && word != null) {
        ConfirmDialog(
            title = "Удалить слово?",
            text = "«${word.word}» исчезнет из словаря вместе с этапом изучения. Отменить удаление нельзя.",
            confirmText = "Удалить",
            onConfirm = {
                isConfirmingDelete = false
                viewModel.delete()
            },
            onDismiss = { isConfirmingDelete = false },
        )
    }
}

@Composable
private fun WordCard(word: Word, playback: PlaybackState, onPlay: () -> Unit) {
    SozUpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(word.word, style = MaterialTheme.typography.headlineLarge)
                    word.transcription?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                PronunciationButton(playback, onPlay)
            }
            PlaybackErrorText(playback)
            Text(
                word.translation,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            word.partOfSpeech?.let { LabeledText("Часть речи", partOfSpeechRu(it)) }
            word.definition?.let { LabeledText("Определение", it) }
            word.example?.let { LabeledText("Пример", it) }
        }
    }
}

@Composable
private fun ProgressCard(word: Word) {
    SozUpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Изучение", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusBadge(word.status)
            }
            LabeledText(
                "Этап",
                if (word.reviewCount == 0) {
                    "Ещё не повторялось"
                } else {
                    "${word.learningStage + 1} из ${Word.LAST_STAGE + 1}, интервал ${formatInterval(word.interval)}"
                },
            )
            LabeledText("Повторений", word.reviewCount.toString())
            word.lastReviewedAt?.let { LabeledText("Последнее повторение", formatDateTime(it)) }
            LabeledText(
                "Следующее повторение",
                if (word.isDue(System.currentTimeMillis())) "Можно повторить сейчас" else formatDateTime(word.nextReviewAt),
            )
            LabeledText("Добавлено", formatDateTime(word.createdAt))
        }
    }
}

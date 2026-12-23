package kz.sozup.app.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.Word
import kz.sozup.app.presentation.components.DistributionBar
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.FlipCard
import kz.sozup.app.presentation.components.LabeledText
import kz.sozup.app.presentation.components.SozUpCard
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.MaxContentWidth
import kz.sozup.app.presentation.components.MessageState
import kz.sozup.app.presentation.components.NoticeBox
import kz.sozup.app.presentation.components.PlaybackErrorText
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.ProgressRing
import kz.sozup.app.presentation.components.PronunciationButton
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SecondaryButton
import kz.sozup.app.presentation.components.toMessage
import kz.sozup.app.presentation.theme.extraColors
import kz.sozup.app.presentation.viewmodel.TrainingUiState
import kz.sozup.app.presentation.viewmodel.TrainingViewModel
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.countRu
import kz.sozup.app.utils.formatDateTime
import kz.sozup.app.utils.formatInterval

@Composable
fun TrainingScreen(onClose: () -> Unit, viewModel: TrainingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    TrainingContent(
        state = state,
        playback = playback,
        onClose = onClose,
        onFlip = viewModel::flip,
        onGrade = viewModel::grade,
        onPlay = viewModel::playPronunciation,
        onRestart = viewModel::start,
    )
}

@Composable
fun TrainingContent(
    state: TrainingUiState,
    playback: PlaybackState,
    onClose: () -> Unit,
    onFlip: () -> Unit,
    onGrade: (ReviewGrade) -> Unit,
    onPlay: () -> Unit,
    onRestart: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SozUpTopBar("Тренировка", onClose) },
    ) { padding ->
        when (state) {
            TrainingUiState.Loading -> LoadingState(Modifier.padding(padding))
            is TrainingUiState.Error -> ScreenColumn(padding) { ErrorState(state.error, onRestart) }
            is TrainingUiState.Empty -> ScreenColumn(padding) { NothingToReview(state, onClose) }
            is TrainingUiState.Finished -> ScreenColumn(padding) { Summary(state, onRestart, onClose) }
            is TrainingUiState.Card -> CardContent(state, playback, padding, onFlip, onGrade, onPlay)
        }
    }
}

@Composable
private fun NothingToReview(state: TrainingUiState.Empty, onClose: () -> Unit) {
    MessageState(
        Icons.Rounded.CheckCircle,
        "Сейчас нечего повторять",
        if (state.nextReviewAt != null) {
            "Следующая карточка: ${formatDateTime(state.nextReviewAt)}. До этого можно добавить новые слова."
        } else {
            "Добавьте слова через поиск, и они сразу появятся здесь."
        },
    ) {
        PrimaryButton("Вернуться", onClose)
    }
}

@Composable
private fun CardContent(
    state: TrainingUiState.Card,
    playback: PlaybackState,
    padding: PaddingValues,
    onFlip: () -> Unit,
    onGrade: (ReviewGrade) -> Unit,
    onPlay: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxSize().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SessionProgress(state)
            AnimatedContent(
                targetState = state,
                contentKey = { it.position },
                transitionSpec = {
                    (slideInHorizontally { it / 2 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 2 } + fadeOut())
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "card",
            ) { card ->
                FlipCard(
                    isFlipped = card.isFlipped,
                    onFlip = onFlip,
                    modifier = Modifier.fillMaxSize().testTag("flip_card"),
                    front = { CardFront(card.word, playback, onPlay) },
                    back = { CardBack(card.word) },
                )
            }
            state.saveError?.let { NoticeBox(it.toMessage().title, isError = true) }
            if (state.isFlipped) {
                GradeButtons(state, onGrade)
            } else {
                PrimaryButton("Показать ответ", onFlip, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun SessionProgress(state: TrainingUiState.Card) {
    val progress by animateFloatAsState((state.position - 1f) / state.total, label = "progress")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(1f), drawStopIndicator = {})
        Text("${state.position} из ${state.total}", style = MaterialTheme.typography.titleSmall)
    }
}

/** Содержимое по центру, а если не помещается, прокручивается. */
@Composable
private fun CardSide(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun CardFront(word: Word, playback: PlaybackState, onPlay: () -> Unit) = CardSide {
    Text(
        word.word,
        style = if (word.word.length > 12) {
            MaterialTheme.typography.headlineLarge
        } else {
            MaterialTheme.typography.displaySmall
        },
        textAlign = TextAlign.Center,
    )
    word.transcription?.let {
        Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PronunciationButton(playback, onPlay)
    PlaybackErrorText(playback)
}

@Composable
private fun CardBack(word: Word) = CardSide {
    Text(
        word.translation,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )
    word.definition?.let { LabeledText("Определение", it) }
    word.example?.let { LabeledText("Пример", it) }
}

@Composable
private fun GradeButtons(state: TrainingUiState.Card, onGrade: (ReviewGrade) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReviewGrade.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { grade ->
                    GradeButton(
                        grade = grade,
                        interval = formatInterval(state.intervals.getValue(grade)),
                        enabled = !state.isSaving,
                        onClick = { onGrade(grade) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GradeButton(
    grade: ReviewGrade,
    interval: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (grade) {
        ReviewGrade.FORGOT -> colors.errorContainer to colors.onErrorContainer
        ReviewGrade.HARD -> colors.tertiaryContainer to colors.onTertiaryContainer
        ReviewGrade.GOOD -> colors.primaryContainer to colors.onPrimaryContainer
        ReviewGrade.EASY ->
            MaterialTheme.extraColors.successContainer to MaterialTheme.extraColors.onSuccessContainer
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content,
        ),
        contentPadding = PaddingValues(8.dp),
        modifier = modifier.heightIn(min = 60.dp).testTag("grade_${grade.name}"),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(grade.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            Text("через $interval", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Summary(state: TrainingUiState.Finished, onRestart: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProgressRing(
            progress = state.successPercent / 100f,
            size = 148.dp,
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${state.successPercent}%", style = MaterialTheme.typography.displaySmall)
                Text(
                    "успешно",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text("Тренировка завершена", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            "Вы повторили ${countRu(state.total, "карточку", "карточки", "карточек")}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        SozUpCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReviewGrade.entries.forEach { grade ->
                    DistributionBar(grade.label, state.answers[grade] ?: 0, state.total, grade.barColor)
                }
            }
        }
        PrimaryButton("Готово", onClose, Modifier.fillMaxWidth())
        SecondaryButton("Проверить ещё карточки", onRestart, Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh)
    }
}

private val ReviewGrade.label: String
    get() = when (this) {
        ReviewGrade.FORGOT -> "Не помню"
        ReviewGrade.HARD -> "Сложно"
        ReviewGrade.GOOD -> "Помню"
        ReviewGrade.EASY -> "Легко"
    }

private val ReviewGrade.barColor: Color
    @Composable get() = when (this) {
        ReviewGrade.FORGOT -> MaterialTheme.colorScheme.error
        ReviewGrade.HARD -> MaterialTheme.colorScheme.tertiary
        ReviewGrade.GOOD -> MaterialTheme.colorScheme.primary
        ReviewGrade.EASY -> MaterialTheme.extraColors.success
    }

package kz.sozup.app.presentation.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.R
import kz.sozup.app.domain.model.Dashboard
import kz.sozup.app.domain.model.Statistics
import kz.sozup.app.domain.model.Word
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.SozUpCard
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.ProgressRing
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SectionTitle
import kz.sozup.app.presentation.components.StatusBadge
import kz.sozup.app.presentation.theme.Amber
import kz.sozup.app.presentation.theme.Violet
import kz.sozup.app.presentation.theme.extraColors
import kz.sozup.app.presentation.viewmodel.HomeViewModel
import kz.sozup.app.presentation.viewmodel.UiState
import kz.sozup.app.utils.countRu
import kz.sozup.app.utils.pluralRu

@Composable
fun HomeScreen(
    onStartTraining: () -> Unit,
    onOpenWord: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        when (val current = state) {
            UiState.Loading, UiState.Empty -> LoadingState(Modifier.padding(padding))
            is UiState.Error -> ScreenColumn(padding) { ErrorState(current.error, viewModel::retry) }
            is UiState.Success -> ScreenColumn(padding) {
                val dashboard = current.data
                Header(viewModel.greeting)
                GoalCard(dashboard, onStartTraining)
                StatGrid(dashboard.statistics)
                if (dashboard.recentWords.isEmpty()) {
                    FirstWordCard(onOpenSearch)
                } else {
                    if (!dashboard.remindersEnabled) ReminderCard(onOpenSettings)
                    dashboard.wordOfTheDay?.let { WordOfTheDay(it) { onOpenWord(it.id) } }
                    RecentWords(dashboard.recentWords, onOpenWord, onOpenDictionary)
                }
            }
        }
    }
}

@Composable
private fun Header(greeting: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "$greeting!",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Продолжим учить английский",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Image(painterResource(R.drawable.ic_logo), contentDescription = "SozUp", Modifier.size(52.dp))
    }
}

@Composable
private fun GoalCard(dashboard: Dashboard, onStartTraining: () -> Unit) {
    val statistics = dashboard.statistics
    val isDone = statistics.reviewsToday >= dashboard.dailyGoal
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(Violet, Color(0xFF5546C9))),
                MaterialTheme.shapes.large,
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ProgressRing(
                progress = dashboard.goalProgress,
                size = 104.dp,
                color = Amber,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "Цель дня: ${statistics.reviewsToday} из ${dashboard.dailyGoal}"
                },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${statistics.reviewsToday}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text("из ${dashboard.dailyGoal}", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Цель дня", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    if (isDone) {
                        "Выполнена! Отличная работа"
                    } else {
                        val left = dashboard.dailyGoal - statistics.reviewsToday
                        "Осталось ответить на ${countRu(left, "карточку", "карточки", "карточек")}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
            }
        }
        Button(
            onClick = onStartTraining,
            enabled = statistics.dueWords > 0,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Violet,
                disabledContainerColor = Color.White.copy(alpha = 0.18f),
                disabledContentColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (statistics.dueWords > 0) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, Modifier.padding(end = 8.dp))
            }
            Text(
                when {
                    statistics.dueWords > 0 -> "Начать тренировку"
                    statistics.totalWords == 0 -> "Добавьте первое слово"
                    else -> "Сейчас всё повторено"
                },
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun StatGrid(statistics: Statistics) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Icons.AutoMirrored.Rounded.MenuBook,
                statistics.totalWords,
                pluralRu(statistics.totalWords, "слово в словаре", "слова в словаре", "слов в словаре"),
                MaterialTheme.colorScheme.primary,
            )
            StatTile(
                Icons.Rounded.CheckCircle,
                statistics.learnedWords,
                pluralRu(statistics.learnedWords, "слово выучено", "слова выучено", "слов выучено"),
                MaterialTheme.extraColors.success,
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Icons.Rounded.Schedule,
                statistics.dueWords,
                pluralRu(statistics.dueWords, "карточка ждёт", "карточки ждут", "карточек ждут"),
                MaterialTheme.colorScheme.primary,
            )
            StatTile(
                Icons.Rounded.LocalFireDepartment,
                statistics.streakDays,
                pluralRu(statistics.streakDays, "день подряд", "дня подряд", "дней подряд"),
                MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

@Composable
private fun RowScope.StatTile(
    icon: ImageVector,
    value: Int,
    label: String,
    tint: Color,
) {
    SozUpCard(Modifier.weight(1f).fillMaxHeight()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            Column {
                Text(value.toString(), style = MaterialTheme.typography.headlineSmall)
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FirstWordCard(onOpenSearch: () -> Unit) {
    SozUpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Начните свой словарь", style = MaterialTheme.typography.titleLarge)
            Text(
                "Найдите слово, сохраните его с переводом, и оно сразу появится в тренировке.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton("Найти слово", onOpenSearch, Modifier.fillMaxWidth(), icon = Icons.Rounded.Search)
        }
    }
}

@Composable
private fun ReminderCard(onOpenSettings: () -> Unit) {
    SozUpCard(
        Modifier.fillMaxWidth(),
        onClick = onOpenSettings,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                "Включите напоминания, чтобы не пропустить повторение",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
private fun WordOfTheDay(word: Word, onClick: () -> Unit) {
    SectionTitle("Слово дня")
    SozUpCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    word.word,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(20.dp), MaterialTheme.colorScheme.tertiary)
            }
            word.transcription?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(word.translation, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            word.definition?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RecentWords(words: List<Word>, onOpenWord: (Long) -> Unit, onOpenDictionary: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle("Недавно добавлены", Modifier.weight(1f))
        TextButton(onClick = onOpenDictionary) { Text("Все") }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        words.forEach { word ->
            SozUpCard(Modifier.fillMaxWidth(), onClick = { onOpenWord(word.id) }) {
                Row(Modifier.padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            word.word,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            word.translation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(Modifier.padding(start = 10.dp)) { StatusBadge(word.status) }
                }
            }
        }
    }
}

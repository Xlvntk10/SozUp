package kz.sozup.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.domain.model.Dashboard
import kz.sozup.app.domain.model.Statistics
import kz.sozup.app.domain.usecase.SpacedRepetitionScheduler
import kz.sozup.app.presentation.components.ActivityChart
import kz.sozup.app.presentation.components.DistributionBar
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.SozUpCard
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.MessageState
import kz.sozup.app.presentation.components.PrimaryButton
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SectionTitle
import kz.sozup.app.presentation.theme.extraColors
import kz.sozup.app.presentation.viewmodel.StatisticsViewModel
import kz.sozup.app.presentation.viewmodel.UiState
import kz.sozup.app.utils.formatInterval
import kz.sozup.app.utils.pluralRu

@Composable
fun StatisticsScreen(onOpenSearch: () -> Unit, viewModel: StatisticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SozUpTopBar("Прогресс") },
    ) { padding ->
        when (val current = state) {
            UiState.Loading, UiState.Empty -> LoadingState(Modifier.padding(padding))
            is UiState.Error -> ScreenColumn(padding) { ErrorState(current.error, viewModel::retry) }
            is UiState.Success -> ScreenColumn(padding) {
                val statistics = current.data.statistics
                if (statistics.totalWords == 0 && statistics.totalReviews == 0) {
                    MessageState(
                        Icons.Rounded.BarChart,
                        "Статистики пока нет",
                        "Она появится после первых слов и тренировок.",
                    ) {
                        PrimaryButton("Найти слово", onOpenSearch, icon = Icons.Rounded.Search)
                    }
                } else {
                    StatisticsContent(current.data)
                }
            }
        }
    }
}

@Composable
private fun StatisticsContent(dashboard: Dashboard) {
    val statistics = dashboard.statistics
    SozUpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                Text("Цель дня", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "${statistics.reviewsToday} из ${dashboard.dailyGoal}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            LinearProgressIndicator(
                progress = { dashboard.goalProgress },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
        }
    }
    SectionTitle("Ответы за 7 дней")
    SozUpCard(Modifier.fillMaxWidth()) {
        ActivityChart(statistics.lastSevenDays, Modifier.padding(20.dp))
    }
    StatisticTiles(statistics)
    SectionTitle("Слова по этапам")
    StageDistribution(statistics)
}

@Composable
private fun StatisticTiles(statistics: Statistics) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(
                statistics.learnedWords.toString(),
                pluralRu(statistics.learnedWords, "слово выучено", "слова выучено", "слов выучено"),
            )
            Tile(
                statistics.sessionCount.toString(),
                pluralRu(statistics.sessionCount, "тренировка", "тренировки", "тренировок"),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(
                statistics.successPercent?.let { "$it%" } ?: "Нет данных",
                "успешных ответов",
            )
            Tile(
                statistics.streakDays.toString(),
                pluralRu(statistics.streakDays, "день подряд", "дня подряд", "дней подряд"),
            )
        }
    }
}

@Composable
private fun RowScope.Tile(value: String, label: String) {
    SozUpCard(Modifier.weight(1f).fillMaxHeight()) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StageDistribution(statistics: Statistics) {
    SozUpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Этап показывает, через сколько слово вернётся на повторение",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DistributionBar("Новые", statistics.newWords, statistics.totalWords, MaterialTheme.colorScheme.secondary)
            statistics.wordsByStage.forEachIndexed { stage, count ->
                DistributionBar(
                    label = formatInterval(SpacedRepetitionScheduler.INTERVALS[stage]),
                    count = count,
                    total = statistics.totalWords,
                    color = if (stage == statistics.wordsByStage.lastIndex) {
                        MaterialTheme.extraColors.success
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        }
    }
}

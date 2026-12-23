package kz.sozup.app.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kz.sozup.app.domain.model.Dashboard
import kz.sozup.app.domain.model.Statistics
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.repository.SettingsRepository
import kz.sozup.app.domain.repository.TrainingRepository
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.utils.TimeTicker
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Пересчитывает статистику при любом изменении Room и раз в полминуты по часам. */
class ObserveStatisticsUseCase @Inject constructor(
    private val wordRepository: WordRepository,
    private val trainingRepository: TrainingRepository,
    private val calculator: StatisticsCalculator,
    private val ticker: TimeTicker,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<Statistics> = combine(
        wordRepository.observeWords(),
        trainingRepository.observeReviews(),
        trainingRepository.observeSessionCount(),
        ticker.ticks(),
    ) { words, reviews, sessions, _ ->
        calculator.calculate(words, reviews, sessions, clock.millis(), clock.zone)
    }
}

class ObserveDashboardUseCase @Inject constructor(
    private val wordRepository: WordRepository,
    private val settingsRepository: SettingsRepository,
    private val observeStatistics: ObserveStatisticsUseCase,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<Dashboard> = combine(
        observeStatistics(),
        wordRepository.observeWords(),
        settingsRepository.settings,
    ) { statistics, words, settings ->
        Dashboard(
            statistics = statistics,
            dailyGoal = settings.dailyGoal,
            remindersEnabled = settings.remindersEnabled,
            wordOfTheDay = wordOfTheDay(words),
            recentWords = words.sortedByDescending { it.createdAt }.take(RECENT_LIMIT),
        )
    }

    /** Одно и то же слово в течение дня, на следующий день другое. */
    private fun wordOfTheDay(words: List<Word>): Word? {
        if (words.isEmpty()) return null
        val day = Instant.ofEpochMilli(clock.millis()).atZone(clock.zone).toLocalDate().toEpochDay()
        return words.sortedBy { it.id }[(day % words.size).toInt()]
    }

    private companion object {
        const val RECENT_LIMIT = 5
    }
}

package kz.sozup.app.domain.model

import java.time.LocalDate

data class DayActivity(val date: LocalDate, val reviews: Int)

/** Показатели, рассчитанные только по данным Room. */
data class Statistics(
    val totalWords: Int,
    val newWords: Int,
    val learningWords: Int,
    val learnedWords: Int,
    val dueWords: Int,
    val reviewsToday: Int,
    val totalReviews: Int,
    val sessionCount: Int,
    /** Доля успешных ответов от 0 до 100, null, если ответов ещё не было. */
    val successPercent: Int?,
    val streakDays: Int,
    /** Активность за последние 7 дней, от старых к сегодняшнему. */
    val lastSevenDays: List<DayActivity>,
    /** Количество начатых слов на каждом этапе, индекс списка равен этапу. */
    val wordsByStage: List<Int>,
)

data class Dashboard(
    val statistics: Statistics,
    val dailyGoal: Int,
    val remindersEnabled: Boolean,
    val wordOfTheDay: Word?,
    val recentWords: List<Word>,
) {
    val goalProgress: Float
        get() = (statistics.reviewsToday.toFloat() / dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
}

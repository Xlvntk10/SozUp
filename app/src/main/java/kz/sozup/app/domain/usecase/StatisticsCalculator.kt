package kz.sozup.app.domain.usecase

import kz.sozup.app.domain.model.DayActivity
import kz.sozup.app.domain.model.LearningStatus
import kz.sozup.app.domain.model.ReviewRecord
import kz.sozup.app.domain.model.Statistics
import kz.sozup.app.domain.model.Word
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.roundToInt

/** Считает статистику по словам и истории ответов, полученным из Room. */
class StatisticsCalculator @Inject constructor() {

    fun calculate(
        words: List<Word>,
        reviews: List<ReviewRecord>,
        sessionCount: Int,
        now: Long,
        zone: ZoneId,
    ): Statistics {
        val today = now.toLocalDate(zone)
        val reviewsByDay = reviews.groupingBy { it.reviewedAt.toLocalDate(zone) }.eachCount()
        val byStatus = words.groupingBy { it.status }.eachCount()
        val started = words.filter { it.reviewCount > 0 }

        return Statistics(
            totalWords = words.size,
            newWords = byStatus[LearningStatus.NEW] ?: 0,
            learningWords = byStatus[LearningStatus.LEARNING] ?: 0,
            learnedWords = byStatus[LearningStatus.LEARNED] ?: 0,
            dueWords = words.count { it.isDue(now) },
            reviewsToday = reviewsByDay[today] ?: 0,
            totalReviews = reviews.size,
            sessionCount = sessionCount,
            successPercent = successPercent(reviews),
            streakDays = streak(reviewsByDay.keys, today),
            lastSevenDays = (6L downTo 0L).map { daysAgo ->
                val date = today.minusDays(daysAgo)
                DayActivity(date, reviewsByDay[date] ?: 0)
            },
            wordsByStage = (0..Word.LAST_STAGE).map { stage ->
                started.count { it.learningStage == stage }
            },
        )
    }

    private fun successPercent(reviews: List<ReviewRecord>): Int? {
        if (reviews.isEmpty()) return null
        return (reviews.count { it.grade.isSuccessful } * 100.0 / reviews.size).roundToInt()
    }

    /** Серия не сгорает до конца текущего дня, поэтому отсчёт может начаться со вчера. */
    private fun streak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        val lastDay = if (today in activeDays) today else today.minusDays(1)
        return generateSequence(lastDay) { it.minusDays(1) }
            .takeWhile { it in activeDays }
            .count()
    }

    private fun Long.toLocalDate(zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
}

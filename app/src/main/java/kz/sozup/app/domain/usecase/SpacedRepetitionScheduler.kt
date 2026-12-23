package kz.sozup.app.domain.usecase

import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.Word
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Алгоритм интервальных повторений.
 *
 * Слово проходит шесть этапов: 10 минут, 1, 3, 7, 14 и 30 дней.
 * Оценка выбирает следующий этап, а этап задаёт дату следующего показа.
 * Класс не зависит от Android и текущего времени, поэтому проверяется обычным JUnit.
 */
class SpacedRepetitionScheduler @Inject constructor() {

    fun nextStage(currentStage: Int, grade: ReviewGrade): Int {
        val stage = currentStage.coerceIn(0, INTERVALS.lastIndex)
        val next = when (grade) {
            ReviewGrade.FORGOT -> 0
            ReviewGrade.HARD -> stage
            ReviewGrade.GOOD -> stage + 1
            ReviewGrade.EASY -> stage + 2
        }
        return next.coerceIn(0, INTERVALS.lastIndex)
    }

    fun intervalFor(currentStage: Int, grade: ReviewGrade): Long =
        INTERVALS[nextStage(currentStage, grade)]

    /** Возвращает копию слова с новым этапом и сроком повторения. */
    fun review(word: Word, grade: ReviewGrade, now: Long): Word {
        val stage = nextStage(word.learningStage, grade)
        val interval = INTERVALS[stage]
        return word.copy(
            learningStage = stage,
            interval = interval,
            lastReviewedAt = now,
            nextReviewAt = now + interval,
            reviewCount = word.reviewCount + 1,
        )
    }

    companion object {
        val INTERVALS: List<Long> = listOf(
            TimeUnit.MINUTES.toMillis(10),
            TimeUnit.DAYS.toMillis(1),
            TimeUnit.DAYS.toMillis(3),
            TimeUnit.DAYS.toMillis(7),
            TimeUnit.DAYS.toMillis(14),
            TimeUnit.DAYS.toMillis(30),
        )
    }
}

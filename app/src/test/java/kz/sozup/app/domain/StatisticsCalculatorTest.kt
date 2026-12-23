package kz.sozup.app.domain

import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.ReviewRecord
import kz.sozup.app.domain.model.Statistics
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.usecase.StatisticsCalculator
import kz.sozup.app.testing.TEST_NOW
import kz.sozup.app.testing.TEST_ZONE
import kz.sozup.app.testing.testWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class StatisticsCalculatorTest {

    private val today = LocalDate.of(2026, 12, 23)

    private fun calculate(
        words: List<Word> = emptyList(),
        reviews: List<ReviewRecord> = emptyList(),
    ): Statistics = StatisticsCalculator().calculate(words, reviews, 0, TEST_NOW, TEST_ZONE)

    private fun review(
        daysAgo: Long,
        grade: ReviewGrade = ReviewGrade.GOOD,
        time: LocalTime = LocalTime.of(10, 0),
    ) = ReviewRecord(
        wordId = 1,
        sessionId = 1,
        grade = grade,
        reviewedAt = today.minusDays(daysAgo).atTime(time).atZone(TEST_ZONE).toInstant().toEpochMilli(),
    )

    @Test
    fun `empty data gives zeros and no success rate`() {
        val statistics = calculate()
        assertEquals(0, statistics.totalWords)
        assertEquals(0, statistics.streakDays)
        assertNull(statistics.successPercent)
        assertEquals(List(7) { 0 }, statistics.lastSevenDays.map { it.reviews })
    }

    @Test
    fun `words are counted by status stage and due date`() {
        val statistics = calculate(
            words = listOf(
                testWord("new"),
                testWord("first", reviewCount = 1, stage = 0, nextReviewAt = TEST_NOW + 1),
                testWord("middle", reviewCount = 3, stage = 2, nextReviewAt = TEST_NOW - 1),
                testWord("learned", reviewCount = 5, stage = 5, nextReviewAt = TEST_NOW + TimeUnit.DAYS.toMillis(9)),
            ),
        )
        assertEquals(4, statistics.totalWords)
        assertEquals(1, statistics.newWords)
        assertEquals(2, statistics.learningWords)
        assertEquals(1, statistics.learnedWords)
        assertEquals(2, statistics.dueWords)
        assertEquals(listOf(1, 0, 1, 0, 0, 1), statistics.wordsByStage)
    }

    @Test
    fun `only forgot counts as unsuccessful`() {
        val statistics = calculate(
            reviews = listOf(
                review(0, ReviewGrade.FORGOT),
                review(0, ReviewGrade.HARD),
                review(0, ReviewGrade.GOOD),
            ),
        )
        assertEquals(67, statistics.successPercent)
        assertEquals(3, statistics.reviewsToday)
    }

    @Test
    fun `streak counts consecutive days including today`() {
        assertEquals(3, calculate(reviews = listOf(review(0), review(0), review(1), review(2))).streakDays)
    }

    @Test
    fun `streak survives until the end of a day without training`() {
        assertEquals(2, calculate(reviews = listOf(review(1), review(2))).streakDays)
    }

    @Test
    fun `missed day resets streak`() {
        assertEquals(0, calculate(reviews = listOf(review(2), review(3))).streakDays)
        assertEquals(1, calculate(reviews = listOf(review(0), review(2))).streakDays)
    }

    @Test
    fun `days are split by local midnight`() {
        val statistics = calculate(
            reviews = listOf(review(0, time = LocalTime.of(0, 1)), review(1, time = LocalTime.of(23, 59))),
        )
        assertEquals(1, statistics.reviewsToday)
        assertEquals(1, statistics.lastSevenDays[5].reviews)
    }

    @Test
    fun `chart covers exactly seven days`() {
        val statistics = calculate(reviews = listOf(review(0), review(6), review(7)))
        assertEquals(7, statistics.lastSevenDays.size)
        assertEquals(today.minusDays(6), statistics.lastSevenDays.first().date)
        assertEquals(today, statistics.lastSevenDays.last().date)
        assertEquals(2, statistics.lastSevenDays.sumOf { it.reviews })
    }
}

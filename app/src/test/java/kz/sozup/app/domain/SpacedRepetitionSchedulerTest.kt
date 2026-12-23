package kz.sozup.app.domain

import kz.sozup.app.domain.model.LearningStatus
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.usecase.SpacedRepetitionScheduler
import kz.sozup.app.testing.TEST_NOW
import kz.sozup.app.testing.testWord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class SpacedRepetitionSchedulerTest {

    private val scheduler = SpacedRepetitionScheduler()

    @Test
    fun `intervals match the specification`() {
        val expected = listOf(
            TimeUnit.MINUTES.toMillis(10),
            TimeUnit.DAYS.toMillis(1),
            TimeUnit.DAYS.toMillis(3),
            TimeUnit.DAYS.toMillis(7),
            TimeUnit.DAYS.toMillis(14),
            TimeUnit.DAYS.toMillis(30),
        )
        assertEquals(expected, SpacedRepetitionScheduler.INTERVALS)
        assertEquals(Word.LAST_STAGE, SpacedRepetitionScheduler.INTERVALS.lastIndex)
    }

    @Test
    fun `forgot returns any stage to the first interval`() {
        (0..Word.LAST_STAGE).forEach { stage ->
            assertEquals(0, scheduler.nextStage(stage, ReviewGrade.FORGOT))
        }
    }

    @Test
    fun `hard keeps the current stage`() {
        (0..Word.LAST_STAGE).forEach { stage ->
            assertEquals(stage, scheduler.nextStage(stage, ReviewGrade.HARD))
        }
    }

    @Test
    fun `good moves one stage forward`() {
        assertEquals(1, scheduler.nextStage(0, ReviewGrade.GOOD))
        assertEquals(4, scheduler.nextStage(3, ReviewGrade.GOOD))
    }

    @Test
    fun `easy moves two stages forward`() {
        assertEquals(2, scheduler.nextStage(0, ReviewGrade.EASY))
        assertEquals(5, scheduler.nextStage(3, ReviewGrade.EASY))
    }

    @Test
    fun `stage never exceeds the last interval`() {
        assertEquals(Word.LAST_STAGE, scheduler.nextStage(Word.LAST_STAGE, ReviewGrade.GOOD))
        assertEquals(Word.LAST_STAGE, scheduler.nextStage(Word.LAST_STAGE, ReviewGrade.EASY))
        assertEquals(Word.LAST_STAGE, scheduler.nextStage(Word.LAST_STAGE - 1, ReviewGrade.EASY))
    }

    @Test
    fun `corrupted stage is brought back into range`() {
        assertEquals(1, scheduler.nextStage(-7, ReviewGrade.GOOD))
        assertEquals(Word.LAST_STAGE, scheduler.nextStage(99, ReviewGrade.HARD))
    }

    @Test
    fun `review updates schedule and keeps word content`() {
        val word = testWord("apple", id = 4, reviewCount = 2, stage = 1)

        val reviewed = scheduler.review(word, ReviewGrade.GOOD, TEST_NOW)

        assertEquals(2, reviewed.learningStage)
        assertEquals(TimeUnit.DAYS.toMillis(3), reviewed.interval)
        assertEquals(TEST_NOW, reviewed.lastReviewedAt)
        assertEquals(TEST_NOW + TimeUnit.DAYS.toMillis(3), reviewed.nextReviewAt)
        assertEquals(3, reviewed.reviewCount)
        assertEquals(word.translation, reviewed.translation)
    }

    @Test
    fun `every grade gives a different date for a word in the middle`() {
        val word = testWord("apple", reviewCount = 3, stage = 2)
        val dates = ReviewGrade.entries.map { scheduler.review(word, it, TEST_NOW).nextReviewAt }
        assertEquals(dates.sorted(), dates)
        assertEquals(ReviewGrade.entries.size, dates.toSet().size)
    }

    @Test
    fun `five good answers make a new word learned`() {
        var word = testWord("apple")
        assertEquals(LearningStatus.NEW, word.status)
        repeat(4) { word = scheduler.review(word, ReviewGrade.GOOD, TEST_NOW) }
        assertEquals(LearningStatus.LEARNING, word.status)
        word = scheduler.review(word, ReviewGrade.GOOD, TEST_NOW)
        assertEquals(LearningStatus.LEARNED, word.status)
    }
}

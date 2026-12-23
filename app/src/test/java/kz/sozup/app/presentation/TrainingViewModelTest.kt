package kz.sozup.app.presentation

import androidx.lifecycle.ViewModelStore
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.usecase.GetTrainingWordsUseCase
import kz.sozup.app.domain.usecase.GradeCardUseCase
import kz.sozup.app.domain.usecase.SpacedRepetitionScheduler
import kz.sozup.app.presentation.viewmodel.TrainingUiState
import kz.sozup.app.presentation.viewmodel.TrainingViewModel
import kz.sozup.app.testing.FakeClock
import kz.sozup.app.testing.FakePlayer
import kz.sozup.app.testing.FakeReminderScheduler
import kz.sozup.app.testing.FakeTrainingRepository
import kz.sozup.app.testing.FakeWordRepository
import kz.sozup.app.testing.MainDispatcherRule
import kz.sozup.app.testing.TEST_NOW
import kz.sozup.app.testing.diskFailure
import kz.sozup.app.testing.testWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit

class TrainingViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val words = FakeWordRepository()
    private val training = FakeTrainingRepository(words)
    private val reminders = FakeReminderScheduler()
    private val player = FakePlayer()

    private fun createViewModel(vararg initial: Word): TrainingViewModel {
        words.words.value = initial.toList()
        val clock = FakeClock()
        val scheduler = SpacedRepetitionScheduler()
        return TrainingViewModel(
            GetTrainingWordsUseCase(words, clock),
            GradeCardUseCase(training, scheduler, reminders, clock),
            scheduler,
            player,
        )
    }

    private fun TrainingViewModel.answer(grade: ReviewGrade) {
        flip()
        grade(grade)
    }

    private val TrainingViewModel.card get() = state.value as TrainingUiState.Card

    @Test
    fun `only due words are trained`() {
        val viewModel = createViewModel(
            testWord("due", id = 1),
            testWord("later", id = 2, nextReviewAt = TEST_NOW + 1),
        )
        assertEquals("due", viewModel.card.word.word)
        assertEquals(1, viewModel.card.total)
    }

    @Test
    fun `nothing due shows the next review time`() {
        val next = TEST_NOW + TimeUnit.DAYS.toMillis(1)
        val viewModel = createViewModel(testWord("later", id = 1, nextReviewAt = next))
        assertEquals(TrainingUiState.Empty(next), viewModel.state.value)
        assertEquals(TrainingUiState.Empty(null), createViewModel().state.value)
    }

    @Test
    fun `grade before the answer is ignored`() {
        val viewModel = createViewModel(testWord("apple", id = 1))
        viewModel.grade(ReviewGrade.EASY)
        assertFalse(viewModel.card.isFlipped)
        assertTrue(training.reviews.value.isEmpty())
    }

    @Test
    fun `answers move cards update schedule and end with summary`() {
        val viewModel = createViewModel(testWord("one", id = 1), testWord("two", id = 2))

        viewModel.answer(ReviewGrade.GOOD)
        assertEquals("two", viewModel.card.word.word)
        assertEquals(2, viewModel.card.position)
        assertFalse(viewModel.card.isFlipped)
        viewModel.answer(ReviewGrade.FORGOT)

        val summary = viewModel.state.value as TrainingUiState.Finished
        assertEquals(mapOf(ReviewGrade.GOOD to 1, ReviewGrade.FORGOT to 1), summary.answers)
        assertEquals(50, summary.successPercent)
        assertEquals(TEST_NOW + TimeUnit.DAYS.toMillis(1), words.words.value[0].nextReviewAt)
        assertEquals(TEST_NOW + TimeUnit.MINUTES.toMillis(10), words.words.value[1].nextReviewAt)
        assertEquals("одна тренировка", 1, training.reviews.value.distinctBy { it.sessionId }.size)
        assertEquals(2, reminders.nearestCount)
    }

    @Test
    fun `failed save keeps the card and allows retry`() {
        val viewModel = createViewModel(testWord("apple", id = 1))
        training.failure = diskFailure
        viewModel.answer(ReviewGrade.GOOD)
        assertEquals(AppError.STORAGE, viewModel.card.saveError)
        assertFalse(viewModel.card.isSaving)

        training.failure = null
        viewModel.grade(ReviewGrade.GOOD)
        assertTrue(viewModel.state.value is TrainingUiState.Finished)
        assertEquals(1, training.reviews.value.size)
    }

    @Test
    fun `load failure can be retried`() {
        words.failure = diskFailure
        val viewModel = createViewModel(testWord("apple", id = 1))
        assertEquals(TrainingUiState.Error(AppError.STORAGE), viewModel.state.value)
        words.failure = null
        viewModel.start()
        assertEquals("apple", viewModel.card.word.word)
    }

    @Test
    fun `interval hints match what each grade does`() {
        val viewModel = createViewModel(testWord("apple", id = 1, reviewCount = 1, stage = 1))
        assertEquals(TimeUnit.MINUTES.toMillis(10), viewModel.card.intervals[ReviewGrade.FORGOT])
        assertEquals(TimeUnit.DAYS.toMillis(7), viewModel.card.intervals[ReviewGrade.EASY])
    }

    @Test
    fun `audio player is released with the view model`() {
        val store = ViewModelStore()
        store.put("training", createViewModel(testWord("apple", id = 1)))
        store.clear()
        assertTrue(player.isReleased)
    }
}

package kz.sozup.app.domain.usecase

import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.repository.ReminderScheduler
import kz.sozup.app.domain.repository.TrainingRepository
import kz.sozup.app.domain.repository.WordRepository
import java.time.Clock
import javax.inject.Inject

class GetTrainingWordsUseCase @Inject constructor(
    private val repository: WordRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): List<Word> = repository.getDueWords(clock.millis(), SESSION_LIMIT)

    /** Когда подойдёт срок следующей карточки, если сейчас повторять нечего. */
    suspend fun nextReviewAt(): Long? = repository.getNextReviewAfter(clock.millis())

    companion object {
        const val SESSION_LIMIT = 20
    }
}

/** Оценивает карточку: считает новый срок, пишет историю и обновляет напоминание. */
class GradeCardUseCase @Inject constructor(
    private val trainingRepository: TrainingRepository,
    private val scheduler: SpacedRepetitionScheduler,
    private val reminderScheduler: ReminderScheduler,
    private val clock: Clock,
) {
    /** Возвращает id тренировки или [sessionId], если слово успели удалить. */
    suspend operator fun invoke(sessionId: Long?, word: Word, grade: ReviewGrade): Long? {
        val updated = scheduler.review(word, grade, clock.millis())
        val savedSessionId = trainingRepository.recordReview(sessionId, updated, grade)
        reminderScheduler.scheduleNearestReview()
        return savedSessionId ?: sessionId
    }
}

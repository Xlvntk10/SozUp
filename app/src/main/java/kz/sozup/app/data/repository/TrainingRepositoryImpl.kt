package kz.sozup.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kz.sozup.app.data.local.dao.TrainingDao
import kz.sozup.app.data.mapper.toDomain
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.ReviewRecord
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.repository.TrainingRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrainingRepositoryImpl @Inject constructor(
    private val trainingDao: TrainingDao,
) : TrainingRepository {

    override fun observeReviews(): Flow<List<ReviewRecord>> =
        trainingDao.observeReviews().distinctUntilChanged().map { reviews -> reviews.map { it.toDomain() } }

    override fun observeSessionCount(): Flow<Int> =
        trainingDao.observeSessionCount().distinctUntilChanged()

    override suspend fun recordReview(sessionId: Long?, updatedWord: Word, grade: ReviewGrade): Long? =
        trainingDao.recordReview(
            sessionId = sessionId,
            wordId = updatedWord.id,
            stage = updatedWord.learningStage,
            interval = updatedWord.interval,
            reviewedAt = requireNotNull(updatedWord.lastReviewedAt) { "Слово ещё не оценено" },
            nextReviewAt = updatedWord.nextReviewAt,
            grade = grade.name,
            isSuccessful = grade.isSuccessful,
        )
}

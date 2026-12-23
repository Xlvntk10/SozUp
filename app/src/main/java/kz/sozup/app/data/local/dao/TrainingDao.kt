package kz.sozup.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kz.sozup.app.data.local.entity.ReviewHistoryEntity
import kz.sozup.app.data.local.entity.TrainingSessionEntity

@Dao
interface TrainingDao {

    @Query("SELECT * FROM review_history ORDER BY reviewedAt")
    fun observeReviews(): Flow<List<ReviewHistoryEntity>>

    @Query("SELECT COUNT(*) FROM training_sessions")
    fun observeSessionCount(): Flow<Int>

    @Query("SELECT * FROM training_sessions WHERE id = :id")
    suspend fun getSession(id: Long): TrainingSessionEntity?

    @Insert
    suspend fun insertSession(session: TrainingSessionEntity): Long

    @Insert
    suspend fun insertReview(review: ReviewHistoryEntity): Long

    @Query(
        """
        UPDATE training_sessions SET
            lastAnswerAt = :answeredAt,
            answers = answers + 1,
            successfulAnswers = successfulAnswers + :successIncrement
        WHERE id = :id
        """,
    )
    suspend fun addAnswerToSession(id: Long, answeredAt: Long, successIncrement: Int)

    @Query(
        """
        UPDATE words SET
            learningStage = :stage,
            reviewInterval = :interval,
            lastReviewedAt = :reviewedAt,
            nextReviewAt = :nextReviewAt,
            reviewCount = reviewCount + 1
        WHERE id = :wordId
        """,
    )
    suspend fun updateSchedule(
        wordId: Long,
        stage: Int,
        interval: Long,
        reviewedAt: Long,
        nextReviewAt: Long,
    ): Int

    /**
     * Сохраняет ответ целиком или не сохраняет ничего.
     * Возвращает id тренировки или null, если слово уже удалено.
     */
    @Transaction
    suspend fun recordReview(
        sessionId: Long?,
        wordId: Long,
        stage: Int,
        interval: Long,
        reviewedAt: Long,
        nextReviewAt: Long,
        grade: String,
        isSuccessful: Boolean,
    ): Long? {
        if (updateSchedule(wordId, stage, interval, reviewedAt, nextReviewAt) == 0) return null
        val session = sessionId ?: insertSession(
            TrainingSessionEntity(
                startedAt = reviewedAt,
                lastAnswerAt = reviewedAt,
                answers = 0,
                successfulAnswers = 0,
            ),
        )
        insertReview(
            ReviewHistoryEntity(
                wordId = wordId,
                sessionId = session,
                grade = grade,
                reviewedAt = reviewedAt,
            ),
        )
        addAnswerToSession(session, reviewedAt, if (isSuccessful) 1 else 0)
        return session
    }
}

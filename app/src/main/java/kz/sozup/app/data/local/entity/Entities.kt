package kz.sozup.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "words",
    indices = [Index(value = ["normalizedWord"], unique = true), Index("nextReviewAt")],
)
data class WordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val normalizedWord: String,
    val translation: String,
    val transcription: String?,
    val definition: String?,
    val example: String?,
    val audioUrl: String?,
    val partOfSpeech: String?,
    val createdAt: Long,
    val lastReviewedAt: Long?,
    val nextReviewAt: Long,
    val reviewCount: Int,
    @ColumnInfo(name = "reviewInterval") val interval: Long,
    val learningStage: Int,
    val isFavorite: Boolean,
)

/** Одна тренировка: от первой оценённой карточки до выхода с экрана. */
@Entity(tableName = "training_sessions")
data class TrainingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val lastAnswerAt: Long,
    val answers: Int,
    val successfulAnswers: Int,
)

/**
 * История ответов. При удалении слова запись остаётся с пустым wordId,
 * чтобы серия дней и процент успеха не менялись задним числом.
 */
@Entity(
    tableName = "review_history",
    foreignKeys = [
        ForeignKey(
            entity = WordEntity::class,
            parentColumns = ["id"],
            childColumns = ["wordId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = TrainingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("wordId"), Index("sessionId"), Index("reviewedAt")],
)
data class ReviewHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordId: Long?,
    val sessionId: Long,
    val grade: String,
    val reviewedAt: Long,
)

/** Ответ API, сохранённый для работы без сети и экономии бесплатных запросов. */
@Entity(tableName = "lookup_cache")
data class LookupCacheEntity(
    @PrimaryKey val normalizedWord: String,
    val transcription: String?,
    val audioUrl: String?,
    val meaningsJson: String,
    val translationsJson: String,
    val fetchedAt: Long,
)

package kz.sozup.app.domain.model

/** Самооценка ответа. Успешным считается любой ответ, кроме [FORGOT]. */
enum class ReviewGrade(val isSuccessful: Boolean) {
    FORGOT(false),
    HARD(true),
    GOOD(true),
    EASY(true),
}

/** Одна оценённая карточка из истории тренировок. */
data class ReviewRecord(
    val id: Long = 0,
    val wordId: Long?,
    val sessionId: Long,
    val grade: ReviewGrade,
    val reviewedAt: Long,
)

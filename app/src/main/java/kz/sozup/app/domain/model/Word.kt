package kz.sozup.app.domain.model

/** Слово из личного словаря пользователя. Время хранится в миллисекундах UTC. */
data class Word(
    val id: Long = 0,
    val word: String,
    val normalizedWord: String,
    val translation: String,
    val transcription: String? = null,
    val definition: String? = null,
    val example: String? = null,
    val audioUrl: String? = null,
    val partOfSpeech: String? = null,
    val createdAt: Long,
    val lastReviewedAt: Long? = null,
    val nextReviewAt: Long,
    val reviewCount: Int = 0,
    /** Текущий интервал повторения в миллисекундах, 0 для нового слова. */
    val interval: Long = 0,
    /** Индекс этапа в списке интервалов, от 0 до [LAST_STAGE]. */
    val learningStage: Int = 0,
    val isFavorite: Boolean = false,
) {
    val status: LearningStatus
        get() = when {
            reviewCount == 0 -> LearningStatus.NEW
            learningStage >= LAST_STAGE -> LearningStatus.LEARNED
            else -> LearningStatus.LEARNING
        }

    fun isDue(now: Long): Boolean = nextReviewAt <= now

    companion object {
        const val LAST_STAGE = 5
    }
}

enum class LearningStatus { NEW, LEARNING, LEARNED }

enum class WordFilter { ALL, NEW, LEARNING, LEARNED, FAVORITE }

enum class WordSort { NEWEST, OLDEST, ALPHABET_ASC, ALPHABET_DESC }

/** Поля, которые пользователь заполняет сам или получает из поиска. */
data class WordDraft(
    val word: String,
    val translation: String,
    val transcription: String? = null,
    val definition: String? = null,
    val example: String? = null,
    val audioUrl: String? = null,
    val partOfSpeech: String? = null,
)

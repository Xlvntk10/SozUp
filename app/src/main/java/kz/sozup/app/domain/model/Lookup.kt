package kz.sozup.app.domain.model

/** Одно значение слова из англоязычного словаря. */
data class Meaning(
    val partOfSpeech: String?,
    val definition: String,
    val example: String?,
)

/**
 * Объединённый ответ двух API. Любая часть может отсутствовать:
 * причина хранится в [dictionaryError] и [translationError].
 */
data class WordLookup(
    val word: String,
    val transcription: String? = null,
    val audioUrl: String? = null,
    val meanings: List<Meaning> = emptyList(),
    val translations: List<String> = emptyList(),
    val dictionaryError: AppError? = null,
    val translationError: AppError? = null,
    val isFromCache: Boolean = false,
) {
    val isComplete: Boolean get() = meanings.isNotEmpty() && translations.isNotEmpty()
    val hasData: Boolean get() = meanings.isNotEmpty() || translations.isNotEmpty()
}

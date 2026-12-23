package kz.sozup.app.domain.model

/** Ошибки, понятные слою представления. Детали HTTP и JSON сюда не попадают. */
enum class AppError {
    NO_INTERNET,
    TIMEOUT,
    RATE_LIMITED,
    SERVER,
    MALFORMED_RESPONSE,
    NOT_FOUND,
    EMPTY_RESPONSE,
    STORAGE,
    UNKNOWN,
}

sealed interface DataResult<out T> {
    data class Success<T>(val data: T) : DataResult<T>
    data class Failure(val error: AppError) : DataResult<Nothing>
}

enum class InputError {
    EMPTY_WORD,
    WORD_TOO_LONG,
    WORD_NOT_ENGLISH,
    EMPTY_TRANSLATION,
    TRANSLATION_TOO_LONG,
}

/** Результат добавления или изменения слова. */
sealed interface SaveWordResult {
    data class Saved(val id: Long) : SaveWordResult
    data class Duplicate(val existingId: Long) : SaveWordResult
    data class Invalid(val errors: Set<InputError>) : SaveWordResult
    data object NotFound : SaveWordResult
}

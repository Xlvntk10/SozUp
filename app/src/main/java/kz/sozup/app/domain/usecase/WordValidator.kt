package kz.sozup.app.domain.usecase

import kz.sozup.app.domain.model.InputError
import java.util.Locale
import javax.inject.Inject

/** Проверка и нормализация пользовательского ввода. */
class WordValidator @Inject constructor() {

    /** «  Look   UP » и «look up» считаются одним словом. */
    fun normalize(raw: String): String = clean(raw).lowercase(Locale.ROOT)

    fun clean(raw: String): String = raw
        .replace('’', '\'')
        .trim()
        .replace(WHITESPACE, " ")

    fun validateWord(raw: String): InputError? {
        val word = clean(raw)
        return when {
            word.isEmpty() -> InputError.EMPTY_WORD
            word.length > MAX_WORD_LENGTH -> InputError.WORD_TOO_LONG
            !ENGLISH_WORD.matches(word) -> InputError.WORD_NOT_ENGLISH
            else -> null
        }
    }

    fun validateTranslation(raw: String): InputError? {
        val translation = raw.trim()
        return when {
            translation.isEmpty() -> InputError.EMPTY_TRANSLATION
            translation.length > MAX_TRANSLATION_LENGTH -> InputError.TRANSLATION_TOO_LONG
            else -> null
        }
    }

    fun validate(word: String, translation: String): Set<InputError> =
        setOfNotNull(validateWord(word), validateTranslation(translation))

    companion object {
        const val MAX_WORD_LENGTH = 50
        const val MAX_TRANSLATION_LENGTH = 120
        private val WHITESPACE = Regex("\\s+")
        private val ENGLISH_WORD = Regex("[A-Za-z]+(?:[ '-][A-Za-z]+)*'?")
    }
}

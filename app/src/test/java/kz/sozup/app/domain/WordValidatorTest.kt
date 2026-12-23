package kz.sozup.app.domain

import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.usecase.WordValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WordValidatorTest {

    private val validator = WordValidator()

    @Test
    fun `blank word is rejected`() {
        assertEquals(InputError.EMPTY_WORD, validator.validateWord(""))
        assertEquals(InputError.EMPTY_WORD, validator.validateWord("   \n"))
    }

    @Test
    fun `cyrillic digits and symbols are rejected`() {
        listOf("яблоко", "abc1", "a/b", "hello!", "-word", "а").forEach {
            assertEquals(it, InputError.WORD_NOT_ENGLISH, validator.validateWord(it))
        }
    }

    @Test
    fun `phrases hyphens and apostrophes are accepted`() {
        listOf("apple", "look up", "well-known", "don't", "don’t").forEach {
            assertNull(it, validator.validateWord(it))
        }
    }

    @Test
    fun `length limit is inclusive`() {
        assertNull(validator.validateWord("a".repeat(WordValidator.MAX_WORD_LENGTH)))
        assertEquals(
            InputError.WORD_TOO_LONG,
            validator.validateWord("a".repeat(WordValidator.MAX_WORD_LENGTH + 1)),
        )
    }

    @Test
    fun `normalization ignores case spaces and typographic apostrophe`() {
        assertEquals("look up", validator.normalize("  Look   UP "))
        assertEquals("don't", validator.normalize("Don’t"))
    }

    @Test
    fun `translation must not be blank or too long`() {
        assertEquals(InputError.EMPTY_TRANSLATION, validator.validateTranslation(" "))
        assertEquals(
            InputError.TRANSLATION_TOO_LONG,
            validator.validateTranslation("я".repeat(WordValidator.MAX_TRANSLATION_LENGTH + 1)),
        )
        assertNull(validator.validateTranslation("яблоко"))
    }
}

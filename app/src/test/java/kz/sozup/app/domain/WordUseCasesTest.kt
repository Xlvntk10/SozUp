package kz.sozup.app.domain

import kotlinx.coroutines.test.runTest
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.model.SaveWordResult
import kz.sozup.app.domain.model.WordDraft
import kz.sozup.app.domain.model.WordFilter
import kz.sozup.app.domain.model.WordSort
import kz.sozup.app.domain.usecase.AddWordUseCase
import kz.sozup.app.domain.usecase.ObserveDictionaryUseCase
import kz.sozup.app.domain.usecase.UpdateWordUseCase
import kz.sozup.app.domain.usecase.WordValidator
import kz.sozup.app.testing.FakeClock
import kz.sozup.app.testing.FakeWordRepository
import kz.sozup.app.testing.TEST_NOW
import kz.sozup.app.testing.testWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordUseCasesTest {

    private val repository = FakeWordRepository()
    private val addWord = AddWordUseCase(repository, WordValidator(), FakeClock())
    private val updateWord = UpdateWordUseCase(repository, WordValidator())
    private val dictionary = ObserveDictionaryUseCase(repository)

    @Test
    fun `added word is normalized and due immediately`() = runTest {
        val result = addWord(WordDraft("  Look   Up ", " искать ", example = "  "))

        assertEquals(SaveWordResult.Saved(1), result)
        val word = repository.words.value.single()
        assertEquals("Look Up", word.word)
        assertEquals("look up", word.normalizedWord)
        assertEquals("искать", word.translation)
        assertNull(word.example)
        assertTrue(word.isDue(TEST_NOW))
    }

    @Test
    fun `duplicate with different case is not added`() = runTest {
        addWord(WordDraft("Apple", "яблоко"))
        assertEquals(SaveWordResult.Duplicate(1), addWord(WordDraft(" aPPLE ", "другое")))
        assertEquals("яблоко", repository.words.value.single().translation)
    }

    @Test
    fun `invalid draft reports every wrong field`() = runTest {
        assertEquals(
            SaveWordResult.Invalid(setOf(InputError.WORD_NOT_ENGLISH, InputError.EMPTY_TRANSLATION)),
            addWord(WordDraft("слово", "")),
        )
        assertTrue(repository.words.value.isEmpty())
    }

    @Test
    fun `editing text keeps learning progress`() = runTest {
        repository.words.value = listOf(testWord("apple", id = 1, reviewCount = 4, stage = 3))

        updateWord(1, WordDraft("apple", "яблоко"))

        val word = repository.words.value.single()
        assertEquals("яблоко", word.translation)
        assertEquals(4, word.reviewCount)
        assertEquals(3, word.learningStage)
    }

    @Test
    fun `renaming to an existing word is a duplicate`() = runTest {
        repository.words.value = listOf(testWord("apple", id = 1), testWord("pear", id = 2))
        assertEquals(SaveWordResult.Duplicate(1), updateWord(2, WordDraft("Apple", "груша")))
    }

    @Test
    fun `renaming drops audio of the old spelling`() = runTest {
        repository.words.value = listOf(testWord("aple", id = 1).copy(audioUrl = "https://a/aple.mp3"))
        updateWord(1, WordDraft("apple", "яблоко", audioUrl = "https://a/aple.mp3"))
        assertNull(repository.words.value.single().audioUrl)
    }

    @Test
    fun `updating a deleted word reports not found`() = runTest {
        assertEquals(SaveWordResult.NotFound, updateWord(42, WordDraft("apple", "яблоко")))
    }

    @Test
    fun `dictionary search ignores case in both languages`() {
        val words = listOf(testWord("Apple", translation = "Яблоко"), testWord("Pear", translation = "Груша"))
        fun find(query: String) =
            dictionary.select(words, query, WordFilter.ALL, WordSort.NEWEST).map { it.word }
        assertEquals(listOf("Apple"), find("aPP"))
        assertEquals(listOf("Apple"), find(" яблоко "))
        assertEquals(emptyList<String>(), find("вишня"))
    }

    @Test
    fun `dictionary filters by status and favorites`() {
        val words = listOf(
            testWord("new", isFavorite = true),
            testWord("learning", reviewCount = 1, stage = 1),
            testWord("learned", reviewCount = 5, stage = 5),
        )
        fun filter(filter: WordFilter) = dictionary.select(words, "", filter, WordSort.ALPHABET_ASC).map { it.word }
        assertEquals(listOf("learned", "learning", "new"), filter(WordFilter.ALL))
        assertEquals(listOf("new"), filter(WordFilter.NEW))
        assertEquals(listOf("learning"), filter(WordFilter.LEARNING))
        assertEquals(listOf("learned"), filter(WordFilter.LEARNED))
        assertEquals(listOf("new"), filter(WordFilter.FAVORITE))
    }

    @Test
    fun `dictionary sorts by date and alphabet`() {
        val words = listOf(
            testWord("banana", createdAt = 2),
            testWord("Cherry", createdAt = 3),
            testWord("apple", createdAt = 1),
        )
        fun sort(sort: WordSort) = dictionary.select(words, "", WordFilter.ALL, sort).map { it.word }
        assertEquals(listOf("Cherry", "banana", "apple"), sort(WordSort.NEWEST))
        assertEquals(listOf("apple", "banana", "Cherry"), sort(WordSort.OLDEST))
        assertEquals(listOf("apple", "banana", "Cherry"), sort(WordSort.ALPHABET_ASC))
        assertEquals(listOf("Cherry", "banana", "apple"), sort(WordSort.ALPHABET_DESC))
    }
}

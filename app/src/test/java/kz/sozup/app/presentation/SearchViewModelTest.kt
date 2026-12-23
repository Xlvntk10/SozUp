package kz.sozup.app.presentation

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.model.Meaning
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.domain.usecase.AddWordUseCase
import kz.sozup.app.domain.usecase.LookupWordUseCase
import kz.sozup.app.domain.usecase.WordValidator
import kz.sozup.app.presentation.viewmodel.SearchContent
import kz.sozup.app.presentation.viewmodel.SearchViewModel
import kz.sozup.app.testing.FakeClock
import kz.sozup.app.testing.FakeLookupRepository
import kz.sozup.app.testing.FakePlayer
import kz.sozup.app.testing.FakeWordRepository
import kz.sozup.app.testing.MainDispatcherRule
import kz.sozup.app.testing.diskFailure
import kz.sozup.app.testing.testWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val lookups = FakeLookupRepository()
    private val words = FakeWordRepository()
    private val player = FakePlayer()
    private val validator = WordValidator()

    // Создаётся внутри теста, когда правило уже подменило Dispatchers.Main.
    private val viewModel by lazy {
        SearchViewModel(
            SavedStateHandle(),
            LookupWordUseCase(lookups, validator),
            AddWordUseCase(words, validator, FakeClock()),
            validator,
            player,
            words,
        )
    }

    private val apple = WordLookup(
        word = "apple",
        audioUrl = "https://a/apple.mp3",
        meanings = listOf(Meaning("noun", "A fruit.", null), Meaning("noun", "A tree.", "Under the apple.")),
        translations = listOf("яблоко", "яблоня"),
    )

    private fun TestScope.collectState() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
    }

    private fun search(query: String) {
        viewModel.onQueryChange(query)
        viewModel.search()
    }

    private val result get() = viewModel.state.value.content as SearchContent.Result

    @Test
    fun `invalid input is explained without a request`() = runTest {
        collectState()
        search(" ")
        assertEquals(InputError.EMPTY_WORD, viewModel.state.value.inputError)
        search("слово")
        assertEquals(InputError.WORD_NOT_ENGLISH, viewModel.state.value.inputError)
        assertTrue(lookups.requests.isEmpty())
    }

    @Test
    fun `search shows loading and then result`() = runTest {
        collectState()
        lookups.result = DataResult.Success(apple)
        lookups.gate = CompletableDeferred()

        search(" Apple ")
        assertEquals(SearchContent.Loading, viewModel.state.value.content)

        lookups.gate!!.complete(Unit)
        assertEquals("яблоко", result.translation)
        assertEquals(listOf("apple"), lookups.requests)
    }

    @Test
    fun `failure can be retried`() = runTest {
        collectState()
        lookups.result = DataResult.Failure(AppError.NO_INTERNET)
        search("apple")
        assertEquals(SearchContent.Failure("apple", AppError.NO_INTERNET), viewModel.state.value.content)

        lookups.result = DataResult.Success(apple)
        viewModel.search()
        assertEquals("apple", result.lookup.word)
    }

    @Test
    fun `saved word keeps edited translation and chosen meaning`() = runTest {
        collectState()
        lookups.result = DataResult.Success(apple)
        search("apple")
        viewModel.onTranslationChange("яблочко")
        viewModel.onMeaningSelect(1)
        viewModel.save()

        val saved = words.words.value.single()
        assertEquals("яблочко", saved.translation)
        assertEquals("A tree.", saved.definition)
        assertEquals(saved.id, viewModel.state.value.savedWordId)
    }

    @Test
    fun `word already in dictionary is recognized`() = runTest {
        collectState()
        words.words.value = listOf(testWord("apple", id = 7))
        lookups.result = DataResult.Success(apple)
        search("APPLE")
        assertEquals(7L, viewModel.state.value.savedWordId)
    }

    @Test
    fun `empty translation is not saved`() = runTest {
        collectState()
        lookups.result = DataResult.Success(apple.copy(translations = emptyList()))
        search("apple")
        viewModel.save()
        assertEquals(InputError.EMPTY_TRANSLATION, result.translationInputError)
        assertTrue(words.words.value.isEmpty())
    }

    @Test
    fun `storage failure becomes a message`() = runTest {
        collectState()
        lookups.result = DataResult.Success(apple)
        search("apple")
        words.failure = diskFailure
        viewModel.save()
        assertEquals(AppError.STORAGE, result.saveError)
        assertEquals(false, result.isSaving)
    }

    @Test
    fun `pronunciation uses recording of the found word`() = runTest {
        collectState()
        lookups.result = DataResult.Success(apple)
        search("apple")
        viewModel.playPronunciation()
        assertEquals(listOf("apple" to "https://a/apple.mp3"), player.played)
    }
}

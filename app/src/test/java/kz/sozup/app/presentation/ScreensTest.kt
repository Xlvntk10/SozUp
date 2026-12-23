package kz.sozup.app.presentation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.model.Meaning
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.presentation.screens.SearchActions
import kz.sozup.app.presentation.screens.SearchContentScreen
import kz.sozup.app.presentation.screens.TrainingContent
import kz.sozup.app.presentation.theme.SozUpTheme
import kz.sozup.app.presentation.viewmodel.SearchContent
import kz.sozup.app.presentation.viewmodel.SearchUiState
import kz.sozup.app.presentation.viewmodel.TrainingUiState
import kz.sozup.app.testing.testWord
import kz.sozup.app.utils.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "w360dp-h740dp-xhdpi")
class ScreensTest {

    @get:Rule val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions = SearchActions(
        onQueryChange = {},
        onClear = {},
        onSearch = { calls += "search" },
        onTranslationChange = {},
        onMeaningSelect = {},
        onPlay = {},
        onSave = { calls += "save" },
        onOpenWord = { calls += "open $it" },
        onAddManually = { calls += "manual $it" },
    )

    private fun show(content: @Composable () -> Unit) =
        compose.setContent { SozUpTheme(isDark = false, content = content) }

    private fun showSearch(state: SearchUiState) =
        show { SearchContentScreen(state, PlaybackState.IDLE, actions) }

    @Test
    fun `offline error offers retry and manual input`() {
        showSearch(SearchUiState("apple", content = SearchContent.Failure("apple", AppError.NO_INTERNET)))
        compose.onNodeWithText("Нет подключения к интернету").assertIsDisplayed()
        compose.onNodeWithText("Повторить").performScrollTo().performClick()
        compose.onNodeWithText("Добавить вручную").performScrollTo().performClick()
        assertEquals(listOf("search", "manual apple"), calls)
    }

    @Test
    fun `input error is shown under the field`() {
        showSearch(SearchUiState(inputError = InputError.EMPTY_WORD))
        compose.onNodeWithText("Введите английское слово").assertIsDisplayed()
    }

    @Test
    fun `partial result explains missing translation and can be saved`() {
        val lookup = WordLookup(
            word = "apple",
            meanings = listOf(Meaning("noun", "A fruit.", null)),
            translationError = AppError.RATE_LIMITED,
        )
        showSearch(SearchUiState("apple", content = SearchContent.Result(lookup, translation = "")))
        compose.onNodeWithText("Лимит бесплатных запросов исчерпан", substring = true).assertIsDisplayed()
        compose.onNodeWithText("A fruit.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("save_button").performScrollTo().performClick()
        assertEquals(listOf("save"), calls)
    }

    @Test
    fun `saved word opens from search`() {
        val lookup = WordLookup("apple", translations = listOf("яблоко"))
        showSearch(SearchUiState("apple", content = SearchContent.Result(lookup, "яблоко"), savedWordId = 5))
        compose.onNodeWithTag("open_saved_button").performScrollTo().performClick()
        assertEquals(listOf("open 5"), calls)
    }

    private fun card(isFlipped: Boolean) = TrainingUiState.Card(
        word = testWord("apple", 1, translation = "яблоко"),
        position = 1,
        total = 3,
        intervals = ReviewGrade.entries.associateWith { 600_000L },
        isFlipped = isFlipped,
    )

    private fun showTraining(state: TrainingUiState) = show {
        TrainingContent(
            state, PlaybackState.IDLE,
            onClose = { calls += "close" },
            onFlip = { calls += "flip" },
            onGrade = { calls += it.name },
            onPlay = {},
            onRestart = {},
        )
    }

    @Test
    fun `front side hides translation and grades`() {
        showTraining(card(isFlipped = false))
        compose.onNodeWithText("apple").assertIsDisplayed()
        compose.onNodeWithText("яблоко").assertDoesNotExist()
        compose.onNodeWithTag("grade_GOOD").assertDoesNotExist()
        compose.onNodeWithText("Показать ответ").performClick()
        assertEquals(listOf("flip"), calls)
    }

    @Test
    fun `back side shows translation and four grades`() {
        showTraining(card(isFlipped = true))
        compose.onNodeWithText("яблоко").assertIsDisplayed()
        ReviewGrade.entries.forEach { compose.onNodeWithTag("grade_${it.name}").assertIsDisplayed().performClick() }
        assertEquals(ReviewGrade.entries.map { it.name }, calls)
    }

    @Test
    fun `summary shows success rate`() {
        showTraining(TrainingUiState.Finished(mapOf(ReviewGrade.GOOD to 3, ReviewGrade.FORGOT to 1)))
        compose.onNodeWithText("75%").assertIsDisplayed()
        compose.onNodeWithText("Вы повторили 4 карточки").assertIsDisplayed()
        compose.onNodeWithText("Готово").performScrollTo().performClick()
        assertEquals(listOf("close"), calls)
    }
}

package kz.sozup.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Проверка на устройстве: настоящие Hilt, Room и навигация. Интернет не нужен. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun wordAddedManuallyAppearsInDictionaryAndSurvivesRecreation() {
        // Слово уникально, чтобы тест не зависел от уже сохранённых данных.
        val word = "test" + System.currentTimeMillis().toString().map { 'a' + it.digitToInt() }.joinToString("")

        compose.waitUntilAtLeastOneExists(hasText("Словарь"), TIMEOUT)
        compose.onAllNodesWithText("Словарь").onLast().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Своё слово"), TIMEOUT)
        compose.onNodeWithText("Своё слово").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("word_field"), TIMEOUT)
        compose.onNodeWithTag("word_field").performTextInput(word)
        compose.onNodeWithTag("translation_field").performTextInput("проверка")
        compose.onNodeWithTag("save_button").performScrollTo().performClick()

        compose.waitUntilAtLeastOneExists(hasText(word), TIMEOUT)
        compose.activityRule.scenario.recreate()
        compose.waitUntilAtLeastOneExists(hasText(word), TIMEOUT)
        compose.onNodeWithText(word).assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}

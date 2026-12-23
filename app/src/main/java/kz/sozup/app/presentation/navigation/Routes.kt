package kz.sozup.app.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object SearchRoute

@Serializable
data object DictionaryRoute

@Serializable
data object StatisticsRoute

@Serializable
data object SettingsRoute

@Serializable
data object TrainingRoute

@Serializable
data class WordDetailRoute(val id: Long)

/** [id] равен null при добавлении нового слова. */
@Serializable
data class WordEditRoute(val id: Long? = null, val initialWord: String = "")

enum class TopLevelDestination(val route: Any, val label: String, val icon: ImageVector) {
    HOME(HomeRoute, "Главная", Icons.Rounded.Home),
    SEARCH(SearchRoute, "Поиск", Icons.Rounded.Search),
    DICTIONARY(DictionaryRoute, "Словарь", Icons.AutoMirrored.Rounded.MenuBook),
    STATISTICS(StatisticsRoute, "Прогресс", Icons.Rounded.BarChart),
    SETTINGS(SettingsRoute, "Настройки", Icons.Rounded.Settings),
}

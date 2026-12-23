package kz.sozup.app.domain.model

import java.time.LocalTime

enum class ThemeMode { LIGHT, DARK, SYSTEM }

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyGoal: Int = DEFAULT_DAILY_GOAL,
    val remindersEnabled: Boolean = false,
    val reminderTime: LocalTime = LocalTime.of(19, 0),
) {
    companion object {
        const val DEFAULT_DAILY_GOAL = 10
        const val MIN_DAILY_GOAL = 5
        const val MAX_DAILY_GOAL = 50
    }
}

package kz.sozup.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.domain.repository.SettingsRepository
import java.io.IOException
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<UserSettings> = dataStore.data
        .catch { error ->
            // Нечитаемый файл настроек не должен ронять приложение.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toSettings() }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME] = mode.name }
    }

    override suspend fun setDailyGoal(goal: Int) {
        dataStore.edit {
            it[DAILY_GOAL] = goal.coerceIn(UserSettings.MIN_DAILY_GOAL, UserSettings.MAX_DAILY_GOAL)
        }
    }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[REMINDERS_ENABLED] = enabled }
    }

    override suspend fun setReminderTime(time: LocalTime) {
        dataStore.edit { it[REMINDER_MINUTE_OF_DAY] = time.hour * MINUTES_IN_HOUR + time.minute }
    }

    private fun Preferences.toSettings(): UserSettings {
        val defaults = UserSettings()
        return UserSettings(
            themeMode = ThemeMode.entries.find { it.name == this[THEME] } ?: defaults.themeMode,
            dailyGoal = this[DAILY_GOAL] ?: defaults.dailyGoal,
            remindersEnabled = this[REMINDERS_ENABLED] ?: defaults.remindersEnabled,
            reminderTime = this[REMINDER_MINUTE_OF_DAY]
                ?.let { LocalTime.of(it / MINUTES_IN_HOUR, it % MINUTES_IN_HOUR) }
                ?: defaults.reminderTime,
        )
    }

    private companion object {
        const val MINUTES_IN_HOUR = 60
        val THEME = stringPreferencesKey("theme")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_MINUTE_OF_DAY = intPreferencesKey("reminder_minute_of_day")
    }
}

package kz.sozup.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kz.sozup.app.data.repository.SettingsRepositoryImpl
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalTime

class SettingsRepositoryTest {

    @get:Rule val folder = TemporaryFolder()

    private fun <T> withRepository(block: suspend (SettingsRepositoryImpl) -> T): T = runBlocking {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        block(SettingsRepositoryImpl(store)).also { job.cancelAndJoin() }
    }

    @Test
    fun `defaults are used on first launch`() {
        assertEquals(UserSettings(), withRepository { it.settings.first() })
    }

    @Test
    fun `settings survive restart`() {
        withRepository {
            it.setThemeMode(ThemeMode.DARK)
            it.setDailyGoal(25)
            it.setRemindersEnabled(true)
            it.setReminderTime(LocalTime.of(8, 45))
        }
        assertEquals(
            UserSettings(ThemeMode.DARK, 25, true, LocalTime.of(8, 45)),
            withRepository { it.settings.first() },
        )
    }

    @Test
    fun `daily goal stays within limits`() {
        assertEquals(
            UserSettings.MAX_DAILY_GOAL,
            withRepository { it.setDailyGoal(1000); it.settings.first().dailyGoal },
        )
        assertEquals(
            UserSettings.MIN_DAILY_GOAL,
            withRepository { it.setDailyGoal(0); it.settings.first().dailyGoal },
        )
    }
}

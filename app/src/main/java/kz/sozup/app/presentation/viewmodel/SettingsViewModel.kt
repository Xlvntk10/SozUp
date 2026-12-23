package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.domain.repository.ReminderScheduler
import kz.sozup.app.domain.repository.SettingsRepository
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.notification.ReviewNotifier
import java.time.Clock
import java.time.LocalTime
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val wordRepository: WordRepository,
    private val notifier: ReviewNotifier,
    private val clock: Clock,
) : ViewModel() {

    private val source = RetryableSource()
    val state: StateFlow<UiState<UserSettings>> = source.states { settingsRepository.settings }
        .stateIn(viewModelScope, WhileUiSubscribed, UiState.Loading)

    private val _canNotify = MutableStateFlow(notifier.canNotify())

    /** Разрешены ли уведомления в системе. Меняется вне приложения, поэтому перечитывается. */
    val canNotify: StateFlow<Boolean> = _canNotify.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun retry() = source.retry()

    fun refreshPermission() {
        _canNotify.value = notifier.canNotify()
    }

    fun onMessageShown() {
        _message.value = null
    }

    fun setThemeMode(mode: ThemeMode) = save { settingsRepository.setThemeMode(mode) }

    fun setDailyGoal(goal: Int) = save { settingsRepository.setDailyGoal(goal) }

    fun setRemindersEnabled(enabled: Boolean) = save {
        settingsRepository.setRemindersEnabled(enabled)
        reminderScheduler.applySettings()
    }

    fun setReminderTime(time: LocalTime) = save {
        settingsRepository.setReminderTime(time)
        reminderScheduler.applySettings()
    }

    /** Ответ на системный запрос разрешения. */
    fun onPermissionResult(isGranted: Boolean) {
        refreshPermission()
        if (isGranted) {
            setRemindersEnabled(true)
        } else {
            _message.value = "Без разрешения напоминания не придут. Его можно выдать в настройках телефона"
        }
    }

    // Инструменты проверки. Экран показывает их только в debug-сборке.

    fun debugShowNotification() {
        val isShown = notifier.showReviewReminder(dueWords = DEBUG_CARD_COUNT)
        _message.value = if (isShown) "Уведомление отправлено" else "Уведомления запрещены в системе"
    }

    fun debugRunWorker() {
        reminderScheduler.runCheckNow()
        _message.value = "Worker запущен. Уведомление придёт, если напоминания включены и есть слова на повторение"
    }

    fun debugMakeWordsDue() = save {
        wordRepository.makeAllWordsDue(clock.millis())
        _message.value = "Все слова готовы к повторению"
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            if (storageCall { block() } is DataResult.Failure) _message.value = "Не удалось сохранить изменения"
        }
    }

    private companion object {
        const val DEBUG_CARD_COUNT = 12
    }
}

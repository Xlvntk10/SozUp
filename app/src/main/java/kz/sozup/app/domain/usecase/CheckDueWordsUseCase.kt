package kz.sozup.app.domain.usecase

import kotlinx.coroutines.flow.first
import kz.sozup.app.domain.repository.SettingsRepository
import kz.sozup.app.domain.repository.WordRepository
import java.time.Clock
import javax.inject.Inject

/** Сколько карточек ждут повторения. 0, если напоминания выключены. */
class CheckDueWordsUseCase @Inject constructor(
    private val wordRepository: WordRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Int {
        if (!settingsRepository.settings.first().remindersEnabled) return 0
        return wordRepository.countDueWords(clock.millis())
    }
}

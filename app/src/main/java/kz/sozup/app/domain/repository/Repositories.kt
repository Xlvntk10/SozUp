package kz.sozup.app.domain.repository

import kotlinx.coroutines.flow.Flow
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.ReviewRecord
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.model.WordLookup
import java.time.LocalTime

/** Личный словарь. Единственный источник данных: Room. */
interface WordRepository {
    fun observeWords(): Flow<List<Word>>
    fun observeWord(id: Long): Flow<Word?>
    suspend fun getWord(id: Long): Word?
    suspend fun findByNormalizedWord(normalizedWord: String): Word?

    /** Возвращает id нового слова или null, если такое слово уже есть. */
    suspend fun addWord(word: Word): Long?

    /** Возвращает false, если новое написание уже занято другим словом. */
    suspend fun updateWord(word: Word): Boolean
    suspend fun deleteWord(id: Long)
    suspend fun setFavorite(id: Long, isFavorite: Boolean)
    suspend fun getDueWords(now: Long, limit: Int): List<Word>
    suspend fun countDueWords(now: Long): Int

    /** Ближайшее повторение строго после [now]. */
    suspend fun getNextReviewAfter(now: Long): Long?

    /** Переносит срок всех слов на [now]. Используется только в debug-инструментах. */
    suspend fun makeAllWordsDue(now: Long)
}

/** История тренировок. */
interface TrainingRepository {
    fun observeReviews(): Flow<List<ReviewRecord>>
    fun observeSessionCount(): Flow<Int>

    /**
     * Атомарно сохраняет новый срок слова, запись истории и счётчики тренировки.
     * [sessionId] равен null для первой карточки: тогда создаётся новая тренировка.
     */
    suspend fun recordReview(sessionId: Long?, updatedWord: Word, grade: ReviewGrade): Long?
}

/** Поиск слова в сети с кэшем в Room. */
interface LookupRepository {
    suspend fun lookup(normalizedWord: String): DataResult<WordLookup>
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDailyGoal(goal: Int)
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun setReminderTime(time: LocalTime)
}

/** Планировщик фоновых напоминаний. Реализация работает на WorkManager. */
interface ReminderScheduler {
    /** Запускает или останавливает задачи после изменения настроек. */
    suspend fun applySettings()

    /** Восстанавливает задачи при старте приложения, не сбивая уже запланированные. */
    suspend fun ensureScheduled()

    /** Перепланирует разовую проверку на ближайшее повторение. */
    suspend fun scheduleNearestReview()

    /** Немедленно запускает проверку. Используется только в debug-инструментах. */
    fun runCheckNow()
}

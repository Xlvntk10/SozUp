package kz.sozup.app.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kz.sozup.app.data.local.dao.LookupCacheDao
import kz.sozup.app.data.local.entity.LookupCacheEntity
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.ReviewRecord
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.domain.repository.LookupRepository
import kz.sozup.app.domain.repository.ReminderScheduler
import kz.sozup.app.domain.repository.SettingsRepository
import kz.sozup.app.domain.repository.TrainingRepository
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.notification.ReviewNotifier
import kz.sozup.app.utils.PlaybackState
import kz.sozup.app.utils.PronunciationPlayer
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** 23 декабря 2026, 12:00 в Кызылорде. */
val TEST_ZONE: ZoneId = ZoneId.of("Asia/Qyzylorda")
val TEST_NOW: Long = Instant.parse("2026-12-23T07:00:00Z").toEpochMilli()

class FakeClock(var now: Long = TEST_NOW, private val zoneId: ZoneId = TEST_ZONE) : Clock() {
    override fun getZone(): ZoneId = zoneId
    override fun withZone(zone: ZoneId): Clock = FakeClock(now, zone)
    override fun instant(): Instant = Instant.ofEpochMilli(now)
}

fun testWord(
    word: String,
    id: Long = 0,
    translation: String = "перевод",
    createdAt: Long = TEST_NOW,
    nextReviewAt: Long = TEST_NOW,
    reviewCount: Int = 0,
    stage: Int = 0,
    isFavorite: Boolean = false,
) = Word(
    id = id,
    word = word,
    normalizedWord = word.lowercase(),
    translation = translation,
    createdAt = createdAt,
    nextReviewAt = nextReviewAt,
    reviewCount = reviewCount,
    learningStage = stage,
    isFavorite = isFavorite,
)

class FakeWordRepository(initial: List<Word> = emptyList()) : WordRepository {
    val words = MutableStateFlow(initial)
    var failure: Exception? = null

    override fun observeWords(): Flow<List<Word>> = words
    override fun observeWord(id: Long): Flow<Word?> = words.map { list -> list.find { it.id == id } }
    override suspend fun getWord(id: Long): Word? = words.value.find { it.id == id }
    override suspend fun findByNormalizedWord(normalizedWord: String): Word? {
        failure?.let { throw it }
        return words.value.find { it.normalizedWord == normalizedWord }
    }

    override suspend fun addWord(word: Word): Long? {
        if (words.value.any { it.normalizedWord == word.normalizedWord }) return null
        val id = (words.value.maxOfOrNull { it.id } ?: 0) + 1
        words.update { it + word.copy(id = id) }
        return id
    }

    override suspend fun updateWord(word: Word): Boolean {
        val isTaken = words.value.any { it.id != word.id && it.normalizedWord == word.normalizedWord }
        if (isTaken) return false
        words.update { list -> list.map { if (it.id == word.id) word else it } }
        return true
    }

    override suspend fun deleteWord(id: Long) = words.update { list -> list.filter { it.id != id } }
    override suspend fun setFavorite(id: Long, isFavorite: Boolean) = words.update { list ->
        list.map { if (it.id == id) it.copy(isFavorite = isFavorite) else it }
    }

    override suspend fun getDueWords(now: Long, limit: Int): List<Word> {
        failure?.let { throw it }
        return words.value.filter { it.isDue(now) }.sortedBy { it.nextReviewAt }.take(limit)
    }

    override suspend fun countDueWords(now: Long): Int {
        failure?.let { throw it }
        return words.value.count { it.isDue(now) }
    }

    override suspend fun getNextReviewAfter(now: Long): Long? =
        words.value.map { it.nextReviewAt }.filter { it > now }.minOrNull()

    override suspend fun makeAllWordsDue(now: Long) =
        words.update { list -> list.map { it.copy(nextReviewAt = minOf(it.nextReviewAt, now)) } }
}

class FakeTrainingRepository(private val wordRepository: FakeWordRepository) : TrainingRepository {
    val reviews = MutableStateFlow<List<ReviewRecord>>(emptyList())
    var failure: Exception? = null

    override fun observeReviews(): Flow<List<ReviewRecord>> = reviews
    override fun observeSessionCount(): Flow<Int> = reviews.map { list -> list.distinctBy { it.sessionId }.size }

    override suspend fun recordReview(sessionId: Long?, updatedWord: Word, grade: ReviewGrade): Long? {
        failure?.let { throw it }
        val session = sessionId ?: ((reviews.value.maxOfOrNull { it.sessionId } ?: 0) + 1)
        wordRepository.words.update { list -> list.map { if (it.id == updatedWord.id) updatedWord else it } }
        reviews.update {
            it + ReviewRecord(it.size + 1L, updatedWord.id, session, grade, updatedWord.lastReviewedAt!!)
        }
        return session
    }
}

class FakeSettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun setThemeMode(mode: ThemeMode) = settings.update { it.copy(themeMode = mode) }
    override suspend fun setDailyGoal(goal: Int) = settings.update { it.copy(dailyGoal = goal) }
    override suspend fun setRemindersEnabled(enabled: Boolean) =
        settings.update { it.copy(remindersEnabled = enabled) }
    override suspend fun setReminderTime(time: LocalTime) = settings.update { it.copy(reminderTime = time) }
}

class FakeReminderScheduler : ReminderScheduler {
    var applyCount = 0
    var nearestCount = 0
    override suspend fun applySettings() { applyCount++ }
    override suspend fun ensureScheduled() = Unit
    override suspend fun scheduleNearestReview() { nearestCount++ }
    override fun runCheckNow() = Unit
}

class FakeLookupRepository : LookupRepository {
    var result: DataResult<WordLookup> = DataResult.Failure(AppError.NOT_FOUND)
    var requests = mutableListOf<String>()

    /** Если задан, ответ придёт только после завершения. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun lookup(normalizedWord: String): DataResult<WordLookup> {
        requests += normalizedWord
        gate?.await()
        return result
    }
}

class FakeLookupCacheDao : LookupCacheDao {
    val entries = mutableMapOf<String, LookupCacheEntity>()
    override suspend fun get(normalizedWord: String): LookupCacheEntity? = entries[normalizedWord]
    override suspend fun save(entry: LookupCacheEntity) { entries[entry.normalizedWord] = entry }
}

class FakePlayer : PronunciationPlayer {
    override val state = MutableStateFlow(PlaybackState.IDLE)
    val played = mutableListOf<Pair<String, String?>>()
    var isReleased = false
    override fun play(word: String, audioUrl: String?) { played += word to audioUrl }
    override fun stop() = Unit
    override fun release() { isReleased = true }
}

class FakeNotifier(var isAllowed: Boolean = true) : ReviewNotifier {
    val shown = mutableListOf<Int>()
    override fun canNotify(): Boolean = isAllowed
    override fun showReviewReminder(dueWords: Int): Boolean {
        if (isAllowed) shown += dueWords
        return isAllowed
    }
}

val diskFailure = IOException("disk")

package kz.sozup.app.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.LearningStatus
import kz.sozup.app.domain.model.SaveWordResult
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.model.WordDraft
import kz.sozup.app.domain.model.WordFilter
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.domain.model.WordSort
import kz.sozup.app.domain.repository.LookupRepository
import kz.sozup.app.domain.repository.ReminderScheduler
import kz.sozup.app.domain.repository.WordRepository
import java.time.Clock
import javax.inject.Inject

class LookupWordUseCase @Inject constructor(
    private val repository: LookupRepository,
    private val validator: WordValidator,
) {
    suspend operator fun invoke(query: String): DataResult<WordLookup> =
        repository.lookup(validator.normalize(query))
}

/** Добавляет слово. Новое слово сразу доступно для тренировки. */
class AddWordUseCase @Inject constructor(
    private val repository: WordRepository,
    private val validator: WordValidator,
    private val clock: Clock,
) {
    suspend operator fun invoke(draft: WordDraft): SaveWordResult {
        val errors = validator.validate(draft.word, draft.translation)
        if (errors.isNotEmpty()) return SaveWordResult.Invalid(errors)

        val normalized = validator.normalize(draft.word)
        repository.findByNormalizedWord(normalized)?.let { return SaveWordResult.Duplicate(it.id) }

        val now = clock.millis()
        val id = repository.addWord(
            Word(
                word = validator.clean(draft.word),
                normalizedWord = normalized,
                translation = draft.translation.trim(),
                transcription = draft.transcription.orNullIfBlank(),
                definition = draft.definition.orNullIfBlank(),
                example = draft.example.orNullIfBlank(),
                audioUrl = draft.audioUrl.orNullIfBlank(),
                partOfSpeech = draft.partOfSpeech.orNullIfBlank(),
                createdAt = now,
                nextReviewAt = now,
            ),
        )
        // Уникальный индекс Room защищает от одновременного добавления одного слова.
        return if (id != null) {
            SaveWordResult.Saved(id)
        } else {
            SaveWordResult.Duplicate(repository.findByNormalizedWord(normalized)?.id ?: 0)
        }
    }
}

/** Меняет текстовые поля слова и не трогает его прогресс. */
class UpdateWordUseCase @Inject constructor(
    private val repository: WordRepository,
    private val validator: WordValidator,
) {
    suspend operator fun invoke(id: Long, draft: WordDraft): SaveWordResult {
        val errors = validator.validate(draft.word, draft.translation)
        if (errors.isNotEmpty()) return SaveWordResult.Invalid(errors)

        val current = repository.getWord(id) ?: return SaveWordResult.NotFound
        val normalized = validator.normalize(draft.word)
        val updated = current.copy(
            word = validator.clean(draft.word),
            normalizedWord = normalized,
            translation = draft.translation.trim(),
            transcription = draft.transcription.orNullIfBlank(),
            definition = draft.definition.orNullIfBlank(),
            example = draft.example.orNullIfBlank(),
            // Запись произношения относится к старому написанию.
            audioUrl = current.audioUrl.takeIf { normalized == current.normalizedWord },
            partOfSpeech = draft.partOfSpeech.orNullIfBlank(),
        )
        return if (repository.updateWord(updated)) {
            SaveWordResult.Saved(id)
        } else {
            SaveWordResult.Duplicate(repository.findByNormalizedWord(normalized)?.id ?: 0)
        }
    }
}

class DeleteWordUseCase @Inject constructor(
    private val repository: WordRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(id: Long) {
        repository.deleteWord(id)
        reminderScheduler.scheduleNearestReview()
    }
}

/**
 * Поиск, фильтр и сортировка словаря. Выполняются в Kotlin, потому что LIKE
 * в SQLite игнорирует регистр только у латиницы, а перевод русский.
 */
class ObserveDictionaryUseCase @Inject constructor(
    private val repository: WordRepository,
) {
    operator fun invoke(query: String, filter: WordFilter, sort: WordSort): Flow<List<Word>> =
        repository.observeWords().map { select(it, query, filter, sort) }

    fun select(words: List<Word>, query: String, filter: WordFilter, sort: WordSort): List<Word> {
        val needle = query.trim()
        return words
            .filter { matchesFilter(it, filter) }
            .filter {
                needle.isEmpty() ||
                    it.word.contains(needle, ignoreCase = true) ||
                    it.translation.contains(needle, ignoreCase = true)
            }
            .sortedWith(comparator(sort))
    }

    private fun matchesFilter(word: Word, filter: WordFilter): Boolean = when (filter) {
        WordFilter.ALL -> true
        WordFilter.NEW -> word.status == LearningStatus.NEW
        WordFilter.LEARNING -> word.status == LearningStatus.LEARNING
        WordFilter.LEARNED -> word.status == LearningStatus.LEARNED
        WordFilter.FAVORITE -> word.isFavorite
    }

    private fun comparator(sort: WordSort): Comparator<Word> = when (sort) {
        WordSort.NEWEST -> compareByDescending<Word> { it.createdAt }.thenByDescending { it.id }
        WordSort.OLDEST -> compareBy<Word> { it.createdAt }.thenBy { it.id }
        WordSort.ALPHABET_ASC -> compareBy { it.normalizedWord }
        WordSort.ALPHABET_DESC -> compareByDescending { it.normalizedWord }
    }
}

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

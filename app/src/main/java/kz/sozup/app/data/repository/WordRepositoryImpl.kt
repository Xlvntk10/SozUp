package kz.sozup.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kz.sozup.app.data.local.dao.WordDao
import kz.sozup.app.data.mapper.toDomain
import kz.sozup.app.data.mapper.toEntity
import kz.sozup.app.domain.model.Word
import kz.sozup.app.domain.repository.WordRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WordRepositoryImpl @Inject constructor(
    private val wordDao: WordDao,
) : WordRepository {

    override fun observeWords(): Flow<List<Word>> =
        wordDao.observeAll().distinctUntilChanged().map { words -> words.map { it.toDomain() } }

    override fun observeWord(id: Long): Flow<Word?> =
        wordDao.observeById(id).distinctUntilChanged().map { it?.toDomain() }

    override suspend fun getWord(id: Long): Word? = wordDao.getById(id)?.toDomain()

    override suspend fun findByNormalizedWord(normalizedWord: String): Word? =
        wordDao.getByNormalizedWord(normalizedWord)?.toDomain()

    override suspend fun addWord(word: Word): Long? =
        wordDao.insert(word.toEntity()).takeIf { it != INSERT_IGNORED }

    override suspend fun updateWord(word: Word): Boolean = wordDao.updateContent(
        id = word.id,
        word = word.word,
        normalizedWord = word.normalizedWord,
        translation = word.translation,
        transcription = word.transcription,
        definition = word.definition,
        example = word.example,
        audioUrl = word.audioUrl,
        partOfSpeech = word.partOfSpeech,
    ) > 0

    override suspend fun deleteWord(id: Long) = wordDao.deleteById(id)

    override suspend fun setFavorite(id: Long, isFavorite: Boolean) =
        wordDao.setFavorite(id, isFavorite)

    override suspend fun getDueWords(now: Long, limit: Int): List<Word> =
        wordDao.getDue(now, limit).map { it.toDomain() }

    override suspend fun countDueWords(now: Long): Int = wordDao.countDue(now)

    override suspend fun getNextReviewAfter(now: Long): Long? = wordDao.getNextReviewAfter(now)

    override suspend fun makeAllWordsDue(now: Long) = wordDao.makeAllDue(now)

    private companion object {
        const val INSERT_IGNORED = -1L
    }
}

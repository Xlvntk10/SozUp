package kz.sozup.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kz.sozup.app.data.local.entity.WordEntity

@Dao
interface WordDao {

    @Query("SELECT * FROM words ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE id = :id")
    fun observeById(id: Long): Flow<WordEntity?>

    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun getById(id: Long): WordEntity?

    @Query("SELECT * FROM words WHERE normalizedWord = :normalizedWord")
    suspend fun getByNormalizedWord(normalizedWord: String): WordEntity?

    /** Возвращает -1, если слово уже есть: сработал уникальный индекс. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(word: WordEntity): Long

    /**
     * Обновляет только текст слова, чтобы правка не перезаписала прогресс.
     * Возвращает 0, если слова нет или новое написание уже занято.
     */
    @Query(
        """
        UPDATE OR IGNORE words SET
            word = :word,
            normalizedWord = :normalizedWord,
            translation = :translation,
            transcription = :transcription,
            definition = :definition,
            example = :example,
            audioUrl = :audioUrl,
            partOfSpeech = :partOfSpeech
        WHERE id = :id
        """,
    )
    suspend fun updateContent(
        id: Long,
        word: String,
        normalizedWord: String,
        translation: String,
        transcription: String?,
        definition: String?,
        example: String?,
        audioUrl: String?,
        partOfSpeech: String?,
    ): Int

    @Query("UPDATE words SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM words WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM words WHERE nextReviewAt <= :now ORDER BY nextReviewAt, id LIMIT :limit")
    suspend fun getDue(now: Long, limit: Int): List<WordEntity>

    @Query("SELECT COUNT(*) FROM words WHERE nextReviewAt <= :now")
    suspend fun countDue(now: Long): Int

    @Query("SELECT MIN(nextReviewAt) FROM words WHERE nextReviewAt > :now")
    suspend fun getNextReviewAfter(now: Long): Long?

    @Query("UPDATE words SET nextReviewAt = :now WHERE nextReviewAt > :now")
    suspend fun makeAllDue(now: Long)
}

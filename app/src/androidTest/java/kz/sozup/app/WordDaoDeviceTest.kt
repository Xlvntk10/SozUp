package kz.sozup.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kz.sozup.app.data.local.SozUpDatabase
import kz.sozup.app.data.local.entity.WordEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** DAO на SQLite самого устройства. */
@RunWith(AndroidJUnit4::class)
class WordDaoDeviceTest {

    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        SozUpDatabase::class.java,
    ).build()
    private val dao = database.wordDao()

    private fun word(text: String, nextReviewAt: Long) = WordEntity(
        word = text,
        normalizedWord = text,
        translation = "перевод",
        transcription = null,
        definition = null,
        example = null,
        audioUrl = null,
        partOfSpeech = null,
        createdAt = 0,
        lastReviewedAt = null,
        nextReviewAt = nextReviewAt,
        reviewCount = 0,
        interval = 0,
        learningStage = 0,
        isFavorite = false,
    )

    @After
    fun close() = database.close()

    @Test
    fun insertIgnoresDuplicate() = runBlocking {
        dao.insert(word("apple", 0))
        assertEquals(-1L, dao.insert(word("apple", 0)))
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun dueQueryAndDeleteWork() = runBlocking {
        val id = dao.insert(word("due", 10))
        dao.insert(word("later", 100))
        assertEquals(listOf("due"), dao.getDue(now = 50, limit = 10).map { it.word })
        dao.deleteById(id)
        assertNull(dao.getById(id))
    }
}

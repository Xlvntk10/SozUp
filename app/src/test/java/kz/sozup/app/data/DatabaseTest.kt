package kz.sozup.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kz.sozup.app.data.local.SozUpDatabase
import kz.sozup.app.data.repository.TrainingRepositoryImpl
import kz.sozup.app.data.repository.WordRepositoryImpl
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.usecase.SpacedRepetitionScheduler
import kz.sozup.app.testing.TEST_NOW
import kz.sozup.app.testing.testWord
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** DAO и репозитории на настоящей SQLite через Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class DatabaseTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var database: SozUpDatabase
    private val words get() = WordRepositoryImpl(database.wordDao())
    private val training get() = TrainingRepositoryImpl(database.trainingDao())

    @Before
    fun open() {
        database = Room.databaseBuilder(context, SozUpDatabase::class.java, "test.db").build()
    }

    @After
    fun close() {
        database.close()
        context.deleteDatabase("test.db")
    }

    @Test
    fun `words survive closing the database`() = runBlocking {
        val id = words.addWord(testWord("apple", translation = "яблоко", isFavorite = true))!!
        database.close()
        open()
        val restored = words.getWord(id)!!
        assertEquals("яблоко", restored.translation)
        assertTrue(restored.isFavorite)
    }

    @Test
    fun `unique index rejects a duplicate`() = runBlocking {
        assertNotNull(words.addWord(testWord("Apple")))
        assertNull(words.addWord(testWord("apple")))
        assertEquals(1, words.observeWords().first().size)
    }

    @Test
    fun `update to a taken spelling changes nothing`() = runBlocking {
        words.addWord(testWord("apple"))
        val id = words.addWord(testWord("pear"))!!
        val pear = words.getWord(id)!!
        assertFalse(words.updateWord(pear.copy(normalizedWord = "apple")))
        assertEquals("pear", words.getWord(id)!!.normalizedWord)
    }

    @Test
    fun `due words are selected by time and order`() = runBlocking {
        words.addWord(testWord("future", nextReviewAt = TEST_NOW + 1))
        words.addWord(testWord("now", nextReviewAt = TEST_NOW))
        words.addWord(testWord("overdue", nextReviewAt = TEST_NOW - 100))
        assertEquals(listOf("overdue", "now"), words.getDueWords(TEST_NOW, 10).map { it.word })
        assertEquals(listOf("overdue"), words.getDueWords(TEST_NOW, 1).map { it.word })
        assertEquals(2, words.countDueWords(TEST_NOW))
        assertEquals(TEST_NOW + 1, words.getNextReviewAfter(TEST_NOW))
    }

    @Test
    fun `review is stored in word history and session`() = runBlocking {
        val id = words.addWord(testWord("apple"))!!
        val scheduler = SpacedRepetitionScheduler()

        val first = scheduler.review(words.getWord(id)!!, ReviewGrade.FORGOT, TEST_NOW)
        val session = training.recordReview(null, first, ReviewGrade.FORGOT)!!
        val second = scheduler.review(words.getWord(id)!!, ReviewGrade.EASY, TEST_NOW + 5)
        assertEquals(session, training.recordReview(session, second, ReviewGrade.EASY))

        val stored = words.getWord(id)!!
        assertEquals(2, stored.reviewCount)
        assertEquals(2, stored.learningStage)
        assertEquals(second.nextReviewAt, stored.nextReviewAt)
        assertEquals(listOf(ReviewGrade.FORGOT, ReviewGrade.EASY), training.observeReviews().first().map { it.grade })
        val storedSession = database.trainingDao().getSession(session)!!
        assertEquals(2, storedSession.answers)
        assertEquals(1, storedSession.successfulAnswers)
        assertEquals(TEST_NOW + 5, storedSession.lastAnswerAt)
    }

    @Test
    fun `deleting a word keeps its history`() = runBlocking {
        val id = words.addWord(testWord("apple"))!!
        val reviewed = SpacedRepetitionScheduler().review(words.getWord(id)!!, ReviewGrade.GOOD, TEST_NOW)
        training.recordReview(null, reviewed, ReviewGrade.GOOD)

        words.deleteWord(id)

        assertNull(words.getWord(id))
        assertNull(training.observeReviews().first().single().wordId)
        assertEquals(1, training.observeSessionCount().first())
    }

    @Test
    fun `review of a deleted word creates no empty session`() = runBlocking {
        val reviewed = SpacedRepetitionScheduler().review(testWord("ghost", id = 99), ReviewGrade.GOOD, TEST_NOW)
        assertNull(training.recordReview(null, reviewed, ReviewGrade.GOOD))
        assertEquals(0, training.observeSessionCount().first())
    }

    @Test
    fun `favorite and make due change only their columns`() = runBlocking {
        val id = words.addWord(testWord("apple", nextReviewAt = TEST_NOW + 500, reviewCount = 2, stage = 1))!!
        words.setFavorite(id, true)
        words.makeAllWordsDue(TEST_NOW)
        val word = words.getWord(id)!!
        assertTrue(word.isFavorite)
        assertEquals(TEST_NOW, word.nextReviewAt)
        assertEquals(2, word.reviewCount)
    }
}

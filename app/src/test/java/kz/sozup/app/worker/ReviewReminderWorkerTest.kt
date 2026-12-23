package kz.sozup.app.worker

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.domain.usecase.CheckDueWordsUseCase
import kz.sozup.app.domain.usecase.ReminderTimeCalculator
import kz.sozup.app.notification.ReviewNotifier
import kz.sozup.app.notification.SystemReviewNotifier
import kz.sozup.app.testing.FakeClock
import kz.sozup.app.testing.FakeNotifier
import kz.sozup.app.testing.FakeSettingsRepository
import kz.sozup.app.testing.FakeWordRepository
import kz.sozup.app.testing.TEST_NOW
import kz.sozup.app.testing.diskFailure
import kz.sozup.app.testing.testWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalTime
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "ru")
class ReviewReminderWorkerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clock = FakeClock()
    private val words = FakeWordRepository()
    private val settings = FakeSettingsRepository(UserSettings(remindersEnabled = true))
    private val notifier = FakeNotifier()
    private val scheduler = WorkManagerReminderScheduler(context, settings, words, ReminderTimeCalculator(), clock)

    private fun factory(notifier: ReviewNotifier = this.notifier) = object : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ) = ReviewReminderWorker(
            appContext, workerParameters, CheckDueWordsUseCase(words, settings, clock), notifier, scheduler,
        )
    }

    private fun runWorker(notifier: ReviewNotifier = this.notifier, attempt: Int = 0): ListenableWorker.Result =
        runBlocking {
            TestListenableWorkerBuilder<ReviewReminderWorker>(context)
                .setWorkerFactory(factory(notifier))
                .setRunAttemptCount(attempt)
                .build()
                .doWork()
        }

    private fun work(name: String): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().filter { !it.state.isFinished }

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).setWorkerFactory(factory()).build(),
        )
    }

    @Test
    fun `worker announces the number of due words`() {
        words.words.value = listOf(testWord("one", 1), testWord("two", 2), testWord("later", 3, nextReviewAt = TEST_NOW + 9))
        assertTrue(runWorker() is ListenableWorker.Result.Success)
        assertEquals(listOf(2), notifier.shown)
    }

    @Test
    fun `worker is silent when nothing is due or reminders are off`() {
        runWorker()
        words.words.value = listOf(testWord("one", 1))
        settings.settings.value = UserSettings(remindersEnabled = false)
        runWorker()
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun `storage failure is retried and then given up`() {
        words.failure = diskFailure
        assertTrue(runWorker(attempt = 0) is ListenableWorker.Result.Retry)
        assertTrue(runWorker(attempt = 3) is ListenableWorker.Result.Failure)
    }

    @Test
    @Config(sdk = [32])
    fun `system notification has russian plural and opens training`() {
        words.words.value = List(12) { testWord("w$it", it + 1L) }
        runWorker(SystemReviewNotifier(context))

        val manager = context.getSystemService(NotificationManager::class.java)
        val notification = shadowOf(manager).allNotifications.single()
        assertEquals("Пора повторить слова!", notification.extras.getString("android.title"))
        assertEquals("Сегодня вас ждут 12 карточек", notification.extras.getString("android.text"))
        assertEquals(
            "kz.sozup.app.action.OPEN_TRAINING",
            shadowOf(notification.contentIntent).savedIntent.action,
        )
    }

    @Test
    @Config(sdk = [34])
    fun `denied permission does not break the worker`() {
        words.words.value = listOf(testWord("one", 1))
        assertTrue(runWorker(SystemReviewNotifier(context)) is ListenableWorker.Result.Success)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun `repeated scheduling does not duplicate work`() = runBlocking {
        words.words.value = listOf(testWord("later", 1, nextReviewAt = TEST_NOW + TimeUnit.DAYS.toMillis(1)))
        repeat(3) {
            scheduler.ensureScheduled()
            scheduler.scheduleNearestReview()
        }
        assertEquals(1, work(WorkManagerReminderScheduler.WORK_DAILY).size)
        assertEquals(1, work(WorkManagerReminderScheduler.WORK_NEAREST).size)
    }

    @Test
    fun `nearest check is planned for review time`() = runBlocking {
        settings.settings.value = UserSettings(remindersEnabled = true, reminderTime = LocalTime.of(9, 0))
        words.words.value = listOf(testWord("soon", 1, nextReviewAt = TEST_NOW + TimeUnit.MINUTES.toMillis(10)))
        scheduler.scheduleNearestReview()
        val planned = work(WorkManagerReminderScheduler.WORK_NEAREST).single()
        assertEquals(TimeUnit.MINUTES.toMillis(10), planned.initialDelayMillis)
    }

    @Test
    fun `turning reminders off cancels work`() = runBlocking {
        words.words.value = listOf(testWord("later", 1, nextReviewAt = TEST_NOW + 1000))
        scheduler.applySettings()
        assertFalse(work(WorkManagerReminderScheduler.WORK_DAILY).isEmpty())
        settings.settings.value = UserSettings(remindersEnabled = false)
        scheduler.applySettings()
        assertTrue(work(WorkManagerReminderScheduler.WORK_DAILY).isEmpty())
        assertTrue(work(WorkManagerReminderScheduler.WORK_NEAREST).isEmpty())
    }

    @Test
    fun `nearest check continues the chain after itself`() = runBlocking {
        val day = TimeUnit.DAYS.toMillis(1)
        words.words.value = listOf(testWord("one", 1, nextReviewAt = TEST_NOW + 1000), testWord("two", 2, nextReviewAt = TEST_NOW + day))
        scheduler.scheduleNearestReview()
        val first = work(WorkManagerReminderScheduler.WORK_NEAREST).single()

        clock.now = TEST_NOW + TimeUnit.HOURS.toMillis(8)
        WorkManagerTestInitHelper.getTestDriver(context)!!.setInitialDelayMet(first.id)

        assertEquals(listOf(1), notifier.shown)
        val next = work(WorkManagerReminderScheduler.WORK_NEAREST).single()
        assertTrue(next.id != first.id)
    }

    @Test
    fun `manual check runs at once`() {
        words.words.value = listOf(testWord("one", 1))
        scheduler.runCheckNow()
        assertEquals(listOf(1), notifier.shown)
    }
}

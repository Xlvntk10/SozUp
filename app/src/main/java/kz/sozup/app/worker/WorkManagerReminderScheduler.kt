package kz.sozup.app.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.domain.repository.ReminderScheduler
import kz.sozup.app.domain.repository.SettingsRepository
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.domain.usecase.ReminderTimeCalculator
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Держит не больше двух задач: ежедневную проверку и разовую на ближайшее повторение.
 * Уникальные имена не дают задачам дублироваться.
 */
@Singleton
class WorkManagerReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val wordRepository: WordRepository,
    private val timeCalculator: ReminderTimeCalculator,
    private val clock: Clock,
) : ReminderScheduler {

    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    override suspend fun applySettings() {
        schedule(ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
    }

    override suspend fun ensureScheduled() {
        schedule(ExistingPeriodicWorkPolicy.KEEP)
    }

    override suspend fun scheduleNearestReview() {
        val settings = settingsRepository.settings.first()
        if (settings.remindersEnabled) {
            enqueueNearest(settings, notBefore = clock.millis(), ExistingWorkPolicy.REPLACE)
        }
    }

    override fun runCheckNow() {
        workManager.enqueueUniqueWork(
            WORK_MANUAL,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ReviewReminderWorker>().build(),
        )
    }

    /**
     * Планирует следующую проверку из самого Worker. Между уведомлениями выдерживается пауза.
     * Политика REPLACE отменила бы работающую разовую задачу, поэтому она продолжает цепочку.
     */
    suspend fun scheduleAfterCheck(isNearestCheck: Boolean) {
        val settings = settingsRepository.settings.first()
        if (!settings.remindersEnabled) return
        val policy = if (isNearestCheck) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
        enqueueNearest(settings, notBefore = clock.millis() + MIN_PAUSE_MS, policy)
    }

    private suspend fun schedule(periodicPolicy: ExistingPeriodicWorkPolicy) {
        val settings = settingsRepository.settings.first()
        if (!settings.remindersEnabled) {
            workManager.cancelUniqueWork(WORK_DAILY)
            workManager.cancelUniqueWork(WORK_NEAREST)
            return
        }
        val now = clock.millis()
        val firstRun = timeCalculator.nextDailyCheckAt(now, settings.reminderTime, clock.zone)
        workManager.enqueueUniquePeriodicWork(
            WORK_DAILY,
            periodicPolicy,
            PeriodicWorkRequestBuilder<ReviewReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(firstRun - now, TimeUnit.MILLISECONDS)
                .build(),
        )
        enqueueNearest(settings, notBefore = now, ExistingWorkPolicy.REPLACE)
    }

    private suspend fun enqueueNearest(
        settings: UserSettings,
        notBefore: Long,
        policy: ExistingWorkPolicy,
    ) {
        val now = clock.millis()
        val nextReview = wordRepository.getNextReviewAfter(now)
        if (nextReview == null) {
            // Из самого Worker отменять нечего: он и есть последняя задача цепочки.
            if (policy == ExistingWorkPolicy.REPLACE) workManager.cancelUniqueWork(WORK_NEAREST)
            return
        }
        val runAt = timeCalculator.nearestReminderAt(nextReview, notBefore, settings.reminderTime, clock.zone)
        workManager.enqueueUniqueWork(
            WORK_NEAREST,
            policy,
            OneTimeWorkRequestBuilder<ReviewReminderWorker>()
                .addTag(TAG_NEAREST)
                .setInitialDelay(runAt - now, TimeUnit.MILLISECONDS)
                .build(),
        )
    }

    companion object {
        const val WORK_DAILY = "daily_review_check"
        const val WORK_NEAREST = "nearest_review_check"
        const val WORK_MANUAL = "manual_review_check"
        const val TAG_NEAREST = "nearest"
        private val MIN_PAUSE_MS = TimeUnit.HOURS.toMillis(1)
    }
}

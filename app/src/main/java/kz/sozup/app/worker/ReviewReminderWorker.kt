package kz.sozup.app.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kz.sozup.app.domain.usecase.CheckDueWordsUseCase
import kz.sozup.app.notification.ReviewNotifier

/**
 * Проверяет в Room, есть ли карточки с подошедшим сроком, и показывает уведомление.
 * Система может запустить работу позже запланированного, поэтому число карточек
 * считается в момент запуска, а не при планировании.
 */
@HiltWorker
class ReviewReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val checkDueWords: CheckDueWordsUseCase,
    private val notifier: ReviewNotifier,
    private val scheduler: WorkManagerReminderScheduler,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val dueWords = checkDueWords()
        val isShown = dueWords > 0 && notifier.showReviewReminder(dueWords)
        scheduler.scheduleAfterCheck(
            isNearestCheck = tags.contains(WorkManagerReminderScheduler.TAG_NEAREST),
        )
        Result.success(workDataOf(KEY_DUE_WORDS to dueWords, KEY_IS_SHOWN to isShown))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Проверка повторений не удалась", e)
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    companion object {
        const val KEY_DUE_WORDS = "due_words"
        const val KEY_IS_SHOWN = "is_shown"
        private const val MAX_ATTEMPTS = 3
        private const val TAG = "ReviewReminderWorker"
    }
}

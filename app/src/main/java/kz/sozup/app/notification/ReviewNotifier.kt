package kz.sozup.app.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kz.sozup.app.MainActivity
import kz.sozup.app.R
import javax.inject.Inject

interface ReviewNotifier {
    fun canNotify(): Boolean

    /** Возвращает false, если пользователь запретил уведомления. */
    fun showReviewReminder(dueWords: Int): Boolean
}

class SystemReviewNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ReviewNotifier {

    private val manager = NotificationManagerCompat.from(context)

    override fun canNotify(): Boolean {
        val isGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return isGranted && manager.areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // Разрешение проверяет canNotify().
    override fun showReviewReminder(dueWords: Int): Boolean {
        createChannel()
        if (!canNotify()) return false
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand_violet))
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(
                context.resources.getQuantityString(R.plurals.reminder_text, dueWords, dueWords),
            )
            .setContentIntent(trainingIntent())
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        // Один id: новое напоминание заменяет старое, а не копится в шторке.
        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.reminder_channel_description) }
        manager.createNotificationChannel(channel)
    }

    private fun trainingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_TRAINING)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "review_reminders"
        const val NOTIFICATION_ID = 1001
    }
}

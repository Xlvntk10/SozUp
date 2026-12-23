package kz.sozup.app.domain.usecase

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Выбирает время напоминания. До времени из настроек пользователя не беспокоим,
 * после него напоминаем, как только подходит срок карточки.
 */
class ReminderTimeCalculator @Inject constructor() {

    fun nearestReminderAt(
        nextReviewAt: Long,
        notBefore: Long,
        reminderTime: LocalTime,
        zone: ZoneId,
    ): Long {
        val candidate = Instant.ofEpochMilli(maxOf(nextReviewAt, notBefore)).atZone(zone)
        val allowedFrom = candidate.toLocalDate().atTime(reminderTime).atZone(zone)
        return maxOf(candidate, allowedFrom).toInstant().toEpochMilli()
    }

    fun nextDailyCheckAt(now: Long, reminderTime: LocalTime, zone: ZoneId): Long {
        val current = Instant.ofEpochMilli(now).atZone(zone)
        val today = current.toLocalDate().atTime(reminderTime).atZone(zone)
        val next = if (today.isAfter(current)) {
            today
        } else {
            current.toLocalDate().plusDays(1).atTime(reminderTime).atZone(zone)
        }
        return next.toInstant().toEpochMilli()
    }
}

package kz.sozup.app.domain

import kz.sozup.app.domain.usecase.ReminderTimeCalculator
import kz.sozup.app.testing.TEST_ZONE
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderTimeCalculatorTest {

    private val calculator = ReminderTimeCalculator()
    private val reminderTime = LocalTime.of(19, 0)

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(TEST_ZONE).toInstant().toEpochMilli()

    @Test
    fun `early review waits for reminder time`() {
        assertEquals(at(24, 19), calculator.nearestReminderAt(at(24, 8), at(23, 12), reminderTime, TEST_ZONE))
    }

    @Test
    fun `review after reminder time is announced at once`() {
        assertEquals(at(23, 20, 15), calculator.nearestReminderAt(at(23, 20, 15), at(23, 20), reminderTime, TEST_ZONE))
    }

    @Test
    fun `pause between notifications is respected`() {
        assertEquals(at(23, 21), calculator.nearestReminderAt(at(23, 20, 5), at(23, 21), reminderTime, TEST_ZONE))
    }

    @Test
    fun `pause crossing midnight moves reminder to next evening`() {
        assertEquals(at(24, 19), calculator.nearestReminderAt(at(23, 23, 50), at(24, 0, 30), reminderTime, TEST_ZONE))
    }

    @Test
    fun `daily check is today or tomorrow`() {
        assertEquals(at(23, 19), calculator.nextDailyCheckAt(at(23, 12), reminderTime, TEST_ZONE))
        assertEquals(at(24, 19), calculator.nextDailyCheckAt(at(23, 19), reminderTime, TEST_ZONE))
    }
}

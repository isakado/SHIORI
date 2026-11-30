package jp.isakado.shiori.notification

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderNotificationSchedulerTest {
    @Test
    fun notificationIsScheduledAtNineOnTheReminderDate() {
        val dueAt = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, 30)
        }.timeInMillis

        val trigger = Calendar.getInstance().apply {
            timeInMillis = ReminderNotificationScheduler.notificationTriggerTime(dueAt)
        }

        assertEquals(2026, trigger.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, trigger.get(Calendar.MONTH))
        assertEquals(30, trigger.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, trigger.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, trigger.get(Calendar.MINUTE))
    }
}

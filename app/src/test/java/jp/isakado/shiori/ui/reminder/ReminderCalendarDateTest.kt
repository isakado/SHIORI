package jp.isakado.shiori.ui.reminder

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderCalendarDateTest {
    @Test
    fun leapMonthStartsInCorrectWeekdayColumn() {
        val february2024 = Calendar.getInstance().apply {
            clear()
            set(2024, Calendar.FEBRUARY, 1)
        }.timeInMillis

        val cells = monthDayCells(february2024, Calendar.MONDAY)

        assertEquals(35, cells.size)
        assertEquals(1, cells[3])
        assertEquals(29, cells.filterNotNull().last())
        assertEquals(29, cells.filterNotNull().size)
    }

    @Test
    fun fourWeekMonthDoesNotAddAnExtraRow() {
        val february2021 = Calendar.getInstance().apply {
            clear()
            set(2021, Calendar.FEBRUARY, 1)
        }.timeInMillis

        val cells = monthDayCells(february2021, Calendar.MONDAY)

        assertEquals(28, cells.size)
        assertEquals(1, cells.first())
        assertEquals(28, cells.last())
    }
}

package ntu.ntth.grandsoniq.feature.auth.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BirthdayDateTest {
    private val today = BirthdayDate(2026, 6, 15)

    @Test
    fun changingTheMonthOrYearClampsTheDay() {
        assertEquals(BirthdayDate(2024, 2, 29), BirthdayDate(2024, 2, 31).clampedTo(today))
        assertEquals(BirthdayDate(2025, 2, 28), BirthdayDate(2025, 2, 29).clampedTo(today))
        assertEquals(BirthdayDate(2025, 4, 30), BirthdayDate(2025, 4, 31).clampedTo(today))
    }

    @Test
    fun currentYearAndMonthCannotSelectFutureDates() {
        assertEquals(today, BirthdayDate(2026, 12, 31).clampedTo(today))
        assertEquals(today, BirthdayDate(2026, 6, 16).clampedTo(today))
        assertEquals(BirthdayDate(2025, 12, 31), BirthdayDate(2025, 12, 31).clampedTo(today))
    }

    @Test
    fun currentMonthHasAllDaysWhileFutureDatesRemainInvalid() {
        val december22 = BirthdayDate(2026, 12, 22)
        val december31 = december22.copy(day = 31)
        val previousDecember31 = december31.copy(year = 2025)

        assertEquals(31, december22.daysInMonth())
        assertEquals(december22, december31.clampedTo(december22))
        assertEquals(previousDecember31, previousDecember31.clampedTo(december22))
    }

    @Test
    fun keepsTheExistingStorageFormat() {
        val date = BirthdayDate(2002, 8, 12)
        assertEquals("12/08/2002", date.label())
        assertEquals("2002-08-12", date.storedValue())
        assertEquals(date, BirthdayDate.fromStoredValue(date.storedValue()))
        assertNull(BirthdayDate.fromStoredValue(null))
    }
}

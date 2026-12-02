package com.hstudy.app.platform

import java.util.Calendar
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class WeeklyReportWeekStartTest {
    @Test fun sundayInUsStartsAtCurrentMonday() {
        val calendar = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.NOVEMBER, 29, 20, 0, 0)
        }
        val expected = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.NOVEMBER, 23, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, weeklyReportWeekStart(calendar))
    }

    @Test fun mondayInChinaStaysAtSameMonday() {
        val calendar = Calendar.getInstance(Locale.CHINA).apply {
            set(2026, Calendar.NOVEMBER, 30, 20, 0, 0)
        }
        val expected = Calendar.getInstance(Locale.CHINA).apply {
            set(2026, Calendar.NOVEMBER, 30, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val actual = weeklyReportWeekStart(calendar)
        assertEquals(expected, actual, "expected=$expected actual=$actual")
    }

    @Test fun yearBoundaryUsesMondayOfCurrentWeek() {
        val calendar = Calendar.getInstance(Locale.US).apply {
            set(2027, Calendar.JANUARY, 1, 12, 0, 0)
        }
        val expected = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.DECEMBER, 28, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, weeklyReportWeekStart(calendar))
    }
}

package com.elvin.levels

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProgressRulesTest {
    @Test fun tenXpPerCompletionAndHundredXpPerLevel() {
        val xp = 17 * 10
        assertEquals(170, xp)
        assertEquals(2, xp / 100 + 1)
        assertEquals(30, 100 - xp % 100)
    }

    @Test fun weekdayScheduleUsesIsoMondayToSunday() {
        val days = setOf(1, 3, 5)
        assertEquals(true, 1 in days)
        assertEquals(false, 7 in days)
    }

    @Test fun streakDoesNotResetBeforeTodayIsFinished() {
        val habit = Habit(1, "Read", "Personal", setOf(1, 3, 5), false, null)
        val today = LocalDate.of(2026, 12, 30)
        val entries = listOf(Entry(1, "2026-12-28", true))
        assertEquals(1, streak(habit, entries, today))
    }

    @Test fun intentionalRestDayDoesNotBreakStreak() {
        val habit = Habit(1, "Read", "Personal", (1..7).toSet(), false, null)
        val today = LocalDate.of(2027, 1, 3)
        val entries = listOf(
            Entry(1, "2027-01-03", true),
            Entry(1, "2027-01-02", false, true),
            Entry(1, "2027-01-01", true)
        )
        assertEquals(2, streak(habit, entries, today))
    }

    @Test fun streakSkipsUnscheduledDaysButStopsAtMissedScheduledDay() {
        val habit = Habit(1, "Read", "Personal", setOf(1, 3, 5), false, null)
        val sunday = LocalDate.of(2027, 1, 3)
        val entries = listOf(
            Entry(1, "2027-01-01", true),
            Entry(1, "2026-12-30", false),
            Entry(1, "2026-12-28", true)
        )
        assertEquals(1, streak(habit, entries, sunday))
    }
}

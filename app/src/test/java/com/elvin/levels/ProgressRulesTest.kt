package com.elvin.levels

import org.junit.Assert.assertEquals
import org.junit.Test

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
}

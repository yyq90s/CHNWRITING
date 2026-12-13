package app.hanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SchedulerTest {
    @Test
    fun goodReviewsGrowInterval() {
        var s = Scheduler.review(null, "我", Grade.GOOD, today = 100)
        assertEquals(101, s.dueDay)
        s = Scheduler.review(s, "我", Grade.GOOD, today = 101)
        assertEquals(104, s.dueDay)
        s = Scheduler.review(s, "我", Grade.GOOD, today = 104)
        assertTrue(s.intervalDays >= 7)
    }

    @Test
    fun againResetsAndLowersEase() {
        var s = Scheduler.review(null, "我", Grade.EASY, today = 0)
        s = Scheduler.review(s, "我", Grade.AGAIN, today = 3)
        assertEquals(0, s.reps)
        assertEquals(1, s.lapses)
        assertEquals(4, s.dueDay)
        assertTrue(s.ease < 2.65)
    }

    @Test
    fun plannerPutsDueReviewsFirstThenNew() {
        val states = listOf(
            ReviewState("大", dueDay = 5, lastReviewDay = 1),
            ReviewState("人", dueDay = 9, lastReviewDay = 1),
        )
        val plan = DailyPlanner.plan(states, listOf("大", "人", "一", "十"), today = 6, newPerDay = 1)
        assertEquals(listOf("大"), plan.reviews)
        assertEquals(listOf("一"), plan.newChars)
    }
}

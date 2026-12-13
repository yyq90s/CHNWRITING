package app.hanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WritingSessionTest {
    @Test
    fun perfectCharacterIsEasy() {
        val ch = Fixtures.get("大")
        val s = WritingSession(ch, PracticeMode.QUIZ)
        ch.medians.forEach { assertIs<StrokeFeedback.Accepted>(s.submit(Fixtures.drawn(it))) }
        assertTrue(s.isComplete)
        assertEquals(Grade.EASY, s.grade())
    }

    @Test
    fun quizShowsHintAfterThreeMisses() {
        val ch = Fixtures.get("十")
        val s = WritingSession(ch, PracticeMode.QUIZ)
        val wrong = Fixtures.drawn(ch.medians[0]).reversed()
        repeat(2) { assertEquals(false, (s.submit(wrong) as StrokeFeedback.Rejected).showHint) }
        assertEquals(true, (s.submit(wrong) as StrokeFeedback.Rejected).showHint)
        assertEquals(0, s.currentStroke)
        assertEquals(Grade.HARD, s.grade())
    }

    @Test
    fun traceNeverBetterThanGood() {
        val ch = Fixtures.get("一")
        val s = WritingSession(ch, PracticeMode.TRACE)
        s.submit(Fixtures.drawn(ch.medians[0]))
        assertEquals(Grade.GOOD, s.grade())
    }
}

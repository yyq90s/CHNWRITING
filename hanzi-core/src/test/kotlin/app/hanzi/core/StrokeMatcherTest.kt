package app.hanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StrokeMatcherTest {
    private val matcher = StrokeMatcher(Strictness.STANDARD)

    @Test
    fun acceptsEveryStrokeDrawnAlongItsMedian() {
        for (c in listOf("一", "十", "人", "我", "大")) {
            val ch = Fixtures.get(c)
            ch.medians.forEachIndexed { i, m ->
                val r = matcher.match(Fixtures.drawn(m), ch.medians, i)
                assertTrue(r.accepted, "$c stroke $i rejected: ${r.error}")
            }
        }
    }

    @Test
    fun reportsReversedStroke() {
        val ch = Fixtures.get("一")
        val r = matcher.match(Fixtures.drawn(ch.medians[0]).reversed(), ch.medians, 0)
        assertFalse(r.accepted)
        assertEquals(StrokeError.WRONG_DIRECTION, r.error)
    }

    @Test
    fun reportsWrongOrder() {
        val ch = Fixtures.get("十") // stroke 0 horizontal, stroke 1 vertical
        val r = matcher.match(Fixtures.drawn(ch.medians[1]), ch.medians, 0)
        assertFalse(r.accepted)
        assertEquals(StrokeError.WRONG_ORDER, r.error)
    }

    @Test
    fun rejectsStrokeInWrongPlace() {
        val ch = Fixtures.get("一")
        val far = ch.medians[0].map { Point(it.x, it.y + 600) }
        val r = matcher.match(Fixtures.drawn(far), ch.medians, 0)
        assertFalse(r.accepted)
        assertEquals(StrokeError.WRONG_POSITION, r.error)
    }

    @Test
    fun rejectsTinyStroke() {
        val ch = Fixtures.get("一")
        val start = ch.medians[0].first()
        val r = matcher.match(listOf(start, start + Point(20.0, 0.0)), ch.medians, 0)
        assertFalse(r.accepted)
    }

    @Test
    fun beginnerIsMoreLenientThanStrict() {
        val ch = Fixtures.get("十")
        // The right stroke, but written 200 units too low.
        val sloppy = Fixtures.drawn(ch.medians[0].map { Point(it.x, it.y - 200) })
        assertTrue(StrokeMatcher(Strictness.BEGINNER).match(sloppy, ch.medians, 0).accepted)
        assertFalse(StrokeMatcher(Strictness.STRICT).match(sloppy, ch.medians, 0).accepted)
    }
}

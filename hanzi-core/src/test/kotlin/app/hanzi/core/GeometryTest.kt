package app.hanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeometryTest {
    @Test
    fun resampleKeepsEndsAndSpacing() {
        val line = listOf(Point(0.0, 0.0), Point(10.0, 0.0), Point(10.0, 10.0))
        val r = Geometry.resample(line, 5)
        assertEquals(5, r.size)
        assertEquals(Point(0.0, 0.0), r.first())
        assertEquals(Point(10.0, 10.0), r.last())
        r.zipWithNext().forEach { (a, b) -> assertEquals(5.0, Geometry.distance(a, b), 1e-6) }
    }

    @Test
    fun frechetOfIdenticalCurvesIsZero() {
        val c = listOf(Point(0.0, 0.0), Point(1.0, 1.0), Point(2.0, 0.0))
        assertEquals(0.0, Geometry.frechet(c, c), 1e-9)
        assertTrue(Geometry.frechet(c, c.map { it + Point(0.0, 3.0) }) >= 3.0 - 1e-9)
    }

    @Test
    fun frameRoundTrip() {
        val frame = CharacterFrame(512f)
        val p = frame.toData(256f, 100f)
        assertEquals(256f, frame.toScreenX(p), 1e-3f)
        assertEquals(100f, frame.toScreenY(p), 1e-3f)
        assertEquals(512.0, p.x, 1e-6)
        assertEquals(700.0, p.y, 1e-6)
    }
}

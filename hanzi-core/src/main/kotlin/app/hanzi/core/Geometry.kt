package app.hanzi.core

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A point in character data space: x in 0..1024, y in -124..900, y pointing UP (Make Me a Hanzi convention). */
data class Point(val x: Double, val y: Double) {
    operator fun minus(o: Point) = Point(x - o.x, y - o.y)
    operator fun plus(o: Point) = Point(x + o.x, y + o.y)
    operator fun times(k: Double) = Point(x * k, y * k)
    operator fun div(k: Double) = Point(x / k, y / k)
    fun magnitude(): Double = sqrt(x * x + y * y)
}

object Geometry {
    fun distance(a: Point, b: Point): Double = (a - b).magnitude()

    fun length(points: List<Point>): Double =
        points.zipWithNext().sumOf { (a, b) -> distance(a, b) }

    fun average(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.sum() / values.size

    fun cosineSimilarity(a: Point, b: Point): Double {
        val denom = a.magnitude() * b.magnitude()
        return if (denom == 0.0) 0.0 else (a.x * b.x + a.y * b.y) / denom
    }

    fun stripDuplicates(points: List<Point>): List<Point> {
        if (points.size < 2) return points
        val out = ArrayList<Point>(points.size)
        out.add(points.first())
        for (p in points.drop(1)) if (p != out.last()) out.add(p)
        return out
    }

    /** Distance from [p] to segment [a]-[b]. */
    fun distanceToSegment(p: Point, a: Point, b: Point): Double {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        if (len2 == 0.0) return distance(p, a)
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0.0, 1.0)
        return distance(p, a + ab * t)
    }

    fun distanceToPolyline(p: Point, line: List<Point>): Double {
        if (line.size == 1) return distance(p, line[0])
        return line.zipWithNext().minOf { (a, b) -> distanceToSegment(p, a, b) }
    }

    /** Resample a polyline into [n] points spaced evenly along its length. */
    fun resample(points: List<Point>, n: Int): List<Point> {
        require(n >= 2)
        if (points.isEmpty()) return emptyList()
        val total = length(points)
        if (points.size == 1 || total == 0.0) return List(n) { points.first() }
        val step = total / (n - 1)
        val out = ArrayList<Point>(n)
        out.add(points.first())
        var segIndex = 0
        var segStart = points[0]
        var walked = 0.0 // distance walked along the current segment
        for (i in 1 until n - 1) {
            var remaining = step
            while (true) {
                val segEnd = points[segIndex + 1]
                val segLen = distance(segStart, segEnd) - walked
                if (remaining <= segLen || segIndex + 2 >= points.size) {
                    val full = distance(segStart, segEnd)
                    walked += remaining
                    val t = if (full == 0.0) 0.0 else min(1.0, walked / full)
                    out.add(segStart + (segEnd - segStart) * t)
                    break
                }
                remaining -= segLen
                segIndex++
                segStart = points[segIndex]
                walked = 0.0
            }
        }
        out.add(points.last())
        return out
    }

    /** Discrete Fréchet distance between two curves. */
    fun frechet(a: List<Point>, b: List<Point>): Double {
        if (a.isEmpty() || b.isEmpty()) return Double.POSITIVE_INFINITY
        val ca = DoubleArray(b.size)
        val prev = DoubleArray(b.size)
        for (i in a.indices) {
            for (j in b.indices) {
                val d = distance(a[i], b[j])
                ca[j] = when {
                    i == 0 && j == 0 -> d
                    i == 0 -> max(ca[j - 1], d)
                    j == 0 -> max(prev[0], d)
                    else -> max(minOf(prev[j], prev[j - 1], ca[j - 1]), d)
                }
            }
            ca.copyInto(prev)
        }
        return prev[b.size - 1]
    }

    /**
     * Normalise a curve for shape comparison: resample, centre on its mean and
     * scale so the start/end points sit about 1 unit from the centre.
     */
    fun normalizeCurve(points: List<Point>, samples: Int = 30): List<Point> {
        val r = resample(points, samples)
        val mean = Point(average(r.map { it.x }), average(r.map { it.y }))
        val translated = r.map { it - mean }
        val scale = sqrt(average(listOf(
            translated.first().magnitude().let { it * it },
            translated.last().magnitude().let { it * it },
        )))
        if (scale == 0.0) return translated
        return translated.map { it / scale }
    }

    fun rotate(points: List<Point>, theta: Double): List<Point> {
        val c = cos(theta)
        val s = sin(theta)
        return points.map { Point(c * it.x - s * it.y, s * it.x + c * it.y) }
    }
}

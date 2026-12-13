package app.hanzi.core

import kotlin.math.PI

/** How forgiving stroke checking is. Higher leniency accepts sloppier strokes. */
enum class Strictness(val leniency: Double) {
    BEGINNER(1.5),
    STANDARD(1.0),
    STRICT(0.7),
}

/** Why a stroke was rejected. Shown to the learner as a short hint. */
enum class StrokeError {
    WRONG_DIRECTION,
    WRONG_ORDER,
    TOO_SHORT,
    WRONG_POSITION,
    WRONG_SHAPE,
}

data class StrokeResult(
    val accepted: Boolean,
    val error: StrokeError? = null,
    /** Average distance (data units) from the user's points to the expected stroke. */
    val averageDistance: Double = Double.POSITIVE_INFINITY,
)

/**
 * Compares one stroke drawn by the learner with the expected stroke median.
 *
 * The approach follows Hanzi Writer's matcher (MIT, https://github.com/chanind/hanzi-writer):
 * a stroke passes when it is close to the median on average, starts and ends near the
 * median's ends, runs in the same direction, has a similar shape (Fréchet distance of
 * normalised curves, allowing small rotations) and is not much shorter.
 */
class StrokeMatcher(private val strictness: Strictness = Strictness.STANDARD) {

    private data class Checks(
        val avgDist: Double,
        val withinDistance: Boolean,
        val startAndEnd: Boolean,
        val direction: Boolean,
        val shape: Boolean,
        val length: Boolean,
    ) {
        val isMatch get() = withinDistance && startAndEnd && direction && shape && length
    }

    /**
     * @param userPoints the learner's stroke in data space, in drawing order
     * @param medians all stroke medians of the character
     * @param strokeIndex index of the stroke the learner is expected to write now
     * @param outlineVisible true when the character outline is shown (trace mode); tightens the distance check
     */
    fun match(
        userPoints: List<Point>,
        medians: List<List<Point>>,
        strokeIndex: Int,
        outlineVisible: Boolean = false,
    ): StrokeResult {
        val points = Geometry.stripDuplicates(userPoints)
        if (points.size < 2) return StrokeResult(false, StrokeError.TOO_SHORT)
        val expected = medians[strokeIndex]
        val distMod = if (outlineVisible || strokeIndex > 0) 0.5 else 1.0
        val leniency = strictness.leniency

        val checks = check(points, expected, leniency, distMod)
        if (checks.isMatch) {
            // If a later stroke fits better, the learner probably wrote the wrong stroke:
            // re-check with reduced leniency.
            val closestLater = medians.drop(strokeIndex + 1)
                .map { check(points, it, leniency, distMod) }
                .filter { it.isMatch }
                .minOfOrNull { it.avgDist }
            if (closestLater != null && closestLater < checks.avgDist) {
                val adj = 0.6 * (closestLater + checks.avgDist) / (2 * checks.avgDist)
                val again = check(points, expected, leniency * adj, distMod)
                return if (again.isMatch) StrokeResult(true, null, again.avgDist)
                else StrokeResult(false, StrokeError.WRONG_ORDER, again.avgDist)
            }
            return StrokeResult(true, null, checks.avgDist)
        }

        // Diagnose the failure.
        if (check(points.reversed(), expected, leniency, distMod).isMatch) {
            return StrokeResult(false, StrokeError.WRONG_DIRECTION, checks.avgDist)
        }
        if (medians.drop(strokeIndex + 1).any { check(points, it, leniency, distMod).isMatch }) {
            return StrokeResult(false, StrokeError.WRONG_ORDER, checks.avgDist)
        }
        val error = when {
            !checks.withinDistance -> StrokeError.WRONG_POSITION
            !checks.length -> StrokeError.TOO_SHORT
            !checks.startAndEnd -> StrokeError.WRONG_POSITION
            else -> StrokeError.WRONG_SHAPE
        }
        return StrokeResult(false, error, checks.avgDist)
    }

    private fun check(points: List<Point>, median: List<Point>, leniency: Double, distMod: Double): Checks {
        val avgDist = Geometry.average(points.map { Geometry.distanceToPolyline(it, median) })
        val within = avgDist <= AVERAGE_DISTANCE_THRESHOLD * distMod * leniency
        val startAndEnd =
            Geometry.distance(median.first(), points.first()) <= START_END_THRESHOLD * leniency &&
                Geometry.distance(median.last(), points.last()) <= START_END_THRESHOLD * leniency
        return Checks(
            avgDist = avgDist,
            withinDistance = within,
            startAndEnd = startAndEnd,
            direction = directionMatches(points, median),
            shape = shapeMatches(points, median, leniency),
            length = leniency * (Geometry.length(points) + 25) / (Geometry.length(median) + 25) >= MIN_LENGTH_RATIO,
        )
    }

    private fun directionMatches(points: List<Point>, median: List<Point>): Boolean {
        val edges = points.zipWithNext { a, b -> b - a }
        val medianVectors = median.zipWithNext { a, b -> b - a }
        if (edges.isEmpty() || medianVectors.isEmpty()) return false
        val sims = edges.map { e -> medianVectors.maxOf { Geometry.cosineSimilarity(it, e) } }
        return Geometry.average(sims) > COSINE_THRESHOLD
    }

    private fun shapeMatches(points: List<Point>, median: List<Point>, leniency: Double): Boolean {
        val a = Geometry.normalizeCurve(points)
        val b = Geometry.normalizeCurve(median)
        val best = SHAPE_ROTATIONS.minOf { Geometry.frechet(a, Geometry.rotate(b, it)) }
        return best <= FRECHET_THRESHOLD * leniency
    }

    companion object {
        const val AVERAGE_DISTANCE_THRESHOLD = 350.0
        const val START_END_THRESHOLD = 250.0
        const val COSINE_THRESHOLD = 0.0
        const val FRECHET_THRESHOLD = 0.4
        const val MIN_LENGTH_RATIO = 0.35
        private val SHAPE_ROTATIONS = listOf(PI / 16, PI / 32, 0.0, -PI / 32, -PI / 16)
    }
}

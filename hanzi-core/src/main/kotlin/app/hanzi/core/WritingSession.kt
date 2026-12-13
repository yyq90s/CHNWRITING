package app.hanzi.core

/** The three ways a character can be practised. */
enum class PracticeMode {
    /** Grey outline under the writing area. */
    TRACE,
    /** Empty grid; the stroke is flashed after a mistake. */
    HINTED,
    /** No help until the learner has missed a stroke [WritingSession.HINT_AFTER_MISTAKES] times. */
    QUIZ,
}

/** Review grade fed into the scheduler, 1 (worst) to 4 (best). */
enum class Grade { AGAIN, HARD, GOOD, EASY }

sealed interface StrokeFeedback {
    data class Accepted(val strokeIndex: Int, val characterComplete: Boolean) : StrokeFeedback
    data class Rejected(val strokeIndex: Int, val error: StrokeError, val showHint: Boolean) : StrokeFeedback
}

/** State of writing one character, stroke by stroke. Not thread-safe; use from the UI thread. */
class WritingSession(
    val character: HanziCharacter,
    val mode: PracticeMode,
    strictness: Strictness = Strictness.STANDARD,
) {
    private val matcher = StrokeMatcher(strictness)
    private val mistakes = IntArray(character.strokeCount)

    var currentStroke: Int = 0
        private set

    val isComplete: Boolean get() = currentStroke >= character.strokeCount
    val totalMistakes: Int get() = mistakes.sum()
    fun mistakesOn(stroke: Int): Int = mistakes[stroke]

    fun submit(points: List<Point>): StrokeFeedback {
        check(!isComplete) { "Character already complete" }
        val result = matcher.match(
            userPoints = points,
            medians = character.medians,
            strokeIndex = currentStroke,
            outlineVisible = mode == PracticeMode.TRACE,
        )
        return if (result.accepted) {
            val index = currentStroke
            currentStroke++
            StrokeFeedback.Accepted(index, isComplete)
        } else {
            mistakes[currentStroke]++
            val showHint = when (mode) {
                PracticeMode.TRACE, PracticeMode.HINTED -> true
                PracticeMode.QUIZ -> mistakes[currentStroke] >= HINT_AFTER_MISTAKES
            }
            StrokeFeedback.Rejected(currentStroke, result.error ?: StrokeError.WRONG_SHAPE, showHint)
        }
    }

    /** Grade for the review scheduler. Tracing is easier, so it never earns more than GOOD. */
    fun grade(): Grade {
        val g = when (totalMistakes) {
            0 -> Grade.EASY
            in 1..2 -> Grade.GOOD
            in 3..5 -> Grade.HARD
            else -> Grade.AGAIN
        }
        return if (mode == PracticeMode.TRACE && g == Grade.EASY) Grade.GOOD else g
    }

    companion object {
        const val HINT_AFTER_MISTAKES = 3
    }
}

package app.hanzi.core

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.roundToInt

/** Spaced-repetition state of one character. Days are epoch days (LocalDate.toEpochDay()). */
@Serializable
data class ReviewState(
    val char: String,
    val ease: Double = 2.5,
    val intervalDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val dueDay: Long,
    val lastReviewDay: Long,
)

/**
 * A small SM-2 style scheduler. Good enough for the prototype; FSRS can replace it later
 * without changing callers.
 */
object Scheduler {
    const val MIN_EASE = 1.3

    fun review(previous: ReviewState?, char: String, grade: Grade, today: Long): ReviewState {
        val s = previous ?: ReviewState(char = char, dueDay = today, lastReviewDay = today)
        return when (grade) {
            Grade.AGAIN -> s.copy(
                ease = max(MIN_EASE, s.ease - 0.2),
                intervalDays = 1,
                reps = 0,
                lapses = s.lapses + (if (previous != null) 1 else 0),
                dueDay = today + 1,
                lastReviewDay = today,
            )
            Grade.HARD -> {
                val interval = max(1, (s.intervalDays * 1.2).roundToInt())
                s.copy(
                    ease = max(MIN_EASE, s.ease - 0.15),
                    intervalDays = interval,
                    reps = s.reps + 1,
                    dueDay = today + interval,
                    lastReviewDay = today,
                )
            }
            Grade.GOOD -> {
                val interval = when (s.reps) {
                    0 -> 1
                    1 -> 3
                    else -> max(s.intervalDays + 1, (s.intervalDays * s.ease).roundToInt())
                }
                s.copy(intervalDays = interval, reps = s.reps + 1, dueDay = today + interval, lastReviewDay = today)
            }
            Grade.EASY -> {
                val interval = when (s.reps) {
                    0 -> 3
                    1 -> 6
                    else -> max(s.intervalDays + 1, (s.intervalDays * s.ease * 1.3).roundToInt())
                }
                s.copy(
                    ease = s.ease + 0.15,
                    intervalDays = interval,
                    reps = s.reps + 1,
                    dueDay = today + interval,
                    lastReviewDay = today,
                )
            }
        }
    }
}

/** Builds today's task list: due reviews first, then a few new characters. */
object DailyPlanner {
    data class Plan(val reviews: List<String>, val newChars: List<String>) {
        val all: List<String> get() = reviews + newChars
    }

    fun plan(
        states: Collection<ReviewState>,
        curriculum: List<String>,
        today: Long,
        newPerDay: Int = 5,
        maxReviews: Int = 30,
    ): Plan {
        val reviews = states.filter { it.dueDay <= today }
            .sortedWith(compareBy({ it.dueDay }, { it.ease }))
            .take(maxReviews)
            .map { it.char }
        val known = states.mapTo(HashSet()) { it.char }
        val newChars = curriculum.filter { it !in known }.take(newPerDay)
        return Plan(reviews, newChars)
    }
}

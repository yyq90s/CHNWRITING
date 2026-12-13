package app.hanzi.core

import kotlinx.serialization.Serializable
import kotlin.math.max

/** A piece of a passage: either a character the learner writes, or text filled in for them. */
sealed interface PassageToken {
    val text: String

    /** A character to write. [position] counts written characters from the start of the passage. */
    data class Write(override val text: String, val position: Int) : PassageToken

    /** Punctuation, spaces, Latin letters, digits and unsupported characters: shown, not written. */
    data class Fixed(override val text: String) : PassageToken
}

data class PassageSegment(val index: Int, val tokens: List<PassageToken>) {
    val written: List<PassageToken.Write> get() = tokens.filterIsInstance<PassageToken.Write>()
    val text: String get() = tokens.joinToString("") { it.text }
}

class Passage(val segments: List<PassageSegment>) {
    val tokens: List<PassageToken> get() = segments.flatMap { it.tokens }
    val written: List<PassageToken.Write> get() = segments.flatMap { it.written }
    val uniqueChars: List<String> get() = written.map { it.text }.distinct()
    val text: String get() = segments.joinToString("") { it.text }
}

/**
 * Splits text into short segments for whole-passage practice.
 * Sentences end at 。！？!?；; or a line break; a sentence with more than [maxSegment]
 * characters to write is split again after ，,、：: and, failing that, every [maxSegment] characters.
 */
object PassageParser {
    const val MAX_SEGMENT = 12
    private val sentenceEnd = setOf("。", "！", "？", "!", "?", "；", ";", "\n", "…")
    private val clauseEnd = setOf("，", ",", "、", "：", ":")

    fun parse(
        text: String,
        isSupported: (String) -> Boolean,
        maxChars: Int = CustomTextParser.MAX_INPUT_CHARS,
        maxSegment: Int = MAX_SEGMENT,
    ): Passage {
        val input = if (text.codePointCount(0, text.length) > maxChars) {
            text.substring(0, text.offsetByCodePoints(0, maxChars))
        } else text

        // 1. Tokenise.
        val tokens = ArrayList<PassageToken>()
        var position = 0
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val s = String(Character.toChars(cp))
            tokens += if (CustomTextParser.isHan(cp) && isSupported(s)) PassageToken.Write(s, position++) else PassageToken.Fixed(s)
            i += Character.charCount(cp)
        }

        // 2. Sentences.
        val sentences = splitAfter(tokens) { it is PassageToken.Fixed && it.text in sentenceEnd }

        // 3. Split long sentences.
        val pieces = sentences.flatMap { sentence ->
            if (sentence.count { it is PassageToken.Write } <= maxSegment) listOf(sentence)
            else splitAfter(sentence) { it is PassageToken.Fixed && it.text in clauseEnd }
                .flatMap { chunkBy(it, maxSegment) }
        }

        // 4. Attach pieces with nothing to write (e.g. a lone line break) to the previous piece.
        val merged = ArrayList<MutableList<PassageToken>>()
        for (p in pieces) {
            if (p.none { it is PassageToken.Write } && merged.isNotEmpty()) merged.last().addAll(p)
            else merged += p.toMutableList()
        }
        // A leading piece with nothing to write joins the next one.
        if (merged.size > 1 && merged.first().none { it is PassageToken.Write }) {
            val head = merged.removeAt(0)
            merged[0] = (head + merged[0]).toMutableList()
        }
        val segments = merged
            .filter { seg -> seg.any { it is PassageToken.Write } }
            .mapIndexed { idx, seg -> PassageSegment(idx, trimLeadingSpace(seg)) }
        return Passage(segments)
    }

    private fun splitAfter(tokens: List<PassageToken>, isEnd: (PassageToken) -> Boolean): List<List<PassageToken>> {
        val out = ArrayList<List<PassageToken>>()
        var cur = ArrayList<PassageToken>()
        for (t in tokens) {
            cur += t
            if (isEnd(t)) {
                out += cur
                cur = ArrayList()
            }
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    private fun chunkBy(tokens: List<PassageToken>, max: Int): List<List<PassageToken>> {
        val out = ArrayList<List<PassageToken>>()
        var cur = ArrayList<PassageToken>()
        var count = 0
        for (t in tokens) {
            if (t is PassageToken.Write && count == max) {
                out += cur
                cur = ArrayList()
                count = 0
            }
            cur += t
            if (t is PassageToken.Write) count++
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    private fun trimLeadingSpace(tokens: List<PassageToken>): List<PassageToken> =
        tokens.dropWhile { it is PassageToken.Fixed && it.text.isBlank() }
}

/** How much help a passage segment gives. Hints shrink level by level. */
enum class PassageLevel(
    val number: Int,
    val label: String,
    /** What the passage panel shows for characters not yet written. */
    val upcoming: Upcoming,
) {
    TRACE(1, "Trace", Upcoming.CHARACTER),
    PINYIN(2, "Write with pinyin", Upcoming.PINYIN),
    PINYIN_RECALL(3, "Pinyin only", Upcoming.PINYIN),
    RECALL(4, "From memory", Upcoming.BLANK);

    enum class Upcoming { CHARACTER, PINYIN, BLANK }

    /**
     * Writing mode for one character at this level. At the trace level, characters the
     * learner already knows skip tracing.
     */
    fun modeFor(known: Boolean): PracticeMode = when (this) {
        TRACE -> if (known) PracticeMode.HINTED else PracticeMode.TRACE
        PINYIN -> PracticeMode.HINTED
        PINYIN_RECALL, RECALL -> PracticeMode.QUIZ
    }

    companion object {
        fun of(number: Int): PassageLevel = entries.first { it.number == number.coerceIn(1, 4) }
    }
}

/**
 * Saved progress through a passage. [levels] holds, per segment, the level being practised
 * (1..4) or [MASTERED] once level 4 is passed.
 */
@Serializable
data class PassageProgress(
    val levels: List<Int>,
    val finalPassed: Boolean = false,
    val finalAttempts: Int = 0,
) {
    companion object {
        const val MASTERED = 5
        fun start(passage: Passage) = PassageProgress(List(passage.segments.size) { 1 })
    }
}

/** What to practise next. */
sealed interface PassageTarget {
    data class Segment(val index: Int, val level: PassageLevel) : PassageTarget
    /** Every segment mastered: write the whole passage from memory. */
    data object WholePassage : PassageTarget
    data object Done : PassageTarget
}

data class SegmentOutcome(val passed: Boolean, val newLevel: Int)

object PassageRules {
    /** A run passes when no hint was needed and mistakes stay within one per five characters (at least one allowed). */
    fun passed(characters: Int, mistakes: Int, usedHint: Boolean): Boolean =
        !usedHint && mistakes <= max(1, characters / 5)

    fun target(progress: PassageProgress): PassageTarget {
        val i = progress.levels.indexOfFirst { it < PassageProgress.MASTERED }
        return when {
            i >= 0 -> PassageTarget.Segment(i, PassageLevel.of(progress.levels[i]))
            !progress.finalPassed -> PassageTarget.WholePassage
            else -> PassageTarget.Done
        }
    }

    fun afterSegment(
        progress: PassageProgress,
        segment: Int,
        characters: Int,
        mistakes: Int,
        usedHint: Boolean,
    ): Pair<PassageProgress, SegmentOutcome> {
        val ok = passed(characters, mistakes, usedHint)
        val level = progress.levels[segment]
        val next = if (ok) level + 1 else level
        val updated = progress.copy(levels = progress.levels.toMutableList().also { it[segment] = next })
        return updated to SegmentOutcome(ok, next)
    }

    fun afterWholePassage(progress: PassageProgress, characters: Int, mistakes: Int, usedHint: Boolean): Pair<PassageProgress, Boolean> {
        val ok = passed(characters, mistakes, usedHint)
        return progress.copy(finalPassed = ok, finalAttempts = progress.finalAttempts + 1) to ok
    }

    /** Fraction of the way to mastering the passage, 0..1, for progress bars. */
    fun completion(progress: PassageProgress): Float {
        if (progress.levels.isEmpty()) return 0f
        val steps = progress.levels.sumOf { it - 1 }.toFloat()
        val total = progress.levels.size * 4f + 1f
        return ((steps + if (progress.finalPassed) 1 else 0) / total).coerceIn(0f, 1f)
    }
}

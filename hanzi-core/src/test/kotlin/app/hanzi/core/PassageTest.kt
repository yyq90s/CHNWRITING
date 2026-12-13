package app.hanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PassageTest {
    private val all: (String) -> Boolean = { true }

    @Test
    fun keepsEveryCharacterInOrderIncludingRepeats() {
        val p = PassageParser.parse("我爱我家。", all)
        assertEquals(listOf("我", "爱", "我", "家"), p.written.map { it.text })
        assertEquals(listOf(0, 1, 2, 3), p.written.map { it.position })
        assertEquals(listOf("我", "爱", "家"), p.uniqueChars)
        assertEquals("我爱我家。", p.text)
    }

    @Test
    fun splitsSentencesAndAutoFillsPunctuation() {
        val p = PassageParser.parse("你好！我叫Tom。你呢？", all)
        assertEquals(listOf("你好！", "我叫Tom。", "你呢？"), p.segments.map { it.text })
        assertEquals(2, p.segments[1].written.size)
    }

    @Test
    fun splitsLongSentencesAtCommasThenByLength() {
        val long = "一二三四五六七八，九十一二三四五六七八九十一二三四五六。"
        val p = PassageParser.parse(long, all, maxSegment = 12)
        assertTrue(p.segments.all { it.written.size <= 12 })
        assertEquals(long, p.text)
        assertEquals(26, p.written.size)
    }

    @Test
    fun unsupportedCharactersAreFilledIn() {
        val p = PassageParser.parse("你𠀀好", isSupported = { it != "𠀀" })
        assertEquals(listOf("你", "好"), p.written.map { it.text })
        assertEquals("你𠀀好", p.text)
    }

    @Test
    fun lineBreaksDoNotMakeEmptySegments() {
        val p = PassageParser.parse("\n\n春眠不觉晓\n\n处处闻啼鸟\n", all)
        assertEquals(2, p.segments.size)
        assertEquals("春眠不觉晓\n\n", p.segments[0].text)
    }

    @Test
    fun levelsAdvanceOnlyOnCleanRuns() {
        val passage = PassageParser.parse("你好。再见。", all)
        var progress = PassageProgress.start(passage)
        assertEquals(PassageTarget.Segment(0, PassageLevel.TRACE), PassageRules.target(progress))

        // Used a hint: stay on level 1.
        progress = PassageRules.afterSegment(progress, 0, characters = 2, mistakes = 0, usedHint = true).first
        assertEquals(1, progress.levels[0])

        // Four clean runs master segment 0.
        repeat(4) { progress = PassageRules.afterSegment(progress, 0, 2, mistakes = 1, usedHint = false).first }
        assertEquals(PassageProgress.MASTERED, progress.levels[0])
        assertEquals(PassageTarget.Segment(1, PassageLevel.TRACE), PassageRules.target(progress))

        repeat(4) { progress = PassageRules.afterSegment(progress, 1, 2, 0, false).first }
        assertEquals(PassageTarget.WholePassage, PassageRules.target(progress))

        val (failed, ok1) = PassageRules.afterWholePassage(progress, 4, mistakes = 3, usedHint = false)
        assertEquals(false, ok1)
        val (done, ok2) = PassageRules.afterWholePassage(failed, 4, mistakes = 0, usedHint = false)
        assertEquals(true, ok2)
        assertEquals(PassageTarget.Done, PassageRules.target(done))
        assertEquals(1f, PassageRules.completion(done))
    }

    @Test
    fun mistakeAllowanceScalesWithLength() {
        assertTrue(PassageRules.passed(characters = 3, mistakes = 1, usedHint = false))
        assertTrue(!PassageRules.passed(characters = 3, mistakes = 2, usedHint = false))
        assertTrue(PassageRules.passed(characters = 20, mistakes = 4, usedHint = false))
    }

    @Test
    fun traceLevelSkipsTracingForKnownCharacters() {
        assertEquals(PracticeMode.TRACE, PassageLevel.TRACE.modeFor(known = false))
        assertEquals(PracticeMode.HINTED, PassageLevel.TRACE.modeFor(known = true))
        assertEquals(PracticeMode.QUIZ, PassageLevel.RECALL.modeFor(known = false))
    }
}

package app.hanzi.core

object Fixtures {
    private val chars: Map<String, HanziCharacter> by lazy {
        val text = Fixtures::class.java.getResource("/fixture.tsv")!!.readText(Charsets.UTF_8)
        text.lines().filter { it.isNotBlank() }.map { HanziCharacter.fromTsvLine(it) }.associateBy { it.char }
    }

    fun get(c: String): HanziCharacter = chars.getValue(c)

    /** A plausible hand-drawn version of a median: resampled, with a small wobble. */
    fun drawn(median: List<Point>, wobble: Double = 15.0): List<Point> =
        Geometry.resample(median, 20).mapIndexed { i, p -> Point(p.x + if (i % 2 == 0) wobble else -wobble, p.y + wobble / 2) }
}

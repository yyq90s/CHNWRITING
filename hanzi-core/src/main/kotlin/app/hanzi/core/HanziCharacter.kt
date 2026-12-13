package app.hanzi.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One line of data/hanzi.tsv.gz, as written by tools/build_data.py. */
@Serializable
data class CharacterRecord(
    val c: String,
    val strokes: List<String>,
    val medians: List<List<List<Double>>>,
    val pinyin: List<String> = emptyList(),
    val def: String = "",
    val radical: String = "",
    val decomp: String = "",
    val hsk: Int? = null,
    val examples: List<String> = emptyList(),
)

/** A character ready for animation and stroke checking. */
class HanziCharacter(val record: CharacterRecord) {
    val char: String get() = record.c
    /** SVG path data of each stroke outline, in data space. */
    val strokeOutlines: List<String> get() = record.strokes
    /** Centre line of each stroke, in writing order and direction. */
    val medians: List<List<Point>> = record.medians.map { m -> m.map { Point(it[0], it[1]) } }
    val strokeCount: Int get() = medians.size

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(text: String): HanziCharacter = HanziCharacter(json.decodeFromString(CharacterRecord.serializer(), text))

        /** Parse a `<char>\t<json>` line. */
        fun fromTsvLine(line: String): HanziCharacter = fromJson(line.substringAfter('\t'))
    }
}

/**
 * Maps between data space and a square on screen of side [size] pixels.
 * Data space: x 0..1024 to the right, y -124..900 upward.
 */
class CharacterFrame(val size: Float) {
    private val scale get() = size / DATA_SIZE

    fun toData(screenX: Float, screenY: Float): Point =
        Point(screenX / scale.toDouble(), DATA_TOP - screenY / scale.toDouble())

    fun toScreenX(p: Point): Float = (p.x * scale).toFloat()
    fun toScreenY(p: Point): Float = ((DATA_TOP - p.y) * scale).toFloat()

    companion object {
        const val DATA_SIZE = 1024f
        const val DATA_TOP = 900.0
    }
}

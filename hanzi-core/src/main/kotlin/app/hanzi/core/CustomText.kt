package app.hanzi.core

/** One character pulled out of text the learner typed or pasted. */
data class CustomTextItem(
    val char: String,
    /** The sentence the character first appears in, for the character card. */
    val context: String,
    /** False when there is no stroke data for this character. */
    val supported: Boolean,
)

data class CustomTextResult(
    val items: List<CustomTextItem>,
    /** True when the input was longer than the limit and was cut. */
    val truncated: Boolean,
) {
    val practisable: List<CustomTextItem> get() = items.filter { it.supported }
    val unsupported: List<CustomTextItem> get() = items.filterNot { it.supported }
}

/**
 * Turns free text into a practice list: keeps only Han characters, removes duplicates,
 * keeps first-appearance order and remembers the sentence each one came from.
 */
object CustomTextParser {
    const val MAX_INPUT_CHARS = 500
    private const val MAX_CONTEXT = 40
    private val sentenceEnd = setOf('。', '！', '？', '!', '?', '；', ';', '\n', '…')

    fun parse(text: String, isSupported: (String) -> Boolean, maxChars: Int = MAX_INPUT_CHARS): CustomTextResult {
        val truncated = text.codePointCount(0, text.length) > maxChars
        val input = if (truncated) text.substring(0, text.offsetByCodePoints(0, maxChars)) else text

        val seen = LinkedHashMap<String, CustomTextItem>()
        val sentence = StringBuilder()
        val pending = ArrayList<String>() // chars first seen in the current sentence

        fun flush() {
            val ctx = sentence.toString().trim().let { if (it.length > MAX_CONTEXT) it.take(MAX_CONTEXT) + "…" else it }
            for (c in pending) seen[c] = CustomTextItem(c, ctx, isSupported(c))
            pending.clear()
            sentence.clear()
        }

        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val s = String(Character.toChars(cp))
            sentence.append(s)
            if (isHan(cp) && s !in seen && s !in pending) pending.add(s)
            if (cp < 0x10000 && cp.toChar() in sentenceEnd) flush()
            i += Character.charCount(cp)
        }
        flush()
        return CustomTextResult(seen.values.toList(), truncated)
    }

    fun isHan(codePoint: Int): Boolean = Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN
}

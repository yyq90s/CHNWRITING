package app.hanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CustomTextTest {
    @Test
    fun extractsUniqueHanWithContext() {
        val r = CustomTextParser.parse("我爱北京。Hello 123，我们爱中国！", isSupported = { it != "们" })
        assertEquals(listOf("我", "爱", "北", "京", "们", "中", "国"), r.items.map { it.char })
        assertEquals("我爱北京。", r.items.first { it.char == "京" }.context)
        assertEquals("Hello 123，我们爱中国！", r.items.first { it.char == "国" }.context)
        assertEquals(listOf("们"), r.unsupported.map { it.char })
        assertEquals(6, r.practisable.size)
    }

    @Test
    fun truncatesLongInput() {
        val r = CustomTextParser.parse("一".repeat(10) + "二", isSupported = { true }, maxChars = 10)
        assertTrue(r.truncated)
        assertEquals(listOf("一"), r.items.map { it.char })
    }
}

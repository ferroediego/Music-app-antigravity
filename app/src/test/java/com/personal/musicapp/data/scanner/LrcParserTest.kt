package com.personal.musicapp.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesStandardAndMultiTimestampLrcWithOffset() {
        val sample = """
            [ti:Test Song]
            [ar:Test Artist]
            [offset:500]
            [00:01.00]Primeira linha
            [00:05.25][00:15.50]Refrão repetido
            [00:10.000]Segunda linha
        """.trimIndent()

        val lines = LrcParser.parse(sample)
        assertEquals(4, lines.size)
        assertEquals(1_500L, lines[0].timestampMs)
        assertEquals("Primeira linha", lines[0].text)
        assertEquals(5_750L, lines[1].timestampMs)
        assertEquals("Refrão repetido", lines[1].text)
        assertEquals(10_500L, lines[2].timestampMs)
        assertEquals("Segunda linha", lines[2].text)
        assertEquals(16_000L, lines[3].timestampMs)
        assertEquals("Refrão repetido", lines[3].text)
    }

    @Test
    fun findsActiveLineUsingBinarySearch() {
        val lines = LrcParser.parse(
            """
            [00:02.00]Line 1
            [00:06.00]Line 2
            [00:12.00]Line 3
            """.trimIndent()
        )
        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 1_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 2_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 5_999L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 6_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 99_000L))
    }
}

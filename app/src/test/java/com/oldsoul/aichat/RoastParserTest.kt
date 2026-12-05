package com.oldsoul.aichat

import com.oldsoul.aichat.ui.roast.RoastParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RoastParserTest {

    @Test
    fun parse_extractsRoastMultilineFixAndScore() {
        val reply = """
            Roast: Three !! in one line. That's a trust exercise.
            Fix:
            val name = user?.profile?.name
                ?: "Guest"
            Score: 2/10
        """.trimIndent()

        val parsed = RoastParser.parse(reply)
        assertNotNull(parsed)
        assertEquals("Three !! in one line. That's a trust exercise.", parsed?.roast)
        assertEquals("val name = user?.profile?.name\n    ?: \"Guest\"", parsed?.fix)
        assertEquals(2, parsed?.score)
    }

    @Test
    fun parse_returnsNullWhenLabelIsMissing() {
        val reply = """
            Roast: Looks sketchy.
            Fix: Use safe calls.
        """.trimIndent()

        assertNull(RoastParser.parse(reply))
    }
}

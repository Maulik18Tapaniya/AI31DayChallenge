package com.oldsoul.aichat

import com.oldsoul.aichat.ui.interviewer.ScorecardParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ScorecardParserTest {

    @Test
    fun parse_extractsAllRequiredFields() {
        val reply = """
            Score: 7/10
            Strongest: Answer 2 clearly explained rememberSaveable.
            Weakest: Answer 4 missed strong skipping mode.
            Study next: Compose stability and Baseline Profiles.
        """.trimIndent()

        val parsed = ScorecardParser.parse(reply)
        assertNotNull(parsed)
        assertEquals(7, parsed?.score)
        assertEquals("Answer 2 clearly explained rememberSaveable.", parsed?.strongestAnswer)
        assertEquals("Answer 4 missed strong skipping mode.", parsed?.weakestAnswer)
        assertEquals("Compose stability and Baseline Profiles.", parsed?.studyNext)
    }

    @Test
    fun parse_returnsNullWhenAnyRequiredLineIsMissing() {
        val reply = """
            Score: 7/10
            Strongest: Answer 2 was clear.
            Weakest: Answer 4 was brief.
        """.trimIndent()

        assertNull(ScorecardParser.parse(reply))
    }
}

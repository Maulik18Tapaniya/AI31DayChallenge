package com.oldsoul.aichat.ui.interviewer

/**
 * Parses the final scorecard lines ("Score:", "Strongest:", "Weakest:", "Study next:")
 * from Gemini's reply. Returns null if any required label is missing.
 */
object ScorecardParser {

    private val scoreRegex = Regex("""\b(\d{1,2})\b""")

    fun parse(rawText: String): ParsedScorecard? {
        if (rawText.isBlank()) return null

        var score: Int? = null
        var strongest: String? = null
        var weakest: String? = null
        var studyNext: String? = null

        for (line in rawText.lines()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("Score:", ignoreCase = true) -> {
                    score = extractScore(trimmed.substringAfter(":").trim())
                }

                trimmed.startsWith("Strongest:", ignoreCase = true) -> {
                    val value = trimmed.substringAfter(":").trim()
                    if (value.isNotEmpty()) strongest = value
                }

                trimmed.startsWith("Weakest:", ignoreCase = true) -> {
                    val value = trimmed.substringAfter(":").trim()
                    if (value.isNotEmpty()) weakest = value
                }

                trimmed.startsWith("Study next:", ignoreCase = true) -> {
                    val value = trimmed.substringAfter(":").trim()
                    if (value.isNotEmpty()) studyNext = value
                }
            }
        }

        if (score == null || strongest == null || weakest == null || studyNext == null) {
            return null
        }

        return ParsedScorecard(
            score = score,
            strongestAnswer = strongest,
            weakestAnswer = weakest,
            studyNext = studyNext
        )
    }

    private fun extractScore(text: String): Int? {
        val match = scoreRegex.find(text) ?: return null
        return match.groupValues[1].toIntOrNull()?.coerceIn(0, 10)
    }
}

package com.oldsoul.aichat.ui.roast

/**
 * Parses Gemini's response lines starting with "Roast:", "Fix:", and "Score:".
 * Returns null if any required label is missing or the score cannot be parsed,
 * allowing the UI to fall back to the plain reply safely.
 */
object RoastParser {

    private enum class Section { NONE, ROAST, FIX, SCORE }

    private val scoreRegex = Regex("""\b(\d{1,2})\b""")

    fun parse(rawText: String): ParsedRoast? {
        if (rawText.isBlank()) return null

        var currentSection = Section.NONE
        val roastLines = mutableListOf<String>()
        val fixLines = mutableListOf<String>()
        var scoreValue: Int? = null
        var sawRoast = false
        var sawFix = false
        var sawScore = false

        for (line in rawText.lines()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("Roast:", ignoreCase = true) -> {
                    sawRoast = true
                    currentSection = Section.ROAST
                    val content = trimmed.substringAfter(":").trim()
                    if (content.isNotEmpty()) roastLines.add(content)
                }

                trimmed.startsWith("Fix:", ignoreCase = true) -> {
                    sawFix = true
                    currentSection = Section.FIX
                    val content = line.substringAfter(":").trimStart()
                    if (content.isNotBlank()) fixLines.add(content)
                }

                trimmed.startsWith("Score:", ignoreCase = true) -> {
                    sawScore = true
                    currentSection = Section.SCORE
                    val content = trimmed.substringAfter(":").trim()
                    scoreValue = extractScore(content)
                }

                else -> when (currentSection) {
                    Section.ROAST -> if (trimmed.isNotEmpty()) roastLines.add(trimmed)
                    Section.FIX -> fixLines.add(line)
                    Section.SCORE -> if (scoreValue == null) {
                        scoreValue = extractScore(trimmed)
                    }
                    Section.NONE -> Unit
                }
            }
        }

        if (!sawRoast || !sawFix || !sawScore) return null

        val roast = roastLines.joinToString(" ").trim()
        val fix = cleanCodeBlock(fixLines)
        val score = scoreValue ?: return null

        if (roast.isEmpty() || fix.isEmpty()) return null

        return ParsedRoast(
            roast = roast,
            fix = fix,
            score = score.coerceIn(0, 10)
        )
    }

    private fun extractScore(text: String): Int? {
        val match = scoreRegex.find(text) ?: return null
        return match.groupValues[1].toIntOrNull()?.coerceIn(0, 10)
    }

    private fun cleanCodeBlock(lines: List<String>): String {
        val trimmedLines = lines
            .dropWhile { it.isBlank() || it.trim().startsWith("```") }
            .dropLastWhile { it.isBlank() || it.trim().startsWith("```") }
        return trimmedLines.joinToString("\n").trimIndent().trim()
    }
}

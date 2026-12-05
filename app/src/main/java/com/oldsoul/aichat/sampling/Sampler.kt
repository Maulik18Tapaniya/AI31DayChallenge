package com.oldsoul.aichat.sampling

import kotlin.math.exp
import kotlin.random.Random

/**
 * Pure Kotlin implementation of temperature scaling, Top-K, Top-P (nucleus) filtering,
 * and weighted random sampling for the Day 3 Sampling Playground.
 */
object Sampler {

    val scores: Map<String, Double> = linkedMapOf(
        "flexible" to 4.2,
        "open" to 3.4,
        "customizable" to 2.9,
        "powerful" to 2.3,
        "ubiquitous" to 1.6,
        "fun" to 0.9
    )

    /**
     * Converts raw [scores] into a probability distribution using softmax with [temperature].
     */
    fun probabilities(
        scores: Map<String, Double>,
        temperature: Double
    ): Map<String, Double> {
        require(scores.isNotEmpty()) { "Scores map must not be empty." }
        val safeTemperature = temperature.coerceAtLeast(1e-6)
        val maxScore = scores.values.max()
        val expScores = scores.mapValues { (_, score) ->
            exp((score - maxScore) / safeTemperature)
        }
        val total = expScores.values.sum()
        return expScores.mapValues { (_, value) -> value / total }
    }

    /**
     * Filters [words] by keeping at most [topK] highest-probability words and then
     * retaining the smallest prefix whose cumulative probability reaches [topP].
     */
    fun shortlist(
        words: Map<String, Double>,
        topK: Int,
        topP: Double
    ): Map<String, Double> {
        if (words.isEmpty()) return emptyMap()
        val k = topK.coerceIn(1, words.size)
        val p = topP.coerceIn(0.0, 1.0)

        val sortedTopK = words.entries
            .sortedByDescending { it.value }
            .take(k)

        val result = linkedMapOf<String, Double>()
        var cumulative = 0.0
        for (entry in sortedTopK) {
            result[entry.key] = entry.value
            cumulative += entry.value
            if (cumulative >= p) {
                break
            }
        }
        return result
    }

    /**
     * Samples a single word from [words] proportional to its probability weight.
     */
    fun pick(
        words: Map<String, Double>,
        random: Random = Random.Default
    ): String {
        require(words.isNotEmpty()) { "Cannot pick from an empty shortlist." }
        val total = words.values.sum()
        val target = random.nextDouble() * total
        var cumulative = 0.0
        for ((word, probability) in words) {
            cumulative += probability
            if (target <= cumulative) {
                return word
            }
        }
        return words.keys.last()
    }
}

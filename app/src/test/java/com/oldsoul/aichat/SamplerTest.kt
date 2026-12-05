package com.oldsoul.aichat

import com.oldsoul.aichat.sampling.Sampler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SamplerTest {

    @Test
    fun scores_hasSixWordsAndFlexibleIsHighest() {
        assertEquals(6, Sampler.scores.size)
        assertTrue(Sampler.scores.containsKey("flexible"))
        val highestWord = Sampler.scores.maxByOrNull { it.value }?.key
        assertEquals("flexible", highestWord)
    }

    @Test
    fun probabilities_addUpToOneAcrossTemperatures() {
        val temperatures = listOf(0.1, 0.5, 1.0, 1.5, 2.0)
        for (temp in temperatures) {
            val probs = Sampler.probabilities(Sampler.scores, temp)
            assertEquals(Sampler.scores.size, probs.size)
            assertEquals(1.0, probs.values.sum(), 1e-9)
            assertTrue(probs.values.all { it > 0.0 })
        }
    }

    @Test
    fun shortlist_topKEqualsOneAlwaysRetainsFlexible() {
        val temperatures = listOf(0.1, 1.0, 2.0)
        val topPs = listOf(0.1, 0.5, 1.0)
        for (temp in temperatures) {
            val probs = Sampler.probabilities(Sampler.scores, temp)
            for (topP in topPs) {
                val shortlisted = Sampler.shortlist(probs, topK = 1, topP = topP)
                assertEquals(1, shortlisted.size)
                assertTrue(shortlisted.containsKey("flexible"))
                assertEquals("flexible", Sampler.pick(shortlisted))
            }
        }
    }

    @Test
    fun shortlist_respectsTopKLimit() {
        val probs = Sampler.probabilities(Sampler.scores, temperature = 1.0)
        val shortlisted = Sampler.shortlist(probs, topK = 3, topP = 1.0)
        assertEquals(3, shortlisted.size)
        assertTrue(shortlisted.containsKey("flexible"))
    }
}

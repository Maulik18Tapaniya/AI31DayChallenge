package com.oldsoul.aichat.ui.sampling

import androidx.lifecycle.ViewModel
import com.oldsoul.aichat.sampling.Sampler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

/**
 * ViewModel for the Day 3 Sampling Playground screen.
 * Computes live probability distributions and word shortlists using [Sampler]
 * without making any external AI model calls.
 */
class SamplingPlaygroundViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<SamplingPlaygroundUiState> = _uiState.asStateFlow()

    fun onTemperatureChanged(value: Float) {
        val clamped = value.coerceIn(0.1f, 2.0f)
        _uiState.update { state ->
            recomputeWords(state.copy(temperature = clamped))
        }
    }

    fun onTopKChanged(value: Float) {
        val k = value.roundToInt().coerceIn(1, Sampler.scores.size)
        _uiState.update { state ->
            recomputeWords(state.copy(topK = k))
        }
    }

    fun onTopPChanged(value: Float) {
        val clamped = value.coerceIn(0.1f, 1.0f)
        _uiState.update { state ->
            recomputeWords(state.copy(topP = clamped))
        }
    }

    fun pickTwentyWords() {
        val currentState = _uiState.value
        val probs = Sampler.probabilities(
            scores = Sampler.scores,
            temperature = currentState.temperature.toDouble()
        )
        val shortlisted = Sampler.shortlist(
            words = probs,
            topK = currentState.topK,
            topP = currentState.topP.toDouble()
        )

        val counts = linkedMapOf<String, Int>()
        repeat(20) {
            val picked = Sampler.pick(shortlisted)
            counts[picked] = (counts[picked] ?: 0) + 1
        }

        val sortedCounts = counts.entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }

        _uiState.update { state ->
            state.copy(
                pickCounts = sortedCounts,
                totalPicks = 20
            )
        }
    }

    private fun buildInitialState(): SamplingPlaygroundUiState {
        return recomputeWords(SamplingPlaygroundUiState())
    }

    private fun recomputeWords(state: SamplingPlaygroundUiState): SamplingPlaygroundUiState {
        val probs = Sampler.probabilities(
            scores = Sampler.scores,
            temperature = state.temperature.toDouble()
        )
        val shortlisted = Sampler.shortlist(
            words = probs,
            topK = state.topK,
            topP = state.topP.toDouble()
        )

        val items = probs.entries
            .sortedByDescending { it.value }
            .map { (word, probability) ->
                WordProbabilityItem(
                    word = word,
                    probability = probability,
                    isIncluded = shortlisted.containsKey(word)
                )
            }

        return state.copy(words = items)
    }
}

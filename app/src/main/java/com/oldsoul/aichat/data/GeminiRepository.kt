package com.oldsoul.aichat.data

import android.util.Log
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.FirebaseAIException
import com.oldsoul.aichat.ui.productionsafe.collectWithInitialRetry
import com.oldsoul.aichat.ui.productionsafe.safeModel
import com.oldsoul.aichat.ui.productionsafe.withRetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Represents a streamed piece of content and/or token usage metadata from Gemini.
 */
data class StreamChunk(
    val text: String? = null,
    val totalTokens: Int? = null
)

/**
 * Repository responsible for communicating with Gemini via the Firebase AI Logic SDK.
 *
 * Uses [safeModel] (30-second timeout) and [withRetry] / [collectWithInitialRetry]
 * for production-safe requests.
 */
class GeminiRepository(
    private val model: GenerativeModel = safeModel
) {

    /**
     * Streams generated text chunks and token usage metadata for a single independent [prompt] from Gemini.
     * Retries only if no text has arrived yet; never retries after partial output has been received.
     */
    fun generateResponseStream(prompt: String): Flow<StreamChunk> = flow {
        var hasReceivedText = false
        try {
            model.generateContentStream(prompt).collectWithInitialRetry(
                hasReceivedText = { hasReceivedText }
            ) { chunk ->
                val text = chunk.text
                val totalTokens = chunk.usageMetadata?.totalTokenCount
                if (!text.isNullOrEmpty()) {
                    hasReceivedText = true
                }
                if (!text.isNullOrEmpty() || totalTokens != null) {
                    emit(StreamChunk(text = text, totalTokens = totalTokens))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAIException) {
            Log.e(
                TAG,
                "FirebaseAIException during generateContentStream [type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Unexpected exception during generateContentStream [type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            throw e
        }
    }

    /**
     * Sends a single independent [prompt] to Gemini and returns the generated text response.
     */
    suspend fun generateResponse(prompt: String): Result<String> {
        return try {
            val response = withRetry { model.generateContent(prompt) }
            val text = response.text?.trim()
            if (text.isNullOrEmpty()) {
                Result.failure(IllegalStateException("Gemini returned an empty response."))
            } else {
                Result.success(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAIException) {
            Log.e(
                TAG,
                "FirebaseAIException during generateContent [type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Unexpected exception during generateContent [type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "GeminiRepository"
    }
}

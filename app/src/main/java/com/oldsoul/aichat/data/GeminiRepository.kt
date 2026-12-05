package com.oldsoul.aichat.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.GenerativeBackend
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
 * Uses [GenerativeBackend.googleAI] to target the Gemini Developer API without embedding
 * any API key in client code.
 */
class GeminiRepository(
    private val model: GenerativeModel = Firebase
        .ai(backend = GenerativeBackend.googleAI())
        .generativeModel(MODEL_NAME)
) {

    /**
     * Streams generated text chunks and token usage metadata for a single independent [prompt] from Gemini.
     */
    fun generateResponseStream(prompt: String): Flow<StreamChunk> = flow {
        try {
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                val totalTokens = chunk.usageMetadata?.totalTokenCount
                if (!text.isNullOrEmpty() || totalTokens != null) {
                    emit(StreamChunk(text = text, totalTokens = totalTokens))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAIException) {
            Log.e(
                TAG,
                "FirebaseAIException during generateContentStream [model=$MODEL_NAME, type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Unexpected exception during generateContentStream [model=$MODEL_NAME, type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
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
            val response = model.generateContent(prompt)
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
                "FirebaseAIException during generateContent [model=$MODEL_NAME, type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Unexpected exception during generateContent [model=$MODEL_NAME, type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}]",
                e
            )
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "GeminiRepository"
        const val MODEL_NAME = "gemini-3.5-flash-lite"
    }
}

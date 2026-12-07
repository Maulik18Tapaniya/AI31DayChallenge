package com.oldsoul.aichat.ui.productionsafe

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

sealed interface AiError {
    val message: String
    val retry: Boolean
}

data class Temporary(override val message: String) : AiError { override val retry = true }
data class Permanent(override val message: String) : AiError { override val retry = false }

fun Throwable.toAiError(): AiError = when {
    this is java.io.IOException || cause is java.io.IOException ->
        Temporary("No internet. Connect and tap Retry.")
    this is QuotaExceededException -> Temporary("Too many people are using this right now. Trying again…")
    this is ServerException -> Temporary("The AI is busy. Trying again…")
    this is RequestTimeoutException -> Temporary("This is taking too long. Check your internet.")
    this is PromptBlockedException -> Permanent("That request was blocked. Try different words.")
    this is ResponseStoppedException -> Permanent("The AI stopped before finishing. Try again.")
    this is InvalidAPIKeyException || this is ServiceDisabledException ->
        Permanent("The app isn't set up correctly. Please update it.")
    else -> Permanent("Something went wrong. Tap Retry.")
}

val safeRequestOptions = RequestOptions(timeoutInMillis = 30_000L)

val safeModel: GenerativeModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = "gemini-3.5-flash-lite",
            requestOptions = safeRequestOptions
        )
}

suspend fun <T> withRetry(times: Int = 3, block: suspend () -> T): T {
    var wait = 1_000L
    repeat(times - 1) {
        try {
            return block()
        } catch (e: Throwable) {
            if (e is CancellationException || !e.toAiError().retry) throw e
            delay(wait + Random.nextLong(250))
            wait *= 2
        }
    }
    return block()
}

private class PartialStreamException(val original: Throwable) : Exception(original)

/**
 * Collects a streaming [Flow] with [withRetry] only if no text has arrived yet.
 * Once [hasReceivedText] returns true, any failure is rethrown immediately without retrying.
 */
suspend fun <T> Flow<T>.collectWithInitialRetry(
    hasReceivedText: () -> Boolean,
    times: Int = 3,
    onChunk: suspend (T) -> Unit
) {
    try {
        withRetry(times = times) {
            try {
                collect { chunk -> onChunk(chunk) }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                if (hasReceivedText()) throw PartialStreamException(e)
                throw e
            }
        }
    } catch (e: PartialStreamException) {
        throw e.original
    }
}

fun isDeviceOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

const val OFFLINE_ERROR_MESSAGE = "You are offline. Connect to the internet and tap Retry."

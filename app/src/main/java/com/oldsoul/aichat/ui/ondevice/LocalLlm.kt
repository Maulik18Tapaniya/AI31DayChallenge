package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File

val CHAT = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7)
val GREEDY = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1)

class LocalLlm(private val context: Context) {
    private var engine: Engine? = null
    private var chat: Conversation? = null
    var backend = "none"
        private set

    /** Loads the model once: GPU first, then CPU. Returns the load time in ms. */
    suspend fun load(model: File): Long = withContext(Dispatchers.IO) {
        require(model.exists()) { "No model at ${model.path}" }
        val start = SystemClock.elapsedRealtime()
        val errors = mutableListOf<String>()
        for ((name, choice) in listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())) {
            var candidate: Engine? = null
            try {
                candidate = Engine(
                    EngineConfig(
                        modelPath = model.path,
                        backend = choice,
                        cacheDir = context.cacheDir.path
                    )
                )
                candidate.initialize()
                engine = candidate
                backend = name
                break
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val msg = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
                errors.add("$name: $msg")
                runCatching { candidate?.close() }
            }
        }
        checkNotNull(engine) {
            "Load failed (${errors.joinToString("; ")})"
        }
        newChat()
        SystemClock.elapsedRealtime() - start
    }

    /** Forgets the chat history. The model stays loaded. Accepts sampling settings. */
    fun newChat(sampler: SamplerConfig = CHAT) {
        chat?.close()
        chat = checkNotNull(engine).createConversation(
            ConversationConfig(
                systemInstruction = Contents.of("Answer briefly and exactly as asked."),
                samplerConfig = sampler,
            )
        )
    }

    /** Streams the reply, piece by piece. */
    fun send(text: String): Flow<String> = callbackFlow {
        val conversation = checkNotNull(chat)
        conversation.sendMessageAsync(
            text,
            object : MessageCallback {
                override fun onMessage(message: Message) {
                    trySend(message.toString())
                }

                override fun onDone() {
                    close()
                }

                override fun onError(throwable: Throwable) {
                    close(throwable)
                }
            }
        )
        awaitClose()
    }.flowOn(Dispatchers.IO)

    fun close() {
        chat?.close()
        engine?.close()
    }
}

data class ReplyStats(val firstTokenMs: Long, val tokensPerSecond: Double)

suspend fun LocalLlm.sendMeasured(text: String, onPiece: (String) -> Unit): ReplyStats {
    val sent = SystemClock.elapsedRealtime()
    var first = 0L
    var chars = 0
    send(text).collect { piece ->
        if (first == 0L) first = SystemClock.elapsedRealtime()
        chars += piece.length
        onPiece(piece)
    }
    val decodeSeconds = (SystemClock.elapsedRealtime() - first).coerceAtLeast(1) / 1000.0
    return ReplyStats(
        firstTokenMs = if (first == 0L) 0L else first - sent,
        tokensPerSecond = (chars / 4.0) / decodeSeconds
    )
}

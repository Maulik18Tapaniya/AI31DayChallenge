package com.oldsoul.aichat.ui.interview

import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.content
import com.oldsoul.aichat.ui.productionsafe.withRetry

enum class Memory { FULL, LAST_3 }

class Interview(private val model: GenerativeModel) {
    private val history = mutableListOf<Content>()

    suspend fun ask(message: String, memory: Memory): GenerateContentResponse {
        val visible = when (memory) {
            Memory.FULL -> history.toList()
            Memory.LAST_3 -> history.takeLast(6) // 3 messages + 3 replies
        }
        return withRetry { model.startChat(visible).sendMessage(message) }
    }

    fun remember(message: String, reply: GenerateContentResponse) {
        history += content("user") { text(message) }
        history += reply.candidates.first().content
    }
}
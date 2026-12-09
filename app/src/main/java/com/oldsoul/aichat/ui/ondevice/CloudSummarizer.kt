package com.oldsoul.aichat.ui.ondevice


import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object CloudSummarizer {

    private val cloudModel = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel("gemini-3.5-flash-lite")

    fun summarizeInCloud(text: String): Flow<String> =
        cloudModel.generateContentStream(
            "Summarise this in up to three short bullets. Start each bullet with \"* \". " +
                    "Use only facts from the text.\n\n" + text
        ).map { it.text.orEmpty() }
}

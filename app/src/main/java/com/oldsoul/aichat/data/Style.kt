package com.oldsoul.aichat.data

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.oldsoul.aichat.ui.productionsafe.safeRequestOptions
import com.oldsoul.aichat.utils.examples
import com.oldsoul.aichat.utils.persona

enum class Style { PLAIN, PERSONA, EXAMPLES }

fun modelFor(style: Style): GenerativeModel {
    val instruction = when (style) {
        Style.PLAIN -> null
        Style.PERSONA -> persona
        Style.EXAMPLES -> persona + "\n\n" + examples
    }
    return Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = instruction?.let { content { text(it) } },
            requestOptions = safeRequestOptions,
        )
}
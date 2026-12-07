package com.oldsoul.aichat.ui.crorepati

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.oldsoul.aichat.ui.productionsafe.safeRequestOptions

val quizSchema = Schema.obj(
    mapOf(
        "questions" to Schema.array(
            Schema.obj(
                mapOf(
                    "question" to Schema.string(),
                    "options" to Schema.array(Schema.string()),
                    "answer" to Schema.integer(),
                    "explanation" to Schema.string(),
                    "level" to Schema.enumeration(listOf("easy", "medium", "hard")),
                )
            )
        )
    )
)


val quizMaster = """
    You write questions for a TV-style quiz game.
    - Write 12 questions on the player's topic, from easy to hard.
    - Each question has exactly 4 options, and only one is correct.
    - "answer" is the position of the correct option: 0, 1, 2 or 3.
    - Use well-known facts only. If you are not sure, pick another question.
    - "explanation" is one short sentence on why the answer is right.
    - If the topic is unsafe or makes no sense, use "General knowledge".
""".trimIndent()


val quizModel = Firebase.ai(backend = GenerativeBackend.googleAI())
    .generativeModel(
        modelName = "gemini-3.5-flash-lite",
        systemInstruction = content { text(quizMaster) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = quizSchema
        },
        requestOptions = safeRequestOptions,
    )

private val hintMaster = """
    You are a helpful lifeline assistant in a TV quiz game.
    Give a single short, one-line hint for the question.
    Do NOT name, spell out, or quote the correct answer.
""".trimIndent()

val hintModel = Firebase.ai(backend = GenerativeBackend.googleAI())
    .generativeModel(
        modelName = "gemini-3.5-flash-lite",
        systemInstruction = content { text(hintMaster) },
        requestOptions = safeRequestOptions,
    )
package com.oldsoul.aichat.data

import com.oldsoul.aichat.ui.crorepati.quizModel
import com.oldsoul.aichat.ui.productionsafe.withRetry
import org.json.JSONObject

data class Question(
    val question: String,
    val options: List<String>,
    val answer: Int,
    val explanation: String,
    val level: String,
)

fun parseQuiz(json: String): List<Question> {
    val list = JSONObject(json).getJSONArray("questions")
    return List(list.length()) { i ->
        val q = list.getJSONObject(i)
        val options = q.getJSONArray("options")
        Question(
            question = q.getString("question"),
            options = List(options.length()) { options.getString(it) },
            answer = q.getInt("answer"),
            explanation = q.getString("explanation"),
            level = q.getString("level"),
        )
    }
}


fun Question.isValid(): Boolean =
    question.isNotBlank() &&
            options.size == 4 &&
            options.map { it.trim().lowercase() }.distinct().size == 4 &&
            answer in 0..3

fun Question.shuffled(): Question {
    val order = options.indices.shuffled()
    return copy(options = order.map { options[it] }, answer = order.indexOf(answer))
}

suspend fun newGame(topic: String): List<Question>? {
    repeat(2) {
        val json = withRetry { quizModel.generateContent("Topic: $topic") }.text.orEmpty()
        val all = runCatching { parseQuiz(json) }.getOrDefault(emptyList())
        val good = all.filter { it.isValid() }
        println("Valid: ${good.size} of ${all.size}")
        if (good.size >= 10) return good.take(10).map { it.shuffled() }
    }
    return null
}

val prizes = listOf(
    "₹1,000", "₹2,000", "₹5,000", "₹10,000", "₹20,000",
    "₹50,000", "₹1,00,000", "₹12,50,000", "₹50,00,000", "₹1 crore",
)

fun Question.fiftyFifty(): Set<Int> =
    (options.indices - answer).shuffled().take(2).toSet()
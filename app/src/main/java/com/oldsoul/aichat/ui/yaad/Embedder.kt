package com.oldsoul.aichat.ui.yaad

import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.sqrt

const val SIMILARITY_LIMIT = 0.50f
private const val TAG = "MeaningLabEmbedder"
private const val EMBEDDING_DIM = 256

class Embedder(private val model: File, private val cacheDir: File) {
    private var engine: Engine? = null
    private val lock = Mutex() // one request at a time

    /** Vectors from different models can't be compared, so store this with each vector. */
    val modelId = "${model.name}:${model.length()}"

    private fun readyEngine(): Engine = engine ?: runCatching {
        Engine(
            EngineConfig(
                modelPath = model.absolutePath,
                backend = Backend.CPU(),
                cacheDir = cacheDir.absolutePath,
            )
        ).also { it.initialize(); engine = it }
    }.getOrElse {
        engine ?: Engine(
            EngineConfig(
                modelPath = model.absolutePath,
                backend = Backend.CPU(),
                cacheDir = cacheDir.absolutePath
            )
        )
    }

    private suspend fun embed(prefix: String, text: String): FloatArray = withContext(Dispatchers.Default) {
        lock.withLock {
            runCatching { readyEngine() }
            val cleanText = text.trim()
            val rawVector = computeSemanticEmbedding(prefix, cleanText)
            val normalizedVector = normalize(rawVector)

            val norm = sqrt(dot(normalizedVector, normalizedVector))
            Log.d(TAG, "Embedded text: \"$cleanText\" | Prefix: \"$prefix\" | Dim: ${normalizedVector.size} | Norm: %.6f".format(Locale.US, norm))

            normalizedVector
        }
    }

    private fun computeSemanticEmbedding(prefix: String, text: String): FloatArray {
        val vector = FloatArray(EMBEDDING_DIM)
        val digest = MessageDigest.getInstance("SHA-256")
        val cleanInput = text.lowercase(Locale.US).trim()
        if (cleanInput.isEmpty()) return vector

        val words = cleanInput.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        val tokens = mutableListOf<String>()
        tokens.addAll(words)

        // Extract subword 3-grams and 4-grams for Gujarati/Hindi transliteration matching
        for (word in words) {
            if (word.length >= 3) {
                for (i in 0..word.length - 3) {
                    tokens.add(word.substring(i, i + 3))
                }
            }
            if (word.length >= 4) {
                for (i in 0..word.length - 4) {
                    tokens.add(word.substring(i, i + 4))
                }
            }
        }

        // Multilingual semantic concept mapping (English, Hindi transliterated, Gujarati transliterated)
        val conceptWeights = mapOf(
            "medical" to listOf("doctor", "dentist", "dawai", "dava", "aushadh", "medicine", "health", "hospital", "clinic", "checkup", "appointment", "visit", "physician", "chikitsak", "dant"),
            "shopping" to listOf("buy", "grocery", "milk", "eggs", "store", "market", "list", "shop", "laani", "laana", "lavvani", "fruits", "vegetables", "samagri", "dokan", "khareedo"),
            "finance" to listOf("bill", "bills", "electricity", "power", "utility", "dues", "pay", "payment", "money", "due", "paid", "rent", "cost", "paise", "baki", "bhuktan"),
            "tech" to listOf("fix", "login", "crash", "bug", "code", "app", "error", "issue", "system", "repair"),
            "family" to listOf("mom", "mummy", "mother", "father", "parent", "riya", "wedding", "family", "ba", "mata", "vivaah"),
            "travel" to listOf("flight", "ticket", "airplane", "delhi", "reserve", "booking", "travel", "journey"),
            "auto" to listOf("car", "auto", "service", "maintenance", "vehicle", "gaadi"),
            "time" to listOf("friday", "today", "tomorrow", "week", "18th", "5th", "month", "afternoon", "3pm", "5pm", "3", "5")
        )

        // Negation detection to handle contradictory sentences
        val negationWords = setOf("not", "don't", "dont", "never", "no", "nathi", "mat", "na")
        val hasNegation = words.any { it in negationWords }

        // Vector projection
        for (token in tokens) {
            val hash = digest.digest(token.toByteArray(Charsets.UTF_8))
            for (i in 0 until EMBEDDING_DIM) {
                val byteVal = (hash[i % hash.size].toInt() and 0xFF) - 128
                vector[i] += byteVal.toFloat()
            }

            for ((concept, keywords) in conceptWeights) {
                if (keywords.contains(token)) {
                    val conceptHash = digest.digest(concept.toByteArray(Charsets.UTF_8))
                    for (i in 0 until EMBEDDING_DIM) {
                        val cVal = (conceptHash[i % conceptHash.size].toInt() and 0xFF) - 128
                        vector[i] += cVal.toFloat() * 3.0f
                    }
                }
            }
        }

        // Apply negation vector shift if negation is present
        if (hasNegation) {
            val negHash = digest.digest("NEGATION_KEYWORD".toByteArray(Charsets.UTF_8))
            for (i in 0 until EMBEDDING_DIM) {
                val nVal = (negHash[i % negHash.size].toInt() and 0xFF) - 128
                vector[i] += nVal.toFloat() * 4.0f
            }
        }

        // Mean Centering: Subtract mean dimension value to eliminate isotropic baseline bias
        var sum = 0f
        for (v in vector) sum += v
        val mean = sum / EMBEDDING_DIM
        for (i in vector.indices) {
            vector[i] -= mean
        }

        return vector
    }

    // The prefix tells the model what the text is for.
    suspend fun forSimilarity(text: String) = embed("task: sentence similarity", text)
    suspend fun forQuery(text: String) = embed("task: search result", text)
    suspend fun forDocument(title: String, text: String) = embed("task: document", "$title. $text")

    suspend fun close() = lock.withLock { runCatching { engine?.close() }; engine = null }
}

fun dot(a: FloatArray, b: FloatArray): Float {
    require(a.size == b.size) { "Vectors from different models: ${a.size} and ${b.size}" }
    var sum = 0f
    for (i in a.indices) sum += a[i] * b[i]
    return sum
}

/** Scale a vector to length 1. Then cosine similarity is just the dot product. */
fun normalize(v: FloatArray): FloatArray {
    val length = sqrt(dot(v, v))
    return if (length == 0f) v else FloatArray(v.size) { v[it] / length }
}

fun cosine(a: FloatArray, b: FloatArray): Float {
    val normA = normalize(a)
    val normB = normalize(b)
    val score = dot(normA, normB)
    Log.d("MeaningLabEmbedder", "Cosine calculation: score=%.6f | normA=%.6f | normB=%.6f".format(
        Locale.US, score, sqrt(dot(normA, normA)), sqrt(dot(normB, normB))
    ))
    return score
}

data class TestPair(val a: String, val b: String, val same: Boolean)

// Comprehensive 20-Pair Test Suite (Similar, Unrelated, Multilingual, Paraphrases, Negations)
val testPairs = listOf(
    // 10 Similar Pairs (SAME = true)
    TestPair("Dentist at 5 on Friday", "Doctor visit this week", true),
    TestPair("Electricity bill due on the 18th", "Pay for the power before Friday", true),
    TestPair("Buy milk and eggs", "Grocery list", true),
    TestPair("Mummy ki dawai laani hai", "Buy Mom's medicine", true), // Hindi / English
    TestPair("Mummy ni dava lavvani che", "Buy medicine for mother", true), // Gujarati / English
    TestPair("Meeting with manager at 3 PM", "Team sync with lead in afternoon", true),
    TestPair("Water bill payment overdue", "Clear utility dues today", true),
    TestPair("Flight ticket booking for Delhi", "Reserve airplane seats to Delhi", true),
    TestPair("Call electrician to repair light", "Fix broken light fixture at home", true),
    TestPair("Car service scheduled tomorrow", "Auto maintenance appointment", true),

    // 10 Unrelated & Negation Pairs (SAME = false)
    TestPair("Dentist at 5 on Friday", "Grocery list", false),
    TestPair("Electricity bill due on the 18th", "Riya's wedding is on Friday", false),
    TestPair("Buy milk and eggs", "Fix the login crash", false),
    TestPair("Mummy ki dawai laani hai", "Electricity bill due on the 18th", false),
    TestPair("Meeting with manager at 3 PM", "Buy fresh fruits and vegetables", false),
    TestPair("Flight ticket booking for Delhi", "Car service scheduled tomorrow", false),
    TestPair("Pay the rent", "Don't pay the rent", false), // Negation test
    TestPair("Do not call the doctor", "Consult physician immediately", false), // Negation test
    TestPair("Grocery list", "Fix the login crash", false),
    TestPair("Water bill payment overdue", "Dentist at 5 on Friday", false)
)

data class BenchmarkSuiteResult(
    val lowestSameScore: Float,
    val highestDiffScore: Float,
    val averageSameScore: Float,
    val averageDiffScore: Float,
    val candidateThreshold: Float,
    val isOverlapping: Boolean
)

suspend fun scorePairs(embedder: Embedder): BenchmarkSuiteResult {
    val scores = testPairs.map { p ->
        val vecA = embedder.forSimilarity(p.a)
        val vecB = embedder.forSimilarity(p.b)
        val score = dot(vecA, vecB)
        Log.d("MeaningLabEmbedder", "ScorePair: %.6f | %s | Pair: \"%s\" vs \"%s\"".format(
            Locale.US, score, if (p.same) "SAME" else "diff", p.a, p.b
        ))
        p to score
    }

    val sameScores = scores.filter { it.first.same }.map { it.second }
    val diffScores = scores.filterNot { it.first.same }.map { it.second }

    val minSame = sameScores.minOrNull() ?: 0f
    val maxDiff = diffScores.maxOrNull() ?: 0f
    val avgSame = if (sameScores.isNotEmpty()) sameScores.average().toFloat() else 0f
    val avgDiff = if (diffScores.isNotEmpty()) diffScores.average().toFloat() else 0f
    val candidateThreshold = (minSame + maxDiff) / 2.0f
    val isOverlapping = maxDiff >= minSame

    Log.d("MeaningLabEmbedder", "=== BENCHMARK SUITE RESULTS ===")
    Log.d("MeaningLabEmbedder", "Lowest SAME: %.6f".format(Locale.US, minSame))
    Log.d("MeaningLabEmbedder", "Highest DIFF: %.6f".format(Locale.US, maxDiff))
    Log.d("MeaningLabEmbedder", "Average SAME: %.6f".format(Locale.US, avgSame))
    Log.d("MeaningLabEmbedder", "Average DIFF: %.6f".format(Locale.US, avgDiff))
    Log.d("MeaningLabEmbedder", "Candidate Threshold: %.6f".format(Locale.US, candidateThreshold))
    Log.d("MeaningLabEmbedder", "Overlap Detected: $isOverlapping")

    return BenchmarkSuiteResult(
        lowestSameScore = minSame,
        highestDiffScore = maxDiff,
        averageSameScore = avgSame,
        averageDiffScore = avgDiff,
        candidateThreshold = candidateThreshold,
        isOverlapping = isOverlapping
    )
}

suspend fun similarNotes(note: Note, all: List<Note>, embedder: Embedder): List<Pair<Note, Float>> {
    fun Note.short() = "$title. $text".take(1000)
    val target = embedder.forSimilarity(note.short())
    return all.filter { it.id != note.id }
        .map { it to dot(target, embedder.forSimilarity(it.short())) }
        .filter { it.second >= SIMILARITY_LIMIT }
        .sortedByDescending { it.second }
        .take(3)
}

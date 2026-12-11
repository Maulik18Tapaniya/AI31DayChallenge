package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import android.os.Debug
import java.io.File

data class Probe(val question: String, val mustContain: List<String>)

val PROBES = listOf(
    Probe("What is the capital of Australia? One word.", listOf("canberra")),
    Probe("What is 17 times 23? Only the number.", listOf("391")),
    Probe("How many days are in a leap year? Only the number.", listOf("366")),
    Probe("Translate 'thank you' into French.", listOf("merci")),
    Probe("Is Kotlin statically typed? Answer yes or no.", listOf("yes")),
    Probe("Reply with only this JSON: {\"ok\": true}", listOf("\"ok\"", "true")),
    Probe("Which Android API runs deferrable background work that must survive a reboot? Two words or less.", listOf("workmanager")),
    Probe("Spell the word Android backwards, letters only.", listOf("diordna"))
)

const val SPEED_PROMPT = "Explain in about 120 words how an Android app should handle a slow network."

data class Bench(
    val name: String,
    val fileMb: Long,
    val loadMs: Long,
    val ramMb: Int,
    val passed: Int,
    val total: Int,
    val tokensPerSecond: Double,
    val backend: String,
    val isFailed: Boolean = false,
    val errorMessage: String? = null
)

fun pssMb(): Int = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024

suspend fun bench(
    context: Context,
    file: File,
    onProgress: (probeIndex: Int, totalProbes: Int) -> Unit = { _, _ -> }
): Bench {
    val llm = LocalLlm(context)
    val before = pssMb()
    val loadMs = try {
        llm.load(file)
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        return Bench(
            name = file.name,
            fileMb = (file.length() / 1_000_000).coerceAtLeast(1),
            loadMs = 0,
            ramMb = 0,
            passed = 0,
            total = PROBES.size,
            tokensPerSecond = 0.0,
            backend = "Failed",
            isFailed = true,
            errorMessage = e.message ?: "Out of memory or failed to load"
        )
    }
    val ramMb = (pssMb() - before).coerceAtLeast(0)
    try {
        var passed = 0
        for ((index, probe) in PROBES.withIndex()) {
            onProgress(index + 1, PROBES.size)
            llm.newChat(GREEDY)
            val answer = StringBuilder()
            llm.sendMeasured(probe.question) { answer.append(it) }
            if (probe.mustContain.all { answer.contains(it, ignoreCase = true) }) passed++
        }
        val speeds = List(3) {
            llm.newChat(GREEDY)
            llm.sendMeasured(SPEED_PROMPT) {}.tokensPerSecond
        }.sorted()
        return Bench(
            name = file.name,
            fileMb = (file.length() / 1_000_000).coerceAtLeast(1),
            loadMs = loadMs,
            ramMb = ramMb,
            passed = passed,
            total = PROBES.size,
            tokensPerSecond = speeds[1], // middle speed
            backend = llm.backend
        )
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        return Bench(
            name = file.name,
            fileMb = (file.length() / 1_000_000).coerceAtLeast(1),
            loadMs = loadMs,
            ramMb = ramMb,
            passed = 0,
            total = PROBES.size,
            tokensPerSecond = 0.0,
            backend = llm.backend,
            isFailed = true,
            errorMessage = e.message ?: "Failed during benchmark run"
        )
    } finally {
        runCatching { llm.close() }
    }
}

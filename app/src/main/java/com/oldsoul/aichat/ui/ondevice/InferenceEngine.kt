package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

enum class Where { DEVICE, CLOUD }

interface InferenceEngine {
    val name: String
    val where: Where
    suspend fun prepare()
    fun generate(prompt: String): Flow<String>
    fun close()
}

class DeviceEngine(
    context: Context,
    private val file: File
) : InferenceEngine {
    private val llm = LocalLlm(context)

    override val name: String
        get() = "Device · ${file.nameWithoutExtension} (${llm.backend})"

    override val where: Where = Where.DEVICE

    override suspend fun prepare() {
        llm.load(file)
    }

    override fun generate(prompt: String): Flow<String> {
        llm.newChat(GREEDY)
        return llm.send(prompt)
    }

    override fun close() = llm.close()
}

class CloudEngine(
    private val modelName: String = "gemini-3.5-flash-lite"
) : InferenceEngine {
    private val model = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 2048
            },
        )

    override val name: String
        get() = "Cloud · $modelName"

    override val where: Where = Where.CLOUD

    override suspend fun prepare() = Unit

    override fun generate(prompt: String): Flow<String> =
        model.generateContentStream(prompt).map { it.text.orEmpty() }

    override fun close() = Unit
}

data class Task(val name: String, val prompt: String)

data class RunResult(
    val engine: String,
    val task: String,
    val ttftMs: Long?,
    val totalMs: Long,
    val tokensPerSecond: Double?,
    val outTokens: Int,
    val error: String?,
    val thermal: Int,
)

suspend fun measure(context: Context, engine: InferenceEngine, task: Task): RunResult {
    val start = SystemClock.elapsedRealtime()
    var first = 0L
    var chars = 0
    var firstChars = 0
    val error = try {
        withTimeout(60_000) {
            engine.generate(task.prompt).collect { piece ->
                if (first == 0L) {
                    first = SystemClock.elapsedRealtime()
                    firstChars = piece.length
                }
                chars += piece.length
            }
        }
        null
    } catch (e: TimeoutCancellationException) {
        "timeout"
    } catch (e: CancellationException) {
        throw e // the harness was stopped: don't record it
    } catch (e: Exception) {
        e.javaClass.simpleName
    }
    val end = SystemClock.elapsedRealtime()
    val decodeSeconds = (end - first).coerceAtLeast(1) / 1000.0
    val thermal = context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: 0
    return RunResult(
        engine = engine.name,
        task = task.name,
        ttftMs = if (first > 0) first - start else null,
        totalMs = end - start,
        tokensPerSecond = if (first > 0) ((chars - firstChars) / 4.0) / decodeSeconds else null,
        outTokens = chars / 4,
        error = error,
        thermal = thermal,
    )
}

private val DOMAIN_SUMMARY_TEXT = """
Modern Android apps increasingly combine on-device language models with cloud APIs to deliver responsive, privacy-preserving AI features. Running a compact quantized model like Gemma 3 1B directly on the user's phone eliminates network round-trips, works in airplane mode, and keeps sensitive text on the device. However, mobile hardware has tight memory and thermal constraints: an int4 model still requires roughly 1.3 times its file size in RAM once the KV cache and runtime buffers are allocated, and sustained decoding on the CPU or GPU can warm the battery and trigger thermal throttling.

By contrast, cloud models such as Gemini Flash-Lite offer larger context windows, stronger reasoning, and zero local storage footprint, at the cost of network latency, cellular data usage, and availability only when connected. A hybrid router chooses the best backend per request based on prompt length, model readiness, and user preference. Benchmarking both engines with identical prompts, greedy sampling, and strict timeouts reveals the real trade-offs between time-to-first-token, sustained decode speed, and reliability across Wi-Fi, mobile data, and offline conditions.
""".trimIndent()

val TASKS = listOf(
    Task("short", "In one sentence, what does a ViewModel do in Android?"),
    Task("summary", "Summarise in three bullets:\n\n$DOMAIN_SUMMARY_TEXT"),
    Task(
        "json",
        "Reply with only JSON with keys name, city, date: 'Priya flies to Pune on 14 March.'"
    ),
)

data class EngineReport(
    val engine: String,
    val prepareMs: Long,
    val runs: List<RunResult>
)

suspend fun runHarness(
    context: Context,
    engines: List<InferenceEngine>,
    runs: Int = 5,
    onProgress: (String) -> Unit,
): List<EngineReport> = engines.map { engine ->
    try {
        onProgress("${engine.name} · preparing…")
        val prepareStart = SystemClock.elapsedRealtime()
        engine.prepare()
        val prepareMs = SystemClock.elapsedRealtime() - prepareStart

        val results = mutableListOf<RunResult>()
        for (task in TASKS) {
            onProgress("${engine.name} · ${task.name} · warm-up")
            measure(context, engine, task) // warm-up: thrown away
            repeat(runs) { i ->
                onProgress("${engine.name} · ${task.name} · run ${i + 1} of $runs")
                results += measure(context, engine, task)
            }
        }
        EngineReport(engine.name, prepareMs, results)
    } finally {
        engine.close()
    }
}

fun <T : Comparable<T>> List<T>.pct(p: Double): T? =
    if (isEmpty()) null else sorted()[((size - 1) * p).roundToInt()]

data class Row(
    val engine: String,
    val task: String,
    val ttftMedian: Long?,
    val ttftP90: Long?,
    val tpsMedian: Double?,
    val totalMedian: Long?,
    val errors: Int,
    val runs: Int,
)

fun EngineReport.rows(): List<Row> = runs.groupBy { it.task }.map { (task, rs) ->
    val ok = rs.filter { it.error == null }
    Row(
        engine = engine,
        task = task,
        ttftMedian = ok.mapNotNull { it.ttftMs }.pct(0.5),
        ttftP90 = ok.mapNotNull { it.ttftMs }.pct(0.9),
        tpsMedian = ok.mapNotNull { it.tokensPerSecond }.pct(0.5),
        totalMedian = ok.map { it.totalMs }.pct(0.5),
        errors = rs.size - ok.size,
        runs = rs.size,
    )
}

fun List<EngineReport>.toCsv(): String =
    "engine,task,ttft_ms,total_ms,tokens_per_s,out_tokens,error,thermal\n" +
        flatMap { it.runs }.joinToString("\n") {
            "${it.engine},${it.task},${it.ttftMs ?: ""},${it.totalMs}," +
                "${it.tokensPerSecond?.let { s -> String.format(Locale.US, "%.1f", s) } ?: ""}," +
                "${it.outTokens},${it.error ?: ""},${it.thermal}"
        }

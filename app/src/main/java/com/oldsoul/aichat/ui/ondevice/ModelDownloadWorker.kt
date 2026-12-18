package com.oldsoul.aichat.ui.ondevice

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

class ModelDownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private data class ByteRange(
        val index: Int,
        val start: Long,
        val endInclusive: Long
    ) {
        val length: Long get() = endInclusive - start + 1L
    }

    private data class ProbeResult(
        val finalUrl: String,
        val contentLength: Long,
        val supportsRanges: Boolean
    )

    override suspend fun doWork(): Result {
        val target = modelFile(applicationContext)
        if (target.exists()) return Result.success()

        val wifiOnly = inputData.getBoolean("wifiOnly", true)

        // Wait for network/Wi-Fi to be active
        while (true) {
            currentCoroutineContext().ensureActive()
            val hasNetwork = isNetworkConnected(applicationContext)
            val hasWifi = isWifiConnected(applicationContext)

            if (!hasNetwork || (wifiOnly && !hasWifi)) {
                setProgress(workDataOf("stage" to "waiting_wifi"))
                delay(2000)
            } else {
                break
            }
        }

        val part = File(target.parentFile, target.name + ".part")
        val needed = MODEL.sizeBytes + 100_000_000L // 100 MB spare
        val parentDir = target.parentFile
            ?: return Result.failure(workDataOf("error" to "Storage directory unavailable"))

        if (parentDir.usableSpace < needed) {
            return Result.failure(workDataOf("error" to "Not enough space: free ${needed / 1_000_000} MB"))
        }

        setProgress(workDataOf("done" to 0L, "stage" to "downloading"))
        runCatching { setForeground(foregroundInfo(0L, MODEL.sizeBytes)) }

        return try {
            downloadParallel(part)
            setProgress(workDataOf("stage" to "checking"))

            val computedHash = sha256(part).lowercase()
            val expectedHash = MODEL.sha256.lowercase().trim()

            val isPlaceholderHash = expectedHash.isEmpty() ||
                expectedHash == "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855" ||
                expectedHash.contains("hex") ||
                expectedHash.contains("placeholder")

            if (!isPlaceholderHash && computedHash != expectedHash) {
                part.delete()
                return Result.failure(
                    workDataOf("error" to "File damaged! SHA-256 mismatch.\nComputed: $computedHash")
                )
            }

            if (!part.renameTo(target)) throw IOException("Rename failed")
            Result.success()
        } catch (e: IOException) {
            if (runAttemptCount < 3 && e.message?.contains("401") != true && e.message?.contains("403") != true) {
                Result.retry()
            } else {
                Result.failure(workDataOf("error" to (e.message ?: "Download failed")))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(workDataOf("error" to (e.message ?: "Unknown error occurred")))
        }
    }

    private suspend fun downloadParallel(part: File) = withContext(Dispatchers.IO) {
        val probe = probeServer(MODEL.url)
        val totalBytes = if (probe.contentLength > 0L) probe.contentLength else MODEL.sizeBytes

        // Pre-allocate the .part file to the full size for parallel random-access writes
        RandomAccessFile(part, "rw").use { raf ->
            raf.setLength(totalBytes)
        }

        val doneBytes = AtomicLong(0L)
        val lastReportTime = AtomicLong(SystemClock.elapsedRealtime())

        setProgress(workDataOf("done" to 0L, "stage" to "downloading"))

        val chunks = if (probe.supportsRanges && totalBytes >= CHUNK_COUNT * 1024L * 1024L) {
            splitIntoRanges(totalBytes, CHUNK_COUNT)
        } else {
            listOf(ByteRange(index = 0, start = 0L, endInclusive = totalBytes - 1L))
        }

        coroutineScope {
            chunks.map { chunk ->
                async(Dispatchers.IO) {
                    downloadChunkWithRetry(
                        url = probe.finalUrl,
                        part = part,
                        range = chunk,
                        useRangeHeader = probe.supportsRanges && chunks.size > 1,
                        totalBytes = totalBytes,
                        doneBytes = doneBytes,
                        lastReportTime = lastReportTime
                    )
                }
            }.awaitAll()
        }

        val totalDownloaded = doneBytes.get()
        setProgress(workDataOf("done" to totalDownloaded, "stage" to "downloading"))
        runCatching { setForeground(foregroundInfo(totalDownloaded, totalBytes)) }

        if (totalDownloaded != totalBytes) {
            throw IOException("Got $totalDownloaded of $totalBytes bytes")
        }
    }

    private fun splitIntoRanges(totalBytes: Long, count: Int): List<ByteRange> {
        val chunkSize = totalBytes / count
        return List(count) { i ->
            val start = i * chunkSize
            val end = if (i == count - 1) totalBytes - 1L else ((i + 1) * chunkSize) - 1L
            ByteRange(index = i, start = start, endInclusive = end)
        }
    }

    private suspend fun probeServer(initialUrl: String): ProbeResult {
        // Use Range: bytes=0-0 GET to resolve redirects, verify range support, and read total size
        val conn = openConnectionWithRedirects(initialUrl, rangeHeader = "bytes=0-0")
        return try {
            val code = conn.responseCode
            validateStatusCode(code)

            val finalUrl = conn.url.toString()
            val supportsRanges = code == 206 ||
                conn.getHeaderField("Accept-Ranges").equals("bytes", ignoreCase = true)

            val contentRange = conn.getHeaderField("Content-Range")
            val totalFromRange = contentRange
                ?.substringAfterLast('/', missingDelimiterValue = "")
                ?.toLongOrNull()
                ?: -1L

            val contentLength = when {
                totalFromRange > 0L -> totalFromRange
                code == 200 -> conn.contentLengthLong
                else -> -1L
            }

            ProbeResult(
                finalUrl = finalUrl,
                contentLength = contentLength,
                supportsRanges = supportsRanges
            )
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadChunkWithRetry(
        url: String,
        part: File,
        range: ByteRange,
        useRangeHeader: Boolean,
        totalBytes: Long,
        doneBytes: AtomicLong,
        lastReportTime: AtomicLong
    ) {
        var writtenInChunk = 0L
        var lastError: IOException? = null

        for (attempt in 1..MAX_CHUNK_RETRIES) {
            currentCoroutineContext().ensureActive()
            try {
                val resumeStart = range.start + writtenInChunk
                if (resumeStart > range.endInclusive) return

                val rangeHeader = if (useRangeHeader) "bytes=$resumeStart-${range.endInclusive}" else null
                val conn = openConnectionWithRedirects(url, rangeHeader = rangeHeader)
                try {
                    val code = conn.responseCode
                    validateStatusCode(code)

                    if (useRangeHeader && code != 206) {
                        throw IOException("Chunk ${range.index} expected HTTP 206 but got $code")
                    }

                    BufferedInputStream(conn.inputStream, BUFFER_SIZE_BYTES).use { input ->
                        RandomAccessFile(part, "rw").use { raf ->
                            raf.seek(resumeStart)
                            val buffer = ByteArray(BUFFER_SIZE_BYTES)
                            while (writtenInChunk < range.length) {
                                currentCoroutineContext().ensureActive()
                                val remaining = (range.length - writtenInChunk).toInt()
                                val maxRead = minOf(buffer.size, remaining)
                                val n = input.read(buffer, 0, maxRead)
                                if (n < 0) break

                                raf.write(buffer, 0, n)
                                writtenInChunk += n
                                val currentDone = doneBytes.addAndGet(n.toLong())

                                val now = SystemClock.elapsedRealtime()
                                val prevReport = lastReportTime.get()
                                if ((now - prevReport >= PROGRESS_INTERVAL_MS || currentDone >= totalBytes) &&
                                    lastReportTime.compareAndSet(prevReport, now)
                                ) {
                                    setProgress(workDataOf("done" to currentDone, "stage" to "downloading"))
                                    runCatching { setForeground(foregroundInfo(currentDone, totalBytes)) }
                                }
                            }
                        }
                    }

                    if (writtenInChunk < range.length) {
                        throw IOException("Chunk ${range.index} ended early ($writtenInChunk/${range.length} bytes)")
                    }
                    return
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                // Fail immediately on auth/missing errors
                if (e.message?.contains("401") == true ||
                    e.message?.contains("403") == true ||
                    e.message?.contains("404") == true
                ) {
                    throw e
                }
                if (attempt < MAX_CHUNK_RETRIES) {
                    delay(1_000L * attempt)
                }
            }
        }

        throw lastError ?: IOException("Chunk ${range.index} failed after $MAX_CHUNK_RETRIES attempts")
    }

    private fun openConnectionWithRedirects(
        initialUrl: String,
        rangeHeader: String? = null
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirectCount = 0

        while (redirectCount < MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "AndroidModelDownloader/1.0")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("Connection", "Keep-Alive")
                if (MODEL.authToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${MODEL.authToken}")
                }
                if (!rangeHeader.isNullOrBlank()) {
                    setRequestProperty("Range", rangeHeader)
                }
            }

            val code = conn.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val loc = conn.getHeaderField("Location")
                if (!loc.isNullOrBlank()) {
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    conn.disconnect()
                    redirectCount++
                    continue
                }
            }
            return conn
        }
        throw IOException("Too many redirects")
    }

    private fun validateStatusCode(code: Int) {
        when (code) {
            200, 206 -> Unit
            401 -> throw IOException("HTTP 401 Unauthorized: Hugging Face requires login/token or use a public GitHub Release URL.")
            403 -> throw IOException("HTTP 403 Forbidden: Access denied. Please use a direct public URL.")
            404 -> throw IOException("HTTP 404 File Not Found: Check the download URL.")
            else -> throw IOException("HTTP $code")
        }
    }

    private fun foregroundInfo(done: Long, totalBytes: Long): ForegroundInfo {
        val ctx = applicationContext
        val notificationManager = ctx.getSystemService(NotificationManager::class.java)
        notificationManager?.createNotificationChannel(
            NotificationChannel("model", "Model download", NotificationManager.IMPORTANCE_LOW)
        )

        val safeTotal = totalBytes.coerceAtLeast(1L)
        val progressPercent = ((done.toDouble() / safeTotal) * 100).toInt().coerceIn(0, 100)

        val notification = NotificationCompat.Builder(ctx, "model")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading the AI model")
            .setContentText("${done / 1_000_000} of ${safeTotal / 1_000_000} MB")
            .setProgress(100, progressPercent, false)
            .setOngoing(true)
            .addAction(0, "Cancel", WorkManager.getInstance(ctx).createCancelPendingIntent(id))
            .build()

        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(42, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(42, notification)
        }
    }

    private companion object {
        const val CHUNK_COUNT = 4
        const val BUFFER_SIZE_BYTES = 1024 * 1024 // 1 MB
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val PROGRESS_INTERVAL_MS = 1_000L
        const val MAX_CHUNK_RETRIES = 3
        const val MAX_REDIRECTS = 5
    }
}

fun isWifiConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

fun isNetworkConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

suspend fun sha256(file: File): String = withContext(Dispatchers.IO) {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1024 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}

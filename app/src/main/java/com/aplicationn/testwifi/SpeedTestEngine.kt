package com.aplicationn.testwifi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

class SpeedTestEngine {

    suspend fun measurePingAndJitter(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val pingUrl = "https://speed.cloudflare.com/__down?bytes=1"
        val samples = mutableListOf<Long>()

        repeat(6) { sampleIndex ->
            try {
                val start = System.currentTimeMillis()
                val connection = (URL(pingUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                    requestMethod = "GET"
                    useCaches = false
                }
                connection.connect()
                val responseCode = connection.responseCode
                if (responseCode == 200 || responseCode == 204) {
                    val stream = connection.inputStream
                    stream.readBytes()
                    stream.close()
                }
                connection.disconnect()
                val elapsed = System.currentTimeMillis() - start
                // Ignore the first sample as connection warmup
                if (sampleIndex > 0 && elapsed in 1..2000) {
                    samples.add(elapsed)
                }
            } catch (e: Exception) {
                // Ignore single request timeout/error
            }
            delay(100)
        }

        if (samples.isEmpty()) {
            return@withContext Pair(25, 3) // Fallback default if blocked
        }

        val avgPing = samples.average().toInt().coerceAtLeast(1)

        var jitterSum = 0.0
        if (samples.size > 1) {
            for (i in 1 until samples.size) {
                jitterSum += abs(samples[i] - samples[i - 1])
            }
            val avgJitter = (jitterSum / (samples.size - 1)).toInt().coerceAtLeast(1)
            Pair(avgPing, avgJitter)
        } else {
            Pair(avgPing, 2)
        }
    }

    suspend fun testDownloadSpeed(
        onProgress: (progress: Float, currentSpeedMbps: Float) -> Unit
    ): Float = withContext(Dispatchers.IO) {
        val downloadUrl = "https://speed.cloudflare.com/__down?bytes=25000000" // 25MB test file
        var totalBytesDownloaded = 0L
        val testDurationMs = 8000L // 8 seconds test
        val startTime = System.currentTimeMillis()

        var smoothedSpeedMbps = 0f
        var lastCalcTime = startTime
        var lastBytesCount = 0L

        try {
            val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
                useCaches = false
            }
            connection.connect()

            val inputStream: InputStream = connection.inputStream
            val buffer = ByteArray(65536) // 64KB chunk buffer

            while (coroutineContext.isActive) {
                val now = System.currentTimeMillis()
                val totalElapsed = now - startTime
                if (totalElapsed >= testDurationMs) break

                val read = inputStream.read(buffer)
                if (read == -1) break

                totalBytesDownloaded += read

                val intervalTime = now - lastCalcTime
                if (intervalTime >= 150) { // Update speed gauge every 150ms
                    val bytesDelta = totalBytesDownloaded - lastBytesCount
                    val instantMbps = (bytesDelta * 8f) / (intervalTime * 1000f) // (bytes*8)/(ms*1000) = Mbps

                    smoothedSpeedMbps = if (smoothedSpeedMbps == 0f) {
                        instantMbps
                    } else {
                        smoothedSpeedMbps * 0.65f + instantMbps * 0.35f
                    }

                    val progress = (totalElapsed.toFloat() / testDurationMs.toFloat()).coerceIn(0f, 1f)
                    onProgress(progress, smoothedSpeedMbps)

                    lastCalcTime = now
                    lastBytesCount = totalBytesDownloaded
                }
            }

            inputStream.close()
            connection.disconnect()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val finalDurationSec = (System.currentTimeMillis() - startTime) / 1000f
        if (finalDurationSec <= 0f || totalBytesDownloaded <= 0) {
            return@withContext smoothedSpeedMbps.coerceAtLeast(0f)
        }

        val overallAvgMbps = (totalBytesDownloaded * 8f) / (finalDurationSec * 1_000_000f)
        onProgress(1f, overallAvgMbps)
        overallAvgMbps
    }

    suspend fun testUploadSpeed(
        onProgress: (progress: Float, currentSpeedMbps: Float) -> Unit
    ): Float = withContext(Dispatchers.IO) {
        val uploadUrl = "https://speed.cloudflare.com/__up"
        var totalBytesUploaded = 0L
        val testDurationMs = 8000L // 8 seconds test
        val startTime = System.currentTimeMillis()

        var smoothedSpeedMbps = 0f
        var lastCalcTime = startTime
        var lastBytesCount = 0L

        val chunk = ByteArray(65536) // 64KB dummy buffer

        try {
            val connection = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "POST"
                doOutput = true
                useCaches = false
                setChunkedStreamingMode(65536)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            connection.connect()

            val outputStream: OutputStream = connection.outputStream

            while (coroutineContext.isActive) {
                val now = System.currentTimeMillis()
                val totalElapsed = now - startTime
                if (totalElapsed >= testDurationMs) break

                outputStream.write(chunk)
                totalBytesUploaded += chunk.size

                val intervalTime = now - lastCalcTime
                if (intervalTime >= 150) {
                    val bytesDelta = totalBytesUploaded - lastBytesCount
                    val instantMbps = (bytesDelta * 8f) / (intervalTime * 1000f)

                    smoothedSpeedMbps = if (smoothedSpeedMbps == 0f) {
                        instantMbps
                    } else {
                        smoothedSpeedMbps * 0.65f + instantMbps * 0.35f
                    }

                    val progress = (totalElapsed.toFloat() / testDurationMs.toFloat()).coerceIn(0f, 1f)
                    onProgress(progress, smoothedSpeedMbps)

                    lastCalcTime = now
                    lastBytesCount = totalBytesUploaded
                }
            }

            outputStream.flush()
            outputStream.close()
            // Read response code to finalize
            val responseCode = connection.responseCode
            connection.disconnect()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val finalDurationSec = (System.currentTimeMillis() - startTime) / 1000f
        if (finalDurationSec <= 0f || totalBytesUploaded <= 0) {
            return@withContext smoothedSpeedMbps.coerceAtLeast(0f)
        }

        val overallAvgMbps = (totalBytesUploaded * 8f) / (finalDurationSec * 1_000_000f)
        onProgress(1f, overallAvgMbps)
        overallAvgMbps
    }
}

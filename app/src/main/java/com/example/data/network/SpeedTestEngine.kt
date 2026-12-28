package com.example.data.network

import com.example.data.model.SpeedTestProgress
import com.example.data.model.TestPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

class SpeedTestEngine(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val serverLabel = "Cloudflare Global Edge"

    fun runSpeedTest(): Flow<SpeedTestProgress> = channelFlow {
        val activeCalls = java.util.concurrent.CopyOnWriteArrayList<Call>()
        val isAborted = AtomicBoolean(false)

        fun emitState(state: SpeedTestProgress) {
            trySend(state)
        }

        val liveSamples = mutableListOf<Double>()

        try {
            withContext(ioDispatcher) {
                // Phase 1: Ping, Jitter & Packet Loss
                emitState(
                    SpeedTestProgress(
                        phase = TestPhase.PING,
                        progressFraction = 0.04f,
                        serverLabel = serverLabel,
                    )
                )

                val pingAttempts = 8
                val rttsMs = mutableListOf<Double>()
                var failedPings = 0

                for (i in 0 until pingAttempts) {
                    if (!isActive || isAborted.get()) throw CancellationException()
                    val url = if (i % 2 == 0) {
                        "https://speed.cloudflare.com/__down?bytes=0&cb=${System.nanoTime()}"
                    } else {
                        "https://connectivitycheck.gstatic.com/generate_204?cb=${System.nanoTime()}"
                    }
                    val req = Request.Builder()
                        .url(url)
                        .header("Cache-Control", "no-cache")
                        .build()
                    val call = client.newCall(req)
                    activeCalls.add(call)
                    val startNs = System.nanoTime()
                    try {
                        call.execute().use { response ->
                            response.body?.close()
                            if (response.isSuccessful || response.code == 204) {
                                val rttMs = (System.nanoTime() - startNs) / 1_000_000.0
                                rttsMs.add(rttMs)
                            } else {
                                failedPings++
                            }
                        }
                    } catch (e: IOException) {
                        if (!isActive) throw CancellationException()
                        failedPings++
                    } finally {
                        activeCalls.remove(call)
                    }

                    val avgPing = if (rttsMs.isNotEmpty()) rttsMs.minOrNull() ?: 0.0 else 0.0
                    val jitter = computeJitter(rttsMs)
                    val loss = (failedPings.toDouble() / (i + 1)) * 100.0

                    emitState(
                        SpeedTestProgress(
                            phase = TestPhase.PING,
                            progressFraction = 0.04f + 0.14f * ((i + 1).toFloat() / pingAttempts),
                            pingMs = avgPing,
                            jitterMs = jitter,
                            packetLossPercent = loss,
                            serverLabel = serverLabel,
                        )
                    )
                    delay(70)
                }

                if (rttsMs.isEmpty()) {
                    emitState(
                        SpeedTestProgress(
                            phase = TestPhase.ERROR,
                            errorMessage = "Unable to reach speed test server. Check your internet connection.",
                            serverLabel = serverLabel,
                        )
                    )
                    return@withContext
                }

                // Ignore the very first cold DNS/TLS handshake sample when we have >= 3 samples
                val warmRtts = if (rttsMs.size >= 3) rttsMs.drop(1) else rttsMs
                val finalPing = warmRtts.sorted().let { sorted ->
                    sorted[(sorted.size * 0.25).toInt().coerceIn(0, sorted.lastIndex)]
                }
                val finalJitter = computeJitter(warmRtts)
                val finalLoss = (failedPings.toDouble() / pingAttempts) * 100.0

                // Phase 2: Download Test (multi-stream HTTP GET)
                liveSamples.clear()
                val downloadBytes = AtomicLong(0L)
                val dlStartNs = System.nanoTime()
                val dlDurationMs = 7_500L
                val dlDone = AtomicBoolean(false)
                val dlStreams = 3
                val chunkBytes = 10_000_000L

                val dlJob = launch {
                    coroutineScope {
                        repeat(dlStreams) { streamIdx ->
                            launch {
                                val buffer = ByteArray(32 * 1024)
                                var iter = 0
                                while (isActive && !dlDone.get() && !isAborted.get()) {
                                    val req = Request.Builder()
                                        .url("https://speed.cloudflare.com/__down?bytes=$chunkBytes&s=$streamIdx&i=${iter++}&t=${System.nanoTime()}")
                                        .header("Cache-Control", "no-cache")
                                        .build()
                                    val call = client.newCall(req)
                                    activeCalls.add(call)
                                    try {
                                        call.execute().use { resp ->
                                            if (!resp.isSuccessful) {
                                                delay(150)
                                                return@use
                                            }
                                            val source = resp.body?.source() ?: return@use
                                            while (isActive && !dlDone.get()) {
                                                val read = source.read(buffer)
                                                if (read == -1) break
                                                downloadBytes.addAndGet(read.toLong())
                                            }
                                        }
                                    } catch (_: IOException) {
                                        if (dlDone.get() || !isActive) break
                                        delay(100)
                                    } finally {
                                        activeCalls.remove(call)
                                    }
                                }
                            }
                        }
                    }
                }

                var smoothedDlMbps = 0.0
                var prevBytes = 0L
                var prevTimeNs = dlStartNs
                var sustainedDlSamples = mutableListOf<Double>()

                while (isActive) {
                    delay(120)
                    val nowNs = System.nanoTime()
                    val elapsedMs = (nowNs - dlStartNs) / 1_000_000L
                    val totalBytes = downloadBytes.get()
                    val dtSec = ((nowNs - prevTimeNs) / 1_000_000_000.0).coerceAtLeast(0.01)
                    val instantMbps = ((totalBytes - prevBytes) * 8.0) / (dtSec * 1_000_000.0)
                    prevBytes = totalBytes
                    prevTimeNs = nowNs

                    smoothedDlMbps = if (smoothedDlMbps == 0.0) instantMbps
                    else smoothedDlMbps * 0.62 + instantMbps * 0.38

                    if (elapsedMs > 900 && instantMbps > 0.05) {
                        sustainedDlSamples.add(instantMbps)
                    }
                    liveSamples.add(smoothedDlMbps.coerceAtLeast(0.0))
                    if (liveSamples.size > 40) liveSamples.removeAt(0)

                    val fraction = (elapsedMs.toFloat() / dlDurationMs).coerceIn(0f, 1f)
                    val overallDl = ((totalBytes * 8.0) / ((elapsedMs / 1000.0).coerceAtLeast(0.1) * 1_000_000.0))

                    emitState(
                        SpeedTestProgress(
                            phase = TestPhase.DOWNLOAD,
                            progressFraction = 0.18f + 0.41f * fraction,
                            currentGaugeMbps = smoothedDlMbps.coerceAtLeast(0.0),
                            downloadMbps = overallDl,
                            pingMs = finalPing,
                            jitterMs = finalJitter,
                            packetLossPercent = finalLoss,
                            bytesTransferred = totalBytes,
                            serverLabel = serverLabel,
                            liveSamplesMbps = liveSamples.toList(),
                        )
                    )

                    if (elapsedMs >= dlDurationMs) break
                }

                dlDone.set(true)
                activeCalls.forEach { it.cancel() }
                dlJob.cancel()

                val totalDlElapsedSec = ((System.nanoTime() - dlStartNs) / 1_000_000_000.0).coerceAtLeast(0.1)
                val finalDlMbps = if (sustainedDlSamples.size >= 4) {
                    val trimmed = sustainedDlSamples.sorted()
                    // Use upper-middle trimmed mean to accurately reflect steady line throughput after slow-start
                    val low = (trimmed.size * 0.2).toInt()
                    val high = (trimmed.size * 0.9).toInt().coerceAtLeast(low + 1)
                    trimmed.subList(low, high).average()
                } else {
                    (downloadBytes.get() * 8.0) / (totalDlElapsedSec * 1_000_000.0)
                }

                if (downloadBytes.get() == 0L) {
                    emitState(
                        SpeedTestProgress(
                            phase = TestPhase.ERROR,
                            pingMs = finalPing,
                            jitterMs = finalJitter,
                            packetLossPercent = finalLoss,
                            errorMessage = "Download test returned no data. Verify internet connectivity.",
                            serverLabel = serverLabel,
                        )
                    )
                    return@withContext
                }

                // Brief pause to settle gauge before upload
                emitState(
                    SpeedTestProgress(
                        phase = TestPhase.UPLOAD,
                        progressFraction = 0.60f,
                        currentGaugeMbps = 0.0,
                        downloadMbps = finalDlMbps,
                        pingMs = finalPing,
                        jitterMs = finalJitter,
                        packetLossPercent = finalLoss,
                        bytesTransferred = downloadBytes.get(),
                        serverLabel = serverLabel,
                    )
                )
                delay(250)

                // Phase 3: Upload Test (multi-stream HTTP POST)
                liveSamples.clear()
                val uploadBytes = AtomicLong(0L)
                val ulStartNs = System.nanoTime()
                val ulDurationMs = 6_500L
                val ulDone = AtomicBoolean(false)
                val ulStreams = 2
                val payloadChunk = ByteArray(16 * 1024) { idx -> ((idx * 31) and 0xFF).toByte() }
                val uploadPayloadSize = 4L * 1024L * 1024L
                val octetMediaType = "application/octet-stream".toMediaType()

                val ulJob = launch {
                    coroutineScope {
                        repeat(ulStreams) {
                            launch {
                                while (isActive && !ulDone.get() && !isAborted.get()) {
                                    val body = object : RequestBody() {
                                        override fun contentType() = octetMediaType
                                        override fun contentLength() = uploadPayloadSize
                                        override fun writeTo(sink: BufferedSink) {
                                            var written = 0L
                                            while (written < uploadPayloadSize && isActive && !ulDone.get()) {
                                                val toWrite = minOf(payloadChunk.size.toLong(), uploadPayloadSize - written).toInt()
                                                sink.write(payloadChunk, 0, toWrite)
                                                written += toWrite
                                                uploadBytes.addAndGet(toWrite.toLong())
                                            }
                                        }
                                    }
                                    val req = Request.Builder()
                                        .url("https://speed.cloudflare.com/__up?t=${System.nanoTime()}")
                                        .post(body)
                                        .build()
                                    val call = client.newCall(req)
                                    activeCalls.add(call)
                                    try {
                                        call.execute().use { resp -> resp.body?.close() }
                                    } catch (_: IOException) {
                                        if (ulDone.get() || !isActive) break
                                        delay(120)
                                    } finally {
                                        activeCalls.remove(call)
                                    }
                                }
                            }
                        }
                    }
                }

                var smoothedUlMbps = 0.0
                var prevUlBytes = 0L
                var prevUlTimeNs = ulStartNs
                val sustainedUlSamples = mutableListOf<Double>()

                while (isActive) {
                    delay(120)
                    val nowNs = System.nanoTime()
                    val elapsedMs = (nowNs - ulStartNs) / 1_000_000L
                    val totalBytes = uploadBytes.get()
                    val dtSec = ((nowNs - prevUlTimeNs) / 1_000_000_000.0).coerceAtLeast(0.01)
                    val instantMbps = ((totalBytes - prevUlBytes) * 8.0) / (dtSec * 1_000_000.0)
                    prevUlBytes = totalBytes
                    prevUlTimeNs = nowNs

                    smoothedUlMbps = if (smoothedUlMbps == 0.0) instantMbps
                    else smoothedUlMbps * 0.62 + instantMbps * 0.38

                    if (elapsedMs > 900 && instantMbps > 0.05) {
                        sustainedUlSamples.add(instantMbps)
                    }
                    liveSamples.add(smoothedUlMbps.coerceAtLeast(0.0))
                    if (liveSamples.size > 40) liveSamples.removeAt(0)

                    val fraction = (elapsedMs.toFloat() / ulDurationMs).coerceIn(0f, 1f)
                    val overallUl = ((totalBytes * 8.0) / ((elapsedMs / 1000.0).coerceAtLeast(0.1) * 1_000_000.0))

                    emitState(
                        SpeedTestProgress(
                            phase = TestPhase.UPLOAD,
                            progressFraction = 0.60f + 0.40f * fraction,
                            currentGaugeMbps = smoothedUlMbps.coerceAtLeast(0.0),
                            downloadMbps = finalDlMbps,
                            uploadMbps = overallUl,
                            pingMs = finalPing,
                            jitterMs = finalJitter,
                            packetLossPercent = finalLoss,
                            bytesTransferred = downloadBytes.get() + totalBytes,
                            serverLabel = serverLabel,
                            liveSamplesMbps = liveSamples.toList(),
                        )
                    )

                    if (elapsedMs >= ulDurationMs) break
                }

                ulDone.set(true)
                activeCalls.forEach { it.cancel() }
                ulJob.cancel()

                val totalUlElapsedSec = ((System.nanoTime() - ulStartNs) / 1_000_000_000.0).coerceAtLeast(0.1)
                val finalUlMbps = if (sustainedUlSamples.size >= 4) {
                    val trimmed = sustainedUlSamples.sorted()
                    val low = (trimmed.size * 0.2).toInt()
                    val high = (trimmed.size * 0.9).toInt().coerceAtLeast(low + 1)
                    trimmed.subList(low, high).average()
                } else {
                    (uploadBytes.get() * 8.0) / (totalUlElapsedSec * 1_000_000.0)
                }

                emitState(
                    SpeedTestProgress(
                        phase = TestPhase.COMPLETE,
                        progressFraction = 1f,
                        currentGaugeMbps = finalDlMbps,
                        downloadMbps = finalDlMbps,
                        uploadMbps = finalUlMbps,
                        pingMs = finalPing,
                        jitterMs = finalJitter,
                        packetLossPercent = finalLoss,
                        bytesTransferred = downloadBytes.get() + uploadBytes.get(),
                        serverLabel = serverLabel,
                        liveSamplesMbps = liveSamples.toList(),
                    )
                )
            }
        } catch (ce: CancellationException) {
            isAborted.set(true)
            activeCalls.forEach { it.cancel() }
            emitState(SpeedTestProgress(phase = TestPhase.CANCELLED, serverLabel = serverLabel))
            throw ce
        } catch (e: Exception) {
            isAborted.set(true)
            activeCalls.forEach { it.cancel() }
            emitState(
                SpeedTestProgress(
                    phase = TestPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Network error during speed test.",
                    serverLabel = serverLabel,
                )
            )
        }
    }

    private fun computeJitter(rtts: List<Double>): Double {
        if (rtts.size < 2) return 0.0
        var sumDiff = 0.0
        for (i in 1 until rtts.size) {
            sumDiff += abs(rtts[i] - rtts[i - 1])
        }
        return sumDiff / (rtts.size - 1)
    }
}

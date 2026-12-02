/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.util

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.sqrt
import com.hanan_bhatti.cobalt.util.SafeLogger as Log

object AudioWaveformExtractor {
    private const val TAG = "AudioWaveformExtractor"
    const val DEFAULT_BAR_COUNT = 80
    private val memoryCache = LruCache<String, FloatArray>(60)

    suspend fun getWaveform(
        context: Context,
        audioUri: String,
        targetBars: Int = DEFAULT_BAR_COUNT
    ): FloatArray = withContext(Dispatchers.IO) {
        if (audioUri.isBlank()) {
            return@withContext FloatArray(targetBars) { 0.15f }
        }

        memoryCache.get(audioUri)?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached
        }

        val extracted = extractAmplitudes(context, audioUri, targetBars)
        if (extracted != null && extracted.isNotEmpty()) {
            memoryCache.put(audioUri, extracted)
            return@withContext extracted
        }

        // Deterministic fallback if audio file cannot be decoded or is corrupt
        val fallback = generateDeterministicFallback(audioUri, targetBars)
        memoryCache.put(audioUri, fallback)
        fallback
    }

    /**
     * Cache amplitudes recorded directly by the microphone recorder so the player
     * immediately has the real waveform without needing to decode the file first.
     */
    fun cacheRecordedAmplitudes(
        key: String,
        amplitudes: List<Float>,
        targetBars: Int = DEFAULT_BAR_COUNT
    ) {
        if (amplitudes.isEmpty() || key.isBlank()) return
        val result = FloatArray(targetBars)
        val total = amplitudes.size
        for (bar in 0 until targetBars) {
            val startIdx = (bar * total) / targetBars
            val endIdx = maxOf(startIdx + 1, ((bar + 1) * total) / targetBars)
            var maxVal = 0f
            for (i in startIdx until minOf(endIdx, total)) {
                val v = amplitudes[i]
                if (v > maxVal) maxVal = v
            }
            result[bar] = maxVal.coerceIn(0.12f, 0.95f)
        }
        memoryCache.put(key, result)
    }

    private fun extractAmplitudes(
        context: Context,
        audioUri: String,
        targetBars: Int
    ): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var pfd: ParcelFileDescriptor? = null

        try {
            if (audioUri.startsWith("content://")) {
                pfd = try {
                    context.contentResolver.openFileDescriptor(Uri.parse(audioUri), "r")
                } catch (e: Exception) {
                    null
                }
                if (pfd != null) {
                    extractor.setDataSource(pfd.fileDescriptor)
                } else {
                    extractor.setDataSource(context, Uri.parse(audioUri), null)
                }
            } else if (audioUri.startsWith("file://")) {
                val cleanPath = Uri.parse(audioUri).path ?: audioUri.removePrefix("file://")
                extractor.setDataSource(cleanPath)
            } else {
                val localFile = File(audioUri)
                if (localFile.exists()) {
                    extractor.setDataSource(localFile.absolutePath)
                } else {
                    extractor.setDataSource(audioUri)
                }
            }

            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }

            if (audioTrackIndex < 0 || format == null) {
                Log.w(TAG, "No audio track found in $audioUri")
                return null
            }

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(audioTrackIndex)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val rawAmplitudes = mutableListOf<Float>()
            val bufferInfo = MediaCodec.BufferInfo()
            var isInputEOS = false
            var isOutputEOS = false
            val timeoutUs = 5000L
            var buffersRead = 0
            val maxBuffers = 4000 // Guard against runaway files

            while (!isOutputEOS && buffersRead < maxBuffers) {
                if (!isInputEOS) {
                    val inputIndex = codec.dequeueInputBuffer(timeoutUs)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                isInputEOS = true
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                var outputIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                while (outputIndex >= 0) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        isOutputEOS = true
                    }

                    val outputBuffer = codec.getOutputBuffer(outputIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

                        val shortBuffer = outputBuffer.asShortBuffer()
                        val remaining = shortBuffer.remaining()
                        if (remaining > 0) {
                            var sumSquares = 0.0
                            var count = 0
                            val step = max(1, remaining / 64)
                            var idx = 0
                            while (idx < remaining) {
                                val sample = shortBuffer.get(idx).toDouble()
                                sumSquares += sample * sample
                                count++
                                idx += step
                            }
                            if (count > 0) {
                                val rms = sqrt(sumSquares / count).toFloat()
                                rawAmplitudes.add(rms)
                                buffersRead++
                            }
                        }
                    }

                    codec.releaseOutputBuffer(outputIndex, false)
                    if (isOutputEOS) break
                    outputIndex = codec.dequeueOutputBuffer(bufferInfo, 0)
                }
            }

            if (rawAmplitudes.isEmpty()) {
                return null
            }

            return resampleRawAmplitudes(rawAmplitudes, targetBars)
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding audio for waveform: ${e.message}", e)
            return null
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
            try { pfd?.close() } catch (_: Exception) {}
        }
    }

    private fun resampleRawAmplitudes(raw: List<Float>, targetBars: Int): FloatArray {
        val result = FloatArray(targetBars)
        val total = raw.size
        var globalMax = 0f
        for (v in raw) {
            if (v > globalMax) globalMax = v
        }
        if (globalMax <= 50f) {
            return FloatArray(targetBars) { 0.12f }
        }

        for (bar in 0 until targetBars) {
            val startIdx = (bar * total) / targetBars
            val endIdx = maxOf(startIdx + 1, ((bar + 1) * total) / targetBars)
            var peak = 0f
            for (i in startIdx until minOf(endIdx, total)) {
                val v = raw[i]
                if (v > peak) peak = v
            }
            val norm = (peak / globalMax).coerceIn(0f, 1f)
            val curved = Math.pow(norm.toDouble(), 0.65).toFloat()
            result[bar] = (0.12f + curved * 0.83f).coerceIn(0.12f, 0.95f)
        }
        return result
    }

    private fun generateDeterministicFallback(seedString: String, targetBars: Int): FloatArray {
        val hash = seedString.hashCode()
        val rnd = java.util.Random(hash.toLong())
        val result = FloatArray(targetBars)
        var prev = 0.35f
        for (i in 0 until targetBars) {
            val next = (prev + (rnd.nextFloat() - 0.5f) * 0.35f).coerceIn(0.15f, 0.75f)
            result[i] = next
            prev = next
        }
        return result
    }
}

package com.example.util

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

private const val TAG = "AudioExtractor"
private const val MAX_INLINE_AUDIO_BYTES = 11 * 1024 * 1024 // Stay comfortably under 20MB inline limit after base64
private const val TARGET_SAMPLE_RATE = 16_000
private const val DEFAULT_BUFFER_SIZE = 256 * 1024
const val DEFAULT_SCAN_WINDOW_SEC = 120.0 // 2 minutes per fast AI pass

data class ExtractedAudio(
    val bytes: ByteArray,
    val mimeType: String,
    val windowStartSec: Double,
    val windowEndSec: Double,
    val totalDurationSec: Double,
    val hasMoreAudio: Boolean
)

/**
 * Extracts spoken audio directly from a local video Uri using Android's native
 * MediaExtractor / MediaMuxer (fast zero-reencode path for AAC/Opus/Vorbis) with
 * a universal MediaCodec -> 16kHz mono WAV fallback for any other audio codec.
 */
object AudioExtractor {

    suspend fun extractAudioChunk(
        context: Context,
        uriString: String,
        startSec: Double = 0.0,
        maxWindowSec: Double = DEFAULT_SCAN_WINDOW_SEC
    ): Result<ExtractedAudio> = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Video belum dipilih dari perangkat."))
        }

        val uri = try {
            Uri.parse(uriString)
        } catch (e: Exception) {
            return@withContext Result.failure(IllegalArgumentException("Alamat file video tidak valid."))
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }

            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext Result.failure(
                    IllegalStateException("Video ini tidak memiliki trek suara (audio) yang dapat dideteksi.")
                )
            }

            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            val totalDurationSec = (durationUs / 1_000_000.0).coerceAtLeast(0.0)
            val safeStartSec = startSec.coerceAtLeast(0.0)
            val safeEndSec = if (totalDurationSec > 0.0) {
                min(totalDurationSec, safeStartSec + maxWindowSec)
            } else {
                safeStartSec + maxWindowSec
            }

            if (totalDurationSec > 0.0 && safeStartSec >= totalDurationSec) {
                return@withContext Result.failure(
                    IllegalStateException("Posisi waktu sudah berada di akhir video.")
                )
            }

            extractor.selectTrack(audioTrackIndex)
            val startUs = (safeStartSec * 1_000_000.0).toLong()
            val endUs = (safeEndSec * 1_000_000.0).toLong()

            // Fast path 1: AAC -> M4A (audio/mp4) zero-reencode stream copy
            if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                val fastResult = runCatching {
                    streamCopyAudio(
                        context = context,
                        extractor = extractor,
                        audioFormat = audioFormat,
                        outputFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                        extension = "m4a",
                        mimeType = "audio/mp4",
                        startUs = startUs,
                        endUs = endUs,
                        totalDurationSec = totalDurationSec
                    )
                }.getOrNull()
                if (fastResult != null && fastResult.bytes.size > 128) {
                    return@withContext Result.success(fastResult)
                }
                // Re-seek cleanly for fallback
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            // Fast path 2: Opus / Vorbis -> WebM (audio/webm) zero-reencode stream copy
            if (mime == MediaFormat.MIMETYPE_AUDIO_OPUS || mime == MediaFormat.MIMETYPE_AUDIO_VORBIS) {
                val webmResult = runCatching {
                    streamCopyAudio(
                        context = context,
                        extractor = extractor,
                        audioFormat = audioFormat,
                        outputFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM,
                        extension = "webm",
                        mimeType = "audio/webm",
                        startUs = startUs,
                        endUs = endUs,
                        totalDurationSec = totalDurationSec
                    )
                }.getOrNull()
                if (webmResult != null && webmResult.bytes.size > 128) {
                    return@withContext Result.success(webmResult)
                }
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            // Universal fallback path 3: Decode via MediaCodec -> 16kHz mono 16-bit WAV
            currentCoroutineContext().ensureActive()
            val wavResult = decodeToMonoWav(
                extractor = extractor,
                inputFormat = audioFormat,
                mime = mime,
                startUs = startUs,
                endUs = endUs,
                totalDurationSec = totalDurationSec
            )
            Result.success(wavResult)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed extracting audio from video", e)
            Result.failure(e)
        } finally {
            runCatching { extractor.release() }
        }
    }

    private suspend fun streamCopyAudio(
        context: Context,
        extractor: MediaExtractor,
        audioFormat: MediaFormat,
        outputFormat: Int,
        extension: String,
        mimeType: String,
        startUs: Long,
        endUs: Long,
        totalDurationSec: Double
    ): ExtractedAudio {
        val tempFile = File.createTempFile("capcus_audio_", ".$extension", context.cacheDir)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var lastWrittenTimeUs = startUs
        var totalBytes = 0L

        try {
            muxer = MediaMuxer(tempFile.absolutePath, outputFormat)
            val muxerTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val maxInputSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(DEFAULT_BUFFER_SIZE)
            } else {
                DEFAULT_BUFFER_SIZE
            }
            val buffer = ByteBuffer.allocate(maxInputSize)
            val bufferInfo = MediaCodec.BufferInfo()

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            } else {
                extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            var baseTimeUs = -1L
            while (true) {
                currentCoroutineContext().ensureActive()
                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < startUs) {
                    extractor.advance()
                    continue
                }
                if (endUs > startUs && sampleTimeUs > endUs) break
                if (totalBytes + sampleSize > MAX_INLINE_AUDIO_BYTES) break

                if (baseTimeUs < 0L) baseTimeUs = sampleTimeUs
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = (sampleTimeUs - baseTimeUs).coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags

                muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                totalBytes += sampleSize
                lastWrittenTimeUs = sampleTimeUs

                if (!extractor.advance()) break
            }

            if (muxerStarted) {
                muxer.stop()
                muxerStarted = false
            }

            val bytes = tempFile.readBytes()
            val windowStartSec = startUs / 1_000_000.0
            val actualEndSec = (lastWrittenTimeUs / 1_000_000.0).coerceAtLeast(windowStartSec + 0.5)
            val hasMore = totalDurationSec > 0.0 && actualEndSec + 1.5 < totalDurationSec

            return ExtractedAudio(
                bytes = bytes,
                mimeType = mimeType,
                windowStartSec = windowStartSec,
                windowEndSec = actualEndSec,
                totalDurationSec = totalDurationSec,
                hasMoreAudio = hasMore
            )
        } finally {
            runCatching {
                if (muxerStarted) muxer?.stop()
            }
            runCatching { muxer?.release() }
            runCatching { tempFile.delete() }
        }
    }

    private suspend fun decodeToMonoWav(
        extractor: MediaExtractor,
        inputFormat: MediaFormat,
        mime: String,
        startUs: Long,
        endUs: Long,
        totalDurationSec: Double
    ): ExtractedAudio {
        val srcSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
        } else {
            44_100
        }
        val srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
        } else {
            1
        }

        val codec = MediaCodec.createDecoderByType(mime)
        val pcmOut = ByteArrayOutputStream()
        var actualEndUs = startUs
        var outSampleRate = srcSampleRate
        var outChannels = srcChannels

        try {
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var resamplePhase = 0.0
            val maxPcmBytes = MAX_INLINE_AUDIO_BYTES - 44

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || (endUs > startUs && sampleTimeUs > endUs)) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = codec.outputFormat
                        if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            outSampleRate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            outChannels = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && info.presentationTimeUs >= startUs) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val frameCount = totalShorts / outChannels
                            val step = outSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()

                            var f = resamplePhase
                            while (f < frameCount) {
                                val frameIdx = f.toInt()
                                var mixed = 0
                                val base = frameIdx * outChannels
                                for (c in 0 until outChannels) {
                                    mixed += shortBuf.get(base + c).toInt()
                                }
                                val monoSample = (mixed / outChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                pcmOut.write(monoSample and 0xFF)
                                pcmOut.write((monoSample shr 8) and 0xFF)
                                if (pcmOut.size() >= maxPcmBytes) break
                                f += step
                            }
                            resamplePhase = (f - frameCount).coerceAtLeast(0.0)
                            actualEndUs = info.presentationTimeUs
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 || pcmOut.size() >= maxPcmBytes) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
        }

        val pcmData = pcmOut.toByteArray()
        if (pcmData.isEmpty()) {
            throw IllegalStateException("Tidak ada suara yang berhasil diekstrak dari rentang video ini.")
        }

        val wavBytes = wrapPcmAsWav(pcmData, TARGET_SAMPLE_RATE, 1, 16)
        val windowStartSec = startUs / 1_000_000.0
        val actualEndSec = (actualEndUs / 1_000_000.0).coerceAtLeast(windowStartSec + 0.5)
        val hasMore = totalDurationSec > 0.0 && actualEndSec + 1.5 < totalDurationSec

        return ExtractedAudio(
            bytes = wavBytes,
            mimeType = "audio/wav",
            windowStartSec = windowStartSec,
            windowEndSec = actualEndSec,
            totalDurationSec = totalDurationSec,
            hasMoreAudio = hasMore
        )
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(chunkSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM subchunk size
        header.putShort(1.toShort()) // AudioFormat = PCM
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)

        return ByteArray(44 + dataSize).also { out ->
            System.arraycopy(header.array(), 0, out, 0, 44)
            System.arraycopy(pcmData, 0, out, 44, dataSize)
        }
    }
}

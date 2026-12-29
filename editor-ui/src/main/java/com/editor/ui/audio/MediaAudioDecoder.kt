package com.editor.ui.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Decodes real MP3 / AAC / M4A / WAV / OGG / MP4-audio URIs to 48kHz stereo PCM16
 * using native Android [MediaExtractor] + [MediaCodec], with bounded caching and
 * automatic waveform extraction. Falls back cleanly to null (triggering [AudioSynthesizer])
 * when a URI is mock or cannot be decoded.
 */
class MediaAudioDecoder(private val context: Context) {

    data class DecodedAudio(
        val interleavedStereo48k: ShortArray,
        val sampleRateHz: Int = AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ,
        val durationMs: Long
    )

    private val cache = ConcurrentHashMap<String, DecodedAudio>()
    private val failedUris = ConcurrentHashMap.newKeySet<String>()

    fun getOrDecode(uriString: String, maxDurationSec: Int = 90): DecodedAudio? {
        if (!uriString.startsWith("content://") &&
            !uriString.startsWith("file://") &&
            !uriString.startsWith("android.resource://")
        ) {
            return null
        }
        cache[uriString]?.let { return it }
        if (uriString in failedUris) return null

        val decoded = runCatching { decodeInternal(Uri.parse(uriString), maxDurationSec) }
            .onFailure { Log.w(TAG, "Audio decode failed for $uriString, using synth fallback", it) }
            .getOrNull()

        if (decoded != null && decoded.interleavedStereo48k.isNotEmpty()) {
            // Keep memory bounded (~6 tracks max)
            if (cache.size > 6) {
                cache.keys.firstOrNull()?.let { cache.remove(it) }
            }
            cache[uriString] = decoded
        } else {
            failedUris.add(uriString)
        }
        return decoded
    }

    fun extractWaveformPeaks(uriString: String, bucketCount: Int = 96): List<Float> {
        val decoded = getOrDecode(uriString, maxDurationSec = 60) ?: return emptyList()
        val samples = decoded.interleavedStereo48k
        val frames = samples.size / 2
        if (frames <= 0) return emptyList()
        val safeBuckets = bucketCount.coerceIn(16, 180)
        val framesPerBucket = (frames / safeBuckets).coerceAtLeast(1)
        return List(safeBuckets) { bucket ->
            val startFrame = bucket * framesPerBucket
            val endFrame = min(frames, startFrame + framesPerBucket)
            var sumSq = 0.0
            var count = 0
            var f = startFrame
            val step = ((endFrame - startFrame) / 48).coerceAtLeast(1)
            while (f < endFrame) {
                val idx = f * 2
                val mono = 0.5 * (samples[idx] + samples[idx + 1]) / 32768.0
                sumSq += mono * mono
                count += 1
                f += step
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            (0.08f + rms * 2.2f).coerceIn(0.08f, 1.0f)
        }
    }

    fun clearCache() {
        cache.clear()
        failedUris.clear()
    }

    private fun decodeInternal(uri: Uri, maxDurationSec: Int): DecodedAudio? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return null

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            val sourceRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val sourceChannels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val maxSourceFrames = sourceRate.toLong() * maxDurationSec
            val collectedMonoOrStereo = ArrayList<Short>(min(maxSourceFrames.toInt(), sourceRate * 12) * sourceChannels)
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var framesCollected = 0L

            while (!outputDone && framesCollected < maxSourceFrames) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val count = shortBuf.remaining()
                            for (i in 0 until count) {
                                collectedMonoOrStereo.add(shortBuf.get())
                            }
                            framesCollected += (count / sourceChannels)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone -> outputDone = true
                }
            }

            if (collectedMonoOrStereo.isEmpty()) return null
            val stereo48k = resampleToStereo48k(
                src = collectedMonoOrStereo,
                srcRate = sourceRate,
                srcChannels = sourceChannels
            )
            val durationMs = ((stereo48k.size / 2L) * 1000L) / AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ
            return DecodedAudio(stereo48k, AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ, durationMs)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun resampleToStereo48k(
        src: ArrayList<Short>,
        srcRate: Int,
        srcChannels: Int
    ): ShortArray {
        val srcFrames = src.size / srcChannels
        if (srcFrames <= 0) return ShortArray(0)
        val targetRate = AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ
        val dstFrames = ((srcFrames.toLong() * targetRate) / srcRate).toInt().coerceAtLeast(1)
        val dst = ShortArray(dstFrames * 2)
        val ratio = srcFrames.toDouble() / dstFrames.toDouble()

        for (i in 0 until dstFrames) {
            val srcPos = i * ratio
            val f0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
            val f1 = (f0 + 1).coerceIn(0, srcFrames - 1)
            val frac = (srcPos - f0).toFloat()

            val l0 = src[f0 * srcChannels].toFloat()
            val l1 = src[f1 * srcChannels].toFloat()
            val rIdx0 = if (srcChannels >= 2) f0 * srcChannels + 1 else f0 * srcChannels
            val rIdx1 = if (srcChannels >= 2) f1 * srcChannels + 1 else f1 * srcChannels
            val r0 = src[rIdx0].toFloat()
            val r1 = src[rIdx1].toFloat()

            val l = (l0 + (l1 - l0) * frac).toInt().coerceIn(-32768, 32767).toShort()
            val r = (r0 + (r1 - r0) * frac).toInt().coerceIn(-32768, 32767).toShort()
            dst[i * 2] = l
            dst[i * 2 + 1] = r
        }
        return dst
    }

    companion object {
        private const val TAG = "MediaAudioDecoder"
        private const val TIMEOUT_US = 8_000L
    }
}

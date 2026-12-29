package com.editor.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.editor.ui.model.ProjectGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Real-time 48kHz stereo software AudioTrack mixer.
 * Always plays audible sound during preview — decodes imported MP3/AAC/WAV/MP4 audio URIs
 * and seamlessly falls back to [AudioSynthesizer] for mock/preset/failed files so preview
 * is never silently muted.
 */
class LiveAudioPreviewEngine(context: Context) {

    private val decoder = MediaAudioDecoder(context.applicationContext)
    private val projectRef = AtomicReference<ProjectGraph?>(null)
    private val playheadMsRef = AtomicLong(0L)
    private val sampleRate = AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ

    @Volatile
    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null

    fun getDecoder(): MediaAudioDecoder = decoder

    fun updateProject(project: ProjectGraph) {
        projectRef.set(project)
    }

    fun seekTo(playheadMs: Long) {
        playheadMsRef.set(playheadMs.coerceAtLeast(0L))
    }

    fun start(scope: CoroutineScope, initialProject: ProjectGraph, startMs: Long) {
        projectRef.set(initialProject)
        playheadMsRef.set(startMs.coerceAtLeast(0L))
        if (playbackJob?.isActive == true) return

        playbackJob = scope.launch(Dispatchers.Default) {
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBufBytes * 2)
                    .build()
            }.onFailure {
                Log.w(TAG, "Unable to initialize AudioTrack preview mixer", it)
            }.getOrNull() ?: return@launch

            audioTrack = track
            val chunkFrames = 1_920 // 40ms @ 48kHz
            val pcmOut = ShortArray(chunkFrames * 2)

            try {
                track.play()
                var currentSampleFrame = (playheadMsRef.get() * sampleRate) / 1000L

                while (isActive) {
                    val project = projectRef.get() ?: break
                    val plan = AudioRoutingGraph.build(project)

                    // Snap mixer clock if user scrubbed significantly
                    val expectedMs = playheadMsRef.get()
                    val currentMs = (currentSampleFrame * 1000L) / sampleRate
                    if (kotlin.math.abs(expectedMs - currentMs) > 220L) {
                        currentSampleFrame = (expectedMs * sampleRate) / 1000L
                    }

                    mixChunk(
                        plan = plan,
                        startFrame = currentSampleFrame,
                        frameCount = chunkFrames,
                        outInterleaved = pcmOut
                    )

                    track.write(pcmOut, 0, pcmOut.size, AudioTrack.WRITE_BLOCKING)
                    currentSampleFrame += chunkFrames
                    val totalFrames = (project.totalDurationMs.coerceAtLeast(1_000L) * sampleRate) / 1000L
                    if (currentSampleFrame >= totalFrames) {
                        currentSampleFrame = 0L
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "LiveAudioPreviewEngine stopped", t)
            } finally {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
                audioTrack = null
            }
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        stop()
        decoder.clearCache()
    }

    private fun mixChunk(
        plan: AudioRoutingPlan,
        startFrame: Long,
        frameCount: Int,
        outInterleaved: ShortArray
    ) {
        val chunkStartMs = (startFrame * 1000L) / sampleRate
        val chunkEndMs = ((startFrame + frameCount) * 1000L) / sampleRate
        val activeNodes = plan.nodes.filter { it.endMs > chunkStartMs && it.startMs < chunkEndMs }

        if (activeNodes.isEmpty()) {
            outInterleaved.fill(0)
            return
        }

        val limiter = plan.mixer.limiterEnabled
        val ratio = plan.mixer.compressorRatio

        // Pre-resolve decoded buffers outside the sample loop for fast real-time mixing
        val nodeBuffers = activeNodes.map { node ->
            val decoded = if (node.sourceMode == AudioSourceMode.DECODED_URI) {
                decoder.getOrDecode(node.sourceUri)?.interleavedStereo48k
            } else {
                null
            }
            node to decoded
        }

        for (i in 0 until frameCount) {
            val globalFrame = startFrame + i
            val globalMs = (globalFrame * 1000L) / sampleRate
            var mixL = 0f
            var mixR = 0f

            for ((node, decoded) in nodeBuffers) {
                if (globalMs < node.startMs || globalMs >= node.endMs) continue
                val gain = AudioRoutingGraph.computeEnvelopeGain(node, plan, globalMs)
                if (gain <= 0.0001f) continue

                val localMs = (globalMs - node.startMs) + node.sourceTrimInMs
                val localFrame = ((localMs * sampleRate) / 1000L).toInt()
                val (rawL, rawR) = if (decoded != null && decoded.size >= 2) {
                    val idx = (localFrame * 2) % decoded.size
                    val safeIdx = if (idx < 0) 0 else idx - (idx % 2)
                    (decoded[safeIdx] / 32768f) to (decoded[(safeIdx + 1).coerceAtMost(decoded.lastIndex)] / 32768f)
                } else {
                    AudioSynthesizer.sampleFrame(node.fallbackPreset, localFrame.toDouble() / sampleRate)
                }

                mixL += rawL * gain
                mixR += rawR * gain
            }

            outInterleaved[i * 2] = AudioRoutingGraph.softLimitToPcm16(mixL, limiter, ratio)
            outInterleaved[i * 2 + 1] = AudioRoutingGraph.softLimitToPcm16(mixR, limiter, ratio)
        }
    }

    companion object {
        private const val TAG = "LiveAudioPreview"
    }
}

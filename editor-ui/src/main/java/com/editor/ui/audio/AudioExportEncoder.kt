package com.editor.ui.audio

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.editor.ui.model.ExportSpec
import com.editor.ui.model.ProjectGraph
import com.editor.ui.model.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/**
 * Offline exporter that ALWAYS mixes all routed Draft Graph audio nodes at
 * 48kHz stereo and encodes them into the final MP4 as 48kHz AAC (`audio/mp4a-latm`)
 * alongside rendered H.264 video frames (falling back to playable 48kHz WAV only
 * if a device lacks H.264/AAC codec support).
 */
class AudioExportEncoder(
    private val context: Context,
    private val decoder: MediaAudioDecoder
) {
    data class ExportResult(
        val outputPath: String,
        val displayLabel: String,
        val hasAudioTrack: Boolean,
        val routedAudioNodes: Int,
        val sampleRateHz: Int
    )

    suspend fun exportProject(
        project: ProjectGraph,
        spec: ExportSpec,
        onProgress: (String) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.Default) {
        val safeTitle = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cutstudio_edit" }
        val durationMs = project.totalDurationMs.coerceIn(1_000L, 45_000L)
        val sampleRate = AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ
        val plan = AudioRoutingGraph.build(project)

        onProgress("Mixing ${plan.nodes.size} audio nodes at 48kHz...")
        val mixedPcm = mixTimelineToPcm16(plan, durationMs, sampleRate)

        val tempDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val tempMp4 = File(tempDir, "${safeTitle}_${System.currentTimeMillis()}.mp4")

        val mp4Success = runCatching {
            onProgress("Encoding H.264 video + 48kHz AAC audio...")
            encodeMp4With48kAac(
                outputFile = tempMp4,
                project = project,
                spec = spec,
                durationMs = durationMs,
                mixedStereoPcm48k = mixedPcm,
                sampleRate = sampleRate
            )
        }.onFailure {
            Log.w(TAG, "MP4 H.264+AAC encode failed, falling back to 48kHz WAV", it)
        }.isSuccess

        if (mp4Success && tempMp4.exists() && tempMp4.length() > 1024L) {
            val savedPath = publishToMediaStoreOrExternal(
                source = tempMp4,
                displayName = "${safeTitle}_${spec.resolution.label}_48k.mp4",
                mimeType = "video/mp4"
            )
            runCatching { tempMp4.delete() }
            return@withContext Result.success(
                ExportResult(
                    outputPath = savedPath,
                    displayLabel = "MP4 (48kHz AAC • ${plan.nodes.size} AUD)",
                    hasAudioTrack = true,
                    routedAudioNodes = plan.nodes.size,
                    sampleRateHz = sampleRate
                )
            )
        }

        // Reliable 48kHz stereo WAV fallback so audio export never silently produces nothing
        onProgress("Saving 48kHz stereo WAV fallback...")
        val tempWav = File(tempDir, "${safeTitle}_audio_48k.wav")
        WavWriter.writeToFile(tempWav, mixedPcm, sampleRate, 2)
        val savedWav = publishToMediaStoreOrExternal(
            source = tempWav,
            displayName = "${safeTitle}_audio_48k.wav",
            mimeType = "audio/wav"
        )
        runCatching { tempWav.delete() }
        Result.success(
            ExportResult(
                outputPath = savedWav,
                displayLabel = "WAV Fallback (48kHz • ${plan.nodes.size} AUD)",
                hasAudioTrack = true,
                routedAudioNodes = plan.nodes.size,
                sampleRateHz = sampleRate
            )
        )
    }

    /** Deterministic offline mixer matching [LiveAudioPreviewEngine] sample-for-sample. */
    private fun mixTimelineToPcm16(
        plan: AudioRoutingPlan,
        durationMs: Long,
        sampleRate: Int
    ): ShortArray {
        val totalFrames = ((durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(sampleRate)
        val out = ShortArray(totalFrames * 2)
        val limiter = plan.mixer.limiterEnabled
        val ratio = plan.mixer.compressorRatio

        val nodeBuffers = plan.nodes.map { node ->
            val decoded = if (node.sourceMode == AudioSourceMode.DECODED_URI) {
                decoder.getOrDecode(node.sourceUri)?.interleavedStereo48k
            } else {
                null
            }
            node to decoded
        }

        for (frame in 0 until totalFrames) {
            val globalMs = (frame.toLong() * 1000L) / sampleRate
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

            out[frame * 2] = AudioRoutingGraph.softLimitToPcm16(mixL, limiter, ratio)
            out[frame * 2 + 1] = AudioRoutingGraph.softLimitToPcm16(mixR, limiter, ratio)
        }
        return out
    }

    private fun encodeMp4With48kAac(
        outputFile: File,
        project: ProjectGraph,
        spec: ExportSpec,
        durationMs: Long,
        mixedStereoPcm48k: ShortArray,
        sampleRate: Int
    ) {
        val (outW, outH) = when {
            project.settings.aspectRatio.ratio > 1.2f -> 1280 to 720
            project.settings.aspectRatio.ratio < 0.8f -> 720 to 1280
            else -> 720 to 720
        }
        val fps = 24 // lightweight software frame render for fast export on all devices
        val totalVideoFrames = ((durationMs * fps) / 1000L).toInt().coerceAtLeast(fps)

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, (spec.bitrateMbps.coerceIn(2, 16) * 1_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000) // crisp 192kbps 48kHz stereo AAC
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }

        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var videoTrack = -1
        var audioTrack = -1
        var muxerStarted = false

        try {
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            audioEncoder.start()

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = 42f
                typeface = Typeface.DEFAULT_BOLD
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#22D3EE")
                textAlign = Paint.Align.CENTER
                textSize = 26f
            }

            val vInfo = MediaCodec.BufferInfo()
            val aInfo = MediaCodec.BufferInfo()
            var audioSampleCursor = 0
            val totalAudioSamples = mixedStereoPcm48k.size
            var videoEosSent = false
            var audioEosSent = false
            var videoDone = false
            var audioDone = false
            var videoFrameIdx = 0

            while (!videoDone || !audioDone) {
                // Feed video frames onto encoder Surface
                if (!videoEosSent && videoFrameIdx < totalVideoFrames) {
                    val frameMs = (videoFrameIdx.toLong() * 1000L) / fps
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        val activeVid = project.tracks.firstOrNull { it.type == TrackType.VIDEO }
                            ?.clips?.firstOrNull { frameMs in it.startMs..it.endMs }
                        val activeCap = project.tracks.firstOrNull { it.type == TrackType.TEXT }
                            ?.clips?.firstOrNull { frameMs in it.startMs..it.endMs }

                        bgPaint.color = runCatching {
                            Color.parseColor(activeVid?.accentHex ?: "#0B0D10")
                        }.getOrDefault(Color.parseColor("#0B0D10"))
                        canvas.drawColor(Color.parseColor("#0B0D10"))
                        bgPaint.alpha = 90
                        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

                        canvas.drawText(project.title, outW / 2f, outH * 0.42f, textPaint)
                        canvas.drawText(
                            activeVid?.label ?: "CutStudio 48kHz Export",
                            outW / 2f,
                            outH * 0.48f,
                            subPaint
                        )
                        if (activeCap?.textOverlay != null) {
                            canvas.drawText(activeCap.textOverlay.text, outW / 2f, outH * 0.78f, textPaint)
                        }
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    videoFrameIdx += 1
                    if (videoFrameIdx >= totalVideoFrames) {
                        videoEncoder.signalEndOfInputStream()
                        videoEosSent = true
                    }
                }

                // Feed 48kHz stereo PCM into AAC encoder
                if (!audioEosSent) {
                    val inIdx = audioEncoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = audioEncoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val maxShorts = inBuf.remaining() / 2
                            val remaining = totalAudioSamples - audioSampleCursor
                            if (remaining <= 0) {
                                val ptsUs = (audioSampleCursor.toLong() / 2L) * 1_000_000L / sampleRate
                                audioEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                audioEosSent = true
                            } else {
                                val count = minOf(maxShorts, remaining)
                                val shortBuf = inBuf.asShortBuffer()
                                shortBuf.put(mixedStereoPcm48k, audioSampleCursor, count)
                                val ptsUs = (audioSampleCursor.toLong() / 2L) * 1_000_000L / sampleRate
                                audioEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                                audioSampleCursor += count
                            }
                        }
                    }
                }

                // Drain video encoder
                if (!videoDone) {
                    val outIdx = videoEncoder.dequeueOutputBuffer(vInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrack = muxer.addTrack(videoEncoder.outputFormat)
                            if (videoTrack >= 0 && audioTrack >= 0 && !muxerStarted) {
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val data = videoEncoder.getOutputBuffer(outIdx)
                            if (data != null && (vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && vInfo.size > 0 && muxerStarted) {
                                data.position(vInfo.offset)
                                data.limit(vInfo.offset + vInfo.size)
                                muxer.writeSampleData(videoTrack, data, vInfo)
                            }
                            videoEncoder.releaseOutputBuffer(outIdx, false)
                            if ((vInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                videoDone = true
                            }
                        }
                    }
                }

                // Drain audio encoder
                if (!audioDone) {
                    val outIdx = audioEncoder.dequeueOutputBuffer(aInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            audioTrack = muxer.addTrack(audioEncoder.outputFormat)
                            if (videoTrack >= 0 && audioTrack >= 0 && !muxerStarted) {
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val data = audioEncoder.getOutputBuffer(outIdx)
                            if (data != null && (aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && aInfo.size > 0 && muxerStarted) {
                                data.position(aInfo.offset)
                                data.limit(aInfo.offset + aInfo.size)
                                muxer.writeSampleData(audioTrack, data, aInfo)
                            }
                            audioEncoder.releaseOutputBuffer(outIdx, false)
                            if ((aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                audioDone = true
                            }
                        }
                    }
                }
            }
        } finally {
            runCatching { videoEncoder.stop() }
            runCatching { videoEncoder.release() }
            runCatching { audioEncoder.stop() }
            runCatching { audioEncoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun publishToMediaStoreOrExternal(source: File, displayName: String, mimeType: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (mimeType.startsWith("video/")) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            val relPath = if (mimeType.startsWith("video/")) {
                "${Environment.DIRECTORY_MOVIES}/CutStudio"
            } else {
                "${Environment.DIRECTORY_MUSIC}/CutStudio"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            }
            val uri = runCatching { context.contentResolver.insert(collection, values) }.getOrNull()
            if (uri != null) {
                val copied = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(source).use { inp -> inp.copyTo(out) }
                    }
                }.isSuccess
                if (copied) return "$relPath/$displayName"
            }
        }
        val destDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "CutStudio"
        ).apply { mkdirs() }
        val dest = File(destDir, displayName)
        source.copyTo(dest, overwrite = true)
        return dest.absolutePath
    }

    companion object {
        private const val TAG = "AudioExportEncoder"
        private const val TIMEOUT_US = 8_000L
    }
}

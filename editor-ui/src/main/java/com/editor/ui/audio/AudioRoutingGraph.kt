package com.editor.ui.audio

import com.editor.ui.model.AudioMixerSettings
import com.editor.ui.model.Clip
import com.editor.ui.model.ProjectGraph
import com.editor.ui.model.TrackType
import com.editor.ui.model.VoiceChangerPreset
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

enum class AudioSourceMode {
    /** Real device/content/file URI decoded through MediaExtractor + MediaCodec. */
    DECODED_URI,
    /** Deterministic real-time 48kHz PCM synthesis fallback (never silent). */
    SYNTH_FALLBACK
}

enum class SynthPreset {
    TRAP_BEAT,
    LOFI_CHILL,
    PHONK_DRIVE,
    MASS_KUTHU,
    GAMING_BASS,
    MELODY_REEL,
    RISER_FX,
    WHOOSH_SFX,
    BOOM_SFX,
    SHUTTER_SFX,
    SCRATCH_SFX,
    CHEER_SFX,
    VOICEOVER_BED
}

/**
 * Single routed audio node connected from Draft Graph v1 / JSON Graph
 * into both the live software AudioTrack mixer and the offline 48kHz AAC/MP4 export encoder.
 */
data class RoutedAudioNode(
    val routeId: String,
    val trackId: String,
    val trackType: TrackType,
    val clipId: String,
    val label: String,
    val sourceUri: String,
    val startMs: Long,
    val endMs: Long,
    val sourceTrimInMs: Long,
    val clipVolume: Float,
    val gainDb: Float,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val voiceChanger: VoiceChangerPreset,
    val noiseReductionEnabled: Boolean,
    val isBgmCandidate: Boolean,
    val isVoiceOrSfx: Boolean,
    val bpm: Int,
    val sourceMode: AudioSourceMode,
    val fallbackPreset: SynthPreset
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
    val linearGainFromDb: Float get() = dbToLinear(gainDb.coerceIn(-12f, 12f))
}

data class AudioRoutingPlan(
    val nodes: List<RoutedAudioNode>,
    val mixer: AudioMixerSettings,
    val beatMarkersMs: List<Long>,
    val hasSoloTrack: Boolean,
    val connectedAudioTrackClipCount: Int
) {
    val totalEffectiveGain: Float
        get() = (mixer.masterVolume.coerceIn(0f, 1.0f) * mixer.volumeBoost.coerceIn(1.0f, 2.0f))

    fun activeNodesAt(timeMs: Long): List<RoutedAudioNode> =
        nodes.filter { timeMs in it.startMs until it.endMs }
}

fun dbToLinear(db: Float): Float = 10.0.pow(db.toDouble() / 20.0).toFloat()

/**
 * Pure Kotlin audio routing builder, gain/ducking envelope math, and limiter/compressor
 * shared by [LiveAudioPreviewEngine], [AudioExportEncoder], and JVM unit tests.
 */
object AudioRoutingGraph {

    const val TARGET_SAMPLE_RATE_HZ = 48_000
    const val TARGET_CHANNELS = 2

    fun build(project: ProjectGraph): AudioRoutingPlan {
        val audioCapableTracks = project.tracks.filter {
            it.type == TrackType.AUDIO || it.type == TrackType.VIDEO || it.type == TrackType.PIP_OVERLAY
        }
        val hasSolo = audioCapableTracks.any { it.isSolo }

        val nodes = mutableListOf<RoutedAudioNode>()
        var audClipCount = 0

        for (track in audioCapableTracks) {
            val trackAudible = if (hasSolo) {
                track.isSolo && !track.isMuted
            } else {
                !track.isMuted
            }
            if (!trackAudible) continue

            for (clip in track.clips) {
                if (clip.audio.isMuted || clip.durationMs <= 0L) continue
                if (clip.isPhoto) continue

                val isRealUri = clip.sourceUri.startsWith("content://") ||
                    clip.sourceUri.startsWith("file://") ||
                    clip.sourceUri.startsWith("android.resource://")

                // Skip non-imported mock video clips so BGM stays crisp unless extracted
                val isVideoWithMockAudio =
                    (track.type == TrackType.VIDEO || track.type == TrackType.PIP_OVERLAY) && !isRealUri
                if (isVideoWithMockAudio) continue

                val mode = if (isRealUri) AudioSourceMode.DECODED_URI else AudioSourceMode.SYNTH_FALLBACK
                val fallback = chooseSynthPreset(clip)
                val routeId = clip.audioRouteId ?: "route_${track.id}_${clip.id}"
                val isVoiceOrSfx = clip.audio.isVoiceOrSfx ||
                    fallback in setOf(
                        SynthPreset.VOICEOVER_BED,
                        SynthPreset.WHOOSH_SFX,
                        SynthPreset.BOOM_SFX,
                        SynthPreset.SHUTTER_SFX,
                        SynthPreset.SCRATCH_SFX,
                        SynthPreset.CHEER_SFX,
                        SynthPreset.RISER_FX
                    )

                if (track.type == TrackType.AUDIO) {
                    audClipCount += 1
                }

                nodes.add(
                    RoutedAudioNode(
                        routeId = routeId,
                        trackId = track.id,
                        trackType = track.type,
                        clipId = clip.id,
                        label = clip.label,
                        sourceUri = clip.sourceUri,
                        startMs = clip.startMs,
                        endMs = clip.endMs,
                        sourceTrimInMs = clip.sourceTrimInMs,
                        clipVolume = clip.audio.volume.coerceIn(0f, 2f),
                        gainDb = clip.audio.gainDb.coerceIn(-12f, 12f),
                        fadeInMs = clip.audio.fadeInMs.coerceAtLeast(0L),
                        fadeOutMs = clip.audio.fadeOutMs.coerceAtLeast(0L),
                        voiceChanger = clip.audio.voiceChanger,
                        noiseReductionEnabled = clip.audio.noiseReductionEnabled,
                        isBgmCandidate = track.type == TrackType.AUDIO && !isVoiceOrSfx && clip.durationMs >= 2_000L,
                        isVoiceOrSfx = isVoiceOrSfx,
                        bpm = clip.audio.bpm,
                        sourceMode = mode,
                        fallbackPreset = fallback
                    )
                )
            }
        }

        return AudioRoutingPlan(
            nodes = nodes,
            mixer = project.audioMixer.copy(
                sampleRateHz = TARGET_SAMPLE_RATE_HZ,
                channels = TARGET_CHANNELS
            ),
            beatMarkersMs = project.beatMarkersMs,
            hasSoloTrack = hasSolo,
            connectedAudioTrackClipCount = audClipCount
        )
    }

    /**
     * Computes gain multiplier at [globalTimeMs] applying:
     * clip volume × per-clip dB gain × fade in/out × beat ducking × voice/SFX auto-ducking × master volume × boost.
     */
    fun computeEnvelopeGain(
        node: RoutedAudioNode,
        plan: AudioRoutingPlan,
        globalTimeMs: Long
    ): Float {
        if (globalTimeMs < node.startMs || globalTimeMs >= node.endMs) return 0f
        val localMs = (globalTimeMs - node.startMs).coerceAtLeast(0L)
        val remainingMs = (node.endMs - globalTimeMs).coerceAtLeast(0L)

        val fadeInFactor = if (node.fadeInMs > 0L && localMs < node.fadeInMs) {
            localMs.toFloat() / node.fadeInMs.toFloat()
        } else {
            1f
        }
        val fadeOutFactor = if (node.fadeOutMs > 0L && remainingMs < node.fadeOutMs) {
            remainingMs.toFloat() / node.fadeOutMs.toFloat()
        } else {
            1f
        }

        val beatDuckFactor = if (plan.mixer.beatDuckingEnabled && node.isBgmCandidate && plan.beatMarkersMs.isNotEmpty()) {
            val minDist = plan.beatMarkersMs.minOfOrNull { abs(globalTimeMs - it) } ?: Long.MAX_VALUE
            val windowMs = 150L
            if (minDist < windowMs) {
                val closeness = 1f - (minDist.toFloat() / windowMs.toFloat())
                (1f - closeness * plan.mixer.beatDuckingAmount.coerceIn(0f, 0.85f)).coerceIn(0.15f, 1f)
            } else {
                1f
            }
        } else {
            1f
        }

        val voiceDuckFactor = if (plan.mixer.voiceAutoDuckEnabled && node.isBgmCandidate) {
            val otherVoiceActive = plan.nodes.any {
                it.clipId != node.clipId && it.isVoiceOrSfx && globalTimeMs in it.startMs until it.endMs
            }
            if (otherVoiceActive) 0.42f else 1f
        } else {
            1f
        }

        return node.clipVolume *
            node.linearGainFromDb *
            fadeInFactor *
            fadeOutFactor *
            beatDuckFactor *
            voiceDuckFactor *
            plan.totalEffectiveGain
    }

    /** Soft-knee compressor + limiter to prevent harsh clipping even at +12dB gain / 200% boost. */
    fun applyLimiterCompressor(sample: Float, enabled: Boolean, ratio: Float = 3.0f): Float {
        if (!enabled) return sample.coerceIn(-1f, 1f)
        val threshold = 0.72f
        val magnitude = abs(sample)
        if (magnitude <= threshold) return sample
        val sign = if (sample >= 0f) 1f else -1f
        val compressed = threshold + (magnitude - threshold) / ratio.coerceAtLeast(1.5f)
        val limited = tanh(compressed.toDouble()).toFloat()
        return (sign * limited).coerceIn(-0.985f, 0.985f)
    }

    fun softLimitToPcm16(sample: Float, limiterEnabled: Boolean = true, ratio: Float = 3.0f): Short {
        val processed = applyLimiterCompressor(sample, limiterEnabled, ratio)
        return (processed.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
    }

    fun chooseSynthPreset(clip: Clip): SynthPreset {
        val key = "${clip.label} ${clip.sourceUri}".lowercase()
        return when {
            "riser" in key || "sweep" in key -> SynthPreset.RISER_FX
            "whoosh" in key || "whip" in key -> SynthPreset.WHOOSH_SFX
            "boom" in key || "impact" in key || "hit" in key -> SynthPreset.BOOM_SFX
            "shutter" in key || "camera" in key -> SynthPreset.SHUTTER_SFX
            "scratch" in key -> SynthPreset.SCRATCH_SFX
            "cheer" in key || "crowd" in key -> SynthPreset.CHEER_SFX
            "voiceover" in key || "vo_" in clip.id -> SynthPreset.VOICEOVER_BED
            "kuthu" in key || "mass" in key || "dhol" in key || "thara" in key -> SynthPreset.MASS_KUTHU
            "gaming" in key || "esports" in key || "bgmi" in key || "clutch" in key -> SynthPreset.GAMING_BASS
            "melody" in key || "reel" in key || "violin" in key || "breeze" in key -> SynthPreset.MELODY_REEL
            "lo-fi" in key || "lofi" in key || "sunset" in key || "chill" in key -> SynthPreset.LOFI_CHILL
            "phonk" in key || "drift" in key || "synth" in key -> SynthPreset.PHONK_DRIVE
            else -> SynthPreset.TRAP_BEAT
        }
    }
}

package com.editor.ui.model

import kotlinx.serialization.Serializable

/**
 * Immutable Layer 1 project graph serialized as JSON for Undo/Redo snapshots,
 * draft persistence, and cross-platform Android/iOS interchange.
 *
 * Schema version must stay in sync with ios-swiftui-contracts/EditorContracts.swift.
 */
@Serializable
data class ProjectGraph(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val projectId: String,
    val title: String,
    val settings: ProjectSettings = ProjectSettings(),
    val audioMixer: AudioMixerSettings = AudioMixerSettings(),
    val tracks: List<Track> = emptyList(),
    val beatMarkersMs: List<Long> = emptyList(),
    val activeTemplateId: String? = null,
    val doodleStrokes: List<DoodleStroke> = emptyList(),
    val updatedAtEpochMs: Long = 0L
) {
    val totalDurationMs: Long
        get() = tracks.flatMap { it.clips }.maxOfOrNull { it.endMs } ?: 0L

    fun findClip(clipId: String): Pair<Track, Clip>? {
        for (track in tracks) {
            val clip = track.clips.firstOrNull { it.id == clipId }
            if (clip != null) return track to clip
        }
        return null
    }

    fun updateClip(clipId: String, transform: (Clip) -> Clip): ProjectGraph =
        copy(
            tracks = tracks.map { track ->
                if (track.clips.none { it.id == clipId }) {
                    track
                } else {
                    track.copy(
                        clips = track.clips.map { clip ->
                            if (clip.id == clipId) transform(clip) else clip
                        }.sortedBy { it.startMs }
                    )
                }
            }
        )

    fun updateTrack(trackId: String, transform: (Track) -> Track): ProjectGraph =
        copy(tracks = tracks.map { if (it.id == trackId) transform(it) else it })

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class ProjectSettings(
    val aspectRatio: AspectRatio = AspectRatio.RATIO_9_16,
    val resolution: VideoResolution = VideoResolution.HD_1080P,
    val frameRate: FrameRate = FrameRate.FPS_60,
    val backgroundColorHex: String = "#0B0D10"
)

@Serializable
data class AudioMixerSettings(
    val masterVolume: Float = 1.0f,          // 0f..1f
    val volumeBoost: Float = 1.0f,           // 1f..2f (up to 200%)
    val limiterEnabled: Boolean = true,      // Soft-knee limiter/compressor to prevent clipping
    val compressorRatio: Float = 3.0f,       // Dynamic range compression ratio
    val beatDuckingEnabled: Boolean = false,
    val beatDuckingAmount: Float = 0.35f,    // 0f..0.85f attenuation on beat dips
    val voiceAutoDuckEnabled: Boolean = true,// Auto-duck BGM when voiceover/SFX clip plays
    val sampleRateHz: Int = 48_000,          // Locked 48kHz for preview + AAC MP4 export
    val channels: Int = 2
)

@Serializable
data class Track(
    val id: String,
    val type: TrackType,
    val label: String,
    val clips: List<Clip> = emptyList(),
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val isLocked: Boolean = false,
    val isVisible: Boolean = true,
    val orderIndex: Int = 0
)

@Serializable
data class Clip(
    val id: String,
    val trackType: TrackType,
    val label: String,
    val sourceUri: String,
    val startMs: Long,
    val durationMs: Long,
    val sourceTrimInMs: Long = 0L,
    val sourceDurationMs: Long = durationMs,
    val accentHex: String = "#22D3EE",
    val mimeType: String? = null,
    val isPhoto: Boolean = false,
    val isImportedMedia: Boolean = false,
    val audioRouteId: String? = null,
    val isReversed: Boolean = false,
    val isFrozenFrame: Boolean = false,
    val speed: SpeedConfig = SpeedConfig(),
    val transform: ClipTransform = ClipTransform(),
    val keyframes: List<Keyframe> = emptyList(),
    val transitionOut: TransitionConfig? = null,
    val animation: AnimationConfig = AnimationConfig(),
    val audio: AudioConfig = AudioConfig(),
    val visual: VisualConfig = VisualConfig(),
    val ai: AiConfig = AiConfig(),
    val textOverlay: TextOverlayConfig? = null,
    val stickerEmoji: String? = null,
    val waveformSamples: List<Float> = emptyList(),
    val thumbnailSeeds: List<Int> = emptyList()
) {
    val endMs: Long get() = startMs + durationMs
}

@Serializable
data class SpeedConfig(
    val multiplier: Float = 1.0f,
    val curvePreset: SpeedCurvePreset = SpeedCurvePreset.NONE,
    val curveControlPoints: List<CurvePoint> = emptyList()
)

@Serializable
data class CurvePoint(
    val x: Float, // normalized timeline position 0f..1f
    val y: Float  // speed multiplier 0.1f..10f
)

@Serializable
data class ClipTransform(
    val offsetX: Float = 0f,     // normalized -1f..1f relative to viewport width
    val offsetY: Float = 0f,     // normalized -1f..1f relative to viewport height
    val scale: Float = 1.0f,     // 0.1f..4.0f
    val rotationDeg: Float = 0f, // -180f..180f
    val opacity: Float = 1.0f,   // 0f..1f
    val boxWidthRatio: Float = 0.65f,
    val boxHeightRatio: Float = 0.25f,
    val cropZoom: Float = 1.0f,  // 1f..3f inner media crop zoom
    val cropOffsetX: Float = 0f, // -1f..1f crop pan X
    val cropOffsetY: Float = 0f  // -1f..1f crop pan Y
)

@Serializable
data class Keyframe(
    val id: String,
    val timeOffsetMs: Long, // relative to clip startMs
    val property: KeyframeProperty,
    val value: Float,
    val easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT
)

@Serializable
data class TransitionConfig(
    val type: TransitionType,
    val durationMs: Long = 500L
)

@Serializable
data class AnimationConfig(
    val inAnimation: ClipAnimationType = ClipAnimationType.NONE,
    val outAnimation: ClipAnimationType = ClipAnimationType.NONE,
    val comboAnimation: ClipAnimationType = ClipAnimationType.NONE,
    val durationMs: Long = 450L
)

@Serializable
data class AudioConfig(
    val volume: Float = 1.0f,
    val gainDb: Float = 0.0f,                // -12dB .. +12dB per-clip trim gain
    val isMuted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val noiseReductionEnabled: Boolean = false,
    val voiceChanger: VoiceChangerPreset = VoiceChangerPreset.NONE,
    val beatSyncEnabled: Boolean = false,
    val beatSyncDensity: BeatSyncDensity = BeatSyncDensity.BALANCED,
    val beatDuckingEnabled: Boolean = false,
    val isVoiceOrSfx: Boolean = false,
    val bpm: Int = 0,
    val isExtractedAudio: Boolean = false
)

@Serializable
data class VisualConfig(
    val filter: ColorFilterPreset = ColorFilterPreset.NONE,
    val filterIntensity: Float = 0.8f,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val mask: MaskConfig = MaskConfig(),
    val blendMode: BlendMode = BlendMode.NORMAL
)

@Serializable
data class ColorAdjustments(
    val brightness: Float = 0f,   // -1f..1f
    val contrast: Float = 0f,     // -1f..1f
    val saturation: Float = 0f,   // -1f..1f
    val hslHue: Float = 0f,       // -180f..180f
    val hslSaturation: Float = 0f,// -1f..1f
    val hslLuminance: Float = 0f, // -1f..1f
    val vignette: Float = 0f,     // 0f..1f
    val sharpen: Float = 0f,      // 0f..1f
    val temperature: Float = 0f   // -1f..1f
)

@Serializable
data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorHex: String = "#00FF66",
    val similarity: Float = 0.4f,
    val smoothness: Float = 0.25f
)

@Serializable
data class MaskConfig(
    val shape: MaskShape = MaskShape.NONE,
    val feather: Float = 0.15f,
    val inverted: Boolean = false
)

@Serializable
data class AiConfig(
    val backgroundRemoved: Boolean = false,
    val backgroundFeather: Float = 0.2f,
    val motionTrackingEnabled: Boolean = false,
    val motionTrackingTarget: TrackingTarget = TrackingTarget.FACE,
    val autoReframeEnabled: Boolean = false,
    val autoReframeRatio: AspectRatio = AspectRatio.RATIO_9_16,
    val stabilizerEnabled: Boolean = false,
    val stabilizerStrength: Float = 0.6f,
    val captionLanguage: CaptionLanguageStyle = CaptionLanguageStyle.TANGLISH
)

@Serializable
data class TextOverlayConfig(
    val text: String,
    val preset: TextPreset = TextPreset.BOLD_SUBTITLE,
    val kineticAnimation: KineticTextAnimation = KineticTextAnimation.POP_UP,
    val colorHex: String = "#FFFFFF",
    val strokeColorHex: String = "#0B0D10",
    val fontSizeSp: Float = 22f,
    val isCaption: Boolean = false,
    val captionLanguage: CaptionLanguageStyle = CaptionLanguageStyle.ENGLISH
)

@Serializable
data class DoodleStroke(
    val id: String,
    val colorHex: String,
    val strokeWidthDp: Float,
    val isEraser: Boolean = false,
    val points: List<NormalizedPoint> = emptyList()
)

@Serializable
data class NormalizedPoint(
    val x: Float,
    val y: Float
)

import Foundation

// MARK: - Immutable Project Graph (Schema v1 — matches Android ProjectGraph.kt)

public struct ProjectGraph: Codable, Equatable, Sendable {
    public static let currentSchemaVersion = 1

    public let schemaVersion: Int
    public let projectId: String
    public let title: String
    public let settings: ProjectSettings
    public let audioMixer: AudioMixerSettings
    public let tracks: [Track]
    public let beatMarkersMs: [Int64]
    public let activeTemplateId: String?
    public let doodleStrokes: [DoodleStroke]
    public let updatedAtEpochMs: Int64

    public var totalDurationMs: Int64 {
        tracks.flatMap(\.clips).map(\.endMs).max() ?? 0
    }
}

public struct ProjectSettings: Codable, Equatable, Sendable {
    public let aspectRatio: AspectRatio
    public let resolution: VideoResolution
    public let frameRate: FrameRate
    public let backgroundColorHex: String
}

public struct AudioMixerSettings: Codable, Equatable, Sendable {
    public let masterVolume: Float
    public let volumeBoost: Float          // 1.0...2.0 (up to 200%)
    public let limiterEnabled: Bool
    public let compressorRatio: Float
    public let beatDuckingEnabled: Bool
    public let beatDuckingAmount: Float
    public let voiceAutoDuckEnabled: Bool
    public let sampleRateHz: Int           // 48000 Hz
    public let channels: Int               // 2
}

public struct Track: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let type: TrackType
    public let label: String
    public let clips: [Clip]
    public let isMuted: Bool
    public let isSolo: Bool
    public let isLocked: Bool
    public let isVisible: Bool
    public let orderIndex: Int
}

public struct Clip: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let trackType: TrackType
    public let label: String
    public let sourceUri: String
    public let startMs: Int64
    public let durationMs: Int64
    public let sourceTrimInMs: Int64
    public let sourceDurationMs: Int64
    public let accentHex: String
    public let mimeType: String?
    public let isPhoto: Bool
    public let isImportedMedia: Bool
    public let audioRouteId: String?
    public let isReversed: Bool
    public let isFrozenFrame: Bool
    public let speed: SpeedConfig
    public let transform: ClipTransform
    public let keyframes: [Keyframe]
    public let transitionOut: TransitionConfig?
    public let animation: AnimationConfig
    public let audio: AudioConfig
    public let visual: VisualConfig
    public let ai: AiConfig
    public let textOverlay: TextOverlayConfig?
    public let stickerEmoji: String?
    public let waveformSamples: [Float]
    public let thumbnailSeeds: [Int]

    public var endMs: Int64 { startMs + durationMs }
}

public struct SpeedConfig: Codable, Equatable, Sendable {
    public let multiplier: Float
    public let curvePreset: SpeedCurvePreset
    public let curveControlPoints: [CurvePoint]
}

public struct CurvePoint: Codable, Equatable, Sendable {
    public let x: Float
    public let y: Float
}

public struct ClipTransform: Codable, Equatable, Sendable {
    public let offsetX: Float
    public let offsetY: Float
    public let scale: Float
    public let rotationDeg: Float
    public let opacity: Float
    public let boxWidthRatio: Float
    public let boxHeightRatio: Float
    public let cropZoom: Float
    public let cropOffsetX: Float
    public let cropOffsetY: Float
}

public struct Keyframe: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let timeOffsetMs: Int64
    public let property: KeyframeProperty
    public let value: Float
    public let easing: KeyframeEasing
}

public struct TransitionConfig: Codable, Equatable, Sendable {
    public let type: TransitionType
    public let durationMs: Int64
}

public struct AnimationConfig: Codable, Equatable, Sendable {
    public let inAnimation: ClipAnimationType
    public let outAnimation: ClipAnimationType
    public let comboAnimation: ClipAnimationType
    public let durationMs: Int64
}

public struct AudioConfig: Codable, Equatable, Sendable {
    public let volume: Float
    public let gainDb: Float               // -12dB...+12dB
    public let isMuted: Bool
    public let fadeInMs: Int64
    public let fadeOutMs: Int64
    public let noiseReductionEnabled: Bool
    public let voiceChanger: VoiceChangerPreset
    public let beatSyncEnabled: Bool
    public let beatSyncDensity: BeatSyncDensity
    public let beatDuckingEnabled: Bool
    public let isVoiceOrSfx: Bool
    public let bpm: Int
    public let isExtractedAudio: Bool
}

public struct VisualConfig: Codable, Equatable, Sendable {
    public let filter: ColorFilterPreset
    public let filterIntensity: Float
    public let adjustments: ColorAdjustments
    public let chromaKey: ChromaKeyConfig
    public let mask: MaskConfig
    public let blendMode: BlendMode
}

public struct ColorAdjustments: Codable, Equatable, Sendable {
    public let brightness: Float
    public let contrast: Float
    public let saturation: Float
    public let hslHue: Float
    public let hslSaturation: Float
    public let hslLuminance: Float
    public let vignette: Float
    public let sharpen: Float
    public let temperature: Float
}

public struct ChromaKeyConfig: Codable, Equatable, Sendable {
    public let enabled: Bool
    public let keyColorHex: String
    public let similarity: Float
    public let smoothness: Float
}

public struct MaskConfig: Codable, Equatable, Sendable {
    public let shape: MaskShape
    public let feather: Float
    public let inverted: Bool
}

public struct AiConfig: Codable, Equatable, Sendable {
    public let backgroundRemoved: Bool
    public let backgroundFeather: Float
    public let motionTrackingEnabled: Bool
    public let motionTrackingTarget: TrackingTarget
    public let autoReframeEnabled: Bool
    public let autoReframeRatio: AspectRatio
    public let stabilizerEnabled: Bool
    public let stabilizerStrength: Float
    public let captionLanguage: CaptionLanguageStyle
}

public struct TextOverlayConfig: Codable, Equatable, Sendable {
    public let text: String
    public let preset: TextPreset
    public let kineticAnimation: KineticTextAnimation
    public let colorHex: String
    public let strokeColorHex: String
    public let fontSizeSp: Float
    public let isCaption: Bool
    public let captionLanguage: CaptionLanguageStyle
}

public struct DoodleStroke: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let colorHex: String
    public let strokeWidthDp: Float
    public let isEraser: Bool
    public let points: [NormalizedPoint]
}

public struct NormalizedPoint: Codable, Equatable, Sendable {
    public let x: Float
    public let y: Float
}

// MARK: - Feature Enums (mirroring Kotlin ToolModels.kt)

public enum AspectRatio: String, Codable, CaseIterable, Sendable {
    case RATIO_9_16, RATIO_16_9, RATIO_1_1, RATIO_4_5
}

public enum VideoResolution: String, Codable, CaseIterable, Sendable {
    case HD_720P, HD_1080P, UHD_4K
}

public enum FrameRate: String, Codable, CaseIterable, Sendable {
    case FPS_30, FPS_60
}

public enum TrackType: String, Codable, CaseIterable, Sendable {
    case VIDEO, PIP_OVERLAY, AUDIO, TEXT, EFFECT
}

public enum SpeedCurvePreset: String, Codable, CaseIterable, Sendable {
    case NONE, MONTAGE, HERO, BULLET, JUMP_CUT
}

public enum TransitionType: String, Codable, CaseIterable, Sendable {
    case FADE, ZOOM, GLITCH, WHIP_PAN, CAMERA_SHAKE
}

public enum ClipAnimationType: String, Codable, CaseIterable, Sendable {
    case NONE, FADE_IN, SLIDE_UP, ZOOM_BURST, FADE_OUT, SLIDE_DOWN, DISSOLVE_OUT, BOUNCE_COMBO, PENDULUM, ZOOM_PULSE
}

public enum KeyframeProperty: String, Codable, CaseIterable, Sendable {
    case SCALE, POSITION_X, POSITION_Y, ROTATION, OPACITY
}

public enum KeyframeEasing: String, Codable, Sendable {
    case LINEAR, EASE_IN_OUT, SPRING
}

public enum VoiceChangerPreset: String, Codable, CaseIterable, Sendable {
    case NONE, CHIPMUNK, DEEP, ROBOT, STUDIO, LOFI_RADIO, ECHO_HALL
}

public enum BeatSyncDensity: String, Codable, CaseIterable, Sendable {
    case SPARSE, BALANCED, DENSE
}

public enum ColorFilterPreset: String, Codable, CaseIterable, Sendable {
    case NONE, CINEMATIC, VINTAGE, CYBERPUNK, MOODY
}

public enum MaskShape: String, Codable, CaseIterable, Sendable {
    case NONE, LINEAR, CIRCLE, MIRROR, FILMSTRIP
}

public enum BlendMode: String, Codable, CaseIterable, Sendable {
    case NORMAL, SCREEN, MULTIPLY, OVERLAY
}

public enum CaptionLanguageStyle: String, Codable, CaseIterable, Sendable {
    case ENGLISH, TAMIL, TANGLISH
}

public enum TrackingTarget: String, Codable, CaseIterable, Sendable {
    case FACE, BODY, OBJECT, CAMERA
}

public enum TextPreset: String, Codable, CaseIterable, Sendable {
    case BOLD_SUBTITLE, NEON_GLOW, SUNSET_REEL, CYBER_TAG, CLEAN_MINIMAL, TAMIL_HERO
}

public enum KineticTextAnimation: String, Codable, CaseIterable, Sendable {
    case NONE, POP_UP, TYPEWRITER, WAVE, GLITCH_IN, KARAOKE
}

public struct ExportSpec: Codable, Equatable, Sendable {
    public let resolution: VideoResolution
    public let frameRate: FrameRate
    public let bitrateMbps: Int
    public let includeCaptions: Bool
    public let includeWatermark: Bool
}

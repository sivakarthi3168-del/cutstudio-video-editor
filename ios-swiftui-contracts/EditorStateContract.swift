import Foundation
import Combine

// MARK: - Tool Categories & Decoupled Sheet Routing

public enum ToolCategory: String, CaseIterable, Identifiable, Sendable {
    case editTiming
    case transitionsMotion
    case audioBeatSync
    case visualsColorMasks
    case aiSmartTools
    case textStickersTemplates

    public var id: String { rawValue }
}

public enum ToolSheet: Equatable, Identifiable, Sendable {
    case editTiming
    case transitionsMotion
    case audioBeatSync
    case visualsColorMasks
    case aiSmartTools
    case textStickersTemplates

    public var id: String { String(describing: self) }
}

// MARK: - Unidirectional State Snapshot

public struct EditorUiState: Equatable, Sendable {
    public let project: ProjectGraph
    public let selectedClipId: String?
    public let playheadMs: Int64
    public let isPlaying: Bool
    public let isFullscreenPreview: Bool
    public let showSafeZoneGrid: Bool
    public let timelineZoomPxPerSec: Float
    public let magneticSnapEnabled: Bool
    public let activeSnapLineMs: Int64?
    public let activeCategory: ToolCategory
    public let activeSheet: ToolSheet?
    public let activeKeyframeProperty: KeyframeProperty
    public let isDoodleModeActive: Bool
    public let isVoiceoverRecording: Bool
    public let canUndo: Bool
    public let canRedo: Bool
    public let exportSpec: ExportSpec
    public let toastMessage: String?
}

// MARK: - Actions (1:1 parity with Kotlin sealed interface EditorAction)

public enum EditorAction: Sendable {
    // Top bar & project graph
    case updateTitle(String)
    case setAspectRatio(AspectRatio)
    case setResolution(VideoResolution)
    case setFrameRate(FrameRate)
    case undo
    case redo
    case confirmExport(ExportSpec)

    // Viewport
    case togglePlayPause
    case seekTo(timeMs: Int64, enableSnap: Bool)
    case toggleSafeZoneGrid
    case toggleFullscreenPreview
    case updateSelectedTransform(dx: Float, dy: Float, scale: Float, rotationDeg: Float)

    // Timeline
    case selectClip(String?)
    case setTimelineZoom(pxPerSec: Float)
    case toggleMagneticSnap
    case addBeatMarkerAtPlayhead
    case toggleTrackMute(trackId: String)
    case toggleTrackSolo(trackId: String)
    case toggleTrackLock(trackId: String)
    case trimClipStart(clipId: String, deltaMs: Int64)
    case trimClipEnd(clipId: String, deltaMs: Int64)

    // Tool dock & sheets
    case openCategorySheet(ToolCategory)
    case dismissSheet

    // 1. Edit & Timing + Media Import
    case splitAtPlayhead
    case deleteSelectedClip
    case duplicateSelectedClip
    case freezeFrameSelectedClip
    case toggleReverseSelectedClip
    case replaceSelectedClip
    case moveClipLeft
    case moveClipRight
    case updateSelectedCrop(zoom: Float?, offsetX: Float?, offsetY: Float?)
    case importVisualMedia(target: TrackType, uri: String, displayName: String, durationMs: Int64, isPhoto: Bool)
    case setClipSpeed(Float)
    case applySpeedCurve(SpeedCurvePreset)

    // 2. Transitions & Motion
    case applyTransition(TransitionType, durationMs: Int64)
    case applyAnimation(ClipAnimationType)
    case addOrUpdateKeyframe(KeyframeProperty, value: Float)
    case removeKeyframeAtPlayhead

    // 3. Audio, Mixer & Tamil BGM Pack
    case importAudioClip(uri: String, displayName: String, durationMs: Int64)
    case toggleVoiceoverRecording
    case setVoiceChanger(VoiceChangerPreset)
    case toggleNoiseReduction
    case extractAudioFromSelected
    case setAudioFade(fadeInMs: Int64?, fadeOutMs: Int64?)
    case setClipGainDb(Float)
    case setMasterVolume(Float)
    case setVolumeBoost(Float) // 1.0...2.0 (200%)
    case toggleLimiter(Bool)
    case toggleVoiceAutoDuck(Bool)
    case toggleBeatDucking(Bool, amount: Float?)
    case toggleBeatSync(BeatSyncDensity)
    case generateBeatsFromBpm(Int)
    case detectBeatsFromSelectedAudio

    // 4. Visuals, Color & Masks
    case applyColorFilter(ColorFilterPreset, intensity: Float)
    case updateColorAdjustments(ColorAdjustments)
    case updateChromaKey(ChromaKeyConfig)
    case applyMask(MaskConfig)
    case applyBlendMode(BlendMode)

    // 5. AI Smart Tools
    case runAutoCaptions(CaptionLanguageStyle)
    case toggleAiBackgroundRemover(Bool)
    case toggleMotionTracking(Bool, target: TrackingTarget)
    case toggleAutoReframe(Bool, ratio: AspectRatio)
    case toggleAiStabilizer(Bool)

    // 6. Text, Stickers, Doodle & Templates
    case addTextPreset(TextPreset)
    case setKineticTextAnimation(KineticTextAnimation)
    case addSticker(String)
    case toggleDoodleMode(Bool)
    case addDoodleStroke(DoodleStroke)
    case clearDoodles
    case applyReelTemplate(templateId: String)
}

// MARK: - Store & Layer 2 Engine Ports

@MainActor
public protocol EditorStoreProtocol: ObservableObject {
    var state: EditorUiState { get }
    func dispatch(_ action: EditorAction)
    func exportProjectJSON() throws -> Data
}

public protocol MediaRenderPort: Sendable {
    func requestPreviewFrame(project: ProjectGraph, playheadMs: Int64)
    func exportProject(project: ProjectGraph, spec: ExportSpec) async throws -> URL
}

public protocol AiProcessingPort: Sendable {
    func generateAutoCaptions(project: ProjectGraph, language: CaptionLanguageStyle) async throws -> [Clip]
    func detectBeats(audioClip: Clip, density: BeatSyncDensity) async throws -> [Int64]
}

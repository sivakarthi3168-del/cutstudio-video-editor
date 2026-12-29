package com.editor.ui.state

import com.editor.ui.model.AspectRatio
import com.editor.ui.model.AudioLibraryItem
import com.editor.ui.model.BeatSyncDensity
import com.editor.ui.model.BlendMode
import com.editor.ui.model.CaptionLanguageStyle
import com.editor.ui.model.Clip
import com.editor.ui.model.ClipAnimationType
import com.editor.ui.model.ColorAdjustments
import com.editor.ui.model.ColorFilterPreset
import com.editor.ui.model.DoodleStroke
import com.editor.ui.model.ExportSpec
import com.editor.ui.model.FrameRate
import com.editor.ui.model.KeyframeProperty
import com.editor.ui.model.KineticTextAnimation
import com.editor.ui.model.MaskShape
import com.editor.ui.model.ProjectGraph
import com.editor.ui.model.ReelTemplatePreset
import com.editor.ui.model.SpeedCurvePreset
import com.editor.ui.model.TextPreset
import com.editor.ui.model.ToolCategory
import com.editor.ui.model.ToolSheet
import com.editor.ui.model.TrackType
import com.editor.ui.model.TrackingTarget
import com.editor.ui.model.TransitionType
import com.editor.ui.model.VideoResolution
import com.editor.ui.model.VoiceChangerPreset

/**
 * Single source of truth rendered by all Layer 1 Jetpack Compose components.
 * Backed by an immutable JSON-serializable [ProjectGraph] with Undo/Redo history.
 */
data class EditorUiState(
    val project: ProjectGraph,
    val selectedClipId: String? = null,
    val selectedTrackId: String? = null,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isFullscreenPreview: Boolean = false,
    val showSafeZoneGrid: Boolean = true,
    val timelineZoomPxPerSec: Float = 84f,
    val magneticSnapEnabled: Boolean = true,
    val activeSnapLineMs: Long? = null,
    val activeCategory: ToolCategory = ToolCategory.EDIT_TIMING,
    val activeSheet: ToolSheet? = null,
    val activeKeyframeProperty: KeyframeProperty = KeyframeProperty.SCALE,
    val isDoodleModeActive: Boolean = false,
    val doodleBrushColorHex: String = "#22D3EE",
    val doodleBrushWidthDp: Float = 5f,
    val doodleEraserEnabled: Boolean = false,
    val isVoiceoverRecording: Boolean = false,
    val voiceoverElapsedMs: Long = 0L,
    val showExportDialog: Boolean = false,
    val isExporting: Boolean = false,
    val exportProgressLabel: String? = null,
    val exportSpec: ExportSpec = ExportSpec(VideoResolution.HD_1080P, FrameRate.FPS_60, bitrateMbps = 18),
    val lastExportStatus: String? = null,
    val showJsonInspector: Boolean = false,
    val toastMessage: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null,
    val musicLibrary: List<AudioLibraryItem> = emptyList(),
    val sfxLibrary: List<AudioLibraryItem> = emptyList(),
    val stickerLibrary: List<String> = emptyList(),
    val reelTemplates: List<ReelTemplatePreset> = emptyList()
) {
    val selectedClip: Clip?
        get() = selectedClipId?.let { project.findClip(it)?.second }

    val selectedTrackClips: List<Clip>
        get() = selectedClipId?.let { project.findClip(it)?.first?.clips }.orEmpty()

    val totalDurationMs: Long
        get() = project.totalDurationMs.coerceAtLeast(1_000L)
}

/**
 * Unidirectional intents dispatched from Compose views to [EditorViewModel].
 */
sealed interface EditorAction {
    // Project / Top bar
    data class UpdateTitle(val title: String) : EditorAction
    data class SetAspectRatio(val ratio: AspectRatio) : EditorAction
    data class SetResolution(val resolution: VideoResolution) : EditorAction
    data class SetFrameRate(val frameRate: FrameRate) : EditorAction
    data object Undo : EditorAction
    data object Redo : EditorAction
    data class ToggleExportDialog(val visible: Boolean) : EditorAction
    data class UpdateExportSpec(val spec: ExportSpec) : EditorAction
    data object ConfirmExport : EditorAction
    data class ToggleJsonInspector(val visible: Boolean) : EditorAction

    // Viewport / Playback
    data object TogglePlayPause : EditorAction
    data class SeekTo(val timeMs: Long, val enableSnap: Boolean = true) : EditorAction
    data class StepPlayback(val deltaMs: Long) : EditorAction
    data object ToggleSafeZoneGrid : EditorAction
    data object ToggleFullscreenPreview : EditorAction
    data class UpdateSelectedTransform(
        val offsetXDelta: Float = 0f,
        val offsetYDelta: Float = 0f,
        val scaleFactor: Float = 1f,
        val rotationDeltaDeg: Float = 0f
    ) : EditorAction

    // Timeline interactions
    data class SelectClip(val clipId: String?) : EditorAction
    data class SetTimelineZoom(val pxPerSec: Float) : EditorAction
    data object ToggleMagneticSnap : EditorAction
    data object AddBeatMarkerAtPlayhead : EditorAction
    data class ToggleTrackMute(val trackId: String) : EditorAction
    data class ToggleTrackSolo(val trackId: String) : EditorAction
    data class ToggleTrackLock(val trackId: String) : EditorAction
    data class ToggleTrackVisibility(val trackId: String) : EditorAction
    data class TrimClipStart(val clipId: String, val deltaMs: Long) : EditorAction
    data class TrimClipEnd(val clipId: String, val deltaMs: Long) : EditorAction

    // Tool dock & sheets
    data class OpenCategorySheet(val category: ToolCategory) : EditorAction
    data object DismissSheet : EditorAction

    // 1. Edit & Timing + Media Import
    data object SplitAtPlayhead : EditorAction
    data object DeleteSelectedClip : EditorAction
    data object DuplicateSelectedClip : EditorAction
    data object FreezeFrameSelectedClip : EditorAction
    data object ToggleReverseSelectedClip : EditorAction
    data object ReplaceSelectedClip : EditorAction
    data object MoveClipLeft : EditorAction
    data object MoveClipRight : EditorAction
    data class UpdateSelectedCrop(
        val cropZoom: Float? = null,
        val cropOffsetX: Float? = null,
        val cropOffsetY: Float? = null
    ) : EditorAction
    data class ImportVisualMedia(
        val targetTrackType: TrackType,
        val sourceUri: String,
        val displayName: String,
        val durationMs: Long,
        val isPhoto: Boolean,
        val mimeType: String? = null
    ) : EditorAction
    data class SetClipSpeed(val multiplier: Float) : EditorAction
    data class ApplySpeedCurve(val preset: SpeedCurvePreset) : EditorAction

    // 2. Transitions & Motion
    data class ApplyTransition(val type: TransitionType, val durationMs: Long = 500L) : EditorAction
    data class ApplyAnimation(val animation: ClipAnimationType) : EditorAction
    data class SelectKeyframeProperty(val property: KeyframeProperty) : EditorAction
    data class AddOrUpdateKeyframe(val property: KeyframeProperty, val value: Float) : EditorAction
    data object RemoveKeyframeAtPlayhead : EditorAction

    // 3. Audio & Beat Sync
    data class AddAudioItem(val item: AudioLibraryItem) : EditorAction
    data class ImportAudioClip(
        val sourceUri: String,
        val displayName: String,
        val durationMs: Long,
        val mimeType: String? = null,
        val waveformSamples: List<Float> = emptyList()
    ) : EditorAction
    data object ToggleVoiceoverRecording : EditorAction
    data class SetVoiceChanger(val preset: VoiceChangerPreset) : EditorAction
    data object ToggleNoiseReduction : EditorAction
    data object ExtractAudioFromSelected : EditorAction
    data class SetAudioFade(val fadeInMs: Long? = null, val fadeOutMs: Long? = null) : EditorAction
    data class SetAudioVolume(val volume: Float) : EditorAction
    data class SetClipGainDb(val gainDb: Float) : EditorAction
    data class SetMasterVolume(val volume: Float) : EditorAction
    data class SetVolumeBoost(val boost: Float) : EditorAction
    data class ToggleLimiter(val enabled: Boolean) : EditorAction
    data class ToggleVoiceAutoDuck(val enabled: Boolean) : EditorAction
    data class ToggleBeatDucking(val enabled: Boolean, val amount: Float? = null) : EditorAction
    data class ToggleBeatSync(val density: BeatSyncDensity) : EditorAction
    data class AddBgmPackPreset(val preset: com.editor.ui.audio.BgmPackPreset) : EditorAction
    data class GenerateBeatsFromBpm(val bpm: Int) : EditorAction
    data object DetectBeatsFromSelectedAudio : EditorAction

    // 4. Visuals, Color & Masks
    data class ApplyColorFilter(val filter: ColorFilterPreset, val intensity: Float = 0.8f) : EditorAction
    data class UpdateColorAdjustments(val adjustments: ColorAdjustments) : EditorAction
    data class UpdateChromaKey(
        val enabled: Boolean,
        val colorHex: String = "#00FF66",
        val similarity: Float = 0.4f,
        val smoothness: Float = 0.25f
    ) : EditorAction
    data class ApplyMask(val shape: MaskShape, val feather: Float = 0.15f, val inverted: Boolean = false) : EditorAction
    data class ApplyBlendMode(val blendMode: BlendMode) : EditorAction

    // 5. AI Smart Tools
    data class RunAutoCaptions(val language: CaptionLanguageStyle) : EditorAction
    data class ToggleAiBackgroundRemover(val enabled: Boolean, val feather: Float = 0.2f) : EditorAction
    data class ToggleMotionTracking(val enabled: Boolean, val target: TrackingTarget = TrackingTarget.FACE) : EditorAction
    data class ToggleAutoReframe(val enabled: Boolean, val ratio: AspectRatio = AspectRatio.RATIO_9_16) : EditorAction
    data class ToggleAiStabilizer(val enabled: Boolean, val strength: Float = 0.6f) : EditorAction

    // 6. Text, Stickers, Doodle & Templates
    data class AddTextPreset(val preset: TextPreset) : EditorAction
    data class SetKineticTextAnimation(val animation: KineticTextAnimation) : EditorAction
    data class AddSticker(val emoji: String) : EditorAction
    data class ToggleDoodleMode(val active: Boolean) : EditorAction
    data class SetDoodleBrush(val colorHex: String? = null, val widthDp: Float? = null, val eraser: Boolean? = null) : EditorAction
    data class AddDoodleStroke(val stroke: DoodleStroke) : EditorAction
    data object ClearDoodles : EditorAction
    data class ApplyReelTemplate(val template: ReelTemplatePreset) : EditorAction

    // Export status callbacks
    data class SetExportProgress(val isExporting: Boolean, val label: String? = null) : EditorAction
    data class ExportFinished(val status: String, val toast: String) : EditorAction

    // Feedback
    data object ClearToast : EditorAction
}

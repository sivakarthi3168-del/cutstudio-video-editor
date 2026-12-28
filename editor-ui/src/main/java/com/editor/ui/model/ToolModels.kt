package com.editor.ui.model

import kotlinx.serialization.Serializable

@Serializable
enum class AspectRatio(val label: String, val ratio: Float) {
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_1_1("1:1", 1f),
    RATIO_4_5("4:5", 4f / 5f)
}

@Serializable
enum class VideoResolution(val label: String, val shortEdgePx: Int) {
    HD_720P("720p", 720),
    HD_1080P("1080p", 1080),
    UHD_4K("4K", 2160)
}

@Serializable
enum class FrameRate(val fps: Int, val label: String) {
    FPS_30(30, "30fps"),
    FPS_60(60, "60fps")
}

@Serializable
enum class TrackType(val displayName: String, val shortLabel: String) {
    VIDEO("Video", "VID"),
    PIP_OVERLAY("PIP Overlay", "PIP"),
    AUDIO("Audio", "AUD"),
    TEXT("Text & Captions", "TXT"),
    EFFECT("Effects", "FX")
}

/** Six top-level tool dock categories. */
enum class ToolCategory(val title: String, val shortLabel: String) {
    EDIT_TIMING("Edit & Timing", "Edit"),
    TRANSITIONS_MOTION("Transitions & Motion", "Motion"),
    AUDIO_BEAT_SYNC("Audio & Beat Sync", "Audio"),
    VISUALS_COLOR_MASKS("Visuals, Color & Masks", "Color"),
    AI_SMART_TOOLS("AI Smart Tools", "AI Tools"),
    TEXT_STICKERS_TEMPLATES("Text, Stickers & Templates", "Text & FX")
}

/** Decoupled bottom sheet routing via sealed class so features plug in independently. */
sealed class ToolSheet(val category: ToolCategory, val title: String) {
    data object EditTiming : ToolSheet(ToolCategory.EDIT_TIMING, "Edit & Timing")
    data object TransitionsMotion : ToolSheet(ToolCategory.TRANSITIONS_MOTION, "Transitions & Motion")
    data object AudioBeatSync : ToolSheet(ToolCategory.AUDIO_BEAT_SYNC, "Audio & Beat Sync")
    data object VisualsColorMasks : ToolSheet(ToolCategory.VISUALS_COLOR_MASKS, "Visuals, Color & Masks")
    data object AiSmartTools : ToolSheet(ToolCategory.AI_SMART_TOOLS, "AI Smart Tools")
    data object TextStickersTemplates : ToolSheet(ToolCategory.TEXT_STICKERS_TEMPLATES, "Text, Stickers & Templates")

    companion object {
        fun forCategory(category: ToolCategory): ToolSheet = when (category) {
            ToolCategory.EDIT_TIMING -> EditTiming
            ToolCategory.TRANSITIONS_MOTION -> TransitionsMotion
            ToolCategory.AUDIO_BEAT_SYNC -> AudioBeatSync
            ToolCategory.VISUALS_COLOR_MASKS -> VisualsColorMasks
            ToolCategory.AI_SMART_TOOLS -> AiSmartTools
            ToolCategory.TEXT_STICKERS_TEMPLATES -> TextStickersTemplates
        }
    }
}

@Serializable
enum class SpeedCurvePreset(val label: String, val points: List<CurvePoint>) {
    NONE("Custom", listOf(CurvePoint(0f, 1f), CurvePoint(1f, 1f))),
    MONTAGE(
        "Montage",
        listOf(
            CurvePoint(0f, 0.9f),
            CurvePoint(0.25f, 3.2f),
            CurvePoint(0.45f, 0.6f),
            CurvePoint(0.7f, 2.8f),
            CurvePoint(1f, 0.9f)
        )
    ),
    HERO(
        "Hero",
        listOf(
            CurvePoint(0f, 1.0f),
            CurvePoint(0.3f, 2.8f),
            CurvePoint(0.55f, 0.35f),
            CurvePoint(0.75f, 2.5f),
            CurvePoint(1f, 1.0f)
        )
    ),
    BULLET(
        "Bullet",
        listOf(
            CurvePoint(0f, 1.6f),
            CurvePoint(0.35f, 0.25f),
            CurvePoint(0.65f, 0.25f),
            CurvePoint(1f, 2.0f)
        )
    ),
    JUMP_CUT(
        "Jump Cut",
        listOf(
            CurvePoint(0f, 2.2f),
            CurvePoint(0.2f, 0.7f),
            CurvePoint(0.5f, 4.0f),
            CurvePoint(0.8f, 0.7f),
            CurvePoint(1f, 2.2f)
        )
    )
}

@Serializable
enum class TransitionType(val label: String, val iconTag: String) {
    FADE("Fade", "fade"),
    ZOOM("Zoom", "zoom"),
    GLITCH("Glitch", "glitch"),
    WHIP_PAN("Whip Pan", "whip"),
    CAMERA_SHAKE("Shake", "shake")
}

@Serializable
enum class ClipAnimationType(val label: String, val group: AnimationGroup) {
    NONE("None", AnimationGroup.IN),
    FADE_IN("Fade In", AnimationGroup.IN),
    SLIDE_UP("Slide Up", AnimationGroup.IN),
    ZOOM_BURST("Zoom Burst", AnimationGroup.IN),
    FADE_OUT("Fade Out", AnimationGroup.OUT),
    SLIDE_DOWN("Slide Down", AnimationGroup.OUT),
    DISSOLVE_OUT("Dissolve", AnimationGroup.OUT),
    BOUNCE_COMBO("Bounce", AnimationGroup.COMBO),
    PENDULUM("Pendulum", AnimationGroup.COMBO),
    ZOOM_PULSE("Zoom Pulse", AnimationGroup.COMBO)
}

enum class AnimationGroup(val label: String) {
    IN("In"),
    OUT("Out"),
    COMBO("Combo")
}

@Serializable
enum class KeyframeProperty(val label: String, val defaultValue: Float, val min: Float, val max: Float) {
    SCALE("Scale", 1.0f, 0.2f, 3.0f),
    POSITION_X("Pos X", 0.0f, -1.0f, 1.0f),
    POSITION_Y("Pos Y", 0.0f, -1.0f, 1.0f),
    ROTATION("Rotate", 0.0f, -180f, 180f),
    OPACITY("Opacity", 1.0f, 0.0f, 1.0f)
}

@Serializable
enum class KeyframeEasing {
    LINEAR,
    EASE_IN_OUT,
    SPRING
}

@Serializable
enum class VoiceChangerPreset(val label: String) {
    NONE("Original"),
    CHIPMUNK("Chipmunk"),
    DEEP("Deep"),
    ROBOT("Robot"),
    STUDIO("Studio"),
    LOFI_RADIO("Radio"),
    ECHO_HALL("Echo")
}

@Serializable
enum class BeatSyncDensity(val label: String, val intervalMs: Long) {
    SPARSE("Sparse", 1200L),
    BALANCED("Beats 1", 650L),
    DENSE("Beats 2", 380L)
}

@Serializable
enum class ColorFilterPreset(val label: String, val tintHex: String) {
    NONE("Original", "#00000000"),
    CINEMATIC("Cinematic", "#33D97706"),
    VINTAGE("Vintage", "#3D92400E"),
    CYBERPUNK("Cyberpunk", "#40EC4899"),
    MOODY("Moody", "#4D1E293B")
}

@Serializable
enum class MaskShape(val label: String) {
    NONE("None"),
    LINEAR("Linear"),
    CIRCLE("Circle"),
    MIRROR("Mirror"),
    FILMSTRIP("Filmstrip")
}

@Serializable
enum class BlendMode(val label: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay")
}

@Serializable
enum class CaptionLanguageStyle(
    val label: String,
    val sampleLine: String,
    val accentHex: String
) {
    ENGLISH("English", "Watch this insane transition!", "#22D3EE"),
    TAMIL("தமிழ்", "இந்த எடிட் வேற லெவல்!", "#F59E0B"),
    TANGLISH("Tanglish", "Indha cut vera level machi!", "#EC4899")
}

@Serializable
enum class TrackingTarget(val label: String) {
    FACE("Face"),
    BODY("Body"),
    OBJECT("Object"),
    CAMERA("Camera")
}

@Serializable
enum class TextPreset(
    val label: String,
    val textColorHex: String,
    val strokeColorHex: String,
    val sample: String
) {
    BOLD_SUBTITLE("Bold Pop", "#FFFFFF", "#0B0D10", "BOLD HOOK"),
    NEON_GLOW("Neon Cyan", "#22D3EE", "#083344", "NEON VIBE"),
    SUNSET_REEL("Sunset", "#FBBF24", "#7C2D12", "GOLDEN HR"),
    CYBER_TAG("Cyber Pink", "#F472B6", "#3B0764", "DROP IT"),
    CLEAN_MINIMAL("Minimal", "#F3F4F6", "#1F2937", "Minimalist"),
    TAMIL_HERO("Mass Title", "#FACC15", "#111827", "MASS ENTRY")
}

@Serializable
enum class KineticTextAnimation(val label: String) {
    NONE("Static"),
    POP_UP("Pop Up"),
    TYPEWRITER("Typewriter"),
    WAVE("Wave"),
    GLITCH_IN("Glitch In"),
    KARAOKE("Karaoke")
}

@Serializable
data class AudioLibraryItem(
    val id: String,
    val title: String,
    val artistOrCategory: String,
    val durationMs: Long,
    val bpm: Int,
    val isSfx: Boolean
)

@Serializable
data class ReelTemplatePreset(
    val id: String,
    val title: String,
    val clipSlots: Int,
    val durationLabel: String,
    val aspectRatio: AspectRatio,
    val filter: ColorFilterPreset,
    val transition: TransitionType,
    val speedPreset: SpeedCurvePreset,
    val captionStyle: CaptionLanguageStyle,
    val tag: String
)

@Serializable
data class ExportSpec(
    val resolution: VideoResolution,
    val frameRate: FrameRate,
    val bitrateMbps: Int,
    val includeCaptions: Boolean = true,
    val includeWatermark: Boolean = false
)

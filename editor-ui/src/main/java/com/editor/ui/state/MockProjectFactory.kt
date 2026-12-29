package com.editor.ui.state

import com.editor.ui.model.AspectRatio
import com.editor.ui.model.AudioConfig
import com.editor.ui.model.AudioLibraryItem
import com.editor.ui.model.BeatSyncDensity
import com.editor.ui.model.BlendMode
import com.editor.ui.model.CaptionLanguageStyle
import com.editor.ui.model.Clip
import com.editor.ui.model.ClipAnimationType
import com.editor.ui.model.ClipTransform
import com.editor.ui.model.ColorFilterPreset
import com.editor.ui.model.FrameRate
import com.editor.ui.model.Keyframe
import com.editor.ui.model.KeyframeProperty
import com.editor.ui.model.KineticTextAnimation
import com.editor.ui.model.ProjectGraph
import com.editor.ui.model.ProjectSettings
import com.editor.ui.model.ReelTemplatePreset
import com.editor.ui.model.SpeedConfig
import com.editor.ui.model.SpeedCurvePreset
import com.editor.ui.model.TextOverlayConfig
import com.editor.ui.model.TextPreset
import com.editor.ui.model.Track
import com.editor.ui.model.TrackType
import com.editor.ui.model.TransitionConfig
import com.editor.ui.model.TransitionType
import com.editor.ui.model.VideoResolution
import com.editor.ui.model.VisualConfig
import kotlin.math.abs
import kotlin.math.sin

object MockProjectFactory {

    fun createSampleProject(): ProjectGraph {
        val mainVideoClips = listOf(
            Clip(
                id = "vid_1",
                trackType = TrackType.VIDEO,
                label = "Marina Golden Hour",
                sourceUri = "mock://media/marina_sunset.mp4",
                startMs = 0L,
                durationMs = 3_600L,
                sourceDurationMs = 8_000L,
                accentHex = "#0EA5E9",
                transitionOut = TransitionConfig(TransitionType.WHIP_PAN, durationMs = 450L),
                speed = SpeedConfig(multiplier = 1.0f, curvePreset = SpeedCurvePreset.HERO, curveControlPoints = SpeedCurvePreset.HERO.points),
                visual = VisualConfig(filter = ColorFilterPreset.CINEMATIC, filterIntensity = 0.75f),
                keyframes = listOf(
                    Keyframe("kf_v1_0", 0L, KeyframeProperty.SCALE, 1.0f),
                    Keyframe("kf_v1_1", 1_800L, KeyframeProperty.SCALE, 1.18f),
                    Keyframe("kf_v1_2", 3_200L, KeyframeProperty.SCALE, 1.05f)
                ),
                thumbnailSeeds = listOf(11, 12, 13, 14, 15, 16)
            ),
            Clip(
                id = "vid_2",
                trackType = TrackType.VIDEO,
                label = "Street Drift B-Roll",
                sourceUri = "mock://media/drift_broll.mp4",
                startMs = 3_600L,
                durationMs = 3_200L,
                sourceDurationMs = 6_500L,
                accentHex = "#6366F1",
                transitionOut = TransitionConfig(TransitionType.GLITCH, durationMs = 350L),
                visual = VisualConfig(filter = ColorFilterPreset.CYBERPUNK, filterIntensity = 0.65f),
                keyframes = listOf(
                    Keyframe("kf_v2_0", 400L, KeyframeProperty.ROTATION, 0f),
                    Keyframe("kf_v2_1", 2_000L, KeyframeProperty.ROTATION, 4f)
                ),
                thumbnailSeeds = listOf(21, 22, 23, 24, 25)
            ),
            Clip(
                id = "vid_3",
                trackType = TrackType.VIDEO,
                label = "Crowd Hype Finale",
                sourceUri = "mock://media/crowd_hype.mp4",
                startMs = 6_800L,
                durationMs = 2_800L,
                sourceDurationMs = 5_000L,
                accentHex = "#14B8A6",
                thumbnailSeeds = listOf(31, 32, 33, 34)
            )
        )

        val pipClips = listOf(
            Clip(
                id = "pip_1",
                trackType = TrackType.PIP_OVERLAY,
                label = "Reaction Cam PIP",
                sourceUri = "mock://media/reaction_cam.mp4",
                startMs = 1_400L,
                durationMs = 4_400L,
                sourceDurationMs = 7_000L,
                accentHex = "#F97316",
                transform = ClipTransform(
                    offsetX = 0.24f,
                    offsetY = -0.22f,
                    scale = 0.85f,
                    boxWidthRatio = 0.34f,
                    boxHeightRatio = 0.22f
                ),
                keyframes = listOf(
                    Keyframe("kf_p1_0", 0L, KeyframeProperty.OPACITY, 0.2f),
                    Keyframe("kf_p1_1", 600L, KeyframeProperty.OPACITY, 1.0f),
                    Keyframe("kf_p1_2", 3_800L, KeyframeProperty.POSITION_X, 0.24f)
                ),
                visual = VisualConfig(blendMode = BlendMode.NORMAL),
                thumbnailSeeds = listOf(41, 42, 43, 44)
            )
        )

        val audioClips = listOf(
            Clip(
                id = "aud_1",
                trackType = TrackType.AUDIO,
                label = "Anirudh-Style Trap Beat",
                sourceUri = "mock://audio/trap_beat_128bpm.wav",
                startMs = 0L,
                durationMs = 9_600L,
                sourceDurationMs = 18_000L,
                accentHex = "#22D3EE",
                audioRouteId = "route_trk_aud_aud_1",
                audio = AudioConfig(
                    volume = 0.9f,
                    fadeInMs = 300L,
                    fadeOutMs = 600L,
                    beatSyncEnabled = true,
                    beatSyncDensity = BeatSyncDensity.BALANCED,
                    beatDuckingEnabled = false
                ),
                waveformSamples = generateWaveform(seed = 7, count = 96)
            ),
            Clip(
                id = "aud_sfx_1",
                trackType = TrackType.AUDIO,
                label = "Whoosh Hit SFX",
                sourceUri = "mock://audio/whoosh_hit.wav",
                startMs = 3_350L,
                durationMs = 900L,
                sourceDurationMs = 900L,
                accentHex = "#F472B6",
                audioRouteId = "route_trk_aud_aud_sfx_1",
                audio = AudioConfig(volume = 0.78f),
                waveformSamples = generateWaveform(seed = 19, count = 24)
            )
        )

        val textClips = listOf(
            Clip(
                id = "txt_1",
                trackType = TrackType.TEXT,
                label = "Indha cut vera level!",
                sourceUri = "text://preset/bold",
                startMs = 400L,
                durationMs = 2_800L,
                accentHex = "#FACC15",
                transform = ClipTransform(offsetX = 0f, offsetY = 0.26f, scale = 1.0f, boxWidthRatio = 0.76f, boxHeightRatio = 0.14f),
                textOverlay = TextOverlayConfig(
                    text = "Indha cut vera level!",
                    preset = TextPreset.BOLD_SUBTITLE,
                    kineticAnimation = KineticTextAnimation.KARAOKE,
                    colorHex = "#FFFFFF",
                    strokeColorHex = "#0B0D10",
                    isCaption = true,
                    captionLanguage = CaptionLanguageStyle.TANGLISH
                )
            ),
            Clip(
                id = "txt_2",
                trackType = TrackType.TEXT,
                label = "MASS DROP 🔥",
                sourceUri = "text://preset/hero",
                startMs = 3_750L,
                durationMs = 2_600L,
                accentHex = "#EC4899",
                transform = ClipTransform(offsetX = 0f, offsetY = 0.22f, scale = 1.05f, boxWidthRatio = 0.68f, boxHeightRatio = 0.14f),
                textOverlay = TextOverlayConfig(
                    text = "MASS DROP 🔥",
                    preset = TextPreset.CYBER_TAG,
                    kineticAnimation = KineticTextAnimation.POP_UP,
                    colorHex = "#F472B6",
                    strokeColorHex = "#3B0764"
                )
            )
        )

        val effectClips = listOf(
            Clip(
                id = "fx_1",
                trackType = TrackType.EFFECT,
                label = "RGB Split Flash",
                sourceUri = "fx://glitch/rgb_split",
                startMs = 3_150L,
                durationMs = 1_450L,
                accentHex = "#A855F7",
                animation = AnimationConfigStub.glitchCombo()
            ),
            Clip(
                id = "fx_2",
                trackType = TrackType.EFFECT,
                label = "Film Grain Glow",
                sourceUri = "fx://cinematic/grain",
                startMs = 5_800L,
                durationMs = 3_100L,
                accentHex = "#8B5CF6"
            )
        )

        val beatMarkers = generateBeatMarkers(totalMs = 9_600L, intervalMs = BeatSyncDensity.BALANCED.intervalMs)

        return ProjectGraph(
            projectId = "proj_chennai_reel_01",
            title = "Night Drive Reel",
            settings = ProjectSettings(
                aspectRatio = AspectRatio.RATIO_9_16,
                resolution = VideoResolution.HD_1080P,
                frameRate = FrameRate.FPS_60
            ),
            tracks = listOf(
                Track("trk_fx", TrackType.EFFECT, "Effects", effectClips, orderIndex = 0),
                Track("trk_txt", TrackType.TEXT, "Text & CC", textClips, orderIndex = 1),
                Track("trk_pip", TrackType.PIP_OVERLAY, "PIP", pipClips, orderIndex = 2),
                Track("trk_vid", TrackType.VIDEO, "Main Video", mainVideoClips, orderIndex = 3),
                Track("trk_aud", TrackType.AUDIO, "Audio", audioClips, orderIndex = 4)
            ),
            beatMarkersMs = beatMarkers,
            updatedAtEpochMs = 1_766_940_000_000L
        )
    }

    private object AnimationConfigStub {
        fun glitchCombo() = com.editor.ui.model.AnimationConfig(
            comboAnimation = ClipAnimationType.ZOOM_PULSE
        )
    }

    fun generateWaveform(seed: Int, count: Int): List<Float> =
        List(count) { idx ->
            val wave1 = sin((idx + seed) * 0.43).toFloat()
            val wave2 = sin((idx * 1.7 + seed * 2) * 0.21).toFloat()
            val accent = if (idx % 8 == 0) 0.35f else 0f
            (0.22f + abs(wave1 * 0.42f + wave2 * 0.28f) + accent).coerceIn(0.12f, 1.0f)
        }

    fun generateBeatMarkers(totalMs: Long, intervalMs: Long): List<Long> {
        val list = mutableListOf<Long>()
        var t = intervalMs
        while (t < totalMs) {
            list.add(t)
            t += intervalMs
        }
        return list
    }

    fun sampleMusicLibrary(): List<AudioLibraryItem> = listOf(
        AudioLibraryItem("mus_1", "Neon Drift Phonk", "Trending • 132 BPM", 12_000L, 132, false),
        AudioLibraryItem("mus_2", "Madras Lo-Fi Sunset", "Chill • 90 BPM", 15_000L, 90, false),
        AudioLibraryItem("mus_3", "Bass Drop Anthem", "EDM • 128 BPM", 10_000L, 128, false),
        AudioLibraryItem("mus_4", "Midnight Synthwave", "Retro • 110 BPM", 14_000L, 110, false)
    )

    fun sampleSfxLibrary(): List<AudioLibraryItem> = listOf(
        AudioLibraryItem("sfx_1", "Whip Whoosh", "Transition", 650L, 0, true),
        AudioLibraryItem("sfx_2", "Bass Boom", "Impact", 1_100L, 0, true),
        AudioLibraryItem("sfx_3", "Camera Shutter", "UI", 350L, 0, true),
        AudioLibraryItem("sfx_4", "Record Scratch", "FX", 800L, 0, true),
        AudioLibraryItem("sfx_5", "Crowd Cheer", "Ambience", 1_800L, 0, true)
    )

    fun sampleStickers(): List<String> = listOf(
        "🔥", "⚡", "🎬", "✨", "🚀", "💥", "💯", "🎧", "😎", "❤️", "🎯", "👑", "🌟", "📸", "🎵", "🦋"
    )

    fun sampleReelTemplates(): List<ReelTemplatePreset> = listOf(
        ReelTemplatePreset(
            id = "tpl_beat_montage",
            title = "Beat Drop Montage",
            clipSlots = 6,
            durationLabel = "12s",
            aspectRatio = AspectRatio.RATIO_9_16,
            filter = ColorFilterPreset.CYBERPUNK,
            transition = TransitionType.WHIP_PAN,
            speedPreset = SpeedCurvePreset.MONTAGE,
            captionStyle = CaptionLanguageStyle.TANGLISH,
            tag = "TRENDING"
        ),
        ReelTemplatePreset(
            id = "tpl_tamil_mass",
            title = "Mass Slow-Mo Intro",
            clipSlots = 4,
            durationLabel = "10s",
            aspectRatio = AspectRatio.RATIO_9_16,
            filter = ColorFilterPreset.CINEMATIC,
            transition = TransitionType.ZOOM,
            speedPreset = SpeedCurvePreset.HERO,
            captionStyle = CaptionLanguageStyle.TAMIL,
            tag = "HOT"
        ),
        ReelTemplatePreset(
            id = "tpl_vintage_travel",
            title = "Golden Hour Diary",
            clipSlots = 5,
            durationLabel = "15s",
            aspectRatio = AspectRatio.RATIO_4_5,
            filter = ColorFilterPreset.VINTAGE,
            transition = TransitionType.FADE,
            speedPreset = SpeedCurvePreset.BULLET,
            captionStyle = CaptionLanguageStyle.ENGLISH,
            tag = "AESTHETIC"
        )
    )

    fun createInitialState(): EditorUiState {
        val project = createSampleProject()
        return EditorUiState(
            project = project,
            selectedClipId = "vid_1",
            selectedTrackId = "trk_vid",
            playheadMs = 1_650L,
            musicLibrary = sampleMusicLibrary(),
            sfxLibrary = sampleSfxLibrary(),
            stickerLibrary = sampleStickers(),
            reelTemplates = sampleReelTemplates()
        )
    }
}

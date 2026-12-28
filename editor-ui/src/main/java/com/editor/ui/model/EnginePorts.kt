package com.editor.ui.model

/**
 * Layer 2 engine ports decoupled from Layer 1 Compose UI.
 * Real MediaCodec/OpenGL/Vulkan/AVFoundation and on-device AI runners bind here later.
 */
interface MediaRenderPort {
    fun requestPreviewFrame(project: ProjectGraph, playheadMs: Long)
    suspend fun exportProject(project: ProjectGraph, spec: ExportSpec): Result<String>
}

interface AiProcessingPort {
    suspend fun generateAutoCaptions(
        project: ProjectGraph,
        language: CaptionLanguageStyle
    ): List<Clip>

    suspend fun detectBeats(audioClip: Clip, density: BeatSyncDensity): List<Long>
}

interface AudioRecorderPort {
    fun startRecording()
    fun stopRecording(): AudioLibraryItem?
}

/** Lightweight default no-op/stub implementations for immediate UI interactivity. */
class StubMediaRenderPort : MediaRenderPort {
    override fun requestPreviewFrame(project: ProjectGraph, playheadMs: Long) = Unit

    override suspend fun exportProject(project: ProjectGraph, spec: ExportSpec): Result<String> =
        Result.success(
            "exports/${project.title.lowercase().replace(" ", "_")}_${spec.resolution.label}_${spec.frameRate.fps}fps.mp4"
        )
}

class StubAiProcessingPort : AiProcessingPort {
    override suspend fun generateAutoCaptions(
        project: ProjectGraph,
        language: CaptionLanguageStyle
    ): List<Clip> {
        val lines = when (language) {
            CaptionLanguageStyle.ENGLISH -> listOf(
                "Watch this insane beat drop",
                "Zooming right into the sunset",
                "One-tap reel magic!"
            )
            CaptionLanguageStyle.TAMIL -> listOf(
                "இந்த பீட் டிராப் பாருங்க!",
                "செம்ம ஜூம் ட்ரான்சிஷன்",
                "வேற லெவல் ரீல்ஸ் எடிட்!"
            )
            CaptionLanguageStyle.TANGLISH -> listOf(
                "Indha beat drop paarunga!",
                "Semma smooth zoom transition",
                "Vera level reels edit machi!"
            )
        }
        return lines.mapIndexed { idx, line ->
            Clip(
                id = "ai_cap_${language.name.lowercase()}_$idx",
                trackType = TrackType.TEXT,
                label = line,
                sourceUri = "generated://caption/$idx",
                startMs = idx * 2400L + 200L,
                durationMs = 2100L,
                accentHex = language.accentHex,
                textOverlay = TextOverlayConfig(
                    text = line,
                    preset = if (language == CaptionLanguageStyle.TAMIL) {
                        TextPreset.TAMIL_HERO
                    } else {
                        TextPreset.BOLD_SUBTITLE
                    },
                    kineticAnimation = KineticTextAnimation.KARAOKE,
                    colorHex = "#FFFFFF",
                    strokeColorHex = "#0B0D10",
                    isCaption = true,
                    captionLanguage = language
                )
            )
        }
    }

    override suspend fun detectBeats(audioClip: Clip, density: BeatSyncDensity): List<Long> {
        val markers = mutableListOf<Long>()
        var t = audioClip.startMs + density.intervalMs
        while (t < audioClip.endMs) {
            markers.add(t)
            t += density.intervalMs
        }
        return markers
    }
}

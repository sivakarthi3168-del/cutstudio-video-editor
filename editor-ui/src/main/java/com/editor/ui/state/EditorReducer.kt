package com.editor.ui.state

import com.editor.ui.model.AnimationConfig
import com.editor.ui.model.AnimationGroup
import com.editor.ui.model.AudioConfig
import com.editor.ui.model.CaptionLanguageStyle
import com.editor.ui.model.ChromaKeyConfig
import com.editor.ui.model.Clip
import com.editor.ui.model.ClipTransform
import com.editor.ui.model.Keyframe
import com.editor.ui.model.KeyframeProperty
import com.editor.ui.model.MaskConfig
import com.editor.ui.model.ProjectGraph
import com.editor.ui.model.SpeedConfig
import com.editor.ui.model.SpeedCurvePreset
import com.editor.ui.model.TextOverlayConfig
import com.editor.ui.model.ToolSheet
import com.editor.ui.model.TrackType
import com.editor.ui.model.TransitionConfig
import kotlin.math.abs

data class ReductionResult(
    val state: EditorUiState,
    val history: HistoryStack
)

/**
 * Pure deterministic reducer translating [EditorAction] intents into updated
 * [EditorUiState] + [HistoryStack] snapshots. Zero Android dependencies.
 */
object EditorReducer {
    private const val MIN_CLIP_DURATION_MS = 400L
    private const val SNAP_THRESHOLD_MS = 140L

    private var idCounter = 100
    private fun nextId(prefix: String): String {
        idCounter += 1
        return "${prefix}_$idCounter"
    }

    fun reduce(
        state: EditorUiState,
        history: HistoryStack,
        action: EditorAction
    ): ReductionResult = reduceInternal(state, history, action)

    private fun reduceInternal(
        state: EditorUiState,
        history: HistoryStack,
        action: EditorAction
    ): ReductionResult {
        val currentHistory = history
        fun keep(nextState: EditorUiState) = ReductionResult(nextState, currentHistory)
        return when (action) {
        is EditorAction.Undo -> {
            val undone = history.undo(state.project)
            if (undone == null) {
                ReductionResult(state.copy(toastMessage = "Nothing to undo"), history)
            } else {
                val (project, nextHistory) = undone
                ReductionResult(
                    state.syncHistory(project, nextHistory, "Undid ${history.nextUndoLabel.orEmpty()}"),
                    nextHistory
                )
            }
        }

        is EditorAction.Redo -> {
            val redone = history.redo(state.project)
            if (redone == null) {
                ReductionResult(state.copy(toastMessage = "Nothing to redo"), history)
            } else {
                val (project, nextHistory) = redone
                ReductionResult(
                    state.syncHistory(project, nextHistory, "Redid ${history.nextRedoLabel.orEmpty()}"),
                    nextHistory
                )
            }
        }

        is EditorAction.UpdateTitle -> commit(
            state,
            history,
            label = "Rename project",
            toast = null,
            nextProject = state.project.copy(title = action.title.ifBlank { "Untitled Project" })
        )

        is EditorAction.SetAspectRatio -> commit(
            state,
            history,
            label = "Aspect ratio ${action.ratio.label}",
            toast = "Canvas set to ${action.ratio.label}",
            nextProject = state.project.copy(
                settings = state.project.settings.copy(aspectRatio = action.ratio)
            )
        )

        is EditorAction.SetResolution -> commit(
            state,
            history,
            label = "Resolution ${action.resolution.label}",
            toast = "Resolution set to ${action.resolution.label}",
            nextProject = state.project.copy(
                settings = state.project.settings.copy(resolution = action.resolution)
            )
        )

        is EditorAction.SetFrameRate -> commit(
            state,
            history,
            label = "Frame rate ${action.frameRate.label}",
            toast = "Frame rate set to ${action.frameRate.label}",
            nextProject = state.project.copy(
                settings = state.project.settings.copy(frameRate = action.frameRate)
            )
        )

        is EditorAction.ToggleExportDialog ->
            keep(state.copy(showExportDialog = action.visible))

        is EditorAction.UpdateExportSpec ->
            keep(state.copy(exportSpec = action.spec))

        is EditorAction.ConfirmExport -> {
            val file = "exports/${state.project.title.lowercase().replace(" ", "_")}_${state.exportSpec.resolution.label}_${state.exportSpec.frameRate.fps}fps.mp4"
            keep(
                state.copy(
                    showExportDialog = false,
                    lastExportStatus = "Ready: $file",
                    toastMessage = "Export queued: ${state.exportSpec.resolution.label} @ ${state.exportSpec.frameRate.label}"
                )
            )
        }

        is EditorAction.ToggleJsonInspector ->
            keep(state.copy(showJsonInspector = action.visible))

        is EditorAction.TogglePlayPause ->
            keep(state.copy(isPlaying = !state.isPlaying))

        is EditorAction.SeekTo -> {
            val maxMs = state.totalDurationMs
            val raw = action.timeMs.coerceIn(0L, maxMs)
            val snapTarget = if (action.enableSnap && state.magneticSnapEnabled) {
                findSnapTarget(state.project, raw)
            } else {
                null
            }
            val snapped = snapTarget ?: raw
            keep(
                state.copy(
                    playheadMs = snapped,
                    activeSnapLineMs = snapTarget
                )
            )
        }

        is EditorAction.StepPlayback -> {
            val maxMs = state.totalDurationMs
            val next = state.playheadMs + action.deltaMs
            if (next >= maxMs) {
                keep(state.copy(playheadMs = 0L, isPlaying = false))
            } else {
                keep(state.copy(playheadMs = next.coerceAtLeast(0L)))
            }
        }

        is EditorAction.ToggleSafeZoneGrid ->
            keep(state.copy(showSafeZoneGrid = !state.showSafeZoneGrid))

        is EditorAction.ToggleFullscreenPreview ->
            keep(state.copy(isFullscreenPreview = !state.isFullscreenPreview))

        is EditorAction.UpdateSelectedTransform -> {
            val clipId = state.selectedClipId ?: return keep(state)
            val updated = state.project.updateClip(clipId) { clip ->
                val t = clip.transform
                clip.copy(
                    transform = t.copy(
                        offsetX = (t.offsetX + action.offsetXDelta).coerceIn(-0.85f, 0.85f),
                        offsetY = (t.offsetY + action.offsetYDelta).coerceIn(-0.85f, 0.85f),
                        scale = (t.scale * action.scaleFactor).coerceIn(0.25f, 3.0f),
                        rotationDeg = ((t.rotationDeg + action.rotationDeltaDeg + 180f) % 360f) - 180f
                    )
                )
            }
            keep(state.copy(project = updated))
        }

        is EditorAction.SelectClip -> {
            val trackId = action.clipId?.let { state.project.findClip(it)?.first?.id }
            keep(state.copy(selectedClipId = action.clipId, selectedTrackId = trackId))
        }

        is EditorAction.SetTimelineZoom ->
            keep(state.copy(timelineZoomPxPerSec = action.pxPerSec.coerceIn(32f, 240f)))

        is EditorAction.ToggleMagneticSnap ->
            keep(
                state.copy(
                    magneticSnapEnabled = !state.magneticSnapEnabled,
                    activeSnapLineMs = null,
                    toastMessage = if (!state.magneticSnapEnabled) "Magnetic snap ON" else "Magnetic snap OFF"
                )
            )

        is EditorAction.AddBeatMarkerAtPlayhead -> {
            val beatMs = state.playheadMs.coerceAtLeast(0L)
            val alreadyNear = state.project.beatMarkersMs.any { abs(it - beatMs) < 120L }
            val nextMarkers = if (alreadyNear) {
                state.project.beatMarkersMs.filterNot { abs(it - beatMs) < 120L }
            } else {
                (state.project.beatMarkersMs + beatMs).sorted()
            }
            commit(
                state,
                history,
                label = if (alreadyNear) "Remove beat" else "Add beat",
                toast = if (alreadyNear) "Removed beat marker" else "Beat marker added at ${beatMs}ms",
                nextProject = state.project.copy(beatMarkersMs = nextMarkers)
            )
        }

        is EditorAction.ToggleTrackMute -> commit(
            state,
            history,
            label = "Toggle track mute",
            toast = null,
            nextProject = state.project.updateTrack(action.trackId) { it.copy(isMuted = !it.isMuted) }
        )

        is EditorAction.ToggleTrackSolo -> commit(
            state,
            history,
            label = "Toggle track solo",
            toast = null,
            nextProject = state.project.updateTrack(action.trackId) { it.copy(isSolo = !it.isSolo) }
        )

        is EditorAction.ToggleTrackLock -> commit(
            state,
            history,
            label = "Toggle track lock",
            toast = null,
            nextProject = state.project.updateTrack(action.trackId) { it.copy(isLocked = !it.isLocked) }
        )

        is EditorAction.ToggleTrackVisibility -> commit(
            state,
            history,
            label = "Toggle track visibility",
            toast = null,
            nextProject = state.project.updateTrack(action.trackId) { it.copy(isVisible = !it.isVisible) }
        )

        is EditorAction.TrimClipStart -> {
            val found = state.project.findClip(action.clipId) ?: return keep(state)
            val clip = found.second
            val newStart = (clip.startMs + action.deltaMs).coerceIn(0L, clip.endMs - MIN_CLIP_DURATION_MS)
            val appliedDelta = newStart - clip.startMs
            val next = state.project.updateClip(clip.id) {
                it.copy(
                    startMs = newStart,
                    durationMs = (it.durationMs - appliedDelta).coerceAtLeast(MIN_CLIP_DURATION_MS),
                    sourceTrimInMs = (it.sourceTrimInMs + appliedDelta).coerceAtLeast(0L)
                )
            }
            commit(state, history, "Trim start", null, next)
        }

        is EditorAction.TrimClipEnd -> {
            val found = state.project.findClip(action.clipId) ?: return keep(state)
            val clip = found.second
            val newDuration = (clip.durationMs + action.deltaMs).coerceIn(MIN_CLIP_DURATION_MS, 20_000L)
            val next = state.project.updateClip(clip.id) { it.copy(durationMs = newDuration) }
            commit(state, history, "Trim end", null, next)
        }

        is EditorAction.OpenCategorySheet -> {
            val nextSheet = if (state.activeSheet?.category == action.category) {
                null
            } else {
                ToolSheet.forCategory(action.category)
            }
            keep(
                state.copy(
                    activeCategory = action.category,
                    activeSheet = nextSheet,
                    isDoodleModeActive = if (nextSheet != ToolSheet.TextStickersTemplates) false else state.isDoodleModeActive
                )
            )
        }

        is EditorAction.DismissSheet ->
            keep(state.copy(activeSheet = null, isDoodleModeActive = false))

        // 1. Edit & Timing
        is EditorAction.SplitAtPlayhead -> reduceSplit(state, history)
        is EditorAction.DeleteSelectedClip -> reduceDelete(state, history)
        is EditorAction.DuplicateSelectedClip -> reduceDuplicate(state, history)
        is EditorAction.FreezeFrameSelectedClip -> reduceFreezeFrame(state, history)
        is EditorAction.ToggleReverseSelectedClip -> mutateSelectedClip(
            state, history, "Reverse clip", "Reverse toggled"
        ) { it.copy(isReversed = !it.isReversed) }

        is EditorAction.ReplaceSelectedClip -> mutateSelectedClip(
            state, history, "Replace clip", "Clip media swapped with placeholder take"
        ) {
            it.copy(
                label = if (it.label.endsWith("(Take 2)")) it.label.removeSuffix(" (Take 2)") else "${it.label} (Take 2)",
                sourceUri = "${it.sourceUri}?v=2",
                accentHex = if (it.accentHex == "#0EA5E9") "#10B981" else "#0EA5E9"
            )
        }

        is EditorAction.MoveClipLeft -> reduceReorder(state, history, direction = -1)
        is EditorAction.MoveClipRight -> reduceReorder(state, history, direction = 1)

        is EditorAction.UpdateSelectedCrop -> mutateSelectedClip(
            state, history, "Crop frame", null
        ) {
            val t = it.transform
            it.copy(
                transform = t.copy(
                    cropZoom = (action.cropZoom ?: t.cropZoom).coerceIn(1.0f, 3.0f),
                    cropOffsetX = (action.cropOffsetX ?: t.cropOffsetX).coerceIn(-1f, 1f),
                    cropOffsetY = (action.cropOffsetY ?: t.cropOffsetY).coerceIn(-1f, 1f)
                )
            )
        }

        is EditorAction.ImportVisualMedia -> {
            val targetTrack = state.project.tracks.firstOrNull { it.type == action.targetTrackType }
                ?: return keep(state.copy(toastMessage = "No ${action.targetTrackType.shortLabel} track found"))
            val safeDur = if (action.isPhoto) 3_000L else action.durationMs.coerceIn(500L, 120_000L)
            val startAt = if (action.targetTrackType == TrackType.VIDEO) {
                targetTrack.clips.maxOfOrNull { it.endMs } ?: 0L
            } else {
                state.playheadMs.coerceAtLeast(0L)
            }
            val accent = when (action.targetTrackType) {
                TrackType.VIDEO -> if (action.isPhoto) "#38BDF8" else "#0EA5E9"
                TrackType.PIP_OVERLAY -> "#F97316"
                TrackType.EFFECT -> "#A855F7"
                else -> "#22D3EE"
            }
            val newId = nextId(action.targetTrackType.shortLabel.lowercase())
            val imported = Clip(
                id = newId,
                trackType = action.targetTrackType,
                label = action.displayName.ifBlank { if (action.isPhoto) "Imported Photo" else "Imported Video" },
                sourceUri = action.sourceUri,
                startMs = startAt,
                durationMs = safeDur,
                sourceDurationMs = safeDur,
                accentHex = accent,
                mimeType = action.mimeType,
                isPhoto = action.isPhoto,
                isImportedMedia = true,
                audioRouteId = if (!action.isPhoto) "route_${targetTrack.id}_$newId" else null,
                transform = when (action.targetTrackType) {
                    TrackType.PIP_OVERLAY -> ClipTransform(
                        offsetX = 0.22f,
                        offsetY = -0.20f,
                        scale = 0.85f,
                        boxWidthRatio = 0.36f,
                        boxHeightRatio = 0.24f
                    )
                    TrackType.EFFECT -> ClipTransform(boxWidthRatio = 0.9f, boxHeightRatio = 0.9f)
                    else -> ClipTransform()
                }
            )
            val next = state.project.updateTrack(targetTrack.id) {
                it.copy(isVisible = true, clips = (it.clips + imported).sortedBy { c -> c.startMs })
            }
            val kind = if (action.isPhoto) "photo" else "video"
            commit(
                state,
                history,
                label = "Import $kind",
                toast = "Added $kind to ${action.targetTrackType.shortLabel}",
                nextProject = next,
                selectedClipId = imported.id
            )
        }

        is EditorAction.SetClipSpeed -> mutateSelectedClip(
            state, history, "Speed ${"%.1f".format(action.multiplier)}x",
            "Speed set to ${"%.1f".format(action.multiplier)}x"
        ) {
            val clamped = action.multiplier.coerceIn(0.25f, 4.0f)
            it.copy(
                speed = SpeedConfig(
                    multiplier = clamped,
                    curvePreset = SpeedCurvePreset.NONE,
                    curveControlPoints = SpeedCurvePreset.NONE.points
                )
            )
        }

        is EditorAction.ApplySpeedCurve -> mutateSelectedClip(
            state, history, "Curve ${action.preset.label}",
            "Applied ${action.preset.label} speed curve"
        ) {
            it.copy(
                speed = SpeedConfig(
                    multiplier = 1.0f,
                    curvePreset = action.preset,
                    curveControlPoints = action.preset.points
                )
            )
        }

        // 2. Transitions & Motion
        is EditorAction.ApplyTransition -> mutateSelectedClip(
            state, history, "Transition ${action.type.label}",
            "Applied ${action.type.label} transition"
        ) {
            it.copy(transitionOut = TransitionConfig(action.type, action.durationMs.coerceIn(150L, 1_500L)))
        }

        is EditorAction.ApplyAnimation -> mutateSelectedClip(
            state, history, "Animation ${action.animation.label}",
            "Applied ${action.animation.label} (${action.animation.group.label})"
        ) {
            val nextAnim: AnimationConfig = when (action.animation.group) {
                AnimationGroup.IN -> it.animation.copy(inAnimation = action.animation)
                AnimationGroup.OUT -> it.animation.copy(outAnimation = action.animation)
                AnimationGroup.COMBO -> it.animation.copy(comboAnimation = action.animation)
            }
            it.copy(animation = nextAnim)
        }

        is EditorAction.SelectKeyframeProperty ->
            keep(state.copy(activeKeyframeProperty = action.property))

        is EditorAction.AddOrUpdateKeyframe -> {
            val clipId = state.selectedClipId ?: return keep(state.copy(toastMessage = "Select a clip first"))
            val clip = state.selectedClip ?: return keep(state)
            val relativeMs = (state.playheadMs - clip.startMs).coerceIn(0L, clip.durationMs)
            val next = state.project.updateClip(clipId) { target ->
                val filtered = target.keyframes.filterNot {
                    it.property == action.property && abs(it.timeOffsetMs - relativeMs) < 90L
                }
                val added = Keyframe(
                    id = nextId("kf"),
                    timeOffsetMs = relativeMs,
                    property = action.property,
                    value = action.value.coerceIn(action.property.min, action.property.max)
                )
                target.copy(keyframes = (filtered + added).sortedBy { it.timeOffsetMs })
            }
            commit(state, history, "Add keyframe", "Keyframe added for ${action.property.label}", next)
        }

        is EditorAction.RemoveKeyframeAtPlayhead -> {
            val clip = state.selectedClip ?: return keep(state)
            val relativeMs = (state.playheadMs - clip.startMs).coerceIn(0L, clip.durationMs)
            val next = state.project.updateClip(clip.id) { target ->
                target.copy(
                    keyframes = target.keyframes.filterNot {
                        it.property == state.activeKeyframeProperty && abs(it.timeOffsetMs - relativeMs) < 160L
                    }
                )
            }
            commit(state, history, "Remove keyframe", "Removed ${state.activeKeyframeProperty.label} keyframe", next)
        }

        // 3. Audio & Beat Sync
        is EditorAction.AddAudioItem -> {
            val audioTrack = state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }
                ?: return keep(state)
            val newClip = Clip(
                id = nextId(if (action.item.isSfx) "sfx" else "aud"),
                trackType = TrackType.AUDIO,
                label = action.item.title,
                sourceUri = "mock://audio/${action.item.id}.wav",
                startMs = state.playheadMs.coerceAtLeast(0L),
                durationMs = action.item.durationMs.coerceAtMost(8_000L),
                accentHex = if (action.item.isSfx) "#F472B6" else "#22D3EE",
                audio = AudioConfig(volume = 0.85f),
                waveformSamples = MockProjectFactory.generateWaveform(action.item.id.hashCode(), 48)
            )
            val next = state.project.updateTrack(audioTrack.id) {
                it.copy(clips = (it.clips + newClip).sortedBy { c -> c.startMs })
            }
            commit(
                state, history, "Add ${action.item.title}",
                "Added ${action.item.title} to Audio track", next, selectedClipId = newClip.id
            )
        }

        is EditorAction.ToggleVoiceoverRecording -> {
            if (!state.isVoiceoverRecording) {
                keep(
                    state.copy(
                        isVoiceoverRecording = true,
                        voiceoverElapsedMs = 0L,
                        toastMessage = "Voiceover recording started (mic stub)"
                    )
                )
            } else {
                val audioTrack = state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }
                if (audioTrack == null) {
                    keep(state.copy(isVoiceoverRecording = false))
                } else {
                    val dur = state.voiceoverElapsedMs.coerceAtLeast(1_600L)
                    val voClip = Clip(
                        id = nextId("vo"),
                        trackType = TrackType.AUDIO,
                        label = "Voiceover Take",
                        sourceUri = "mock://voiceover/take.wav",
                        startMs = state.playheadMs,
                        durationMs = dur,
                        accentHex = "#FB7185",
                        audio = AudioConfig(volume = 1.0f, noiseReductionEnabled = true),
                        waveformSamples = MockProjectFactory.generateWaveform(dur.toInt(), 36)
                    )
                    val next = state.project.updateTrack(audioTrack.id) {
                        it.copy(clips = (it.clips + voClip).sortedBy { c -> c.startMs })
                    }
                    commit(
                        state.copy(isVoiceoverRecording = false, voiceoverElapsedMs = 0L),
                        history, "Record voiceover", "Voiceover clip added", next, selectedClipId = voClip.id
                    )
                }
            }
        }

        is EditorAction.SetVoiceChanger -> mutateAudioTarget(
            state, history, "Voice ${action.preset.label}",
            "Voice changer: ${action.preset.label}"
        ) { it.copy(voiceChanger = action.preset) }

        is EditorAction.ToggleNoiseReduction -> mutateAudioTarget(
            state, history, "Noise reduction",
            "Noise reduction toggled"
        ) { it.copy(noiseReductionEnabled = !it.noiseReductionEnabled) }

        is EditorAction.ExtractAudioFromSelected -> {
            val videoClip = state.selectedClip ?: return keep(state.copy(toastMessage = "Select a video clip"))
            val audioTrack = state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }
                ?: return keep(state)
            val extracted = Clip(
                id = nextId("ext_aud"),
                trackType = TrackType.AUDIO,
                label = "${videoClip.label} (Audio)",
                sourceUri = "${videoClip.sourceUri}#audio",
                startMs = videoClip.startMs,
                durationMs = videoClip.durationMs,
                accentHex = "#34D399",
                audio = AudioConfig(volume = 1.0f, isExtractedAudio = true),
                waveformSamples = MockProjectFactory.generateWaveform(videoClip.id.hashCode(), 48)
            )
            val next = state.project.updateTrack(audioTrack.id) {
                it.copy(clips = (it.clips + extracted).sortedBy { c -> c.startMs })
            }
            commit(
                state, history, "Extract audio",
                "Extracted audio from ${videoClip.label}", next, selectedClipId = extracted.id
            )
        }

        is EditorAction.SetAudioFade -> mutateAudioTarget(
            state, history, "Adjust audio fade", null
        ) {
            it.copy(
                fadeInMs = action.fadeInMs ?: it.fadeInMs,
                fadeOutMs = action.fadeOutMs ?: it.fadeOutMs
            )
        }

        is EditorAction.SetAudioVolume -> mutateAudioTarget(
            state, history, "Adjust audio volume", null
        ) { it.copy(volume = action.volume.coerceIn(0f, 2.0f)) }

        is EditorAction.ImportAudioClip -> {
            val audioTrack = state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }
                ?: return keep(state.copy(toastMessage = "No AUD track found"))
            val safeDur = action.durationMs.coerceIn(600L, 120_000L)
            val newId = nextId("imp_aud")
            val waves = if (action.waveformSamples.isNotEmpty()) {
                action.waveformSamples
            } else {
                MockProjectFactory.generateWaveform(action.sourceUri.hashCode(), 64)
            }
            val imported = Clip(
                id = newId,
                trackType = TrackType.AUDIO,
                label = action.displayName.ifBlank { "Imported Audio" },
                sourceUri = action.sourceUri,
                startMs = state.playheadMs.coerceAtLeast(0L),
                durationMs = safeDur,
                sourceDurationMs = safeDur,
                accentHex = "#22D3EE",
                mimeType = action.mimeType ?: "audio/*",
                isImportedMedia = true,
                audioRouteId = "route_${audioTrack.id}_$newId",
                audio = AudioConfig(volume = 1.0f, fadeInMs = 150L, fadeOutMs = 250L),
                waveformSamples = waves
            )
            val next = state.project.updateTrack(audioTrack.id) {
                it.copy(
                    isMuted = false,
                    clips = (it.clips + imported).sortedBy { c -> c.startMs }
                )
            }
            commit(
                state, history, "Import audio",
                "Routed ${imported.label} to AUD mixer", next, selectedClipId = imported.id
            )
        }

        is EditorAction.SetMasterVolume -> commit(
            state,
            history,
            label = "Master volume",
            toast = null,
            nextProject = state.project.copy(
                audioMixer = state.project.audioMixer.copy(
                    masterVolume = action.volume.coerceIn(0f, 1.0f)
                )
            )
        )

        is EditorAction.SetVolumeBoost -> commit(
            state,
            history,
            label = "Volume boost",
            toast = null,
            nextProject = state.project.copy(
                audioMixer = state.project.audioMixer.copy(
                    volumeBoost = action.boost.coerceIn(1.0f, 2.0f)
                )
            )
        )

        is EditorAction.ToggleBeatDucking -> commit(
            state,
            history,
            label = "Beat ducking",
            toast = if (action.enabled) "Beat ducking enabled" else "Beat ducking off",
            nextProject = state.project.copy(
                audioMixer = state.project.audioMixer.copy(
                    beatDuckingEnabled = action.enabled,
                    beatDuckingAmount = action.amount?.coerceIn(0.1f, 0.85f)
                        ?: state.project.audioMixer.beatDuckingAmount
                )
            )
        )

        is EditorAction.SetClipGainDb -> mutateAudioTarget(
            state, history, "Clip gain dB", null
        ) { it.copy(gainDb = action.gainDb.coerceIn(-12f, 12f)) }

        is EditorAction.ToggleLimiter -> commit(
            state,
            history,
            label = "Audio limiter",
            toast = if (action.enabled) "Limiter/Compressor ON" else "Limiter/Compressor OFF",
            nextProject = state.project.copy(
                audioMixer = state.project.audioMixer.copy(limiterEnabled = action.enabled)
            )
        )

        is EditorAction.ToggleVoiceAutoDuck -> commit(
            state,
            history,
            label = "Voice auto-duck",
            toast = if (action.enabled) "Auto-ducking BGM on voice/SFX" else "Voice auto-duck OFF",
            nextProject = state.project.copy(
                audioMixer = state.project.audioMixer.copy(voiceAutoDuckEnabled = action.enabled)
            )
        )

        is EditorAction.AddBgmPackPreset -> {
            val audioTrack = state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }
                ?: return keep(state.copy(toastMessage = "No AUD track found"))
            val preset = action.preset
            val newId = nextId("tbp")
            val waveforms = com.editor.ui.audio.AudioSynthesizer.generatePreviewWaveform(
                preset = preset.synthPreset,
                durationMs = preset.durationMs,
                count = if (preset.isSfx) 32 else 88
            )
            val clip = Clip(
                id = newId,
                trackType = TrackType.AUDIO,
                label = preset.title,
                sourceUri = "preset://tamil_pack/${preset.id}",
                startMs = state.playheadMs.coerceAtLeast(0L),
                durationMs = preset.durationMs,
                sourceDurationMs = preset.durationMs,
                accentHex = preset.accentHex,
                audioRouteId = "route_${audioTrack.id}_$newId",
                audio = AudioConfig(
                    volume = if (preset.isSfx) 0.9f else 0.85f,
                    fadeInMs = if (preset.isSfx) 30L else 220L,
                    fadeOutMs = if (preset.isSfx) 120L else 400L,
                    isVoiceOrSfx = preset.isSfx,
                    bpm = preset.bpm
                ),
                waveformSamples = waveforms
            )
            val nextBeats = if (preset.bpm > 0) {
                com.editor.ui.audio.TamilBgmBeatPack.generateBeatsFromBpm(
                    startMs = clip.startMs,
                    endMs = clip.endMs,
                    bpm = preset.bpm
                )
            } else {
                state.project.beatMarkersMs
            }
            val next = state.project
                .updateTrack(audioTrack.id) {
                    it.copy(isMuted = false, clips = (it.clips + clip).sortedBy { c -> c.startMs })
                }
                .copy(beatMarkersMs = nextBeats)
            commit(
                state,
                history,
                label = "Add ${preset.title}",
                toast = if (preset.bpm > 0) "Added ${preset.title} (${preset.bpm} BPM synced)" else "Added ${preset.title}",
                nextProject = next,
                selectedClipId = clip.id
            )
        }

        is EditorAction.GenerateBeatsFromBpm -> {
            val markers = com.editor.ui.audio.TamilBgmBeatPack.generateBeatsFromBpm(
                startMs = 0L,
                endMs = state.totalDurationMs,
                bpm = action.bpm
            )
            commit(
                state,
                history,
                label = "Beat grid ${action.bpm} BPM",
                toast = "Generated ${markers.size} beats @ ${action.bpm} BPM",
                nextProject = state.project.copy(beatMarkersMs = markers)
            )
        }

        is EditorAction.DetectBeatsFromSelectedAudio -> {
            val audioClip = state.selectedClip?.takeIf { it.trackType == TrackType.AUDIO }
                ?: state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }?.clips?.firstOrNull()
                ?: return keep(state.copy(toastMessage = "Add an audio clip first"))
            val detected = com.editor.ui.audio.TamilBgmBeatPack.detectBeatsFromWaveform(
                samples = audioClip.waveformSamples,
                startMs = audioClip.startMs,
                durationMs = audioClip.durationMs
            )
            if (detected.isEmpty()) {
                return keep(state.copy(toastMessage = "No strong energy peaks detected"))
            }
            commit(
                state,
                history,
                label = "Detect beat peaks",
                toast = "Detected ${detected.size} energy peaks on ${audioClip.label}",
                nextProject = state.project.copy(beatMarkersMs = detected)
            )
        }

        is EditorAction.ToggleBeatSync -> {
            val markers = MockProjectFactory.generateBeatMarkers(
                totalMs = state.totalDurationMs,
                intervalMs = action.density.intervalMs
            )
            val next = state.project.copy(beatMarkersMs = markers)
            commit(
                state, history, "Beat sync ${action.density.label}",
                "Synced ${markers.size} beat markers (${action.density.label})", next
            )
        }

        // 4. Visuals, Color & Masks
        is EditorAction.ApplyColorFilter -> mutateSelectedClip(
            state, history, "Filter ${action.filter.label}",
            "Filter: ${action.filter.label}"
        ) {
            it.copy(visual = it.visual.copy(filter = action.filter, filterIntensity = action.intensity))
        }

        is EditorAction.UpdateColorAdjustments -> mutateSelectedClip(
            state, history, "Color adjust", null
        ) {
            it.copy(visual = it.visual.copy(adjustments = action.adjustments))
        }

        is EditorAction.UpdateChromaKey -> mutateSelectedClip(
            state, history, "Chroma key",
            if (action.enabled) "Chroma key enabled" else "Chroma key disabled"
        ) {
            it.copy(
                visual = it.visual.copy(
                    chromaKey = ChromaKeyConfig(
                        enabled = action.enabled,
                        keyColorHex = action.colorHex,
                        similarity = action.similarity,
                        smoothness = action.smoothness
                    )
                )
            )
        }

        is EditorAction.ApplyMask -> mutateSelectedClip(
            state, history, "Mask ${action.shape.label}",
            "Mask: ${action.shape.label}"
        ) {
            it.copy(
                visual = it.visual.copy(
                    mask = MaskConfig(shape = action.shape, feather = action.feather, inverted = action.inverted)
                )
            )
        }

        is EditorAction.ApplyBlendMode -> mutateSelectedClip(
            state, history, "Blend ${action.blendMode.label}",
            "Blend mode: ${action.blendMode.label}"
        ) {
            it.copy(visual = it.visual.copy(blendMode = action.blendMode))
        }

        // 5. AI Smart Tools
        is EditorAction.RunAutoCaptions -> reduceAutoCaptions(state, history, action.language)

        is EditorAction.ToggleAiBackgroundRemover -> mutateSelectedClip(
            state, history, "AI BG remover",
            if (action.enabled) "AI Background Remover enabled" else "AI Background Remover off"
        ) {
            it.copy(ai = it.ai.copy(backgroundRemoved = action.enabled, backgroundFeather = action.feather))
        }

        is EditorAction.ToggleMotionTracking -> mutateSelectedClip(
            state, history, "Motion tracking",
            if (action.enabled) "Tracking ${action.target.label}" else "Motion tracking off"
        ) {
            it.copy(ai = it.ai.copy(motionTrackingEnabled = action.enabled, motionTrackingTarget = action.target))
        }

        is EditorAction.ToggleAutoReframe -> {
            val nextProj = state.project.copy(
                settings = if (action.enabled) {
                    state.project.settings.copy(aspectRatio = action.ratio)
                } else {
                    state.project.settings
                }
            )
            val clipId = state.selectedClipId
            val finalProj = if (clipId != null) {
                nextProj.updateClip(clipId) {
                    it.copy(ai = it.ai.copy(autoReframeEnabled = action.enabled, autoReframeRatio = action.ratio))
                }
            } else {
                nextProj
            }
            commit(
                state, history, "Auto reframe",
                if (action.enabled) "Auto Reframe active (${action.ratio.label})" else "Auto Reframe off",
                finalProj
            )
        }

        is EditorAction.ToggleAiStabilizer -> mutateSelectedClip(
            state, history, "AI Stabilizer",
            if (action.enabled) "AI Stabilizer active" else "AI Stabilizer off"
        ) {
            it.copy(ai = it.ai.copy(stabilizerEnabled = action.enabled, stabilizerStrength = action.strength))
        }

        // 6. Text, Stickers, Doodle & Templates
        is EditorAction.AddTextPreset -> {
            val textTrack = state.project.tracks.firstOrNull { it.type == TrackType.TEXT }
                ?: return keep(state)
            val clip = Clip(
                id = nextId("txt"),
                trackType = TrackType.TEXT,
                label = action.preset.sample,
                sourceUri = "text://preset/${action.preset.name.lowercase()}",
                startMs = state.playheadMs,
                durationMs = 2_400L,
                accentHex = action.preset.textColorHex,
                transform = ClipTransform(offsetX = 0f, offsetY = 0.12f, boxWidthRatio = 0.7f, boxHeightRatio = 0.14f),
                textOverlay = TextOverlayConfig(
                    text = action.preset.sample,
                    preset = action.preset,
                    colorHex = action.preset.textColorHex,
                    strokeColorHex = action.preset.strokeColorHex
                )
            )
            val next = state.project.updateTrack(textTrack.id) {
                it.copy(clips = (it.clips + clip).sortedBy { c -> c.startMs })
            }
            commit(
                state, history, "Add text ${action.preset.label}",
                "Added ${action.preset.label} text", next, selectedClipId = clip.id
            )
        }

        is EditorAction.SetKineticTextAnimation -> {
            val clip = state.selectedClip
            val overlay = clip?.textOverlay
                ?: return keep(state.copy(toastMessage = "Select a text clip for kinetic animation"))
            val next = state.project.updateClip(clip.id) {
                it.copy(textOverlay = overlay.copy(kineticAnimation = action.animation))
            }
            commit(
                state, history, "Kinetic ${action.animation.label}",
                "Text motion: ${action.animation.label}", next
            )
        }

        is EditorAction.AddSticker -> {
            val textTrack = state.project.tracks.firstOrNull { it.type == TrackType.TEXT }
                ?: return keep(state)
            val clip = Clip(
                id = nextId("stk"),
                trackType = TrackType.TEXT,
                label = "Sticker ${action.emoji}",
                sourceUri = "sticker://${action.emoji}",
                startMs = state.playheadMs,
                durationMs = 2_200L,
                accentHex = "#F59E0B",
                transform = ClipTransform(offsetX = 0.18f, offsetY = -0.1f, scale = 1.0f, boxWidthRatio = 0.24f, boxHeightRatio = 0.18f),
                stickerEmoji = action.emoji
            )
            val next = state.project.updateTrack(textTrack.id) {
                it.copy(clips = (it.clips + clip).sortedBy { c -> c.startMs })
            }
            commit(
                state, history, "Add sticker ${action.emoji}",
                "Placed ${action.emoji} sticker", next, selectedClipId = clip.id
            )
        }

        is EditorAction.ToggleDoodleMode ->
            keep(
                state.copy(
                    isDoodleModeActive = action.active,
                    toastMessage = if (action.active) "Draw directly on preview canvas" else "Doodle mode off"
                )
            )

        is EditorAction.SetDoodleBrush ->
            keep(
                state.copy(
                    doodleBrushColorHex = action.colorHex ?: state.doodleBrushColorHex,
                    doodleBrushWidthDp = action.widthDp ?: state.doodleBrushWidthDp,
                    doodleEraserEnabled = action.eraser ?: state.doodleEraserEnabled
                )
            )

        is EditorAction.AddDoodleStroke -> commit(
            state,
            history,
            label = "Doodle stroke",
            toast = null,
            nextProject = state.project.copy(doodleStrokes = state.project.doodleStrokes + action.stroke)
        )

        is EditorAction.ClearDoodles -> commit(
            state,
            history,
            label = "Clear doodles",
            toast = "Cleared doodle layer",
            nextProject = state.project.copy(doodleStrokes = emptyList())
        )

        is EditorAction.ApplyReelTemplate -> {
            val tpl = action.template
            val next = state.project.copy(
                activeTemplateId = tpl.id,
                settings = state.project.settings.copy(aspectRatio = tpl.aspectRatio),
                tracks = state.project.tracks.map { track ->
                    if (track.type == TrackType.VIDEO) {
                        track.copy(
                            clips = track.clips.map { clip ->
                                clip.copy(
                                    visual = clip.visual.copy(filter = tpl.filter),
                                    transitionOut = TransitionConfig(tpl.transition, 420L),
                                    speed = SpeedConfig(
                                        multiplier = 1.0f,
                                        curvePreset = tpl.speedPreset,
                                        curveControlPoints = tpl.speedPreset.points
                                    ),
                                    ai = clip.ai.copy(captionLanguage = tpl.captionStyle)
                                )
                            }
                        )
                    } else {
                        track
                    }
                }
            )
            commit(state, history, "Template ${tpl.title}", "Applied template: ${tpl.title}", next)
        }

        is EditorAction.SetExportProgress ->
            keep(state.copy(isExporting = action.isExporting, exportProgressLabel = action.label))

        is EditorAction.ExportFinished ->
            keep(
                state.copy(
                    isExporting = false,
                    exportProgressLabel = null,
                    showExportDialog = false,
                    lastExportStatus = action.status,
                    toastMessage = action.toast
                )
            )

        is EditorAction.ClearToast -> keep(state.copy(toastMessage = null))
        }
    }

    private fun reduceReorder(state: EditorUiState, history: HistoryStack, direction: Int): ReductionResult {
        val found = state.selectedClipId?.let { state.project.findClip(it) }
            ?: return noHistory(state.copy(toastMessage = "Select a clip to reorder"), history)
        val (track, clip) = found
        val sorted = track.clips.sortedBy { it.startMs }
        val idx = sorted.indexOfFirst { it.id == clip.id }
        val targetIdx = idx + direction
        if (idx < 0 || targetIdx !in sorted.indices) {
            return noHistory(
                state.copy(toastMessage = if (direction < 0) "Already first on track" else "Already last on track"),
                history
            )
        }
        val reordered = sorted.toMutableList()
        val temp = reordered[idx]
        reordered[idx] = reordered[targetIdx]
        reordered[targetIdx] = temp

        // Repack clips sequentially if main video track, otherwise swap startMs
        val packed = if (track.type == TrackType.VIDEO) {
            var cursor = sorted.first().startMs
            reordered.map { c ->
                val placed = c.copy(startMs = cursor)
                cursor += c.durationMs
                placed
            }
        } else {
            val aStart = sorted[idx].startMs
            val bStart = sorted[targetIdx].startMs
            reordered.mapIndexed { i, c ->
                when (i) {
                    idx -> c.copy(startMs = aStart)
                    targetIdx -> c.copy(startMs = bStart)
                    else -> c
                }
            }.sortedBy { it.startMs }
        }
        val next = state.project.updateTrack(track.id) { it.copy(clips = packed) }
        return commit(
            state,
            history,
            label = "Reorder clip",
            toast = if (direction < 0) "Moved clip earlier" else "Moved clip later",
            nextProject = next,
            selectedClipId = clip.id
        )
    }

    private fun reduceSplit(state: EditorUiState, history: HistoryStack): ReductionResult {
        val found = state.selectedClipId?.let { state.project.findClip(it) }
            ?: return noHistory(state.copy(toastMessage = "Select a clip to split"), history)
        val (track, clip) = found
        val splitPoint = state.playheadMs
        if (splitPoint <= clip.startMs + MIN_CLIP_DURATION_MS || splitPoint >= clip.endMs - MIN_CLIP_DURATION_MS) {
            return noHistory(state.copy(toastMessage = "Move playhead inside the clip to split"), history)
        }
        val firstDur = splitPoint - clip.startMs
        val secondDur = clip.durationMs - firstDur
        val first = clip.copy(durationMs = firstDur)
        val second = clip.copy(
            id = nextId("split"),
            startMs = splitPoint,
            durationMs = secondDur,
            sourceTrimInMs = clip.sourceTrimInMs + firstDur,
            label = "${clip.label} (2)"
        )
        val next = state.project.updateTrack(track.id) { tr ->
            tr.copy(
                clips = tr.clips.flatMap { if (it.id == clip.id) listOf(first, second) else listOf(it) }
                    .sortedBy { it.startMs }
            )
        }
        return commit(state, history, "Split clip", "Split clip at playhead", next, selectedClipId = second.id)
    }

    private fun reduceDelete(state: EditorUiState, history: HistoryStack): ReductionResult {
        val found = state.selectedClipId?.let { state.project.findClip(it) }
            ?: return noHistory(state.copy(toastMessage = "Select a clip to delete"), history)
        val (track, clip) = found
        val next = state.project.updateTrack(track.id) { tr ->
            tr.copy(clips = tr.clips.filterNot { it.id == clip.id })
        }
        val fallbackSelection = next.tracks.flatMap { it.clips }.firstOrNull()?.id
        return commit(
            state, history, "Delete ${clip.label}",
            "Deleted ${clip.label}", next, selectedClipId = fallbackSelection
        )
    }

    private fun reduceDuplicate(state: EditorUiState, history: HistoryStack): ReductionResult {
        val found = state.selectedClipId?.let { state.project.findClip(it) }
            ?: return noHistory(state.copy(toastMessage = "Select a clip to duplicate"), history)
        val (track, clip) = found
        val dup = clip.copy(
            id = nextId("dup"),
            startMs = clip.endMs,
            label = "${clip.label} Copy"
        )
        val next = state.project.updateTrack(track.id) { tr ->
            tr.copy(clips = (tr.clips + dup).sortedBy { it.startMs })
        }
        return commit(state, history, "Duplicate clip", "Duplicated ${clip.label}", next, selectedClipId = dup.id)
    }

    private fun reduceFreezeFrame(state: EditorUiState, history: HistoryStack): ReductionResult {
        val found = state.selectedClipId?.let { state.project.findClip(it) }
            ?: return noHistory(state.copy(toastMessage = "Select a clip to freeze"), history)
        val (track, clip) = found
        val freezeClip = clip.copy(
            id = nextId("frz"),
            label = "${clip.label} Freeze",
            startMs = clip.endMs,
            durationMs = 1_500L,
            isFrozenFrame = true,
            accentHex = "#38BDF8"
        )
        val next = state.project.updateTrack(track.id) { tr ->
            tr.copy(clips = (tr.clips + freezeClip).sortedBy { it.startMs })
        }
        return commit(
            state, history, "Freeze frame",
            "Inserted 1.5s freeze frame", next, selectedClipId = freezeClip.id
        )
    }

    private fun reduceAutoCaptions(
        state: EditorUiState,
        history: HistoryStack,
        language: CaptionLanguageStyle
    ): ReductionResult {
        val textTrack = state.project.tracks.firstOrNull { it.type == TrackType.TEXT }
            ?: return noHistory(state, history)
        val sampleLines = when (language) {
            CaptionLanguageStyle.ENGLISH -> listOf(
                "Watch this insane beat drop",
                "Zooming right into the sunset",
                "One-tap reel magic!"
            )
            CaptionLanguageStyle.TAMIL -> listOf(
                "இந்த பீட் டிராப் பாருங்க!",
                "செம்ம ஜூம் ட்ரான்சிஷன்",
                "வேற லெவல் ரீல்ஸ்!"
            )
            CaptionLanguageStyle.TANGLISH -> listOf(
                "Indha beat drop paarunga!",
                "Semma smooth transition",
                "Vera level edit machi!"
            )
        }
        val nonCaptionClips = textTrack.clips.filterNot { it.textOverlay?.isCaption == true }
        val generated = sampleLines.mapIndexed { idx, line ->
            Clip(
                id = nextId("cap"),
                trackType = TrackType.TEXT,
                label = line,
                sourceUri = "ai://caption/${language.name.lowercase()}/$idx",
                startMs = 300L + idx * 2_600L,
                durationMs = 2_300L,
                accentHex = language.accentHex,
                transform = ClipTransform(offsetX = 0f, offsetY = 0.28f, boxWidthRatio = 0.78f, boxHeightRatio = 0.14f),
                textOverlay = TextOverlayConfig(
                    text = line,
                    isCaption = true,
                    captionLanguage = language,
                    colorHex = "#FFFFFF",
                    strokeColorHex = "#0B0D10"
                )
            )
        }
        val next = state.project.updateTrack(textTrack.id) {
            it.copy(clips = (nonCaptionClips + generated).sortedBy { c -> c.startMs })
        }
        return commit(
            state, history, "Auto captions (${language.label})",
            "Generated ${generated.size} ${language.label} captions", next, selectedClipId = generated.firstOrNull()?.id
        )
    }

    private fun mutateSelectedClip(
        state: EditorUiState,
        history: HistoryStack,
        label: String,
        toast: String?,
        transform: (Clip) -> Clip
    ): ReductionResult {
        val clipId = state.selectedClipId ?: return noHistory(state.copy(toastMessage = "Select a clip first"), history)
        val next = state.project.updateClip(clipId, transform)
        return commit(state, history, label, toast, next)
    }

    private fun mutateAudioTarget(
        state: EditorUiState,
        history: HistoryStack,
        label: String,
        toast: String?,
        transform: (AudioConfig) -> AudioConfig
    ): ReductionResult {
        val targetId = state.selectedClip?.takeIf { it.trackType == TrackType.AUDIO }?.id
            ?: state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }?.clips?.firstOrNull()?.id
            ?: return noHistory(state.copy(toastMessage = "Add an audio clip first"), history)
        val next = state.project.updateClip(targetId) { it.copy(audio = transform(it.audio)) }
        return commit(state, history, label, toast, next)
    }

    private fun findSnapTarget(project: ProjectGraph, timeMs: Long): Long? {
        val candidates = buildList {
            add(0L)
            addAll(project.beatMarkersMs)
            project.tracks.forEach { track ->
                track.clips.forEach { clip ->
                    add(clip.startMs)
                    add(clip.endMs)
                }
            }
        }
        return candidates.minByOrNull { abs(it - timeMs) }
            ?.takeIf { abs(it - timeMs) <= SNAP_THRESHOLD_MS }
    }

    private fun commit(
        state: EditorUiState,
        history: HistoryStack,
        label: String,
        toast: String?,
        nextProject: ProjectGraph,
        selectedClipId: String? = state.selectedClipId
    ): ReductionResult {
        val nextHistory = history.push(state.project, label)
        val nextState = state.syncHistory(nextProject, nextHistory, toast).copy(selectedClipId = selectedClipId)
        return ReductionResult(nextState, nextHistory)
    }

    private fun noHistory(state: EditorUiState, history: HistoryStack): ReductionResult =
        ReductionResult(state, history)

    private fun EditorUiState.syncHistory(
        project: ProjectGraph,
        history: HistoryStack,
        toast: String?
    ): EditorUiState = copy(
        project = project,
        canUndo = history.canUndo,
        canRedo = history.canRedo,
        undoLabel = history.nextUndoLabel,
        redoLabel = history.nextRedoLabel,
        toastMessage = toast ?: toastMessage
    )
}

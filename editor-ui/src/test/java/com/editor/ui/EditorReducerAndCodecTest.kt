package com.editor.ui

import com.editor.ui.model.AspectRatio
import com.editor.ui.model.BeatSyncDensity
import com.editor.ui.model.BlendMode
import com.editor.ui.model.CaptionLanguageStyle
import com.editor.ui.model.ClipAnimationType
import com.editor.ui.model.ColorFilterPreset
import com.editor.ui.model.DoodleStroke
import com.editor.ui.model.KeyframeProperty
import com.editor.ui.model.MaskShape
import com.editor.ui.model.NormalizedPoint
import com.editor.ui.model.ProjectGraphCodec
import com.editor.ui.model.SpeedCurvePreset
import com.editor.ui.model.ToolCategory
import com.editor.ui.model.ToolSheet
import com.editor.ui.model.TrackType
import com.editor.ui.model.TransitionType
import com.editor.ui.model.VoiceChangerPreset
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorReducer
import com.editor.ui.state.HistoryStack
import com.editor.ui.state.MockProjectFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorReducerAndCodecTest {

    @Test
    fun projectGraph_jsonRoundTrip_preservesAllTracksAndMetadata() {
        val original = MockProjectFactory.createSampleProject()
        val encoded = ProjectGraphCodec.encode(original)
        val decoded = ProjectGraphCodec.decode(encoded).getOrThrow()

        assertEquals(original, decoded)
        assertTrue(encoded.contains("\"schemaVersion\": 1"))
        assertEquals(5, decoded.tracks.size)
        assertTrue(decoded.beatMarkersMs.isNotEmpty())
    }

    @Test
    fun splitThenUndoAndRedo_restoresExactProjectGraph() {
        val initial = MockProjectFactory.createInitialState().copy(playheadMs = 1_600L)
        val history0 = HistoryStack()

        val splitRes = EditorReducer.reduce(initial, history0, EditorAction.SplitAtPlayhead)
        val videoClipsAfterSplit = splitRes.state.project.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(4, videoClipsAfterSplit.size)
        assertTrue(splitRes.state.canUndo)
        assertFalse(splitRes.state.canRedo)

        val undoRes = EditorReducer.reduce(splitRes.state, splitRes.history, EditorAction.Undo)
        val videoClipsAfterUndo = undoRes.state.project.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(3, videoClipsAfterUndo.size)
        assertEquals(initial.project, undoRes.state.project)
        assertTrue(undoRes.state.canRedo)

        val redoRes = EditorReducer.reduce(undoRes.state, undoRes.history, EditorAction.Redo)
        val videoClipsAfterRedo = redoRes.state.project.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(4, videoClipsAfterRedo.size)
    }

    @Test
    fun speedCurveTransitionAnimationAndKeyframes_updateSelectedClip() {
        var state = MockProjectFactory.createInitialState().copy(playheadMs = 1_200L)
        var history = HistoryStack()

        fun apply(action: EditorAction) {
            val res = EditorReducer.reduce(state, history, action)
            state = res.state
            history = res.history
        }

        apply(EditorAction.ApplySpeedCurve(SpeedCurvePreset.MONTAGE))
        apply(EditorAction.ApplyTransition(TransitionType.CAMERA_SHAKE, durationMs = 600L))
        apply(EditorAction.ApplyAnimation(ClipAnimationType.BOUNCE_COMBO))
        apply(EditorAction.AddOrUpdateKeyframe(KeyframeProperty.OPACITY, 0.45f))

        val clip = state.selectedClip!!
        assertEquals(SpeedCurvePreset.MONTAGE, clip.speed.curvePreset)
        assertEquals(TransitionType.CAMERA_SHAKE, clip.transitionOut?.type)
        assertEquals(600L, clip.transitionOut?.durationMs)
        assertEquals(ClipAnimationType.BOUNCE_COMBO, clip.animation.comboAnimation)
        assertTrue(clip.keyframes.any { it.property == KeyframeProperty.OPACITY && it.value == 0.45f })
    }

    @Test
    fun audioVisualAiAndTextCategories_allRespondDeterministically() {
        var state = MockProjectFactory.createInitialState()
        var history = HistoryStack()

        fun apply(action: EditorAction) {
            val res = EditorReducer.reduce(state, history, action)
            state = res.state
            history = res.history
        }

        // Audio & Beat Sync
        apply(EditorAction.SetVoiceChanger(VoiceChangerPreset.ROBOT))
        apply(EditorAction.ToggleNoiseReduction)
        apply(EditorAction.ToggleBeatSync(BeatSyncDensity.DENSE))
        assertTrue(state.project.beatMarkersMs.size > 15)

        // Visuals, Color & Masks
        apply(EditorAction.ApplyColorFilter(ColorFilterPreset.CYBERPUNK, 0.9f))
        apply(EditorAction.ApplyMask(MaskShape.CIRCLE, feather = 0.2f, inverted = true))
        apply(EditorAction.ApplyBlendMode(BlendMode.SCREEN))
        apply(EditorAction.UpdateChromaKey(enabled = true, colorHex = "#00FF66"))
        val visual = state.selectedClip!!.visual
        assertEquals(ColorFilterPreset.CYBERPUNK, visual.filter)
        assertEquals(MaskShape.CIRCLE, visual.mask.shape)
        assertTrue(visual.mask.inverted)
        assertEquals(BlendMode.SCREEN, visual.blendMode)
        assertTrue(visual.chromaKey.enabled)

        // AI Smart Tools (Tamil / Tanglish auto captions)
        apply(EditorAction.ToggleAiBackgroundRemover(true))
        apply(EditorAction.ToggleAiStabilizer(true))
        assertTrue(state.selectedClip!!.ai.backgroundRemoved)
        assertTrue(state.selectedClip!!.ai.stabilizerEnabled)

        apply(EditorAction.RunAutoCaptions(CaptionLanguageStyle.TAMIL))
        val tamilCaps = state.project.tracks
            .first { it.type == TrackType.TEXT }
            .clips
            .filter { it.textOverlay?.captionLanguage == CaptionLanguageStyle.TAMIL }
        assertEquals(3, tamilCaps.size)

        // Doodle & Reel template
        apply(
            EditorAction.AddDoodleStroke(
                DoodleStroke(
                    id = "d1",
                    colorHex = "#22D3EE",
                    strokeWidthDp = 4f,
                    points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.5f, 0.5f))
                )
            )
        )
        assertEquals(1, state.project.doodleStrokes.size)

        val tpl = state.reelTemplates.last()
        apply(EditorAction.ApplyReelTemplate(tpl))
        assertEquals(tpl.id, state.project.activeTemplateId)
        assertEquals(AspectRatio.RATIO_4_5, state.project.settings.aspectRatio)
    }

    @Test
    fun openCategorySheet_togglesAndPreservesUndoHistory() {
        val initial = MockProjectFactory.createInitialState()
        val afterEdit = EditorReducer.reduce(initial, HistoryStack(), EditorAction.ToggleReverseSelectedClip)
        assertTrue(afterEdit.history.canUndo)

        val openAi = EditorReducer.reduce(
            afterEdit.state,
            afterEdit.history,
            EditorAction.OpenCategorySheet(ToolCategory.AI_SMART_TOOLS)
        )
        assertEquals(ToolSheet.AiSmartTools, openAi.state.activeSheet)
        assertTrue(openAi.history.canUndo)

        val closeAi = EditorReducer.reduce(
            openAi.state,
            openAi.history,
            EditorAction.OpenCategorySheet(ToolCategory.AI_SMART_TOOLS)
        )
        assertNull(closeAi.state.activeSheet)
        assertNotNull(closeAi.history.nextUndoLabel)
    }

    @Test
    fun magneticSnap_snapsPlayheadToNearbyBeatMarker() {
        val initial = MockProjectFactory.createInitialState().copy(magneticSnapEnabled = true)
        val firstBeat = initial.project.beatMarkersMs.first()
        val res = EditorReducer.reduce(
            initial,
            HistoryStack(),
            EditorAction.SeekTo(timeMs = firstBeat + 60L, enableSnap = true)
        )
        assertEquals(firstBeat, res.state.playheadMs)
        assertEquals(firstBeat, res.state.activeSnapLineMs)
    }
}

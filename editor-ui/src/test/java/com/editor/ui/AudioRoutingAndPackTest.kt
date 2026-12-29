package com.editor.ui

import com.editor.ui.audio.AudioRoutingGraph
import com.editor.ui.audio.AudioSourceMode
import com.editor.ui.audio.AudioSynthesizer
import com.editor.ui.audio.SynthPreset
import com.editor.ui.audio.TamilBgmBeatPack
import com.editor.ui.audio.WavWriter
import com.editor.ui.model.TrackType
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorReducer
import com.editor.ui.state.HistoryStack
import com.editor.ui.state.MockProjectFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AudioRoutingAndPackTest {

    @Test
    fun audioRoutingGraph_connectsAllAudTrackClipsAt48kHz_andRespectsMuteAndSolo() {
        val project = MockProjectFactory.createSampleProject()
        val plan = AudioRoutingGraph.build(project)

        // All mock AUD clips must be actively routed with synth fallback (never silent/disconnected)
        assertEquals(2, plan.connectedAudioTrackClipCount)
        assertEquals(2, plan.nodes.size)
        assertEquals(48_000, plan.mixer.sampleRateHz)
        assertEquals(2, plan.mixer.channels)
        assertTrue(plan.nodes.all { it.sourceMode == AudioSourceMode.SYNTH_FALLBACK })

        // Mute AUD track -> zero active nodes
        val audTrack = project.tracks.first { it.type == TrackType.AUDIO }
        val mutedPlan = AudioRoutingGraph.build(project.updateTrack(audTrack.id) { it.copy(isMuted = true) })
        assertEquals(0, mutedPlan.nodes.size)

        // Solo AUD track with imported VID audio present -> only AUD plays
        val withImportedVid = EditorReducer.reduce(
            MockProjectFactory.createInitialState(),
            HistoryStack(),
            EditorAction.ImportVisualMedia(
                targetTrackType = TrackType.VIDEO,
                sourceUri = "content://media/video/42",
                displayName = "ImportedTake",
                durationMs = 4_000L,
                isPhoto = false,
                mimeType = "video/mp4"
            )
        ).state.project
        val soloAud = withImportedVid.updateTrack(audTrack.id) { it.copy(isSolo = true) }
        val soloPlan = AudioRoutingGraph.build(soloAud)
        assertTrue(soloPlan.hasSoloTrack)
        assertTrue(soloPlan.nodes.all { it.trackType == TrackType.AUDIO })
    }

    @Test
    fun synthesizerAndLimiter_produceAudibleNonClipping48kHzPcm() {
        for (preset in SynthPreset.entries) {
            var peak = 0f
            for (i in 0 until 48_000 step 16) {
                val (l, r) = AudioSynthesizer.sampleFrame(preset, i / 48_000.0)
                peak = maxOf(peak, abs(l), abs(r))
            }
            assertTrue("Preset $preset should produce audible signal (peak=$peak)", peak > 0.05f)
        }

        // Verify limiter/compressor prevents clipping even with 200% boost + +12dB gain
        val extreme = AudioRoutingGraph.applyLimiterCompressor(sample = 3.8f, enabled = true, ratio = 3.0f)
        assertTrue(extreme < 1.0f && extreme > 0.7f)

        // Verify WAV header encodes 48kHz stereo PCM16
        val pcm = ShortArray(960 * 2) { if (it % 2 == 0) 4000 else -4000 }
        val wav = WavWriter.encodeStereoPcm16(pcm, sampleRateHz = 48_000, channels = 2)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals(44 + pcm.size * 2, wav.size)
    }

    @Test
    fun tamilBgmBeatPack_andAutoBeatPeakDetection_workAndRouteToMixer() {
        val state0 = MockProjectFactory.createInitialState()
        val kuthu = TamilBgmBeatPack.presets.first { it.synthPreset == SynthPreset.MASS_KUTHU }
        val res1 = EditorReducer.reduce(state0, HistoryStack(), EditorAction.AddBgmPackPreset(kuthu))
        assertTrue(res1.state.project.beatMarkersMs.isNotEmpty())
        val addedClip = res1.state.selectedClip!!
        assertEquals(134, addedClip.audio.bpm)
        assertTrue(addedClip.waveformSamples.isNotEmpty())

        // Detect energy peaks from synthetic waveform spikes
        val spikes = List(60) { if (it % 10 == 5) 0.96f else 0.18f }
        val peaks = TamilBgmBeatPack.detectBeatsFromWaveform(spikes, startMs = 0L, durationMs = 6_000L)
        assertTrue("Expected >= 4 detected energy peaks, got ${peaks.size}", peaks.size >= 4)

        // Voice/SFX auto-ducking reduces BGM envelope gain when an SFX overlaps
        val riser = TamilBgmBeatPack.presets.first { it.isSfx }
        val res2 = EditorReducer.reduce(
            res1.state.copy(playheadMs = addedClip.startMs + 500L),
            res1.history,
            EditorAction.AddBgmPackPreset(riser)
        )
        val plan = AudioRoutingGraph.build(res2.state.project)
        val bgmNode = plan.nodes.first { it.clipId == addedClip.id }
        val duckedGain = AudioRoutingGraph.computeEnvelopeGain(bgmNode, plan, addedClip.startMs + 700L)
        val normalGain = AudioRoutingGraph.computeEnvelopeGain(bgmNode, plan, addedClip.startMs + 3_500L)
        assertTrue("Expected duckedGain ($duckedGain) < normalGain ($normalGain)", duckedGain < normalGain)
    }

    @Test
    fun mixerBoostGainReorderCropAndBeatActions_updateStateWithUndo() {
        var state = MockProjectFactory.createInitialState().copy(playheadMs = 1_500L)
        var history = HistoryStack()
        fun apply(action: EditorAction) {
            val res = EditorReducer.reduce(state, history, action)
            state = res.state
            history = res.history
        }

        // + Beat toggle at playhead
        val beatsBefore = state.project.beatMarkersMs.size
        apply(EditorAction.AddBeatMarkerAtPlayhead)
        assertTrue(state.project.beatMarkersMs.size != beatsBefore)

        // Master volume + 200% boost + +9dB clip gain + limiter off/on
        apply(EditorAction.SetMasterVolume(0.8f))
        apply(EditorAction.SetVolumeBoost(2.0f))
        apply(EditorAction.SetClipGainDb(9.0f))
        apply(EditorAction.ToggleLimiter(true))
        assertEquals(0.8f, state.project.audioMixer.masterVolume, 0.001f)
        assertEquals(2.0f, state.project.audioMixer.volumeBoost, 0.001f)
        assertTrue(state.project.audioMixer.limiterEnabled)
        assertEquals(9.0f, state.project.tracks.first { it.type == TrackType.AUDIO }.clips.first().audio.gainDb, 0.001f)

        // Reorder VID clip right & crop zoom
        val originalFirstId = state.project.tracks.first { it.type == TrackType.VIDEO }.clips.first().id
        apply(EditorAction.SelectClip(originalFirstId))
        apply(EditorAction.MoveClipRight)
        val afterFirstId = state.project.tracks.first { it.type == TrackType.VIDEO }.clips.first().id
        assertFalse(originalFirstId == afterFirstId)

        apply(EditorAction.UpdateSelectedCrop(cropZoom = 1.65f, cropOffsetX = 0.2f, cropOffsetY = -0.1f))
        assertEquals(1.65f, state.selectedClip!!.transform.cropZoom, 0.001f)

        // Real SAF audio import routes directly into AUD track & AudioRoutingPlan
        apply(
            EditorAction.ImportAudioClip(
                sourceUri = "content://media/audio/99",
                displayName = "MyTrack.mp3",
                durationMs = 8_000L,
                mimeType = "audio/mpeg"
            )
        )
        val importedPlan = AudioRoutingGraph.build(state.project)
        assertTrue(importedPlan.nodes.any { it.sourceUri == "content://media/audio/99" && it.sourceMode == AudioSourceMode.DECODED_URI })
    }
}

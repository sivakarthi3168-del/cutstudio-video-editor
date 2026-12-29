package com.editor.ui.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin 48kHz stereo PCM synthesizer.
 * Guarantees real, punchy audible audio in both live preview and 48kHz AAC MP4 export
 * whenever a clip uses a built-in/preset slot OR a device file fails to decode.
 */
object AudioSynthesizer {

    private const val TWO_PI = 2.0 * PI

    /**
     * Synthesizes a single normalized stereo frame Pair(left, right) in [-1f, 1f]
     * at [localTimeSec] for the given [preset].
     */
    fun sampleFrame(preset: SynthPreset, localTimeSec: Double): Pair<Float, Float> {
        val t = localTimeSec.coerceAtLeast(0.0)
        return when (preset) {
            SynthPreset.TRAP_BEAT -> trapBeatFrame(t, bpm = 128.0)
            SynthPreset.PHONK_DRIVE -> phonkFrame(t, bpm = 130.0)
            SynthPreset.MASS_KUTHU -> massKuthuFrame(t, bpm = 134.0)
            SynthPreset.GAMING_BASS -> gamingBassFrame(t, bpm = 140.0)
            SynthPreset.MELODY_REEL -> melodyReelFrame(t, bpm = 96.0)
            SynthPreset.LOFI_CHILL -> lofiChillFrame(t, bpm = 88.0)
            SynthPreset.RISER_FX -> riserFrame(t)
            SynthPreset.WHOOSH_SFX -> whooshFrame(t)
            SynthPreset.BOOM_SFX -> boomFrame(t)
            SynthPreset.SHUTTER_SFX -> shutterFrame(t)
            SynthPreset.SCRATCH_SFX -> scratchFrame(t)
            SynthPreset.CHEER_SFX -> cheerFrame(t)
            SynthPreset.VOICEOVER_BED -> voiceoverBedFrame(t)
        }
    }

    /** Generates a normalized waveform preview envelope [0.12f..1f] for timeline display. */
    fun generatePreviewWaveform(preset: SynthPreset, durationMs: Long, count: Int): List<Float> {
        val safeCount = count.coerceIn(8, 256)
        val durSec = (durationMs / 1000.0).coerceAtLeast(0.2)
        val subSamples = 16
        return List(safeCount) { bucket ->
            val startSec = (bucket.toDouble() / safeCount) * durSec
            var sumSq = 0.0
            for (s in 0 until subSamples) {
                val ts = startSec + (s.toDouble() / subSamples) * (durSec / safeCount)
                val (l, r) = sampleFrame(preset, ts)
                val mono = 0.5 * (l + r)
                sumSq += mono * mono
            }
            val rms = sqrt(sumSq / subSamples).toFloat()
            (0.10f + rms * 1.45f).coerceIn(0.10f, 1.0f)
        }
    }

    private fun trapBeatFrame(t: Double, bpm: Double): Pair<Float, Float> {
        val beatSec = 60.0 / bpm
        val phase = t % beatSec
        val barBeat = ((t / beatSec).toInt()) % 4
        // Punchy 808 kick with pitch drop
        val kickFreq = 52.0 + 110.0 * exp(-phase * 28.0)
        val kick = (sin(TWO_PI * kickFreq * phase) * exp(-phase * 6.5)).toFloat() * 0.55f
        // Sub bass progression (D - Bb - G - A)
        val roots = doubleArrayOf(73.42, 58.27, 49.0, 55.0)
        val root = roots[barBeat]
        val bass = (sin(TWO_PI * root * t) * 0.22f + sin(TWO_PI * root * 2.0 * t) * 0.07f).toFloat()
        // Crisp 1/2 beat hi-hat tick
        val hatPhase = t % (beatSec * 0.5)
        val hat = pseudoNoise(t * 22050.0) * exp(-hatPhase * 52.0).toFloat() * 0.14f
        // Atmospheric minor stab pad
        val pad = (
            sin(TWO_PI * root * 4.0 * t) * 0.06f +
                sin(TWO_PI * root * 4.756 * t) * 0.05f
            ).toFloat()
        val l = kick + bass + pad + hat * 0.85f
        val r = kick + bass + pad + hat * 1.1f
        return l to r
    }

    private fun massKuthuFrame(t: Double, bpm: Double): Pair<Float, Float> {
        val beatSec = 60.0 / bpm
        val phase = t % beatSec
        val subPhase = t % (beatSec / 3.0) // classic 6/8 thappu/dhol feel
        val step = ((t / (beatSec / 3.0)).toInt()) % 6
        val accent = if (step == 0 || step == 2 || step == 3 || step == 5) 1.0f else 0.45f
        val dholFreq = 68.0 + 145.0 * exp(-subPhase * 32.0)
        val dhol = sin(TWO_PI * dholFreq * subPhase).toFloat() * exp(-subPhase * 11.0).toFloat() * 0.42f * accent
        val kick = sin(TWO_PI * (50.0 + 95.0 * exp(-phase * 25.0)) * phase).toFloat() * exp(-phase * 7.0).toFloat() * 0.42f
        val notes = doubleArrayOf(146.83, 164.81, 174.61, 196.0, 220.0, 174.61)
        val lead = (sin(TWO_PI * notes[step] * t) * 0.12f + sin(TWO_PI * notes[step] * 2.0 * t) * 0.05f)
            .toFloat() * exp(-subPhase * 6.0).toFloat()
        val clap = if (step == 3) pseudoNoise(t * 16000.0) * exp(-subPhase * 24.0).toFloat() * 0.25f else 0f
        return (kick + dhol + lead + clap * 0.9f) to (kick + dhol + lead + clap * 1.1f)
    }

    private fun gamingBassFrame(t: Double, bpm: Double): Pair<Float, Float> {
        val beatSec = 60.0 / bpm
        val phase = t % beatSec
        val bar = ((t / beatSec).toInt()) % 4
        val kick = sin(TWO_PI * (48.0 + 135.0 * exp(-phase * 34.0)) * phase).toFloat() * exp(-phase * 7.5).toFloat() * 0.6f
        val wobFreq = doubleArrayOf(55.0, 55.0, 65.41, 49.0)[bar]
        val lfo = (0.55 + 0.45 * sin(TWO_PI * 3.5 * t)).toFloat()
        val wobble = (sin(TWO_PI * wobFreq * t) + 0.4 * sin(TWO_PI * wobFreq * 2.0 * t)).toFloat() * 0.24f * lfo
        val snare = if (bar == 1 || bar == 3) pseudoNoise(t * 18000.0) * exp(-phase * 18.0).toFloat() * 0.22f else 0f
        return (kick + wobble + snare) to (kick + wobble * 0.95f + snare * 1.05f)
    }

    private fun phonkFrame(t: Double, bpm: Double): Pair<Float, Float> {
        val beatSec = 60.0 / bpm
        val phase = t % beatSec
        val step = ((t / (beatSec * 0.5)).toInt()) % 8
        val kick = sin(TWO_PI * (45.0 + 120.0 * exp(-phase * 30.0)) * phase).toFloat() * exp(-phase * 6.0).toFloat() * 0.55f
        // Iconic cowbell melody frequencies
        val cowFreq = doubleArrayOf(523.25, 622.25, 523.25, 783.99, 698.46, 622.25, 523.25, 466.16)[step]
        val cowPhase = t % (beatSec * 0.5)
        val cowbell = (sin(TWO_PI * cowFreq * t) + 0.6 * sin(TWO_PI * cowFreq * 1.49 * t)).toFloat() *
            exp(-cowPhase * 12.0).toFloat() * 0.16f
        val sub = sin(TWO_PI * 52.0 * t).toFloat() * 0.22f
        return (kick + sub + cowbell * 0.85f) to (kick + sub + cowbell * 1.15f)
    }

    private fun melodyReelFrame(t: Double, bpm: Double): Pair<Float, Float> {
        val beatSec = 60.0 / bpm
        val chordIdx = ((t / (beatSec * 2.0)).toInt()) % 4
        val chords = arrayOf(
            doubleArrayOf(220.0, 261.63, 329.63), // Am
            doubleArrayOf(174.61, 220.0, 261.63), // F
            doubleArrayOf(261.63, 329.63, 392.0), // C
            doubleArrayOf(196.0, 246.94, 293.66)  // G
        )
        val chord = chords[chordIdx]
        val pad = (
            sin(TWO_PI * chord[0] * t) +
                sin(TWO_PI * chord[1] * t) * 0.8 +
                sin(TWO_PI * chord[2] * t) * 0.7
            ).toFloat() * 0.12f
        val arpPhase = t % (beatSec * 0.5)
        val arpNote = chord[((t / (beatSec * 0.5)).toInt()) % 3] * 2.0
        val pluck = sin(TWO_PI * arpNote * t).toFloat() * exp(-arpPhase * 7.0).toFloat() * 0.14f
        val softKickPhase = t % beatSec
        val kick = sin(TWO_PI * (58.0 + 40.0 * exp(-softKickPhase * 22.0)) * softKickPhase).toFloat() *
            exp(-softKickPhase * 9.0).toFloat() * 0.22f
        return (pad + kick + pluck * 0.8f) to (pad + kick + pluck * 1.15f)
    }

    private fun lofiChillFrame(t: Double, bpm: Double): Pair<Float, Float> {
        val beatSec = 60.0 / bpm
        val chordIdx = ((t / (beatSec * 4.0)).toInt()) % 2
        val roots = if (chordIdx == 0) doubleArrayOf(196.0, 246.94, 293.66, 369.99) else doubleArrayOf(164.81, 196.0, 246.94, 293.66)
        val warm = roots.fold(0.0) { acc, f -> acc + sin(TWO_PI * f * t) }.toFloat() * 0.08f
        val kickPhase = t % (beatSec * 2.0)
        val kick = sin(TWO_PI * (60.0 + 45.0 * exp(-kickPhase * 20.0)) * kickPhase).toFloat() * exp(-kickPhase * 8.0).toFloat() * 0.26f
        val crackle = pseudoNoise(t * 9000.0) * 0.018f
        return (warm + kick + crackle) to (warm * 0.96f + kick + crackle * 0.8f)
    }

    private fun riserFrame(t: Double): Pair<Float, Float> {
        val norm = (t / 1.8).coerceIn(0.0, 1.0)
        val freq = 140.0 + norm * norm * 1650.0
        val sweep = sin(TWO_PI * freq * t).toFloat() * (norm * norm).toFloat() * 0.38f
        val air = pseudoNoise(t * 14000.0) * norm.toFloat() * 0.22f
        return (sweep + air * 0.8f) to (sweep + air * 1.1f)
    }

    private fun whooshFrame(t: Double): Pair<Float, Float> {
        val norm = (t / 0.65).coerceIn(0.0, 1.0)
        val env = sin(PI * norm).toFloat()
        val noise = pseudoNoise(t * (4000.0 + 14000.0 * norm))
        val body = sin(TWO_PI * (180.0 + 380.0 * norm) * t).toFloat() * 0.2f
        val pan = (norm * 2.0 - 1.0).toFloat()
        val s = (noise * 0.42f + body) * env
        return (s * (1f - pan * 0.4f)) to (s * (1f + pan * 0.4f))
    }

    private fun boomFrame(t: Double): Pair<Float, Float> {
        val freq = 38.0 + 130.0 * exp(-t * 12.0)
        val sub = sin(TWO_PI * freq * t).toFloat() * exp(-t * 3.2).toFloat() * 0.72f
        val transient = pseudoNoise(t * 8000.0) * exp(-t * 28.0).toFloat() * 0.28f
        val v = sub + transient
        return v to v
    }

    private fun shutterFrame(t: Double): Pair<Float, Float> {
        val click1 = exp(-t * 140.0).toFloat()
        val click2 = if (t > 0.06) exp(-(t - 0.06) * 180.0).toFloat() else 0f
        val v = pseudoNoise(t * 24000.0) * (click1 + click2) * 0.55f
        return v to v
    }

    private fun scratchFrame(t: Double): Pair<Float, Float> {
        val modFreq = 260.0 + 420.0 * sin(TWO_PI * 7.5 * t)
        val env = exp(-t * 3.5).toFloat()
        val v = sin(TWO_PI * modFreq * t).toFloat() * env * 0.42f
        return v to v
    }

    private fun cheerFrame(t: Double): Pair<Float, Float> {
        val env = sin(PI * (t / 1.8).coerceIn(0.0, 1.0)).toFloat()
        val crowd = pseudoNoise(t * 6000.0) * 0.28f + pseudoNoise(t * 11000.0) * 0.16f
        val l = crowd * env
        val r = (crowd * 0.85f + pseudoNoise(t * 7500.0) * 0.12f) * env
        return l to r
    }

    private fun voiceoverBedFrame(t: Double): Pair<Float, Float> {
        val mod = (0.4 + 0.6 * sin(TWO_PI * 3.2 * t)).toFloat()
        val v = (sin(TWO_PI * 190.0 * t) * 0.12 + sin(TWO_PI * 380.0 * t) * 0.06).toFloat() * mod
        return v to v
    }

    /** Fast deterministic hash noise in [-1f, 1f] (zero allocations). */
    private fun pseudoNoise(x: Double): Float {
        val s = sin(x * 12.9898 + 78.233) * 43758.5453
        val frac = s - kotlin.math.floor(s)
        return (frac * 2.0 - 1.0).toFloat()
    }
}

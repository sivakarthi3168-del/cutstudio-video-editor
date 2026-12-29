package com.editor.ui.audio

import kotlin.math.abs
import kotlin.math.roundToLong

enum class BgmPackCategory(val label: String) {
    MASS_GAMING("Mass & Gaming"),
    MELODY_REELS("Melody & Reels"),
    RISERS_IMPACTS("Risers & Impacts")
}

/**
 * Royalty-free original procedural preset slot for the "Tamil BGM & Beat Pack".
 * No copyrighted tracks are bundled; each slot can either play its built-in 48kHz
 * procedural synthesis engine OR be bound to a user-imported MP3/WAV/M4A file.
 */
data class BgmPackPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: BgmPackCategory,
    val bpm: Int,
    val durationMs: Long,
    val synthPreset: SynthPreset,
    val isSfx: Boolean,
    val accentHex: String
)

object TamilBgmBeatPack {

    val presets: List<BgmPackPreset> = listOf(
        // Mass & Gaming BGM (original royalty-free procedural grooves)
        BgmPackPreset(
            id = "tbp_mass_kuthu_134",
            title = "Thara Kuthu Groove",
            subtitle = "Mass • 134 BPM • Dhol+Sub",
            category = BgmPackCategory.MASS_GAMING,
            bpm = 134,
            durationMs = 10_000L,
            synthPreset = SynthPreset.MASS_KUTHU,
            isSfx = false,
            accentHex = "#F59E0B"
        ),
        BgmPackPreset(
            id = "tbp_gaming_clutch_140",
            title = "Esports Clutch Drop",
            subtitle = "Gaming • 140 BPM • Bass",
            category = BgmPackCategory.MASS_GAMING,
            bpm = 140,
            durationMs = 12_000L,
            synthPreset = SynthPreset.GAMING_BASS,
            isSfx = false,
            accentHex = "#EF4444"
        ),
        BgmPackPreset(
            id = "tbp_mass_phonk_130",
            title = "Night Entry Phonk",
            subtitle = "Mass • 130 BPM • 808",
            category = BgmPackCategory.MASS_GAMING,
            bpm = 130,
            durationMs = 12_000L,
            synthPreset = SynthPreset.PHONK_DRIVE,
            isSfx = false,
            accentHex = "#A855F7"
        ),
        // Melody & Reels Loops
        BgmPackPreset(
            id = "tbp_melody_breeze_96",
            title = "Marina Breeze Loop",
            subtitle = "Melody • 96 BPM • Warm Pad",
            category = BgmPackCategory.MELODY_REELS,
            bpm = 96,
            durationMs = 12_000L,
            synthPreset = SynthPreset.MELODY_REEL,
            isSfx = false,
            accentHex = "#22D3EE"
        ),
        BgmPackPreset(
            id = "tbp_melody_lofi_88",
            title = "Filter Kaapi Lo-Fi",
            subtitle = "Reels • 88 BPM • Chill",
            category = BgmPackCategory.MELODY_REELS,
            bpm = 88,
            durationMs = 14_000L,
            synthPreset = SynthPreset.LOFI_CHILL,
            isSfx = false,
            accentHex = "#14B8A6"
        ),
        // Risers & Impacts
        BgmPackPreset(
            id = "tbp_riser_sweep",
            title = "Hero Tension Riser",
            subtitle = "Riser • 1.8s Sweep",
            category = BgmPackCategory.RISERS_IMPACTS,
            bpm = 0,
            durationMs = 1_800L,
            synthPreset = SynthPreset.RISER_FX,
            isSfx = true,
            accentHex = "#EC4899"
        ),
        BgmPackPreset(
            id = "tbp_impact_boom",
            title = "Sub Drop Impact",
            subtitle = "Impact • 1.1s Punch",
            category = BgmPackCategory.RISERS_IMPACTS,
            bpm = 0,
            durationMs = 1_100L,
            synthPreset = SynthPreset.BOOM_SFX,
            isSfx = true,
            accentHex = "#FB7185"
        ),
        BgmPackPreset(
            id = "tbp_whip_whoosh",
            title = "Fast Whip Whoosh",
            subtitle = "SFX • 0.65s Transition",
            category = BgmPackCategory.RISERS_IMPACTS,
            bpm = 0,
            durationMs = 650L,
            synthPreset = SynthPreset.WHOOSH_SFX,
            isSfx = true,
            accentHex = "#38BDF8"
        )
    )

    /** Generates evenly spaced beat timestamps from a target BPM across [startMs, endMs). */
    fun generateBeatsFromBpm(startMs: Long, endMs: Long, bpm: Int): List<Long> {
        val safeBpm = bpm.coerceIn(60, 200)
        val intervalMs = (60_000.0 / safeBpm.toDouble()).roundToLong().coerceAtLeast(250L)
        val markers = mutableListOf<Long>()
        var t = startMs.coerceAtLeast(0L) + intervalMs
        while (t < endMs) {
            markers.add(t)
            t += intervalMs
        }
        return markers
    }

    /**
     * Detects energy-peak beat markers directly from normalized waveform amplitude samples [0f..1f].
     * Used for user-imported MP3/WAV/M4A clips so clips & Z/G transitions snap to real drops.
     */
    fun detectBeatsFromWaveform(
        samples: List<Float>,
        startMs: Long,
        durationMs: Long,
        minGapMs: Long = 320L
    ): List<Long> {
        if (samples.size < 4 || durationMs <= 0L) return emptyList()
        val avg = samples.average().toFloat()
        val variance = samples.map { (it - avg) * (it - avg) }.average().toFloat()
        val stdDev = kotlin.math.sqrt(variance.toDouble()).toFloat()
        val threshold = (avg + stdDev * 0.65f).coerceIn(0.35f, 0.92f)

        val msPerSample = durationMs.toDouble() / samples.size.toDouble()
        val markers = mutableListOf<Long>()
        var lastPeakMs = startMs - minGapMs

        for (i in 1 until samples.lastIndex) {
            val prev = samples[i - 1]
            val curr = samples[i]
            val next = samples[i + 1]
            val isLocalMax = curr >= prev && curr >= next && curr >= threshold && abs(curr - prev) > 0.04f
            if (isLocalMax) {
                val ts = startMs + (i * msPerSample).roundToLong()
                if (ts - lastPeakMs >= minGapMs && ts < startMs + durationMs) {
                    markers.add(ts)
                    lastPeakMs = ts
                }
            }
        }
        return markers
    }
}

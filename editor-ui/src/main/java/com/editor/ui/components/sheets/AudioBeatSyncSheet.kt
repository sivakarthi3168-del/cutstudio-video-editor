package com.editor.ui.components.sheets

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.audio.AudioRoutingGraph
import com.editor.ui.audio.BgmPackCategory
import com.editor.ui.audio.TamilBgmBeatPack
import com.editor.ui.model.BeatSyncDensity
import com.editor.ui.model.TrackType
import com.editor.ui.model.VoiceChangerPreset
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.formatTimecode
import com.editor.ui.theme.parseHexColor

/**
 * Category 3: Audio, Mixer & Tamil BGM & Beat Pack.
 * - Mixer: Master Volume, Volume Boost (up to 200%), Per-Clip Gain (-12dB..+12dB),
 *   Limiter/Compressor, Mute/Solo per track, Fade In/Out, Beat Ducking, Voice Auto-Ducking, Import Audio.
 * - Tamil Pack: Royalty-free Mass/Gaming, Melody/Reels, Risers/Impacts + BPM & Energy Peak beat generator.
 * - Library: Stub music/SFX + Extract Audio.
 * - Voice & FX: Voiceover recorder VU meter, Voice Changer, Noise Reduction.
 */
@Composable
fun AudioBeatSyncSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    onImportAudio: () -> Unit = {}
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val audioClip = state.selectedClip?.takeIf { it.trackType == TrackType.AUDIO }
        ?: state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }?.clips?.firstOrNull()
    val audioCfg = audioClip?.audio
    val mixer = state.project.audioMixer
    val routingPlan = remember(state.project) { AudioRoutingGraph.build(state.project) }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        // Live Draft Graph -> 48kHz Audio Mixer / AAC Encoder verification pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (routingPlan.nodes.isNotEmpty()) {
                EditorColors.AccentGreen.copy(alpha = 0.14f)
            } else {
                EditorColors.AccentCoral.copy(alpha = 0.14f)
            },
            border = BorderStroke(
                1.dp,
                if (routingPlan.nodes.isNotEmpty()) EditorColors.AccentGreen.copy(alpha = 0.5f) else EditorColors.AccentCoral
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (routingPlan.nodes.isNotEmpty()) {
                        "Graph Routed: ${routingPlan.nodes.size} nodes (${routingPlan.connectedAudioTrackClipCount} AUD) → 48kHz AAC"
                    } else {
                        "Audio Muted: 0 active nodes routed"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        color = if (routingPlan.nodes.isNotEmpty()) EditorColors.AccentGreen else EditorColors.AccentCoral,
                        fontWeight = FontWeight.Bold
                    )
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = EditorColors.AccentCyan.copy(alpha = 0.2f),
                    modifier = Modifier.clickable { onImportAudio() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, tint = EditorColors.AccentCyan, modifier = Modifier.size(11.dp))
                        Text("Import", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = EditorColors.AccentCyan))
                    }
                }
            }
        }

        SheetTabRow(
            tabs = listOf("Mixer", "Tamil Pack", "Library", "Voice & FX"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            accent = EditorColors.AccentAmber
        )

        when (tabIndex) {
            // 0: Full Mixer controls
            0 -> {
                LabeledSlider(
                    label = "Master Volume",
                    value = mixer.masterVolume,
                    valueRange = 0f..1f,
                    displayValue = "${(mixer.masterVolume * 100).toInt()}%",
                    accent = EditorColors.AccentAmber,
                    onValueChange = { onAction(EditorAction.SetMasterVolume(it)) }
                )
                LabeledSlider(
                    label = "Volume Boost (Soft-Limited)",
                    value = mixer.volumeBoost,
                    valueRange = 1f..2f,
                    displayValue = "${(mixer.volumeBoost * 100).toInt()}%",
                    accent = if (mixer.volumeBoost > 1.5f) EditorColors.AccentCoral else EditorColors.AccentCyan,
                    onValueChange = { onAction(EditorAction.SetVolumeBoost(it)) }
                )
                val clipGainDb = audioCfg?.gainDb ?: 0f
                LabeledSlider(
                    label = "Clip Gain (${audioClip?.label?.take(14) ?: "No AUD"})",
                    value = clipGainDb,
                    valueRange = -12f..12f,
                    displayValue = "${if (clipGainDb > 0f) "+" else ""}${"%.1f".format(clipGainDb)} dB",
                    accent = EditorColors.AccentTeal,
                    onValueChange = { onAction(EditorAction.SetClipGainDb(it)) }
                )

                // Per-track Mute / Solo strip
                SheetSectionHeader("Track Mute / Solo")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        state.project.tracks.filter {
                            it.type == TrackType.AUDIO || it.type == TrackType.VIDEO || it.type == TrackType.PIP_OVERLAY
                        }
                    ) { track ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EditorColors.SurfaceCard,
                            border = BorderStroke(1.dp, EditorColors.HairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(track.type.shortLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = Color.White))
                                SelectablePill(
                                    label = "M",
                                    selected = track.isMuted,
                                    accent = EditorColors.AccentCoral,
                                    onClick = { onAction(EditorAction.ToggleTrackMute(track.id)) }
                                )
                                SelectablePill(
                                    label = "S",
                                    selected = track.isSolo,
                                    accent = EditorColors.SnapYellow,
                                    onClick = { onAction(EditorAction.ToggleTrackSolo(track.id)) }
                                )
                            }
                        }
                    }
                }

                LabeledSlider(
                    label = "Fade In",
                    value = (audioCfg?.fadeInMs ?: 0L).toFloat(),
                    valueRange = 0f..2500f,
                    displayValue = "${audioCfg?.fadeInMs ?: 0L}ms",
                    accent = EditorColors.AccentAmber,
                    onValueChange = { onAction(EditorAction.SetAudioFade(fadeInMs = it.toLong())) }
                )
                LabeledSlider(
                    label = "Fade Out",
                    value = (audioCfg?.fadeOutMs ?: 0L).toFloat(),
                    valueRange = 0f..2500f,
                    displayValue = "${audioCfg?.fadeOutMs ?: 0L}ms",
                    accent = EditorColors.AccentAmber,
                    onValueChange = { onAction(EditorAction.SetAudioFade(fadeOutMs = it.toLong())) }
                )

                ToggleFeatureRow(
                    icon = Icons.Rounded.Shield,
                    title = "Limiter / Compressor",
                    subtitle = "Prevents clipping at +12dB gain / 200% boost",
                    checked = mixer.limiterEnabled,
                    accent = EditorColors.AccentGreen,
                    onCheckedChange = { onAction(EditorAction.ToggleLimiter(it)) }
                )
                ToggleFeatureRow(
                    icon = Icons.Rounded.VolumeDown,
                    title = "Beat Ducking",
                    subtitle = "Subtle BGM dip at timeline beat markers",
                    checked = mixer.beatDuckingEnabled,
                    accent = EditorColors.AccentAmber,
                    onCheckedChange = { onAction(EditorAction.ToggleBeatDucking(it)) }
                )
                ToggleFeatureRow(
                    icon = Icons.Rounded.NoiseAware,
                    title = "Auto-Duck BGM on Voice/SFX",
                    subtitle = "Lowers background music when voice/SFX plays",
                    checked = mixer.voiceAutoDuckEnabled,
                    accent = EditorColors.AccentCyan,
                    onCheckedChange = { onAction(EditorAction.ToggleVoiceAutoDuck(it)) }
                )
            }

            // 1: Tamil BGM & Beat Pack
            1 -> {
                var packCat by remember { mutableStateOf(BgmPackCategory.MASS_GAMING) }
                SheetSectionHeader(
                    "Tamil BGM & Beat Pack",
                    trailing = "Procedural 48kHz + Import"
                )
                Button(
                    onClick = onImportAudio,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorColors.SurfaceCard),
                    border = BorderStroke(1.dp, EditorColors.AccentCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = EditorColors.AccentCyan, modifier = Modifier.size(16.dp))
                    Text(
                        "  Import MP3 / WAV / M4A from Device",
                        style = MaterialTheme.typography.labelMedium.copy(color = EditorColors.AccentCyan)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BgmPackCategory.entries) { cat ->
                        SelectablePill(
                            label = cat.label,
                            selected = packCat == cat,
                            accent = EditorColors.AccentAmber,
                            onClick = { packCat = cat }
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TamilBgmBeatPack.presets.filter { it.category == packCat }.forEach { preset ->
                        val accent = parseHexColor(preset.accentHex, EditorColors.AccentAmber)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EditorColors.SurfaceCard,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAction(EditorAction.AddBgmPackPreset(preset)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.MusicNote, null, tint = accent, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(9.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 11.5.sp))
                                    Text(preset.subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, color = EditorColors.TextMuted))
                                }
                                Icon(Icons.Rounded.Add, "Add Preset", tint = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                SheetSectionHeader("Auto-Beat Generator (Snap Z/G & Clips)")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Detect Peaks",
                        active = true,
                        accent = EditorColors.AccentAmber,
                        onClick = { onAction(EditorAction.DetectBeatsFromSelectedAudio) },
                        modifier = Modifier.weight(1.2f)
                    )
                    listOf(96, 128, 134, 140).forEach { bpm ->
                        SelectablePill(
                            label = "$bpm",
                            selected = audioCfg?.bpm == bpm,
                            accent = EditorColors.AccentCyan,
                            onClick = { onAction(EditorAction.GenerateBeatsFromBpm(bpm)) }
                        )
                    }
                }
            }

            // 2: Library & Extract Audio
            2 -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(
                        icon = Icons.Rounded.GraphicEq,
                        label = "Extract Audio",
                        accent = EditorColors.AccentGreen,
                        onClick = { onAction(EditorAction.ExtractAudioFromSelected) },
                        modifier = Modifier.weight(1f)
                    )
                    BeatSyncDensity.entries.forEach { density ->
                        ActionTile(
                            icon = Icons.Rounded.MusicNote,
                            label = density.label,
                            accent = EditorColors.AccentAmber,
                            onClick = { onAction(EditorAction.ToggleBeatSync(density)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                SheetSectionHeader("Music Library", trailing = "Built-in synth fallback")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.musicLibrary.take(3).forEach { track ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EditorColors.SurfaceCard,
                            border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAction(EditorAction.AddAudioItem(track)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.MusicNote, null, tint = EditorColors.AccentAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp))
                                    Text(track.artistOrCategory, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = EditorColors.TextMuted))
                                }
                                Icon(Icons.Rounded.Add, "Add", tint = EditorColors.AccentCyan, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                SheetSectionHeader("Sound Effects (SFX)")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.sfxLibrary) { sfx ->
                        SelectablePill(
                            label = "+ ${sfx.title}",
                            selected = false,
                            accent = EditorColors.AccentPink,
                            onClick = { onAction(EditorAction.AddAudioItem(sfx)) }
                        )
                    }
                }
            }

            // 3: Voiceover & FX
            3 -> {
                val vuAnim = rememberInfiniteTransition(label = "vu")
                val vuScale by vuAnim.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse),
                    label = "vu_scale"
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EditorColors.SurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (state.isVoiceoverRecording) EditorColors.AccentCoral else EditorColors.HairlineBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (state.isVoiceoverRecording) EditorColors.AccentCoral else EditorColors.AccentAmber)
                                .clickable { onAction(EditorAction.ToggleVoiceoverRecording) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isVoiceoverRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = "Record Voiceover",
                                tint = EditorColors.CanvasBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isVoiceoverRecording) {
                                    "REC ${formatTimecode(state.voiceoverElapsedMs, 60)}"
                                } else {
                                    "Voiceover Recorder"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (state.isVoiceoverRecording) EditorColors.AccentCoral else EditorColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = if (state.isVoiceoverRecording) "Tap stop to place on AUD track" else "Auto-ducks BGM while active",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = EditorColors.TextMuted)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                            listOf(0.4f, 0.8f, 1f, 0.6f, 0.9f).forEach { factor ->
                                val barHeight = if (state.isVoiceoverRecording) 22.dp * factor * vuScale else 4.dp
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(barHeight.coerceAtLeast(3.dp))
                                        .background(
                                            if (state.isVoiceoverRecording) EditorColors.AccentCoral else EditorColors.TextMuted,
                                            CircleShape
                                        )
                                )
                            }
                        }
                    }
                }

                SheetSectionHeader("Voice Changer", trailing = audioCfg?.voiceChanger?.label ?: "Original")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VoiceChangerPreset.entries) { preset ->
                        SelectablePill(
                            label = preset.label,
                            selected = audioCfg?.voiceChanger == preset,
                            accent = EditorColors.AccentAmber,
                            onClick = { onAction(EditorAction.SetVoiceChanger(preset)) }
                        )
                    }
                }

                ToggleFeatureRow(
                    icon = Icons.Rounded.NoiseAware,
                    title = "Noise Reduction",
                    subtitle = "Suppress background wind & room hiss",
                    checked = audioCfg?.noiseReductionEnabled == true,
                    accent = EditorColors.AccentTeal,
                    onCheckedChange = { onAction(EditorAction.ToggleNoiseReduction) }
                )
            }
        }
    }
}

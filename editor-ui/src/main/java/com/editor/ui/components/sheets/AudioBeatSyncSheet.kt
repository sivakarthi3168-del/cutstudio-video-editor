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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.BeatSyncDensity
import com.editor.ui.model.TrackType
import com.editor.ui.model.VoiceChangerPreset
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.formatTimecode

/** Category 3: Audio & Beat Sync (Music, SFX, Voiceover, Voice Changer, NR, Extract, Fade, Beat Sync). */
@Composable
fun AudioBeatSyncSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val audioClip = state.selectedClip?.takeIf { it.trackType == TrackType.AUDIO }
        ?: state.project.tracks.firstOrNull { it.type == TrackType.AUDIO }?.clips?.firstOrNull()
    val audioCfg = audioClip?.audio

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTabRow(
            tabs = listOf("Library", "Voice & FX", "Mix & Beats"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            accent = EditorColors.AccentAmber
        )

        when (tabIndex) {
            0 -> {
                SheetSectionHeader("Music Library", trailing = "Tap to add")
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

            1 -> {
                // Voiceover Recorder stub with animated VU meter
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
                                text = if (state.isVoiceoverRecording) "Tap stop to place on timeline" else "Tap mic to capture narration",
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

            2 -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                LabeledSlider(
                    label = "Volume",
                    value = audioCfg?.volume ?: 1f,
                    valueRange = 0f..1.5f,
                    displayValue = "${((audioCfg?.volume ?: 1f) * 100).toInt()}%",
                    accent = EditorColors.AccentAmber,
                    onValueChange = { onAction(EditorAction.SetAudioVolume(it)) }
                )
                LabeledSlider(
                    label = "Fade In",
                    value = (audioCfg?.fadeInMs ?: 0L).toFloat(),
                    valueRange = 0f..2000f,
                    displayValue = "${audioCfg?.fadeInMs ?: 0L}ms",
                    accent = EditorColors.AccentAmber,
                    onValueChange = { onAction(EditorAction.SetAudioFade(fadeInMs = it.toLong())) }
                )
                LabeledSlider(
                    label = "Fade Out",
                    value = (audioCfg?.fadeOutMs ?: 0L).toFloat(),
                    valueRange = 0f..2000f,
                    displayValue = "${audioCfg?.fadeOutMs ?: 0L}ms",
                    accent = EditorColors.AccentAmber,
                    onValueChange = { onAction(EditorAction.SetAudioFade(fadeOutMs = it.toLong())) }
                )
            }
        }
    }
}

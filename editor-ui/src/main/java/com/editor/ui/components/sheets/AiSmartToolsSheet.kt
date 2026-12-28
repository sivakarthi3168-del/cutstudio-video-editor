package com.editor.ui.components.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.VideoStable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.AspectRatio
import com.editor.ui.model.CaptionLanguageStyle
import com.editor.ui.model.TrackingTarget
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.parseHexColor

/** Category 5: AI Smart Tools (Auto Captions in Tamil/English/Tanglish, BG Remover, Tracking, Auto Reframe, Stabilizer). */
@Composable
fun AiSmartToolsSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val ai = state.selectedClip?.ai
    var selectedLang by remember { mutableStateOf(ai?.captionLanguage ?: CaptionLanguageStyle.TANGLISH) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTabRow(
            tabs = listOf("Auto Captions", "Smart Cut & Track"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            accent = EditorColors.AccentViolet
        )

        when (tabIndex) {
            0 -> {
                SheetSectionHeader("Caption Style Templates", trailing = "Tamil / English / Tanglish")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CaptionLanguageStyle.entries.forEach { lang ->
                        val active = selectedLang == lang
                        val accent = parseHexColor(lang.accentHex, EditorColors.AccentViolet)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) accent.copy(alpha = 0.16f) else EditorColors.SurfaceCard,
                            border = BorderStroke(1.dp, if (active) accent else EditorColors.HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLang = lang }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.titleSmall.copy(color = Color.White, fontSize = 12.sp)
                                    )
                                    Text(
                                        text = "\"${lang.sampleLine}\"",
                                        style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 10.sp)
                                    )
                                }
                                Icon(Icons.Rounded.ClosedCaption, null, tint = accent)
                            }
                        }
                    }
                }
                Button(
                    onClick = { onAction(EditorAction.RunAutoCaptions(selectedLang)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorColors.AccentViolet),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White)
                    Text(
                        text = "  Generate ${selectedLang.label} Captions",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            1 -> {
                ToggleFeatureRow(
                    icon = Icons.Rounded.PersonOff,
                    title = "AI Background Remover",
                    subtitle = "Portrait cutout without green screen",
                    checked = ai?.backgroundRemoved == true,
                    accent = EditorColors.AccentViolet,
                    onCheckedChange = { onAction(EditorAction.ToggleAiBackgroundRemover(it)) }
                )

                ToggleFeatureRow(
                    icon = Icons.Rounded.CenterFocusStrong,
                    title = "Smart Motion Tracking",
                    subtitle = "Lock stickers/text onto ${ai?.motionTrackingTarget?.label ?: "Face"}",
                    checked = ai?.motionTrackingEnabled == true,
                    accent = EditorColors.AccentCyan,
                    onCheckedChange = { enabled ->
                        onAction(EditorAction.ToggleMotionTracking(enabled, ai?.motionTrackingTarget ?: TrackingTarget.FACE))
                    }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackingTarget.entries) { target ->
                        SelectablePill(
                            label = target.label,
                            selected = ai?.motionTrackingTarget == target,
                            accent = EditorColors.AccentCyan,
                            onClick = { onAction(EditorAction.ToggleMotionTracking(true, target)) }
                        )
                    }
                }

                ToggleFeatureRow(
                    icon = Icons.Rounded.CropFree,
                    title = "Auto Reframe",
                    subtitle = "Keep subject centered in ${ai?.autoReframeRatio?.label ?: "9:16"}",
                    checked = ai?.autoReframeEnabled == true,
                    accent = EditorColors.AccentTeal,
                    onCheckedChange = { enabled ->
                        onAction(EditorAction.ToggleAutoReframe(enabled, ai?.autoReframeRatio ?: AspectRatio.RATIO_9_16))
                    }
                )

                ToggleFeatureRow(
                    icon = Icons.Rounded.VideoStable,
                    title = "AI Stabilizer",
                    subtitle = "Smooth handheld camera jitter",
                    checked = ai?.stabilizerEnabled == true,
                    accent = EditorColors.AccentGreen,
                    onCheckedChange = { onAction(EditorAction.ToggleAiStabilizer(it)) }
                )
            }
        }
    }
}

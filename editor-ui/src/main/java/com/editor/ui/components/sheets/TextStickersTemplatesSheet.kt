package com.editor.ui.components.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MovieFilter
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
import com.editor.ui.model.KineticTextAnimation
import com.editor.ui.model.TextPreset
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.parseHexColor

/** Category 6: Text, Stickers, Doodle Overlay & One-Tap Reel/Shorts Templates. */
@Composable
fun TextStickersTemplatesSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTabRow(
            tabs = listOf("Text", "Stickers", "Doodle", "Templates"),
            selectedIndex = tabIndex,
            onSelect = {
                tabIndex = it
                onAction(EditorAction.ToggleDoodleMode(it == 2))
            }
        )

        when (tabIndex) {
            0 -> {
                SheetSectionHeader("Styled Text Presets", trailing = "Tap to insert")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TextPreset.entries) { preset ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EditorColors.SurfaceCard,
                            border = BorderStroke(1.dp, parseHexColor(preset.textColorHex).copy(alpha = 0.6f)),
                            modifier = Modifier.clickable { onAction(EditorAction.AddTextPreset(preset)) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = preset.sample,
                                    color = parseHexColor(preset.textColorHex),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp
                                    )
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = EditorColors.TextMuted)
                                )
                            }
                        }
                    }
                }
                SheetSectionHeader("Kinetic Typography")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KineticTextAnimation.entries) { anim ->
                        SelectablePill(
                            label = anim.label,
                            selected = state.selectedClip?.textOverlay?.kineticAnimation == anim,
                            accent = EditorColors.AccentCyan,
                            onClick = { onAction(EditorAction.SetKineticTextAnimation(anim)) }
                        )
                    }
                }
            }

            1 -> {
                SheetSectionHeader("Emoji & Sticker Drawer", trailing = "Places on preview")
                val rows = state.stickerLibrary.chunked(6)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { emoji ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EditorColors.SurfaceCard,
                                    border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clickable { onAction(EditorAction.AddSticker(emoji)) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 22.sp)
                                    }
                                }
                            }
                            repeat(6 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            2 -> {
                ToggleFeatureRow(
                    icon = Icons.Rounded.Brush,
                    title = "Draw / Doodle Overlay",
                    subtitle = "Sketch directly on the preview viewport above",
                    checked = state.isDoodleModeActive,
                    accent = EditorColors.AccentPink,
                    onCheckedChange = { onAction(EditorAction.ToggleDoodleMode(it)) }
                )
                SheetSectionHeader("Brush Color")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("#22D3EE", "#EC4899", "#FACC15", "#10B981", "#FFFFFF", "#FB7185").forEach { hex ->
                        val active = !state.doodleEraserEnabled && state.doodleBrushColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else EditorColors.HairlineBorder, CircleShape)
                                .clickable { onAction(EditorAction.SetDoodleBrush(colorHex = hex, eraser = false)) }
                        )
                    }
                }
                LabeledSlider(
                    label = "Brush Width",
                    value = state.doodleBrushWidthDp,
                    valueRange = 2f..18f,
                    displayValue = "${state.doodleBrushWidthDp.toInt()}dp",
                    accent = EditorColors.AccentPink,
                    onValueChange = { onAction(EditorAction.SetDoodleBrush(widthDp = it)) }
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionTile(
                        icon = Icons.Rounded.CleaningServices,
                        label = "Eraser",
                        active = state.doodleEraserEnabled,
                        accent = EditorColors.AccentAmber,
                        onClick = { onAction(EditorAction.SetDoodleBrush(eraser = !state.doodleEraserEnabled)) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTile(
                        icon = Icons.Rounded.DeleteSweep,
                        label = "Clear All (${state.project.doodleStrokes.size})",
                        accent = EditorColors.AccentCoral,
                        onClick = { onAction(EditorAction.ClearDoodles) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            3 -> {
                SheetSectionHeader("One-Tap Reel / Shorts Templates")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.reelTemplates.forEach { tpl ->
                        val active = state.project.activeTemplateId == tpl.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) EditorColors.AccentCyan.copy(alpha = 0.14f) else EditorColors.SurfaceCard,
                            border = BorderStroke(1.dp, if (active) EditorColors.AccentCyan else EditorColors.HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAction(EditorAction.ApplyReelTemplate(tpl)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(EditorColors.AccentViolet.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        androidx.compose.material3.Icon(
                                            Icons.Rounded.MovieFilter,
                                            null,
                                            tint = EditorColors.AccentCyan
                                        )
                                    }
                                    Column {
                                        Text(tpl.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp))
                                        Text(
                                            "${tpl.clipSlots} clips • ${tpl.durationLabel} • ${tpl.filter.label} • ${tpl.transition.label}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = EditorColors.TextMuted)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = EditorColors.AccentAmber.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        tpl.tag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.sp,
                                            color = EditorColors.AccentAmber,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

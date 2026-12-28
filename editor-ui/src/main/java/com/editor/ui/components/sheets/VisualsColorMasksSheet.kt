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
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.InvertColors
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.BlendMode
import com.editor.ui.model.ColorAdjustments
import com.editor.ui.model.ColorFilterPreset
import com.editor.ui.model.MaskShape
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.parseHexColor

/** Category 4: Visuals, Color & Masks (Filters, Manual Adjust, Chroma Key, Masking, Blend Modes). */
@Composable
fun VisualsColorMasksSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val visual = state.selectedClip?.visual
    val adjust = visual?.adjustments ?: ColorAdjustments()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetTabRow(
            tabs = listOf("Filters", "Adjust", "Chroma", "Mask/Blend"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            accent = EditorColors.AccentPink
        )

        when (tabIndex) {
            0 -> {
                SheetSectionHeader("Color Grade Presets", trailing = visual?.filter?.label ?: "Original")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ColorFilterPreset.entries) { filter ->
                        val active = visual?.filter == filter
                        val swatchColor = parseHexColor(filter.tintHex, EditorColors.SurfaceHover)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                onAction(EditorAction.ApplyColorFilter(filter, visual?.filterIntensity ?: 0.8f))
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 58.dp, height = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(EditorColors.SurfaceCard, swatchColor.copy(alpha = 0.85f))
                                        )
                                    )
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) EditorColors.AccentPink else EditorColors.HairlineBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = if (active) Color.White else EditorColors.TextSecondary
                                )
                            )
                        }
                    }
                }
                LabeledSlider(
                    label = "Filter Intensity",
                    value = visual?.filterIntensity ?: 0.8f,
                    valueRange = 0f..1f,
                    displayValue = "${((visual?.filterIntensity ?: 0.8f) * 100).toInt()}%",
                    accent = EditorColors.AccentPink,
                    onValueChange = {
                        onAction(EditorAction.ApplyColorFilter(visual?.filter ?: ColorFilterPreset.NONE, it))
                    }
                )
            }

            1 -> {
                LabeledSlider("Brightness", adjust.brightness, -1f..1f, "%.2f".format(adjust.brightness), EditorColors.AccentPink) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(brightness = it)))
                }
                LabeledSlider("Contrast", adjust.contrast, -1f..1f, "%.2f".format(adjust.contrast), EditorColors.AccentPink) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(contrast = it)))
                }
                LabeledSlider("Saturation", adjust.saturation, -1f..1f, "%.2f".format(adjust.saturation), EditorColors.AccentPink) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(saturation = it)))
                }
                LabeledSlider("HSL Hue", adjust.hslHue, -180f..180f, "${adjust.hslHue.toInt()}°", EditorColors.AccentCyan) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(hslHue = it)))
                }
                LabeledSlider("Vignette", adjust.vignette, 0f..1f, "${(adjust.vignette * 100).toInt()}%", EditorColors.AccentViolet) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(vignette = it)))
                }
                LabeledSlider("Sharpen", adjust.sharpen, 0f..1f, "${(adjust.sharpen * 100).toInt()}%", EditorColors.AccentTeal) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(sharpen = it)))
                }
                LabeledSlider("Temperature", adjust.temperature, -1f..1f, "%.2f".format(adjust.temperature), EditorColors.AccentAmber) {
                    onAction(EditorAction.UpdateColorAdjustments(adjust.copy(temperature = it)))
                }
            }

            2 -> {
                val chroma = visual?.chromaKey
                ToggleFeatureRow(
                    icon = Icons.Rounded.AutoFixNormal,
                    title = "Chroma Key (Green Screen)",
                    subtitle = "Sample key color and remove backdrop",
                    checked = chroma?.enabled == true,
                    accent = EditorColors.AccentGreen,
                    onCheckedChange = { enabled ->
                        onAction(
                            EditorAction.UpdateChromaKey(
                                enabled = enabled,
                                colorHex = chroma?.keyColorHex ?: "#00FF66",
                                similarity = chroma?.similarity ?: 0.4f,
                                smoothness = chroma?.smoothness ?: 0.25f
                            )
                        )
                    }
                )
                SheetSectionHeader("Key Color")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("#00FF66", "#22C55E", "#3B82F6", "#06B6D4").forEach { hex ->
                        val active = chroma?.keyColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else EditorColors.HairlineBorder, CircleShape)
                                .clickable {
                                    onAction(
                                        EditorAction.UpdateChromaKey(
                                            enabled = true,
                                            colorHex = hex,
                                            similarity = chroma?.similarity ?: 0.4f,
                                            smoothness = chroma?.smoothness ?: 0.25f
                                        )
                                    )
                                }
                        )
                    }
                }
                LabeledSlider(
                    label = "Similarity",
                    value = chroma?.similarity ?: 0.4f,
                    valueRange = 0f..1f,
                    displayValue = "${((chroma?.similarity ?: 0.4f) * 100).toInt()}%",
                    accent = EditorColors.AccentGreen,
                    onValueChange = {
                        onAction(EditorAction.UpdateChromaKey(true, chroma?.keyColorHex ?: "#00FF66", it, chroma?.smoothness ?: 0.25f))
                    }
                )
                LabeledSlider(
                    label = "Edge Smoothness",
                    value = chroma?.smoothness ?: 0.25f,
                    valueRange = 0f..1f,
                    displayValue = "${((chroma?.smoothness ?: 0.25f) * 100).toInt()}%",
                    accent = EditorColors.AccentGreen,
                    onValueChange = {
                        onAction(EditorAction.UpdateChromaKey(true, chroma?.keyColorHex ?: "#00FF66", chroma?.similarity ?: 0.4f, it))
                    }
                )
            }

            3 -> {
                SheetSectionHeader("Mask Shapes", trailing = visual?.mask?.shape?.label ?: "None")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MaskShape.entries) { shape ->
                        SelectablePill(
                            label = shape.label,
                            selected = visual?.mask?.shape == shape,
                            accent = EditorColors.AccentPink,
                            onClick = {
                                onAction(EditorAction.ApplyMask(shape, visual?.mask?.feather ?: 0.15f, visual?.mask?.inverted ?: false))
                            }
                        )
                    }
                }
                ToggleFeatureRow(
                    icon = Icons.Rounded.InvertColors,
                    title = "Invert Mask",
                    subtitle = "Swap visible and masked regions",
                    checked = visual?.mask?.inverted == true,
                    accent = EditorColors.AccentPink,
                    onCheckedChange = { inv ->
                        onAction(EditorAction.ApplyMask(visual?.mask?.shape ?: MaskShape.CIRCLE, visual?.mask?.feather ?: 0.15f, inv))
                    }
                )
                SheetSectionHeader("Blend Modes", trailing = visual?.blendMode?.label ?: "Normal")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BlendMode.entries) { mode ->
                        SelectablePill(
                            label = mode.label,
                            selected = visual?.blendMode == mode,
                            accent = EditorColors.AccentCyan,
                            onClick = { onAction(EditorAction.ApplyBlendMode(mode)) }
                        )
                    }
                }
            }
        }
    }
}

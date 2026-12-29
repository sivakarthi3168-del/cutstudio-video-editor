package com.editor.ui.components.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.editor.ui.model.CurvePoint
import com.editor.ui.model.SpeedCurvePreset
import com.editor.ui.model.TrackType
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors

/**
 * Category 1: Edit & Timing
 * - Split, Trim, Delete, Duplicate, Freeze, Reverse, Replace
 * - Reorder (Move Earlier / Later)
 * - Scale / Crop zoom & pan controls
 * - Import Video / Photo directly into VID, PIP, or FX layers
 * - Normal & Curve Speed graph
 */
@Composable
fun EditTimingSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    onImportVisual: (TrackType) -> Unit = {}
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val selected = state.selectedClip

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        SheetTabRow(
            tabs = listOf("Actions", "Crop/Scale", "Speed", "Curve"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it }
        )

        when (tabIndex) {
            0 -> {
                SheetSectionHeader("Import Gallery Media", trailing = "Video / Photo")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(Icons.Rounded.AddPhotoAlternate, "+ VID", accent = EditorColors.AccentCyan, onClick = { onImportVisual(TrackType.VIDEO) }, modifier = Modifier.weight(1f))
                    ActionTile(Icons.Rounded.AddPhotoAlternate, "+ PIP", accent = Color(0xFFF97316), onClick = { onImportVisual(TrackType.PIP_OVERLAY) }, modifier = Modifier.weight(1f))
                    ActionTile(Icons.Rounded.AddPhotoAlternate, "+ FX", accent = EditorColors.AccentViolet, onClick = { onImportVisual(TrackType.EFFECT) }, modifier = Modifier.weight(1f))
                }
                SheetSectionHeader("Clip Operations", trailing = selected?.label ?: "No clip")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(Icons.Rounded.ContentCut, "Split", onClick = { onAction(EditorAction.SplitAtPlayhead) }, modifier = Modifier.weight(1f))
                    ActionTile(Icons.Rounded.ContentCopy, "Duplicate", onClick = { onAction(EditorAction.DuplicateSelectedClip) }, modifier = Modifier.weight(1f))
                    ActionTile(Icons.Rounded.AcUnit, "Freeze", active = selected?.isFrozenFrame == true, onClick = { onAction(EditorAction.FreezeFrameSelectedClip) }, modifier = Modifier.weight(1f))
                    ActionTile(Icons.Rounded.FastRewind, "Reverse", active = selected?.isReversed == true, onClick = { onAction(EditorAction.ToggleReverseSelectedClip) }, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        "Move Left",
                        onClick = { onAction(EditorAction.MoveClipLeft) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTile(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        "Move Right",
                        onClick = { onAction(EditorAction.MoveClipRight) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTile(
                        Icons.Rounded.SkipPrevious,
                        "Trim In",
                        onClick = { selected?.let { onAction(EditorAction.TrimClipStart(it.id, 200L)) } },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTile(
                        Icons.Rounded.SkipNext,
                        "Trim Out",
                        onClick = { selected?.let { onAction(EditorAction.TrimClipEnd(it.id, -200L)) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(
                        Icons.Rounded.SwapHoriz,
                        "Replace",
                        onClick = { onAction(EditorAction.ReplaceSelectedClip) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTile(
                        Icons.Rounded.Delete,
                        "Delete",
                        accent = EditorColors.AccentCoral,
                        onClick = { onAction(EditorAction.DeleteSelectedClip) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            1 -> {
                val t = selected?.transform
                SheetSectionHeader("Scale & Crop Framing", trailing = selected?.label ?: "No clip")
                LabeledSlider(
                    label = "Crop Zoom",
                    value = t?.cropZoom ?: 1.0f,
                    valueRange = 1.0f..3.0f,
                    displayValue = "${"%.2f".format(t?.cropZoom ?: 1.0f)}x",
                    onValueChange = { onAction(EditorAction.UpdateSelectedCrop(cropZoom = it)) }
                )
                LabeledSlider(
                    label = "Crop Pan X",
                    value = t?.cropOffsetX ?: 0f,
                    valueRange = -1f..1f,
                    displayValue = "%.2f".format(t?.cropOffsetX ?: 0f),
                    onValueChange = { onAction(EditorAction.UpdateSelectedCrop(cropOffsetX = it)) }
                )
                LabeledSlider(
                    label = "Crop Pan Y",
                    value = t?.cropOffsetY ?: 0f,
                    valueRange = -1f..1f,
                    displayValue = "%.2f".format(t?.cropOffsetY ?: 0f),
                    onValueChange = { onAction(EditorAction.UpdateSelectedCrop(cropOffsetY = it)) }
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionTile(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "Reset Crop",
                        onClick = { onAction(EditorAction.UpdateSelectedCrop(1.0f, 0f, 0f)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            2 -> {
                val multiplier = selected?.speed?.multiplier ?: 1.0f
                SheetSectionHeader("Linear Speed Multiplier", trailing = "${"%.2f".format(multiplier)}x")
                LabeledSlider(
                    label = "Playback Speed",
                    value = multiplier,
                    valueRange = 0.25f..4.0f,
                    displayValue = "${"%.2f".format(multiplier)}x",
                    onValueChange = { onAction(EditorAction.SetClipSpeed(it)) }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f)) { preset ->
                        SelectablePill(
                            label = "${preset}x",
                            selected = kotlin.math.abs(multiplier - preset) < 0.05f,
                            onClick = { onAction(EditorAction.SetClipSpeed(preset)) }
                        )
                    }
                }
            }

            3 -> {
                val activePreset = selected?.speed?.curvePreset ?: SpeedCurvePreset.NONE
                val points = if (selected?.speed?.curveControlPoints?.isNotEmpty() == true) {
                    selected.speed.curveControlPoints
                } else {
                    activePreset.points
                }
                SheetSectionHeader("Velocity Curve Graph", trailing = activePreset.label)
                SpeedCurveCanvas(
                    points = points,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            SpeedCurvePreset.MONTAGE,
                            SpeedCurvePreset.HERO,
                            SpeedCurvePreset.BULLET,
                            SpeedCurvePreset.JUMP_CUT
                        )
                    ) { preset ->
                        SelectablePill(
                            label = preset.label,
                            selected = activePreset == preset,
                            accent = EditorColors.AccentTeal,
                            onClick = { onAction(EditorAction.ApplySpeedCurve(preset)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedCurveCanvas(points: List<CurvePoint>, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E1218))
            .border(1.dp, EditorColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val baselineY = size.height * 0.72f
        drawLine(
            color = EditorColors.TextMuted.copy(alpha = 0.4f),
            start = Offset(0f, baselineY),
            end = Offset(size.width, baselineY),
            strokeWidth = 1.5f
        )

        if (points.size >= 2) {
            val path = Path()
            val mapped = points.map { pt ->
                val x = pt.x.coerceIn(0f, 1f) * size.width
                val normY = ((pt.y - 0.1f) / 4.2f).coerceIn(0f, 1f)
                Offset(x, size.height * (1f - normY))
            }
            path.moveTo(mapped.first().x, mapped.first().y)
            for (i in 1 until mapped.size) {
                val prev = mapped[i - 1]
                val curr = mapped[i]
                val midX = (prev.x + curr.x) / 2f
                path.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
            drawPath(path, color = EditorColors.AccentCyan, style = Stroke(width = 4f, cap = StrokeCap.Round))
            mapped.forEach { pt ->
                drawCircle(Color.White, radius = 5.5f, center = pt)
                drawCircle(EditorColors.AccentCyan, radius = 3.2f, center = pt)
            }
        }
    }
}

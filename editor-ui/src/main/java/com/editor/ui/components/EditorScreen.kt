package com.editor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.editor.ui.components.sheets.EditorBottomSheetHost
import com.editor.ui.components.sheets.LabeledSlider
import com.editor.ui.components.sheets.SelectablePill
import com.editor.ui.components.sheets.SheetSectionHeader
import com.editor.ui.model.FrameRate
import com.editor.ui.model.ProjectGraphCodec
import com.editor.ui.model.VideoResolution
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.state.EditorViewModel
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.VideoEditorTheme
import com.editor.ui.theme.glassPanel
import kotlinx.coroutines.delay

/**
 * Entry point Composable for the Layer 1 multi-track video editor UI module.
 * Drop directly into any Android Activity or Navigation destination.
 */
@Composable
fun VideoEditorRoute(
    onBack: () -> Unit = {},
    editorViewModel: EditorViewModel = viewModel()
) {
    val state by editorViewModel.uiState.collectAsState()
    EditorScreen(
        state = state,
        onAction = editorViewModel::dispatch,
        onBack = onBack
    )
}

@Composable
fun EditorScreen(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Auto-dismiss transient toast banner
    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2_200L)
            onAction(EditorAction.ClearToast)
        }
    }

    VideoEditorTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(EditorColors.CanvasBackground)
                .safeDrawingPadding()
        ) {
            if (state.isFullscreenPreview) {
                PreviewViewport(
                    state = state,
                    onAction = onAction,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    EditorTopBar(
                        state = state,
                        onAction = onAction,
                        onBack = onBack
                    )

                    PreviewViewport(
                        state = state,
                        onAction = onAction,
                        modifier = Modifier
                            .weight(if (state.activeSheet != null) 0.42f else 0.56f)
                            .fillMaxWidth()
                    )

                    MultiTrackTimeline(
                        state = state,
                        onAction = onAction,
                        modifier = Modifier
                            .weight(if (state.activeSheet != null) 0.30f else 0.44f)
                            .fillMaxWidth()
                    )

                    // Decoupled glassmorphism feature bottom sheet host
                    EditorBottomSheetHost(
                        state = state,
                        onAction = onAction
                    )

                    ToolDock(
                        activeCategory = state.activeCategory,
                        isSheetOpen = state.activeSheet != null,
                        onSelectCategory = { onAction(EditorAction.OpenCategorySheet(it)) }
                    )
                }
            }

            // Floating toast pill above tool dock
            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 86.dp)
            ) {
                state.toastMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xEE1A202C),
                        border = BorderStroke(1.dp, EditorColors.AccentCyan.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontSize = 11.sp
                            ),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Export configuration modal
            if (state.showExportDialog) {
                ExportSpecDialog(state = state, onAction = onAction)
            }

            // Live JSON project graph inspector modal
            if (state.showJsonInspector) {
                JsonInspectorDialog(state = state, onDismiss = { onAction(EditorAction.ToggleJsonInspector(false)) })
            }
        }
    }
}

@Composable
private fun ExportSpecDialog(state: EditorUiState, onAction: (EditorAction) -> Unit) {
    val spec = state.exportSpec
    Dialog(onDismissRequest = { onAction(EditorAction.ToggleExportDialog(false)) }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(22.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Export Video",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            SheetSectionHeader("Resolution")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoResolution.entries.forEach { res ->
                    SelectablePill(
                        label = res.label,
                        selected = spec.resolution == res,
                        onClick = { onAction(EditorAction.UpdateExportSpec(spec.copy(resolution = res))) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            SheetSectionHeader("Frame Rate")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FrameRate.entries.forEach { fps ->
                    SelectablePill(
                        label = fps.label,
                        selected = spec.frameRate == fps,
                        onClick = { onAction(EditorAction.UpdateExportSpec(spec.copy(frameRate = fps))) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            LabeledSlider(
                label = "Bitrate",
                value = spec.bitrateMbps.toFloat(),
                valueRange = 8f..50f,
                displayValue = "${spec.bitrateMbps} Mbps",
                onValueChange = { onAction(EditorAction.UpdateExportSpec(spec.copy(bitrateMbps = it.toInt()))) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Burn-in Captions", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = spec.includeCaptions,
                    onCheckedChange = { onAction(EditorAction.UpdateExportSpec(spec.copy(includeCaptions = it))) }
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = { onAction(EditorAction.ToggleExportDialog(false)) },
                    colors = ButtonDefaults.buttonColors(containerColor = EditorColors.SurfaceCard)
                ) { Text("Cancel", color = EditorColors.TextSecondary) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onAction(EditorAction.ConfirmExport) },
                    colors = ButtonDefaults.buttonColors(containerColor = EditorColors.AccentCyan)
                ) { Text("Start Export", color = EditorColors.CanvasBackground, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun JsonInspectorDialog(state: EditorUiState, onDismiss: () -> Unit) {
    val jsonText = remember(state.project) { ProjectGraphCodec.encode(state.project) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .glassPanel(20.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Immutable ProjectGraph JSON (v${state.project.schemaVersion})", style = MaterialTheme.typography.titleSmall)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF07090D),
                border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Text(
                    text = jsonText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = EditorColors.AccentCyan
                    ),
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                )
            }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = EditorColors.AccentCyan),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Close", color = EditorColors.CanvasBackground)
            }
        }
    }
}

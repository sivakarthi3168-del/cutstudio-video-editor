package com.editor.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.editor.ui.audio.AudioRoutingGraph
import com.editor.ui.components.sheets.EditorBottomSheetHost
import com.editor.ui.components.sheets.LabeledSlider
import com.editor.ui.components.sheets.SelectablePill
import com.editor.ui.components.sheets.SheetSectionHeader
import com.editor.ui.model.FrameRate
import com.editor.ui.model.ProjectGraphCodec
import com.editor.ui.model.TrackType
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
 * Attaches Android 48kHz AudioTrack mixer, 48kHz AAC MP4 exporter, and real
 * Photo Picker / SAF launchers for VID, PIP, FX, and AUD imports.
 */
@Composable
fun VideoEditorRoute(
    onBack: () -> Unit = {},
    editorViewModel: EditorViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by editorViewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        editorViewModel.attachAndroidRuntime(context)
    }

    var pendingVisualTarget by remember { mutableStateOf(TrackType.VIDEO) }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            editorViewModel.importVisualMediaFromUri(context, uri, pendingVisualTarget)
        }
    }

    val audioDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            editorViewModel.importAudioFromUri(context, uri)
        }
    }

    EditorScreen(
        state = state,
        onAction = editorViewModel::dispatch,
        onImportVisual = { targetTrack ->
            pendingVisualTarget = targetTrack
            visualMediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        },
        onImportAudio = {
            audioDocumentPicker.launch(arrayOf("audio/*"))
        },
        onBack = onBack
    )
}

@Composable
fun EditorScreen(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    onImportVisual: (TrackType) -> Unit = {},
    onImportAudio: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2_400L)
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
                            .weight(if (state.activeSheet != null) 0.41f else 0.55f)
                            .fillMaxWidth()
                    )

                    MultiTrackTimeline(
                        state = state,
                        onAction = onAction,
                        onImportVisual = onImportVisual,
                        onImportAudio = onImportAudio,
                        modifier = Modifier
                            .weight(if (state.activeSheet != null) 0.31f else 0.45f)
                            .fillMaxWidth()
                    )

                    EditorBottomSheetHost(
                        state = state,
                        onAction = onAction,
                        onImportVisual = onImportVisual,
                        onImportAudio = onImportAudio
                    )

                    ToolDock(
                        activeCategory = state.activeCategory,
                        isSheetOpen = state.activeSheet != null,
                        onSelectCategory = { onAction(EditorAction.OpenCategorySheet(it)) }
                    )
                }
            }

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

            if (state.showExportDialog) {
                ExportSpecDialog(state = state, onAction = onAction)
            }

            if (state.showJsonInspector) {
                JsonInspectorDialog(state = state, onDismiss = { onAction(EditorAction.ToggleJsonInspector(false)) })
            }
        }
    }
}

@Composable
private fun ExportSpecDialog(state: EditorUiState, onAction: (EditorAction) -> Unit) {
    val spec = state.exportSpec
    val routingPlan = remember(state.project) { AudioRoutingGraph.build(state.project) }

    Dialog(onDismissRequest = { if (!state.isExporting) onAction(EditorAction.ToggleExportDialog(false)) }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(22.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Export Video (48kHz AAC Audio)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EditorColors.AccentGreen.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, EditorColors.AccentGreen.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Audio Graph: ${routingPlan.nodes.size} routed nodes (${routingPlan.connectedAudioTrackClipCount} AUD) • 48kHz Stereo AAC • Limiter ${if (routingPlan.mixer.limiterEnabled) "ON" else "OFF"}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        color = EditorColors.AccentGreen
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            if (state.isExporting) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = EditorColors.AccentCyan,
                    trackColor = EditorColors.HairlineBorder
                )
                Text(
                    text = state.exportProgressLabel ?: "Encoding...",
                    style = MaterialTheme.typography.labelSmall.copy(color = EditorColors.AccentCyan)
                )
            } else {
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
                if (state.lastExportStatus != null) {
                    Text(
                        text = state.lastExportStatus,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            color = EditorColors.TextSecondary
                        )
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
                    ) { Text("Export MP4", color = EditorColors.CanvasBackground, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun JsonInspectorDialog(state: EditorUiState, onDismiss: () -> Unit) {
    val jsonText = remember(state.project) { ProjectGraphCodec.encode(state.project) }
    val routingPlan = remember(state.project) { AudioRoutingGraph.build(state.project) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .glassPanel(20.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Draft Graph v${state.project.schemaVersion} • Audio Routing (${routingPlan.nodes.size} nodes @ 48kHz)",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EditorColors.AccentGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, EditorColors.AccentGreen.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = routingPlan.nodes.joinToString("\n") {
                        "• ${it.routeId} [${it.trackType.shortLabel}] ${it.sourceMode} vol=${"%.2f".format(it.clipVolume)} gain=${"%.1f".format(it.gainDb)}dB"
                    }.ifBlank { "• No active audio routes (all muted)" },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        color = EditorColors.AccentGreen
                    ),
                    modifier = Modifier.padding(8.dp)
                )
            }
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

package com.editor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.editor.ui.model.AspectRatio
import com.editor.ui.model.FrameRate
import com.editor.ui.model.VideoResolution
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.glassPanel

@Composable
fun EditorTopBar(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRatioMenu by remember { mutableStateOf(false) }
    var showSpecMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val settings = state.project.settings

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EditorColors.CanvasBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = EditorColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showRenameDialog = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = state.project.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Layer 1 • Draft Graph v${state.project.schemaVersion}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        color = EditorColors.TextMuted
                    ),
                    maxLines = 1
                )
            }

            // Aspect ratio selector pill
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EditorColors.SurfaceCard,
                    border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                    modifier = Modifier.clickable { showRatioMenu = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = "Aspect Ratio",
                            tint = EditorColors.AccentCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = settings.aspectRatio.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = showRatioMenu,
                    onDismissRequest = { showRatioMenu = false },
                    modifier = Modifier.background(EditorColors.SurfaceElevated)
                ) {
                    AspectRatio.entries.forEach { ratio ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = ratio.label,
                                    color = if (ratio == settings.aspectRatio) {
                                        EditorColors.AccentCyan
                                    } else {
                                        EditorColors.TextPrimary
                                    }
                                )
                            },
                            onClick = {
                                onAction(EditorAction.SetAspectRatio(ratio))
                                showRatioMenu = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.width(5.dp))

            // Resolution & FPS badge
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EditorColors.SurfaceCard,
                    border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                    modifier = Modifier.clickable { showSpecMenu = true }
                ) {
                    Text(
                        text = "${settings.resolution.label}·${settings.frameRate.fps}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditorColors.TextPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSpecMenu,
                    onDismissRequest = { showSpecMenu = false },
                    modifier = Modifier.background(EditorColors.SurfaceElevated)
                ) {
                    VideoResolution.entries.forEach { res ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Resolution: ${res.label}",
                                    color = if (res == settings.resolution) EditorColors.AccentCyan else EditorColors.TextPrimary
                                )
                            },
                            onClick = {
                                onAction(EditorAction.SetResolution(res))
                                showSpecMenu = false
                            }
                        )
                    }
                    HorizontalDivider(color = EditorColors.HairlineBorder)
                    FrameRate.entries.forEach { fps ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Frame Rate: ${fps.label}",
                                    color = if (fps == settings.frameRate) EditorColors.AccentCyan else EditorColors.TextPrimary
                                )
                            },
                            onClick = {
                                onAction(EditorAction.SetFrameRate(fps))
                                showSpecMenu = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            // Export CTA
            Button(
                onClick = { onAction(EditorAction.ToggleExportDialog(true)) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .height(32.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            listOf(EditorColors.AccentCyan, EditorColors.AccentTeal)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileUpload,
                    contentDescription = "Export",
                    tint = EditorColors.CanvasBackground,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "Export",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = EditorColors.CanvasBackground,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        // Compact utility strip for Undo/Redo + JSON project graph inspection
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactIconPill(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo",
                    enabled = state.canUndo,
                    onClick = { onAction(EditorAction.Undo) }
                )
                CompactIconPill(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = "Redo",
                    enabled = state.canRedo,
                    onClick = { onAction(EditorAction.Redo) }
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EditorColors.AccentAmber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EditorColors.AccentAmber.copy(alpha = 0.65f)),
                    modifier = Modifier.clickable { onAction(EditorAction.AddBeatMarkerAtPlayhead) }
                ) {
                    Text(
                        text = "+ Beat",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditorColors.AccentAmber
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = EditorColors.SurfaceElevated,
                border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                modifier = Modifier.clickable { onAction(EditorAction.ToggleJsonInspector(true)) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = "Inspect JSON",
                        tint = EditorColors.AccentViolet,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "JSON Graph",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        var draft by remember(state.project.title) { mutableStateOf(state.project.title) }
        Dialog(onDismissRequest = { showRenameDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(20.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Rename Project", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showRenameDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = EditorColors.SurfaceCard)
                    ) { Text("Cancel", color = EditorColors.TextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onAction(EditorAction.UpdateTitle(draft))
                            showRenameDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EditorColors.AccentCyan)
                    ) { Text("Save", color = EditorColors.CanvasBackground) }
                }
            }
        }
    }
}

@Composable
private fun CompactIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) EditorColors.SurfaceCard else EditorColors.SurfaceElevated.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (enabled) EditorColors.HairlineBorder else Color.Transparent),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) EditorColors.TextPrimary else EditorColors.TextMuted,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    color = if (enabled) EditorColors.TextSecondary else EditorColors.TextMuted
                ),
                maxLines = 1
            )
        }
    }
}

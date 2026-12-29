package com.editor.ui.components.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.ToolSheet
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.glassPanel

/**
 * Decoupled glassmorphism bottom sheet host dispatching on sealed [ToolSheet].
 * New categories or rendering panels plug into this single when-expression.
 */
@Composable
fun EditorBottomSheetHost(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    onImportVisual: (com.editor.ui.model.TrackType) -> Unit = {},
    onImportAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.activeSheet != null,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        val sheet = state.activeSheet ?: return@AnimatedVisibility
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp, max = 310.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .glassPanel(cornerRadius = 22.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Drag handle indicator
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(EditorColors.GlassHighlight)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sheet.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                IconButton(
                    onClick = { onAction(EditorAction.DismissSheet) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sheet",
                        tint = EditorColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp)
            ) {
                when (sheet) {
                    ToolSheet.EditTiming -> EditTimingSheet(state, onAction, onImportVisual = onImportVisual)
                    ToolSheet.TransitionsMotion -> TransitionsMotionSheet(state, onAction)
                    ToolSheet.AudioBeatSync -> AudioBeatSyncSheet(state, onAction, onImportAudio = onImportAudio)
                    ToolSheet.VisualsColorMasks -> VisualsColorMasksSheet(state, onAction)
                    ToolSheet.AiSmartTools -> AiSmartToolsSheet(state, onAction)
                    ToolSheet.TextStickersTemplates -> TextStickersTemplatesSheet(state, onAction)
                }
            }
        }
    }
}

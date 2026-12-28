package com.editor.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.ToolCategory
import com.editor.ui.theme.EditorColors

/**
 * Persistent 6-category bottom tool dock inspired by CapCut.
 * Tapping any category toggles its decoupled glassmorphism bottom sheet.
 */
@Composable
fun ToolDock(
    activeCategory: ToolCategory,
    isSheetOpen: Boolean,
    onSelectCategory: (ToolCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(Color(0xFF0A0C10))
            .border(width = 0.75.dp, color = EditorColors.HairlineBorder)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolCategory.entries.forEach { category ->
            val selected = isSheetOpen && activeCategory == category
            val icon = when (category) {
                ToolCategory.EDIT_TIMING -> Icons.Rounded.ContentCut
                ToolCategory.TRANSITIONS_MOTION -> Icons.Rounded.SlowMotionVideo
                ToolCategory.AUDIO_BEAT_SYNC -> Icons.Rounded.MusicNote
                ToolCategory.VISUALS_COLOR_MASKS -> Icons.Rounded.Palette
                ToolCategory.AI_SMART_TOOLS -> Icons.Rounded.AutoAwesome
                ToolCategory.TEXT_STICKERS_TEMPLATES -> Icons.Rounded.TextFields
            }
            val tint = when {
                selected -> when (category) {
                    ToolCategory.AI_SMART_TOOLS -> EditorColors.AccentViolet
                    ToolCategory.AUDIO_BEAT_SYNC -> EditorColors.AccentAmber
                    ToolCategory.VISUALS_COLOR_MASKS -> EditorColors.AccentPink
                    else -> EditorColors.AccentCyan
                }
                else -> EditorColors.TextSecondary
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) tint.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectCategory(category) }
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = category.title,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = category.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else EditorColors.TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(tint)
                    )
                }
            }
        }
    }
}

package com.editor.ui.components.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.editor.ui.model.AnimationGroup
import com.editor.ui.model.ClipAnimationType
import com.editor.ui.model.KeyframeProperty
import com.editor.ui.model.TransitionType
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors

/** Category 2: Transitions & Motion (Clip Transitions, In/Out/Combo Animations, Keyframes). */
@Composable
fun TransitionsMotionSheet(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val selected = state.selectedClip
    var transitionDurMs by remember(selected?.transitionOut?.durationMs) {
        mutableFloatStateOf((selected?.transitionOut?.durationMs ?: 500L).toFloat())
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTabRow(
            tabs = listOf("Transitions", "Animations", "Keyframes"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it }
        )

        when (tabIndex) {
            0 -> {
                SheetSectionHeader(
                    "Clip-to-Clip Transitions",
                    trailing = selected?.transitionOut?.type?.label ?: "None"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TransitionType.entries) { type ->
                        SelectablePill(
                            label = type.label,
                            selected = selected?.transitionOut?.type == type,
                            accent = EditorColors.AccentCyan,
                            onClick = { onAction(EditorAction.ApplyTransition(type, transitionDurMs.toLong())) }
                        )
                    }
                }
                LabeledSlider(
                    label = "Transition Duration",
                    value = transitionDurMs,
                    valueRange = 150f..1500f,
                    displayValue = "${"%.2f".format(transitionDurMs / 1000f)}s",
                    onValueChange = {
                        transitionDurMs = it
                        selected?.transitionOut?.type?.let { type ->
                            onAction(EditorAction.ApplyTransition(type, it.toLong()))
                        }
                    }
                )
            }

            1 -> {
                AnimationGroup.entries.forEach { group ->
                    SheetSectionHeader("${group.label} Animation")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ClipAnimationType.entries.filter { it.group == group }) { anim ->
                            val isActive = when (group) {
                                AnimationGroup.IN -> selected?.animation?.inAnimation == anim
                                AnimationGroup.OUT -> selected?.animation?.outAnimation == anim
                                AnimationGroup.COMBO -> selected?.animation?.comboAnimation == anim
                            }
                            SelectablePill(
                                label = anim.label,
                                selected = isActive,
                                accent = EditorColors.AccentViolet,
                                onClick = { onAction(EditorAction.ApplyAnimation(anim)) }
                            )
                        }
                    }
                }
            }

            2 -> {
                val activeProp = state.activeKeyframeProperty
                var kfValue by remember(activeProp, selected?.id) {
                    mutableFloatStateOf(
                        selected?.keyframes?.lastOrNull { it.property == activeProp }?.value
                            ?: activeProp.defaultValue
                    )
                }
                SheetSectionHeader(
                    "Keyframe Diamond Controls",
                    trailing = "${selected?.keyframes?.size ?: 0} markers"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KeyframeProperty.entries) { prop ->
                        SelectablePill(
                            label = prop.label,
                            selected = activeProp == prop,
                            accent = EditorColors.SnapYellow,
                            onClick = { onAction(EditorAction.SelectKeyframeProperty(prop)) }
                        )
                    }
                }
                LabeledSlider(
                    label = activeProp.label,
                    value = kfValue,
                    valueRange = activeProp.min..activeProp.max,
                    displayValue = "%.2f".format(kfValue),
                    accent = EditorColors.SnapYellow,
                    onValueChange = { kfValue = it }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionTile(
                        icon = Icons.Rounded.Add,
                        label = "Add ◆ Keyframe",
                        active = true,
                        accent = EditorColors.SnapYellow,
                        onClick = { onAction(EditorAction.AddOrUpdateKeyframe(activeProp, kfValue)) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTile(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Remove ◆",
                        accent = EditorColors.AccentCoral,
                        onClick = { onAction(EditorAction.RemoveKeyframeAtPlayhead) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

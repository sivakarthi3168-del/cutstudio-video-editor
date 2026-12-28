package com.editor.ui.state

import com.editor.ui.model.ProjectGraph

data class HistoryEntry(
    val label: String,
    val snapshot: ProjectGraph
)

/**
 * Immutable Undo/Redo history stack storing complete [ProjectGraph] snapshots
 * so every edit can be rolled back or replayed deterministically (including JSON export).
 */
data class HistoryStack(
    val undoStack: List<HistoryEntry> = emptyList(),
    val redoStack: List<HistoryEntry> = emptyList(),
    val maxDepth: Int = 50
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val nextUndoLabel: String? get() = undoStack.lastOrNull()?.label
    val nextRedoLabel: String? get() = redoStack.lastOrNull()?.label

    fun push(previous: ProjectGraph, label: String): HistoryStack {
        val updated = (undoStack + HistoryEntry(label, previous)).takeLast(maxDepth)
        return copy(undoStack = updated, redoStack = emptyList())
    }

    fun undo(current: ProjectGraph): Pair<ProjectGraph, HistoryStack>? {
        val entry = undoStack.lastOrNull() ?: return null
        val newUndo = undoStack.dropLast(1)
        val newRedo = (redoStack + HistoryEntry(entry.label, current)).takeLast(maxDepth)
        return entry.snapshot to copy(undoStack = newUndo, redoStack = newRedo)
    }

    fun redo(current: ProjectGraph): Pair<ProjectGraph, HistoryStack>? {
        val entry = redoStack.lastOrNull() ?: return null
        val newRedo = redoStack.dropLast(1)
        val newUndo = (undoStack + HistoryEntry(entry.label, current)).takeLast(maxDepth)
        return entry.snapshot to copy(undoStack = newUndo, redoStack = newRedo)
    }
}

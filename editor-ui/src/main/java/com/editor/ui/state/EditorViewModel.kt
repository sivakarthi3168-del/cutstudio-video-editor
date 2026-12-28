package com.editor.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.editor.ui.model.MediaRenderPort
import com.editor.ui.model.ProjectGraphCodec
import com.editor.ui.model.StubMediaRenderPort
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Unidirectional ViewModel exposing [uiState] and accepting [EditorAction] intents.
 * Backed by an immutable [ProjectGraph] with Undo/Redo [HistoryStack].
 */
class EditorViewModel(
    initialState: EditorUiState = MockProjectFactory.createInitialState(),
    private val renderPort: MediaRenderPort = StubMediaRenderPort()
) : ViewModel() {

    private var history = HistoryStack()
    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null
    private var voiceoverTimerJob: Job? = null

    fun dispatch(action: EditorAction) {
        val result = EditorReducer.reduce(_uiState.value, history, action)
        history = result.history
        _uiState.value = result.state.copy(
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.nextUndoLabel,
            redoLabel = history.nextRedoLabel
        )
        handleSideEffects(action)
    }

    fun exportProjectJson(): String = ProjectGraphCodec.encode(_uiState.value.project)

    private fun handleSideEffects(action: EditorAction) {
        when (action) {
            is EditorAction.TogglePlayPause -> {
                if (_uiState.value.isPlaying) startPlaybackLoop() else stopPlaybackLoop()
            }
            is EditorAction.SeekTo -> renderPort.requestPreviewFrame(_uiState.value.project, _uiState.value.playheadMs)
            is EditorAction.ToggleVoiceoverRecording -> {
                if (_uiState.value.isVoiceoverRecording) startVoiceoverTimer() else stopVoiceoverTimer()
            }
            else -> Unit
        }
    }

    private fun startPlaybackLoop() {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (_uiState.value.isPlaying) {
                delay(33L) // ~30fps UI preview tick; real engine uses Choreographer/Vsync
                dispatch(EditorAction.StepPlayback(33L))
                renderPort.requestPreviewFrame(_uiState.value.project, _uiState.value.playheadMs)
            }
        }
    }

    private fun stopPlaybackLoop() {
        playbackJob?.cancel()
        playbackJob = null
    }

    private fun startVoiceoverTimer() {
        voiceoverTimerJob?.cancel()
        voiceoverTimerJob = viewModelScope.launch {
            while (_uiState.value.isVoiceoverRecording) {
                delay(100L)
                _uiState.value = _uiState.value.copy(
                    voiceoverElapsedMs = _uiState.value.voiceoverElapsedMs + 100L
                )
            }
        }
    }

    private fun stopVoiceoverTimer() {
        voiceoverTimerJob?.cancel()
        voiceoverTimerJob = null
    }

    override fun onCleared() {
        stopPlaybackLoop()
        stopVoiceoverTimer()
        super.onCleared()
    }
}

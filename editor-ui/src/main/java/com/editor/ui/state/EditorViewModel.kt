package com.editor.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.editor.ui.audio.AudioExportEncoder
import com.editor.ui.audio.LiveAudioPreviewEngine
import com.editor.ui.media.MediaImportHelper
import com.editor.ui.model.MediaRenderPort
import com.editor.ui.model.ProjectGraphCodec
import com.editor.ui.model.StubMediaRenderPort
import com.editor.ui.model.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Unidirectional ViewModel exposing [uiState] and accepting [EditorAction] intents.
 * Backed by an immutable [ProjectGraph] with Undo/Redo [HistoryStack],
 * real-time 48kHz [LiveAudioPreviewEngine], and offline 48kHz AAC MP4 [AudioExportEncoder].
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
    private var exportJob: Job? = null

    private var audioPreviewEngine: LiveAudioPreviewEngine? = null
    private var audioExportEncoder: AudioExportEncoder? = null

    /** Attaches Android runtime engines once when composed in [VideoEditorRoute]. */
    fun attachAndroidRuntime(context: Context) {
        if (audioPreviewEngine == null) {
            val engine = LiveAudioPreviewEngine(context.applicationContext)
            audioPreviewEngine = engine
            audioExportEncoder = AudioExportEncoder(context.applicationContext, engine.getDecoder())
        }
    }

    fun dispatch(action: EditorAction) {
        val result = EditorReducer.reduce(_uiState.value, history, action)
        history = result.history
        val nextState = result.state.copy(
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.nextUndoLabel,
            redoLabel = history.nextRedoLabel
        )
        _uiState.value = nextState

        // Push latest immutable graph immediately into the live 48kHz AudioTrack mixer
        audioPreviewEngine?.updateProject(nextState.project)
        handleSideEffects(action)
    }

    fun importAudioFromUri(context: Context, uri: Uri) {
        val appCtx = context.applicationContext
        attachAndroidRuntime(appCtx)
        viewModelScope.launch(Dispatchers.IO) {
            MediaImportHelper.takePersistableReadPermission(appCtx, uri)
            val meta = MediaImportHelper.inspectMedia(appCtx, uri, forceAudio = true)
            val peaks = audioPreviewEngine?.getDecoder()
                ?.extractWaveformPeaks(meta.uriString, bucketCount = 96)
                .orEmpty()
            dispatch(
                EditorAction.ImportAudioClip(
                    sourceUri = meta.uriString,
                    displayName = meta.displayName,
                    durationMs = meta.durationMs,
                    mimeType = meta.mimeType,
                    waveformSamples = peaks
                )
            )
        }
    }

    fun importVisualMediaFromUri(context: Context, uri: Uri, targetTrackType: TrackType) {
        val appCtx = context.applicationContext
        attachAndroidRuntime(appCtx)
        viewModelScope.launch(Dispatchers.IO) {
            MediaImportHelper.takePersistableReadPermission(appCtx, uri)
            val meta = MediaImportHelper.inspectMedia(appCtx, uri, forceAudio = false)
            // Warm thumbnail cache off the main thread
            MediaImportHelper.loadThumbnail(appCtx, meta.uriString, meta.isPhoto)
            dispatch(
                EditorAction.ImportVisualMedia(
                    targetTrackType = targetTrackType,
                    sourceUri = meta.uriString,
                    displayName = meta.displayName,
                    durationMs = meta.durationMs,
                    isPhoto = meta.isPhoto,
                    mimeType = meta.mimeType
                )
            )
        }
    }

    fun exportProjectJson(): String = ProjectGraphCodec.encode(_uiState.value.project)

    private fun handleSideEffects(action: EditorAction) {
        when (action) {
            is EditorAction.TogglePlayPause -> {
                if (_uiState.value.isPlaying) {
                    startPlaybackLoop()
                    audioPreviewEngine?.start(
                        scope = viewModelScope,
                        initialProject = _uiState.value.project,
                        startMs = _uiState.value.playheadMs
                    )
                } else {
                    stopPlaybackLoop()
                    audioPreviewEngine?.stop()
                }
            }
            is EditorAction.SeekTo -> {
                audioPreviewEngine?.seekTo(_uiState.value.playheadMs)
                renderPort.requestPreviewFrame(_uiState.value.project, _uiState.value.playheadMs)
            }
            is EditorAction.StepPlayback -> {
                audioPreviewEngine?.seekTo(_uiState.value.playheadMs)
                if (!_uiState.value.isPlaying) {
                    audioPreviewEngine?.stop()
                }
            }
            is EditorAction.ToggleVoiceoverRecording -> {
                if (_uiState.value.isVoiceoverRecording) startVoiceoverTimer() else stopVoiceoverTimer()
            }
            is EditorAction.ConfirmExport -> startRealExport()
            else -> Unit
        }
    }

    private fun startRealExport() {
        val exporter = audioExportEncoder ?: return
        if (exportJob?.isActive == true) return
        val snapshot = _uiState.value
        exportJob = viewModelScope.launch {
            dispatch(EditorAction.SetExportProgress(true, "Preparing 48kHz audio & video..."))
            val result = exporter.exportProject(
                project = snapshot.project,
                spec = snapshot.exportSpec,
                onProgress = { label ->
                    dispatch(EditorAction.SetExportProgress(true, label))
                }
            )
            result.fold(
                onSuccess = { out ->
                    dispatch(
                        EditorAction.ExportFinished(
                            status = "${out.displayLabel} → ${out.outputPath}",
                            toast = "Exported ${out.displayLabel} (${out.sampleRateHz / 1000}kHz)"
                        )
                    )
                },
                onFailure = { err ->
                    dispatch(
                        EditorAction.ExportFinished(
                            status = "Export failed: ${err.message}",
                            toast = "Export error: ${err.localizedMessage ?: "unknown"}"
                        )
                    )
                }
            )
        }
    }

    private fun startPlaybackLoop() {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (_uiState.value.isPlaying) {
                delay(33L)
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
        exportJob?.cancel()
        audioPreviewEngine?.release()
        super.onCleared()
    }
}

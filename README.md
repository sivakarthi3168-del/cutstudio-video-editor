# Multi-Track Video Editor UI Module (Layer 1: Presentation & UI)

CapCut-inspired mobile-only multi-track video editor UI module built with **Kotlin & Jetpack Compose** for Android (`:editor-ui`), paired with **matching SwiftUI component contracts** for iOS (`ios-swiftui-contracts/`).

## Structure

- `editor-ui/src/main/java/com/editor/ui/model/`
  - `ProjectGraph.kt` — Immutable `@Serializable` JSON project graph (schema v1)
  - `ToolModels.kt` — Decoupled sealed `ToolSheet` routing & feature enums
  - `ProjectGraphCodec.kt` — `kotlinx.serialization` JSON encoder/decoder
  - `EnginePorts.kt` — Layer 2 interfaces (`MediaRenderPort`, `AiProcessingPort`, `AudioRecorderPort`) + interactive stubs
- `editor-ui/src/main/java/com/editor/ui/state/`
  - `EditorUiState.kt` — Single immutable UI state snapshot & sealed `EditorAction` intents
  - `HistoryStack.kt` — Pure immutable Undo/Redo stack (`maxDepth = 50`)
  - `EditorReducer.kt` — Pure deterministic reducer for all editing, motion, audio, color, AI, and text actions
  - `MockProjectFactory.kt` — Realistic mock clips, audio waveforms, keyframe diamonds, beat markers, music/SFX/sticker/template libraries
  - `EditorViewModel.kt` — `StateFlow<EditorUiState>` holder + playback & voiceover timer coroutines
- `editor-ui/src/main/java/com/editor/ui/theme/EditorTheme.kt` — `#0B0D10` dark canvas, high-contrast accents, `Modifier.glassPanel()`, timecode formatting
- `editor-ui/src/main/java/com/editor/ui/components/`
  - `EditorTopBar.kt` — Back, inline rename, aspect ratio selector (`9:16`, `16:9`, `1:1`, `4:5`), resolution/FPS badge (`720p/1080p/4K`, `30/60fps`), Undo/Redo, JSON inspector, Export CTA
  - `PreviewViewport.kt` — Hardware canvas placeholder, active filter/mask/vignette preview, interactive draggable/pinchable/rotatable bounding box, doodle canvas, safe-zone grid toggle, play/pause, timecode, fullscreen preview
  - `MultiTrackTimeline.kt` — Virtualized multi-track timeline (`LazyColumn` + zoomable lanes), pinch-to-zoom, magnetic snapping with haptics, playhead scrubbing, track headers, waveforms, keyframe diamonds, beat-sync markers, transition badges, draggable trim handles
  - `ToolDock.kt` — Persistent 6-category bottom dock
  - `sheets/` — Glassmorphism `EditorBottomSheetHost` + all 6 interactive feature sheets (`EditTimingSheet`, `TransitionsMotionSheet`, `AudioBeatSyncSheet`, `VisualsColorMasksSheet`, `AiSmartToolsSheet`, `TextStickersTemplatesSheet`)
  - `EditorScreen.kt` — Entry point `VideoEditorRoute` / `EditorScreen`, Export dialog, JSON graph inspector modal
- `ios-swiftui-contracts/`
  - `EditorContracts.swift` — 1:1 `Codable` project graph & enums (schema v1)
  - `EditorStateContract.swift` — `EditorStoreProtocol`, `EditorAction`, Layer 2 ports
  - `EditorViewContracts.swift` — SwiftUI component protocols & `MultiTrackEditorShell`
- `app/` — Runnable Android launcher app (`CutStudio Editor`, `MainActivity` hosting `VideoEditorRoute`)
- `editor-ui/src/test/java/com/editor/ui/EditorReducerAndCodecTest.kt` — Unit tests covering JSON round-trip, split/delete/undo/redo, speed curves, transitions, keyframes, audio/beat sync, color/mask/chroma, Tamil/English/Tanglish captions, doodle strokes, and reel templates.

## Quick Start (Android Studio)

1. Clone this repository and open it in **Android Studio**.
2. Wait for Gradle sync (Android Studio will configure `local.properties` automatically).
3. Select the **`app`** run configuration and click **Run (`▶`)** on an emulator or device (Android 8.0+ / API 26+).

Or from the command line:

```bash
gradle :editor-ui:testDebugUnitTest
gradle :app:assembleDebug
```

## Wiring Layer 2 Engines Later

Implement `MediaRenderPort`, `AiProcessingPort`, and `AudioRecorderPort` and pass them into `EditorViewModel` (Android) or `EditorStoreProtocol` (iOS). All Layer 1 UI actions emit immutable `ProjectGraph` diffs without coupling to MediaCodec, GPU shaders, or AVFoundation.

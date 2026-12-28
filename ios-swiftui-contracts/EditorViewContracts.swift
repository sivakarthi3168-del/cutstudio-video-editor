import SwiftUI

// MARK: - Design Tokens (mirrored from EditorTheme.kt)

public enum EditorPalette {
    public static let canvasBackground = Color(red: 0x0B / 255, green: 0x0D / 255, blue: 0x10 / 255) // #0B0D10
    public static let surfaceElevated  = Color(red: 0x13 / 255, green: 0x16 / 255, blue: 0x1C / 255)
    public static let surfaceCard      = Color(red: 0x1B / 255, green: 0x20 / 255, blue: 0x29 / 255)
    public static let hairlineBorder   = Color(red: 0x2A / 255, green: 0x31 / 255, blue: 0x40 / 255)
    public static let accentCyan       = Color(red: 0x22 / 255, green: 0xD3 / 255, blue: 0xEE / 255)
    public static let accentViolet     = Color(red: 0xA8 / 255, green: 0x55 / 255, blue: 0xF7 / 255)
    public static let accentAmber      = Color(red: 0xF5 / 255, green: 0x9E / 255, blue: 0x0B / 255)
    public static let accentPink       = Color(red: 0xEC / 255, green: 0x48 / 255, blue: 0x99 / 255)
    public static let playheadRed      = Color(red: 0xFF / 255, green: 0x4D / 255, blue: 0x6D / 255)
}

// MARK: - Cross-Platform SwiftUI Component Contracts

/// Top bar contract: Back button, title, aspect ratio picker, resolution/FPS badge, Undo/Redo, Export.
public protocol EditorTopBarContract: View {
    var state: EditorUiState { get }
    var onAction: (EditorAction) -> Void { get }
    var onBack: () -> Void { get }
}

/// Preview viewport contract: AVPlayerLayer/Metal host slot, interactive bounding box,
/// doodle gesture canvas, safe-zone grid toggle, transport & fullscreen toggle.
public protocol PreviewViewportContract: View {
    var state: EditorUiState { get }
    var onAction: (EditorAction) -> Void { get }
}

/// Virtualized 60/120fps multi-track timeline contract: LazyVStack + ScrollView(.horizontal),
/// MagnificationGesture zoom, magnetic snapping, playhead scrubbing, waveform & keyframe diamonds.
public protocol MultiTrackTimelineContract: View {
    var state: EditorUiState { get }
    var onAction: (EditorAction) -> Void { get }
}

/// Bottom 6-category tool dock contract.
public protocol ToolDockContract: View {
    var activeCategory: ToolCategory { get }
    var isSheetOpen: Bool { get }
    var onSelectCategory: (ToolCategory) -> Void { get }
}

/// Glassmorphism bottom sheet host contract dispatching on `ToolSheet`.
public protocol EditorBottomSheetHostContract: View {
    var state: EditorUiState { get }
    var onAction: (EditorAction) -> Void { get }
}

// MARK: - Example Root Layout Shell matching Android EditorScreen.kt

public struct MultiTrackEditorShell<
    TopBar: EditorTopBarContract,
    Viewport: PreviewViewportContract,
    Timeline: MultiTrackTimelineContract,
    SheetHost: EditorBottomSheetHostContract,
    Dock: ToolDockContract
>: View {
    public let state: EditorUiState
    public let topBar: TopBar
    public let viewport: Viewport
    public let timeline: Timeline
    public let sheetHost: SheetHost
    public let dock: Dock

    public init(
        state: EditorUiState,
        topBar: TopBar,
        viewport: Viewport,
        timeline: Timeline,
        sheetHost: SheetHost,
        dock: Dock
    ) {
        self.state = state
        self.topBar = topBar
        self.viewport = viewport
        self.timeline = timeline
        self.sheetHost = sheetHost
        self.dock = dock
    }

    public var body: some View {
        ZStack {
            EditorPalette.canvasBackground.ignoresSafeArea()
            if state.isFullscreenPreview {
                viewport
            } else {
                VStack(spacing: 0) {
                    topBar
                    viewport
                    timeline
                    if state.activeSheet != nil {
                        sheetHost
                            .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 22))
                            .transition(.move(edge: .bottom).combined(with: .opacity))
                    }
                    dock
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

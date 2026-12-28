package com.editor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.AlignHorizontalCenter
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.Clip
import com.editor.ui.model.Track
import com.editor.ui.model.TrackType
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.parseHexColor

private val TRACK_HEADER_WIDTH = 66.dp
private val RULER_HEIGHT = 26.dp

/**
 * Virtualized multi-track timeline built for 60/120fps scrolling.
 * Features pinch-to-zoom, magnetic snapping, playhead scrubbing with haptics,
 * keyframe diamond markers, transition badges, audio waveforms, beat-sync markers,
 * and draggable left/right trim handles on the selected clip.
 */
@Composable
fun MultiTrackTimeline(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val horizontalScroll = rememberScrollState()
    val pxPerSec = state.timelineZoomPxPerSec
    val dpPerSec = with(density) { pxPerSec.toDp() }
    val totalTimelineSec = (state.totalDurationMs / 1000f) + 2f
    val totalTrackWidthDp = dpPerSec * totalTimelineSec

    // Provide subtle haptic tick when crossing a magnetic snap target
    LaunchedEffect(state.activeSnapLineMs) {
        if (state.activeSnapLineMs != null) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0D1016))
            .border(width = 1.dp, color = EditorColors.HairlineBorder)
    ) {
        // Timeline control strip (Snap, Zoom readout, Beat marker count)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(EditorColors.SurfaceElevated)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (state.magneticSnapEnabled) {
                        EditorColors.SnapYellow.copy(alpha = 0.16f)
                    } else {
                        EditorColors.SurfaceCard
                    },
                    border = BorderStroke(
                        1.dp,
                        if (state.magneticSnapEnabled) EditorColors.SnapYellow else EditorColors.HairlineBorder
                    ),
                    modifier = Modifier.clickable { onAction(EditorAction.ToggleMagneticSnap) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlignHorizontalCenter,
                            contentDescription = "Magnetic Snap",
                            tint = if (state.magneticSnapEnabled) EditorColors.SnapYellow else EditorColors.TextMuted,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = if (state.magneticSnapEnabled) "SNAP" else "FREE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                color = if (state.magneticSnapEnabled) EditorColors.SnapYellow else EditorColors.TextMuted
                            )
                        )
                    }
                }

                if (state.project.beatMarkersMs.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = EditorColors.AccentAmber,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${state.project.beatMarkersMs.size} beats",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                color = EditorColors.AccentAmber
                            )
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.ZoomIn, null, tint = EditorColors.TextMuted, modifier = Modifier.size(12.dp))
                Text(
                    text = "${(pxPerSec / 84f * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                )
            }
        }

        // Main timeline grid with pinned headers + zoomable horizontal lanes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(pxPerSec) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            onAction(EditorAction.SetTimelineZoom(pxPerSec * zoom))
                        }
                    }
                }
        ) {
            // Left pinned track header column
            Column(
                modifier = Modifier
                    .width(TRACK_HEADER_WIDTH)
                    .fillMaxHeight()
                    .background(Color(0xFF11151D))
            ) {
                // Ruler corner spacer
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RULER_HEIGHT)
                        .background(EditorColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TRACKS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = EditorColors.TextMuted)
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(state.project.tracks, key = { "hdr_${it.id}" }) { track ->
                        TrackHeaderCell(
                            track = track,
                            height = trackHeightFor(track.type),
                            onToggleMute = { onAction(EditorAction.ToggleTrackMute(track.id)) },
                            onToggleLock = { onAction(EditorAction.ToggleTrackLock(track.id)) },
                            onToggleVisibility = { onAction(EditorAction.ToggleTrackVisibility(track.id)) }
                        )
                    }
                }
            }

            // Right horizontally scrollable ruler + tracks + playhead + snap line
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScroll)
            ) {
                Box(
                    modifier = Modifier
                        .width(totalTrackWidthDp)
                        .fillMaxHeight()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Time ruler with beat-sync diamond markers and scrubbing gesture
                        TimeRulerBar(
                            totalDurationSec = totalTimelineSec,
                            pxPerSec = pxPerSec,
                            beatMarkersMs = state.project.beatMarkersMs,
                            onScrubToMs = { ms -> onAction(EditorAction.SeekTo(ms, enableSnap = true)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(RULER_HEIGHT)
                        )

                        // Virtualized multi-track lanes
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(state.project.tracks, key = { it.id }) { track ->
                                TrackLaneRow(
                                    track = track,
                                    selectedClipId = state.selectedClipId,
                                    pxPerSec = pxPerSec,
                                    beatMarkersMs = state.project.beatMarkersMs,
                                    height = trackHeightFor(track.type),
                                    onSelectClip = { clipId -> onAction(EditorAction.SelectClip(clipId)) },
                                    onTrimStart = { clipId, deltaMs ->
                                        onAction(EditorAction.TrimClipStart(clipId, deltaMs))
                                    },
                                    onTrimEnd = { clipId, deltaMs ->
                                        onAction(EditorAction.TrimClipEnd(clipId, deltaMs))
                                    }
                                )
                            }
                        }
                    }

                    // Vertical magnetic snap guide
                    val snapMs = state.activeSnapLineMs
                    if (snapMs != null) {
                        val snapX = with(density) { (snapMs / 1000f * pxPerSec).toDp() }
                        Box(
                            modifier = Modifier
                                .offset(x = snapX)
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(EditorColors.SnapYellow)
                        )
                    }

                    // Draggable Playhead needle
                    val playheadX = with(density) { (state.playheadMs / 1000f * pxPerSec).toDp() }
                    Box(
                        modifier = Modifier
                            .offset(x = playheadX - 8.dp)
                            .width(16.dp)
                            .fillMaxHeight()
                            .pointerInput(pxPerSec, state.totalDurationMs) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val deltaMs = (dragAmount / pxPerSec * 1000f).toLong()
                                    onAction(EditorAction.SeekTo(state.playheadMs + deltaMs, enableSnap = true))
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 12.dp, height = 12.dp)
                                .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp, topStart = 2.dp, topEnd = 2.dp))
                                .background(EditorColors.PlayheadRed)
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 11.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(EditorColors.PlayheadRed)
                        )
                    }
                }
            }
        }
    }
}

private fun trackHeightFor(type: TrackType): Dp = when (type) {
    TrackType.VIDEO -> 50.dp
    TrackType.AUDIO -> 42.dp
    TrackType.PIP_OVERLAY -> 34.dp
    TrackType.TEXT -> 30.dp
    TrackType.EFFECT -> 28.dp
}

@Composable
private fun TrackHeaderCell(
    track: Track,
    height: Dp,
    onToggleMute: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleVisibility: () -> Unit
) {
    val icon = when (track.type) {
        TrackType.VIDEO -> Icons.Rounded.Movie
        TrackType.PIP_OVERLAY -> Icons.Rounded.PictureInPictureAlt
        TrackType.AUDIO -> Icons.Rounded.MusicNote
        TrackType.TEXT -> Icons.Rounded.TextFields
        TrackType.EFFECT -> Icons.Rounded.AutoFixHigh
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(EditorColors.SurfaceElevated.copy(alpha = 0.85f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, null, tint = EditorColors.TextSecondary, modifier = Modifier.size(11.dp))
            Text(
                text = track.type.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    color = EditorColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (track.type == TrackType.AUDIO || track.type == TrackType.VIDEO) {
                Icon(
                    imageVector = if (track.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = "Mute",
                    tint = if (track.isMuted) EditorColors.AccentCoral else EditorColors.TextMuted,
                    modifier = Modifier
                        .size(12.dp)
                        .clickable { onToggleMute() }
                )
            } else {
                Icon(
                    imageVector = if (track.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Visibility",
                    tint = if (track.isVisible) EditorColors.TextMuted else EditorColors.AccentCoral,
                    modifier = Modifier
                        .size(12.dp)
                        .clickable { onToggleVisibility() }
                )
            }
            Icon(
                imageVector = if (track.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = "Lock",
                tint = if (track.isLocked) EditorColors.AccentAmber else EditorColors.TextMuted,
                modifier = Modifier
                    .size(12.dp)
                    .clickable { onToggleLock() }
            )
        }
    }
}

@Composable
private fun TimeRulerBar(
    totalDurationSec: Float,
    pxPerSec: Float,
    beatMarkersMs: List<Long>,
    onScrubToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xFF141821))
            .pointerInput(pxPerSec) {
                detectTapGestures { offset ->
                    val ms = (offset.x / pxPerSec * 1000f).toLong()
                    onScrubToMs(ms)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val majorStepSec = if (pxPerSec < 55f) 2 else 1
            val totalMajor = totalDurationSec.toInt() + 1
            for (sec in 0..totalMajor step majorStepSec) {
                val x = sec * pxPerSec
                drawLine(
                    color = EditorColors.TextMuted.copy(alpha = 0.65f),
                    start = Offset(x, size.height * 0.45f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.5f
                )
                // Minor half-second ticks
                val halfX = x + pxPerSec * 0.5f
                drawLine(
                    color = EditorColors.TextMuted.copy(alpha = 0.3f),
                    start = Offset(halfX, size.height * 0.7f),
                    end = Offset(halfX, size.height),
                    strokeWidth = 1f
                )
            }
            // Auto Beat-Sync markers (amber dots)
            beatMarkersMs.forEach { beatMs ->
                val x = (beatMs / 1000f) * pxPerSec
                drawCircle(
                    color = EditorColors.AccentAmber,
                    radius = 3.2f,
                    center = Offset(x, size.height * 0.25f)
                )
            }
        }
        val density = LocalDensity.current
        val majorStepSec = if (pxPerSec < 55f) 2 else 1
        for (sec in 0..totalDurationSec.toInt() step majorStepSec) {
            val xDp = with(density) { (sec * pxPerSec).toDp() }
            Text(
                text = "%02d:%02d".format(sec / 60, sec % 60),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = EditorColors.TextMuted),
                modifier = Modifier.offset(x = xDp + 2.dp, y = 1.dp)
            )
        }
    }
}

@Composable
private fun TrackLaneRow(
    track: Track,
    selectedClipId: String?,
    pxPerSec: Float,
    beatMarkersMs: List<Long>,
    height: Dp,
    onSelectClip: (String) -> Unit,
    onTrimStart: (String, Long) -> Unit,
    onTrimEnd: (String, Long) -> Unit
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(Color(0xFF0F131A))
    ) {
        // Subtle vertical beat-sync guide lines across track
        Canvas(modifier = Modifier.fillMaxSize()) {
            beatMarkersMs.forEach { ms ->
                val x = (ms / 1000f) * pxPerSec
                drawLine(
                    color = EditorColors.AccentAmber.copy(alpha = 0.14f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
            }
        }

        track.clips.forEach { clip ->
            val xDp = with(density) { (clip.startMs / 1000f * pxPerSec).toDp() }
            val wDp = with(density) { (clip.durationMs / 1000f * pxPerSec).toDp() }.coerceAtLeast(24.dp)
            val isSelected = clip.id == selectedClipId

            TimelineClipBlock(
                clip = clip,
                isSelected = isSelected,
                isLocked = track.isLocked,
                pxPerSec = pxPerSec,
                modifier = Modifier
                    .offset(x = xDp)
                    .width(wDp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp),
                onSelect = { onSelectClip(clip.id) },
                onTrimStart = { deltaMs -> onTrimStart(clip.id, deltaMs) },
                onTrimEnd = { deltaMs -> onTrimEnd(clip.id, deltaMs) }
            )

            // Transition badge between adjacent video clips
            val transition = clip.transitionOut
            if (transition != null && clip.trackType == TrackType.VIDEO) {
                Box(
                    modifier = Modifier
                        .offset(x = xDp + wDp - 9.dp)
                        .align(Alignment.CenterStart)
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .border(1.dp, EditorColors.CanvasBackground, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = transition.type.label.first().toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = EditorColors.CanvasBackground
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clip: Clip,
    isSelected: Boolean,
    isLocked: Boolean,
    pxPerSec: Float,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
    onTrimStart: (Long) -> Unit,
    onTrimEnd: (Long) -> Unit
) {
    val accent = parseHexColor(clip.accentHex)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = if (clip.trackType == TrackType.AUDIO) 0.25f else 0.55f),
                        accent.copy(alpha = if (clip.trackType == TrackType.AUDIO) 0.18f else 0.34f)
                    )
                )
            )
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color.White else accent.copy(alpha = 0.7f),
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(enabled = !isLocked) { onSelect() }
    ) {
        // Audio waveform canvas inside Audio track clips
        if (clip.trackType == TrackType.AUDIO && clip.waveformSamples.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 4.dp)) {
                val samples = clip.waveformSamples
                val barW = (size.width / samples.size).coerceAtLeast(1.5f)
                val centerY = size.height * 0.55f
                samples.forEachIndexed { idx, amp ->
                    val barH = size.height * 0.78f * amp
                    drawRect(
                        color = accent.copy(alpha = 0.85f),
                        topLeft = Offset(idx * barW, centerY - barH / 2f),
                        size = Size((barW * 0.65f).coerceAtLeast(1f), barH)
                    )
                }
            }
        }

        // Clip title label + status markers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isSelected) 11.dp else 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = clip.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (clip.isReversed) {
                Text("REV", style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, color = EditorColors.SnapYellow))
            }
            if (clip.isFrozenFrame) {
                Text("FRZ", style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, color = EditorColors.AccentCyan))
            }
        }

        // Keyframe diamond markers along bottom of clip
        if (clip.keyframes.isNotEmpty() && clip.durationMs > 0L) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                clip.keyframes.forEach { kf ->
                    val frac = (kf.timeOffsetMs.toFloat() / clip.durationMs.toFloat()).coerceIn(0f, 1f)
                    val cx = (size.width * frac).coerceIn(6f, size.width - 6f)
                    val cy = size.height - 7f
                    val r = 4.5f
                    val diamond = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(diamond, color = EditorColors.SnapYellow)
                }
            }
        }

        // Left & right trim handles when selected
        if (isSelected && !isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(9.dp)
                    .fillMaxHeight()
                    .background(Color.White, RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
                    .pointerInput(clip.id, pxPerSec) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = (dragAmount / pxPerSec * 1000f).toLong()
                            if (deltaMs != 0L) onTrimStart(deltaMs)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .background(EditorColors.CanvasBackground, CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(9.dp)
                    .fillMaxHeight()
                    .background(Color.White, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
                    .pointerInput(clip.id, pxPerSec) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = (dragAmount / pxPerSec * 1000f).toLong()
                            if (deltaMs != 0L) onTrimEnd(deltaMs)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .background(EditorColors.CanvasBackground, CircleShape)
                )
            }
        }
    }
}

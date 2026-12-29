package com.editor.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editor.ui.model.Clip
import com.editor.ui.model.ColorFilterPreset
import com.editor.ui.model.DoodleStroke
import com.editor.ui.model.MaskShape
import com.editor.ui.model.NormalizedPoint
import com.editor.ui.model.TrackType
import com.editor.ui.state.EditorAction
import com.editor.ui.state.EditorUiState
import com.editor.ui.theme.EditorColors
import com.editor.ui.theme.formatTimecode
import com.editor.ui.theme.parseHexColor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hardware-accelerated preview canvas placeholder (SurfaceView/TextureView slot)
 * with interactive bounding box manipulation for PIP/Text/Sticker layers,
 * doodle drawing overlay, safe-zone grid, and playback transport controls.
 */
@Composable
fun PreviewViewport(
    state: EditorUiState,
    onAction: (EditorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeVideoClip = remember(state.project, state.playheadMs) {
        state.project.tracks
            .firstOrNull { it.type == TrackType.VIDEO && it.isVisible }
            ?.clips
            ?.firstOrNull { state.playheadMs in it.startMs..it.endMs }
            ?: state.selectedClip
    }
    val activeOverlays = remember(state.project, state.playheadMs) {
        state.project.tracks
            .filter { (it.type == TrackType.PIP_OVERLAY || it.type == TrackType.TEXT) && it.isVisible }
            .flatMap { it.clips }
            .filter { state.playheadMs in it.startMs..it.endMs }
    }
    val activeEffect = remember(state.project, state.playheadMs) {
        state.project.tracks
            .firstOrNull { it.type == TrackType.EFFECT && it.isVisible }
            ?.clips
            ?.firstOrNull { state.playheadMs in it.startMs..it.endMs }
    }

    val pulseTransition = rememberInfiniteTransition(label = "preview_pulse")
    val ambientPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EditorColors.CanvasBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Aspect-ratio constrained canvas stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(
                        ratio = state.project.settings.aspectRatio.ratio,
                        matchHeightConstraintsFirst = true
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E121A))
                    .border(1.dp, EditorColors.HairlineBorder, RoundedCornerShape(14.dp))
            ) {
                val stageWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val stageHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
                val activeDoodlePoints = remember { mutableStateListOf<NormalizedPoint>() }
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val importedThumb = remember(activeVideoClip?.sourceUri, activeVideoClip?.isPhoto) {
                    val clip = activeVideoClip
                    if (clip != null && clip.isImportedMedia) {
                        com.editor.ui.media.MediaImportHelper.loadThumbnail(ctx, clip.sourceUri, clip.isPhoto)
                    } else {
                        null
                    }
                }

                // 1. Imported photo/video thumbnail preview with live scale/crop transform
                if (importedThumb != null && activeVideoClip != null) {
                    val imgBitmap = remember(importedThumb) { importedThumb.asImageBitmap() }
                    androidx.compose.foundation.Image(
                        bitmap = imgBitmap,
                        contentDescription = activeVideoClip.label,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(activeVideoClip.transform.cropZoom)
                            .offset {
                                IntOffset(
                                    x = (activeVideoClip.transform.cropOffsetX * stageWidthPx * 0.35f).roundToInt(),
                                    y = (activeVideoClip.transform.cropOffsetY * stageHeightPx * 0.35f).roundToInt()
                                )
                            }
                    )
                }

                // 1b. Hardware canvas overlay with filter/adjust/mask tint
                val filterColor = activeVideoClip?.visual?.filter?.let {
                    parseHexColor(it.tintHex, Color.Transparent)
                } ?: Color.Transparent
                val clipAccent = activeVideoClip?.accentHex?.let { parseHexColor(it) }
                    ?: EditorColors.AccentCyan
                val brightnessShift = activeVideoClip?.visual?.adjustments?.brightness ?: 0f

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val shift = sin(ambientPhase + state.playheadMs * 0.002f) * size.width * 0.08f
                    if (importedThumb == null) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    clipAccent.copy(alpha = (0.35f + brightnessShift * 0.15f).coerceIn(0.08f, 0.7f)),
                                    Color(0xFF0B0E14),
                                    EditorColors.AccentViolet.copy(alpha = 0.25f)
                                ),
                                start = Offset(shift, 0f),
                                end = Offset(size.width - shift, size.height)
                            )
                        )
                    }

                    // Simulated animated horizon grid / subject silhouette
                    val horizonY = size.height * (0.58f + sin(ambientPhase) * 0.015f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                clipAccent.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, horizonY - 26f),
                            radius = size.minDimension * 0.48f
                        ),
                        radius = size.minDimension * 0.48f,
                        center = Offset(size.width * 0.5f, horizonY - 26f)
                    )

                    // Simulated mask silhouette preview
                    val maskShape = activeVideoClip?.visual?.mask?.shape ?: MaskShape.NONE
                    if (maskShape != MaskShape.NONE) {
                        val maskColor = Color.Black.copy(alpha = 0.55f)
                        when (maskShape) {
                            MaskShape.CIRCLE -> drawCircle(
                                color = EditorColors.AccentCyan,
                                radius = size.minDimension * 0.36f,
                                style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                            )
                            MaskShape.LINEAR -> drawRect(
                                color = maskColor,
                                topLeft = Offset(0f, size.height * 0.65f),
                                size = Size(size.width, size.height * 0.35f)
                            )
                            MaskShape.MIRROR -> {
                                drawRect(maskColor, Offset.Zero, Size(size.width, size.height * 0.22f))
                                drawRect(maskColor, Offset(0f, size.height * 0.78f), Size(size.width, size.height * 0.22f))
                            }
                            MaskShape.FILMSTRIP -> {
                                drawRect(maskColor, Offset.Zero, Size(size.width * 0.14f, size.height))
                                drawRect(maskColor, Offset(size.width * 0.86f, 0f), Size(size.width * 0.14f, size.height))
                            }
                            MaskShape.NONE -> Unit
                        }
                    }

                    // Active color filter wash
                    if (activeVideoClip?.visual?.filter != ColorFilterPreset.NONE) {
                        drawRect(color = filterColor.copy(alpha = activeVideoClip?.visual?.filterIntensity ?: 0.5f))
                    }

                    // Vignette preview
                    val vignette = activeVideoClip?.visual?.adjustments?.vignette ?: 0f
                    if (vignette > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = vignette * 0.75f)),
                                radius = size.maxDimension * 0.68f
                            )
                        )
                    }

                    // Render persisted doodle strokes
                    state.project.doodleStrokes.forEach { stroke ->
                        drawDoodleStroke(stroke, size)
                    }
                    if (activeDoodlePoints.size > 1) {
                        drawDoodleStroke(
                            DoodleStroke(
                                id = "live",
                                colorHex = state.doodleBrushColorHex,
                                strokeWidthDp = state.doodleBrushWidthDp,
                                isEraser = state.doodleEraserEnabled,
                                points = activeDoodlePoints.toList()
                            ),
                            size
                        )
                    }
                }

                // 2. Status chips inside viewport corner (hardware canvas badge + active FX/AI)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.58f)
                    ) {
                        Text(
                            text = if (state.isPlaying) "LIVE • HW" else "PAUSED • HW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                color = if (state.isPlaying) EditorColors.AccentGreen else EditorColors.TextSecondary
                            ),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    if (activeVideoClip?.ai?.backgroundRemoved == true) {
                        ViewportMiniBadge("AI BG Cut", EditorColors.AccentViolet)
                    }
                    if (activeVideoClip?.ai?.stabilizerEnabled == true) {
                        ViewportMiniBadge("Stabilized", EditorColors.AccentTeal)
                    }
                    if (activeEffect != null) {
                        ViewportMiniBadge(activeEffect.label, EditorColors.AccentPink)
                    }
                }

                // Center active clip label hint
                if (activeVideoClip != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = (-24).dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = activeVideoClip.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = Color.White.copy(alpha = 0.88f),
                                fontWeight = FontWeight.Bold
                            )
                        )
                        val info = buildList {
                            if (activeVideoClip.isFrozenFrame) add("FREEZE")
                            if (activeVideoClip.isReversed) add("REV")
                            if (activeVideoClip.speed.curvePreset.name != "NONE") {
                                add(activeVideoClip.speed.curvePreset.label)
                            } else if (activeVideoClip.speed.multiplier != 1f) {
                                add("${"%.1f".format(activeVideoClip.speed.multiplier)}x")
                            }
                            if (activeVideoClip.visual.filter != ColorFilterPreset.NONE) {
                                add(activeVideoClip.visual.filter.label)
                            }
                        }.joinToString(" • ")
                        if (info.isNotEmpty()) {
                            Text(
                                text = info,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = EditorColors.AccentCyan
                                )
                            )
                        }
                    }
                }

                // 3. Safe-zone grid overlay (Rule of thirds + Reels/Shorts HUD guide)
                if (state.showSafeZoneGrid) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        val guideColor = Color.White.copy(alpha = 0.22f)
                        // Rule of thirds
                        drawLine(guideColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f, pathEffect = dash)
                        drawLine(guideColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1f, pathEffect = dash)
                        drawLine(guideColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f, pathEffect = dash)
                        drawLine(guideColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1f, pathEffect = dash)
                        // Safe-zone inset border
                        val insetX = size.width * 0.08f
                        val insetY = size.height * 0.12f
                        drawRoundRect(
                            color = EditorColors.AccentCyan.copy(alpha = 0.3f),
                            topLeft = Offset(insetX, insetY),
                            size = Size(size.width - insetX * 2, size.height - insetY * 2),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = Stroke(width = 1.2f, pathEffect = dash)
                        )
                    }
                }

                // 4. Interactive bounding boxes for active Text / Sticker / PIP layers
                activeOverlays.forEach { clip ->
                    InteractiveOverlayBox(
                        clip = clip,
                        isSelected = clip.id == state.selectedClipId,
                        stageWidthPx = stageWidthPx,
                        stageHeightPx = stageHeightPx,
                        onSelect = { onAction(EditorAction.SelectClip(clip.id)) },
                        onTransform = { dx, dy, scale, rot ->
                            onAction(
                                EditorAction.UpdateSelectedTransform(
                                    offsetXDelta = dx / stageWidthPx.coerceAtLeast(1f),
                                    offsetYDelta = dy / stageHeightPx.coerceAtLeast(1f),
                                    scaleFactor = scale,
                                    rotationDeltaDeg = rot
                                )
                            )
                        }
                    )
                }

                // 5. Doodle capture layer when Draw/Doodle mode is enabled
                if (state.isDoodleModeActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.dp, EditorColors.AccentPink, RoundedCornerShape(14.dp))
                            .pointerInput(state.doodleBrushColorHex, state.doodleBrushWidthDp, state.doodleEraserEnabled) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        activeDoodlePoints.clear()
                                        activeDoodlePoints.add(
                                            NormalizedPoint(
                                                (start.x / size.width).coerceIn(0f, 1f),
                                                (start.y / size.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activeDoodlePoints.add(
                                            NormalizedPoint(
                                                (change.position.x / size.width).coerceIn(0f, 1f),
                                                (change.position.y / size.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDragEnd = {
                                        if (activeDoodlePoints.size > 1) {
                                            onAction(
                                                EditorAction.AddDoodleStroke(
                                                    DoodleStroke(
                                                        id = "stk_${System.currentTimeMillis()}",
                                                        colorHex = state.doodleBrushColorHex,
                                                        strokeWidthDp = state.doodleBrushWidthDp,
                                                        isEraser = state.doodleEraserEnabled,
                                                        points = activeDoodlePoints.toList()
                                                    )
                                                )
                                            )
                                        }
                                        activeDoodlePoints.clear()
                                    },
                                    onDragCancel = { activeDoodlePoints.clear() }
                                )
                            }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EditorColors.AccentPink,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Brush, null, tint = Color.White, modifier = Modifier.size(11.dp))
                                Text("DRAW MODE", style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontSize = 8.sp))
                            }
                        }
                    }
                }
            }
        }

        // Transport bar: Timecode | Play/Pause | Safe-zone grid | Fullscreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatTimecode(state.playheadMs, state.project.settings.frameRate.fps),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EditorColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                )
                Text(
                    text = " / ${formatTimecode(state.totalDurationMs, state.project.settings.frameRate.fps)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EditorColors.TextMuted,
                        fontSize = 10.sp
                    )
                )
            }

            // Play / Pause pill
            Surface(
                shape = CircleShape,
                color = EditorColors.SurfaceCard,
                border = BorderStroke(1.dp, EditorColors.HairlineBorder),
                modifier = Modifier
                    .size(34.dp)
                    .clickable { onAction(EditorAction.TogglePlayPause) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = EditorColors.AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onAction(EditorAction.ToggleSafeZoneGrid) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridOn,
                        contentDescription = "Safe-Zone Grid",
                        tint = if (state.showSafeZoneGrid) EditorColors.AccentCyan else EditorColors.TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = { onAction(EditorAction.ToggleFullscreenPreview) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (state.isFullscreenPreview) {
                            Icons.Rounded.FullscreenExit
                        } else {
                            Icons.Rounded.Fullscreen
                        },
                        contentDescription = "Fullscreen Preview",
                        tint = EditorColors.TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewportMiniBadge(label: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = tint, modifier = Modifier.size(9.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = Color.White),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InteractiveOverlayBox(
    clip: Clip,
    isSelected: Boolean,
    stageWidthPx: Float,
    stageHeightPx: Float,
    onSelect: () -> Unit,
    onTransform: (dx: Float, dy: Float, scale: Float, rotDeg: Float) -> Unit
) {
    val t = clip.transform
    val density = LocalDensity.current
    val widthDp = with(density) { (stageWidthPx * t.boxWidthRatio).toDp() }
    val heightDp = with(density) { (stageHeightPx * t.boxHeightRatio).toDp() }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = ((stageWidthPx * 0.5f) + t.offsetX * stageWidthPx - (stageWidthPx * t.boxWidthRatio * 0.5f)).roundToInt(),
                    y = ((stageHeightPx * 0.5f) + t.offsetY * stageHeightPx - (stageHeightPx * t.boxHeightRatio * 0.5f)).roundToInt()
                )
            }
            .size(width = widthDp.coerceAtLeast(48.dp), height = heightDp.coerceAtLeast(30.dp))
            .scale(t.scale)
            .rotate(t.rotationDeg)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    clip.trackType == TrackType.PIP_OVERLAY -> Color(0xCC1E293B)
                    clip.stickerEmoji != null -> Color.Transparent
                    else -> Color(0x880B0D10)
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) EditorColors.AccentCyan else Color.White.copy(alpha = 0.25f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onSelect() }
            .pointerInput(clip.id) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    onSelect()
                    onTransform(pan.x, pan.y, zoom, rotation)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            clip.stickerEmoji != null -> Text(
                text = clip.stickerEmoji,
                fontSize = 28.sp,
                textAlign = TextAlign.Center
            )
            clip.textOverlay != null -> Text(
                text = clip.textOverlay.text,
                color = parseHexColor(clip.textOverlay.colorHex, Color.White),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            else -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "PIP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        color = EditorColors.AccentAmber,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = clip.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = Color.White),
                    maxLines = 1
                )
            }
        }

        // Corner handles when selected
        if (isSelected) {
            listOf(
                Alignment.TopStart,
                Alignment.TopEnd,
                Alignment.BottomStart,
                Alignment.BottomEnd
            ).forEach { corner ->
                Box(
                    modifier = Modifier
                        .align(corner)
                        .size(7.dp)
                        .background(Color.White, CircleShape)
                        .border(1.dp, EditorColors.AccentCyan, CircleShape)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-10).dp, y = (-2).dp)
                    .size(14.dp)
                    .background(EditorColors.AccentCyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.RotateRight, null, tint = EditorColors.CanvasBackground, modifier = Modifier.size(9.dp))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDoodleStroke(
    stroke: DoodleStroke,
    canvasSize: Size
) {
    if (stroke.points.size < 2) return
    val path = Path().apply {
        val first = stroke.points.first()
        moveTo(first.x * canvasSize.width, first.y * canvasSize.height)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            lineTo(pt.x * canvasSize.width, pt.y * canvasSize.height)
        }
    }
    drawPath(
        path = path,
        color = if (stroke.isEraser) Color(0xFF0E121A) else parseHexColor(stroke.colorHex, EditorColors.AccentPink),
        style = Stroke(
            width = stroke.strokeWidthDp * density,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

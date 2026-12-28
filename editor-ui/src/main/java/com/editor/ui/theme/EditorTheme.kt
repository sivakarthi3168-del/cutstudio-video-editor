package com.editor.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * High-contrast dark palette centered on the #0B0D10 editor canvas.
 * Shared token values are mirrored in ios-swiftui-contracts/EditorViewContracts.swift.
 */
object EditorColors {
    val CanvasBackground = Color(0xFF0B0D10)
    val SurfaceElevated = Color(0xFF13161C)
    val SurfaceGlass = Color(0xE0151921)
    val SurfaceCard = Color(0xFF1B2029)
    val SurfaceHover = Color(0xFF232A36)
    val HairlineBorder = Color(0xFF2A3140)
    val GlassHighlight = Color(0x28FFFFFF)

    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF9AA4B5)
    val TextMuted = Color(0xFF667085)

    val AccentCyan = Color(0xFF22D3EE)
    val AccentTeal = Color(0xFF14B8A6)
    val AccentViolet = Color(0xFFA855F7)
    val AccentPink = Color(0xFFEC4899)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentGreen = Color(0xFF10B981)
    val AccentCoral = Color(0xFFFB7185)
    val PlayheadRed = Color(0xFFFF4D6D)
    val SnapYellow = Color(0xFFFACC15)
}

private val EditorDarkColorScheme = darkColorScheme(
    primary = EditorColors.AccentCyan,
    onPrimary = EditorColors.CanvasBackground,
    secondary = EditorColors.AccentViolet,
    onSecondary = EditorColors.TextPrimary,
    tertiary = EditorColors.AccentPink,
    background = EditorColors.CanvasBackground,
    onBackground = EditorColors.TextPrimary,
    surface = EditorColors.SurfaceElevated,
    onSurface = EditorColors.TextPrimary,
    surfaceVariant = EditorColors.SurfaceCard,
    onSurfaceVariant = EditorColors.TextSecondary,
    outline = EditorColors.HairlineBorder,
    error = EditorColors.AccentCoral
)

private val EditorTypography = Typography(
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = EditorColors.TextPrimary,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = EditorColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        color = EditorColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = EditorColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        color = EditorColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        color = EditorColors.TextSecondary
    )
)

@Composable
fun VideoEditorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EditorDarkColorScheme,
        typography = EditorTypography,
        content = content
    )
}

/** Glassmorphism surface modifier for bottom sheets, floating HUD pills, and modals. */
fun Modifier.glassPanel(
    cornerRadius: Dp = 22.dp,
    fillBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0xEB181D27),
            Color(0xF5101319)
        )
    )
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(fillBrush)
    .border(
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(EditorColors.GlassHighlight, EditorColors.HairlineBorder)
            )
        ),
        shape = RoundedCornerShape(cornerRadius)
    )

fun parseHexColor(hex: String, fallback: Color = EditorColors.AccentCyan): Color =
    runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)

/** Formats milliseconds as MM:SS.ff timecode based on active frame rate. */
fun formatTimecode(ms: Long, fps: Int = 60): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val frame = ((safeMs % 1_000L) * fps / 1_000L).toInt()
    return "%02d:%02d.%02d".format(minutes, seconds, frame)
}

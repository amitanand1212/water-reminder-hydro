package com.wateralarms.waterreminder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.ui.theme.HydroColors

// The RN app drew its icons with react-native-svg. These are the same paths,
// parsed from their SVG path data and drawn on a Canvas scaled to the viewBox.

private val pathCache = HashMap<String, Path>()

private fun svg(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

private fun DrawScope.fill(d: String, color: Color, alpha: Float = 1f) =
    drawPath(svg(d), color, alpha = alpha)

private fun DrawScope.stroke(
    d: String,
    color: Color,
    width: Float,
    cap: StrokeCap = StrokeCap.Butt,
    join: StrokeJoin = StrokeJoin.Miter,
    alpha: Float = 1f,
) = drawPath(svg(d), color, alpha = alpha, style = Stroke(width, cap = cap, join = join))

/** Canvas whose drawing coordinates are the SVG viewBox ([vw] × [vh]). */
@Composable
fun SvgCanvas(width: Dp, height: Dp, vw: Float, vh: Float, modifier: Modifier = Modifier, draw: DrawScope.() -> Unit) {
    Canvas(modifier.size(width, height)) {
        scale(size.width / vw, size.height / vh, pivot = Offset.Zero) { draw() }
    }
}

@Composable
private fun Icon24(size: Dp, draw: DrawScope.() -> Unit) = SvgCanvas(size, size, 24f, 24f, draw = draw)

private const val GLASS = "M6 3 L18 3 L16.5 20 Q16.3 21 15.3 21 L8.7 21 Q7.7 21 7.5 20 Z"

@Composable
fun GlassIcon(size: Dp = 28.dp, color: Color = HydroColors.primary) = Icon24(size) {
    fill(GLASS, color, 0.18f)
    fill("M7 11 L17 11 L16.5 20 Q16.3 21 15.3 21 L8.7 21 Q7.7 21 7.5 20 Z", color, 0.9f)
    stroke(GLASS, color, 1.4f, join = StrokeJoin.Round)
}

@Composable
fun DropletIcon(size: Dp = 28.dp, color: Color = HydroColors.primary) = Icon24(size) {
    fill("M12 2.5 C12 2.5 5 10 5 14.5 C5 18.6 8.1 21 12 21 C15.9 21 19 18.6 19 14.5 C19 10 12 2.5 12 2.5 Z", color)
    stroke("M9 14.5 C9 16.5 10.3 18 12 18.3", Color.White, 1.4f, cap = StrokeCap.Round, alpha = 0.6f)
}

@Composable
fun ClockIcon(size: Dp = 28.dp, color: Color = HydroColors.primary) = Icon24(size) {
    drawCircle(color, radius = 9f, center = Offset(12f, 12f), style = Stroke(2f))
    stroke("M12 7 L12 12 L15.5 14", color, 2f, StrokeCap.Round, StrokeJoin.Round)
}

@Composable
fun FlameIcon(size: Dp = 28.dp, color: Color = HydroColors.streakOrange) = Icon24(size) {
    fill("M12 2 C12 2 6 7 6 13 a6 6 0 0 0 12 0 c0 -2.5 -1.5 -4.5 -2.5 -5.8 c-0.3 1.6 -1.4 2.3 -2 1.8 C14.5 8.5 15 5 12 2 Z", color)
    fill("M12 12 C10 13 9.5 15 11 16.5 a2.4 2.4 0 0 0 3.4 -0.2 C15.5 15 14.5 13.5 13.5 13 C13.4 13.9 12.8 14.2 12.4 14 C12 13.7 12.3 12.8 12 12 Z", Color(0xFFFFC93C))
}

@Composable
fun HomeTabIcon(size: Dp = 22.dp, color: Color, fill: Color? = null) = Icon24(size) {
    val d = "M3 11 L12 3 L21 11 V20 a1 1 0 0 1 -1 1 H4 a1 1 0 0 1 -1 -1 Z"
    if (fill != null) fill(d, fill)
    stroke(d, color, 2f, join = StrokeJoin.Round)
}

@Composable
fun HistoryTabIcon(size: Dp = 22.dp, color: Color) = Icon24(size) {
    stroke("M6 20 L6 13", color, 2.4f, StrokeCap.Round)
    stroke("M12 20 L12 8", color, 2.4f, StrokeCap.Round)
    stroke("M18 20 L18 4", color, 2.4f, StrokeCap.Round)
}

@Composable
fun RewardsTabIcon(size: Dp = 22.dp, color: Color) = Icon24(size) {
    stroke("M7 4 H17 V9 a5 5 0 0 1 -10 0 Z", color, 2f, join = StrokeJoin.Round)
    stroke("M7 5 H4 c0 3 1 4 3 4", color, 2f)
    stroke("M17 5 H20 c0 3 -1 4 -3 4", color, 2f)
    stroke("M12 14 L12 18", color, 2f, StrokeCap.Round)
    stroke("M8 20 L16 20", color, 2f, StrokeCap.Round)
}

@Composable
fun ProfileTabIcon(size: Dp = 22.dp, color: Color) = Icon24(size) {
    drawCircle(color, radius = 4f, center = Offset(12f, 8f), style = Stroke(2f))
    stroke("M4 21 c0 -4.5 3.5 -7 8 -7 s8 2.5 8 7", color, 2f, StrokeCap.Round)
}

/** Friendly water-droplet mascot (smiling, with little arms). */
@Composable
fun DropletMascot(size: Dp, modifier: Modifier = Modifier) =
    SvgCanvas(size, size * 1.15f, 100f, 115f, modifier) {
        val primary = HydroColors.primary
        val dark = Color(0xFF1A1A2E)
        val cheek = Color(0xFFFF9CAD)
        // Little arms
        stroke("M16 70 Q4 60 8 50", primary, 6f, StrokeCap.Round)
        stroke("M84 70 Q96 60 92 50", primary, 6f, StrokeCap.Round)
        // Body
        drawPath(
            svg("M50 4 C50 4 14 50 14 73 C14 93 30 106 50 106 C70 106 86 93 86 73 C86 50 50 4 50 4 Z"),
            Brush.verticalGradient(listOf(HydroColors.primaryLight, primary), startY = 4f, endY = 106f),
        )
        // Shine
        rotate(-20f, pivot = Offset(36f, 46f)) {
            drawOval(Color.White, Offset(29f, 33f), Size(14f, 26f), alpha = 0.35f)
        }
        // Eyes
        drawCircle(Color.White, 6f, Offset(40f, 72f))
        drawCircle(Color.White, 6f, Offset(60f, 72f))
        drawCircle(dark, 3f, Offset(41f, 73f))
        drawCircle(dark, 3f, Offset(61f, 73f))
        drawCircle(Color.White, 1f, Offset(42.5f, 71.5f))
        drawCircle(Color.White, 1f, Offset(62.5f, 71.5f))
        // Smile
        stroke("M42 84 Q50 92 58 84", dark, 2.5f, StrokeCap.Round)
        // Cheeks
        drawOval(cheek, Offset(29f, 79.5f), Size(8f, 5f), alpha = 0.6f)
        drawOval(cheek, Offset(63f, 79.5f), Size(8f, 5f), alpha = 0.6f)
    }

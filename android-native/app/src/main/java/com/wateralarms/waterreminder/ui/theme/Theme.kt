package com.wateralarms.waterreminder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt

object HydroColors {
    val primary = Color(0xFF1E88FF)
    val primaryLight = Color(0xFF6EC6FF)
    val primaryDark = Color(0xFF1565C0)
    val background = Color(0xFFF7FBFF)
    val backgroundGradientEnd = Color(0xFFD6EEFF)
    val backgroundTabEnd = Color(0xFFEBF5FF)
    val surface = Color.White
    val success = Color(0xFF34C759)
    val warning = Color(0xFFFF9500)
    val error = Color(0xFFFF3B30)
    val textPrimary = Color(0xFF1A1A2E)
    val textSecondary = Color(0xFF6B7280)
    val textTertiary = Color(0xFF9CA3AF)
    val border = Color(0xFFE5E7EB)
    val ringTrack = Color(0xFFE3F2FD)
    val streakOrange = Color(0xFFFF6B35)
    val xpGold = Color(0xFFFFB800)

    val add250Bg = Color(0xFFE3F2FD)
    val add250Icon = Color(0xFF1E88FF)
    val add500Bg = Color(0xFFE0F7FA)
    val add500Icon = Color(0xFF00ACC1)
    val add750Bg = Color(0xFFEDE7F6)
    val add750Icon = Color(0xFF7B1FA2)
    val add1000Bg = Color(0xFFFFF3E0)
    val add1000Icon = Color(0xFFFF6D00)
}

/** `Colors.primary + "12"` in the RN code: the same color at a hex alpha. */
fun Color.hexAlpha(alpha: Int): Color = copy(alpha = alpha / 255f)

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/** Widest a content column may get — only affects tablets/foldables. */
val MaxContentWidth = 520.dp

// Proportional sizing relative to the design device (~393dp wide), as in the
// RN app's utils/responsive.ts.
private const val BASE_WIDTH = 393f

/** Font size that shrinks gently on narrow phones but never grows. */
@Composable
@ReadOnlyComposable
fun fs(size: Number): TextUnit {
    val s = size.toFloat()
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    val moderate = s + (s * width / BASE_WIDTH - s) * 0.5f
    return min(s, moderate).roundToInt().sp
}

/** Fixed-size image dimension that scales down on narrow phones, never up. */
@Composable
@ReadOnlyComposable
fun imageDp(size: Int): Dp {
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    return (size * min(width / BASE_WIDTH, 1f)).roundToInt().dp
}

@Composable
fun HydroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = HydroColors.primary,
            background = HydroColors.background,
            surface = HydroColors.surface,
            onSurface = HydroColors.textPrimary,
            onBackground = HydroColors.textPrimary,
            error = HydroColors.error,
        ),
        content = content,
    )
}

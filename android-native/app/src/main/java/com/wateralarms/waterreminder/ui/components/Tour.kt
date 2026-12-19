package com.wateralarms.waterreminder.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.fs
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Parts of the main screen the first-run tour points at. */
enum class TourTarget { Ring, QuickAdd, Reminder, TabBar }

private data class TourStep(val target: TourTarget, val title: String, val body: String)

private val STEPS = listOf(
    TourStep(TourTarget.Ring, "Your daily goal 💧", "This ring fills up as you drink. Reach 100% to grow your streak."),
    TourStep(TourTarget.QuickAdd, "Log water in one tap", "Tap a glass size whenever you drink. Logged one by mistake? Remove it from Today's Drinks."),
    TourStep(TourTarget.Reminder, "Gentle reminders ⏰", "We'll remind you to drink through the day. Change the times in Profile."),
    TourStep(TourTarget.TabBar, "Track your progress", "See past days in History, earn badges in Rewards, and adjust settings in Profile."),
)

/** Where each [TourTarget] sits on screen, filled in by [tourTarget]. */
class TourTargets {
    internal val bounds = mutableStateMapOf<TourTarget, Rect>()
}

val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/** Report this element's position so the tour can spotlight it. */
@Composable
fun Modifier.tourTarget(target: TourTarget): Modifier {
    val targets = LocalTourTargets.current ?: return this
    return onGloballyPositioned { targets.bounds[target] = it.boundsInRoot() }
}

/** Remembers that a brand-new user still has the tour to see. */
object TourPrefs {
    private fun prefs(context: Context) = context.getSharedPreferences("hydro_tour", Context.MODE_PRIVATE)
    fun isPending(context: Context) = prefs(context).getBoolean("pending", false)
    fun setPending(context: Context, pending: Boolean) = prefs(context).edit().putBoolean("pending", pending).apply()
}

/**
 * Full-screen coach marks: dims everything except the current target and
 * explains it. Must be laid out at the same origin as the targets (the root).
 * Steps whose target is missing or off screen are skipped.
 */
@Composable
fun TourOverlay(targets: TourTargets, onFinish: () -> Unit) {
    // Let the screen settle (entrance animations, layout) before measuring.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(700)
        started = true
    }
    if (!started) return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val screenH = with(density) { maxHeight.toPx() }
        val screenW = with(density) { maxWidth.toPx() }
        val steps = remember(targets.bounds.toMap(), screenH) {
            STEPS.filter { s ->
                val r = targets.bounds[s.target]
                r != null && r.height > 0 && r.top >= 0 && r.bottom <= screenH
            }
        }
        var index by remember { mutableIntStateOf(0) }
        if (steps.isEmpty()) {
            LaunchedEffect(Unit) { onFinish() }
            return@BoxWithConstraints
        }
        val step = steps[index.coerceAtMost(steps.lastIndex)]
        val pad = with(density) { 8.dp.toPx() }
        val hole = targets.bounds.getValue(step.target).let {
            Rect(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad)
        }
        val fade by animateFloatAsState(1f, tween(250), label = "tourFade")
        val isLast = index >= steps.lastIndex
        fun next() = if (isLast) onFinish() else index++

        BackHandler { onFinish() }

        // Dim layer with a rounded cut-out; swallows taps so the app underneath can't be used mid-tour.
        Canvas(
            Modifier
                .fillMaxSize()
                .alpha(fade)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
        ) {
            val radius = CornerRadius(24.dp.toPx())
            drawRect(Color.Black.copy(alpha = 0.72f))
            drawRoundRect(Color.Transparent, hole.topLeft, hole.size, radius, blendMode = BlendMode.Clear)
            drawRoundRect(
                HydroColors.primaryLight, hole.topLeft, hole.size, radius,
                style = Stroke(2.dp.toPx()),
            )
        }

        // Tooltip below the hole if it fits, otherwise above.
        var cardH by remember { mutableIntStateOf(0) }
        val gap = with(density) { 14.dp.toPx() }
        val margin = with(density) { 20.dp.toPx() }
        val below = hole.bottom + gap + cardH <= screenH - margin
        val y = if (below) hole.bottom + gap else hole.top - gap - cardH
        Column(
            Modifier
                .offset { IntOffset(0, y.coerceAtLeast(margin).roundToInt()) }
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .onSizeChanged { cardH = it.height }
                .alpha(if (cardH == 0) 0f else 1f)
                .shadow(12.dp, RoundedCornerShape(20.dp))
                .background(HydroColors.surface, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(step.title, fontSize = fs(17), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)
            Text(step.body, fontSize = fs(14), lineHeight = fs(20), color = HydroColors.textSecondary)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Progress dots
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.indices.forEach { i ->
                        Box(
                            Modifier
                                .size(if (i == index) 18.dp else 7.dp, 7.dp)
                                .background(
                                    if (i == index) HydroColors.primary else HydroColors.border,
                                    CircleShape,
                                ),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!isLast) {
                    Text(
                        "Skip",
                        fontSize = fs(14), fontWeight = FontWeight.SemiBold, color = HydroColors.textSecondary,
                        modifier = Modifier
                            .clickable(onClick = onFinish)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    if (isLast) "Got it!" else "Next",
                    fontSize = fs(14), fontWeight = FontWeight.Bold, color = Color.White,
                    modifier = Modifier
                        .background(HydroColors.primary, RoundedCornerShape(100.dp))
                        .clickable { next() }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                )
            }
        }
    }
}

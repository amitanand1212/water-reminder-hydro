package com.wateralarms.waterreminder.ui.screens

import com.wateralarms.waterreminder.ui.components.vol
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.R
import com.wateralarms.waterreminder.ads.NativeAdCard
import com.wateralarms.waterreminder.ads.NativeAds
import com.wateralarms.waterreminder.data.HydrationStore
import com.wateralarms.waterreminder.data.calculateXPForWater
import com.wateralarms.waterreminder.data.mlToLitres
import com.wateralarms.waterreminder.data.percentComplete
import com.wateralarms.waterreminder.ui.components.CenteredText
import com.wateralarms.waterreminder.ui.components.HydroButton
import com.wateralarms.waterreminder.ui.components.HydroCard
import com.wateralarms.waterreminder.ui.components.ProgressBar
import com.wateralarms.waterreminder.ui.components.ProgressRing
import com.wateralarms.waterreminder.ui.components.ScreenColumn
import com.wateralarms.waterreminder.ui.components.VSpace
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.Spacing
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha
import com.wateralarms.waterreminder.ui.theme.imageDp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Three-phase drinking flow: ready → drinking (2s progress) → "Great Job".
 * The intake is saved when the success phase appears; the screen then closes
 * itself after 2.5s, so tapping "Awesome!" is optional.
 */
@Composable
fun DrinkingScreen(store: HydrationStore, amount: Int, onClose: () -> Unit, onSavedAndExit: () -> Unit) {
    val state by store.state.collectAsState()
    // Snapshot of today before this drink, so the totals below don't double-count
    // once addWater updates the store.
    val before = remember { store.state.value.todayRecord() }
    val currentPct = percentComplete(before.totalMl, before.goalMl)
    val newTotal = before.totalMl + amount
    val newPct = percentComplete(newTotal, before.goalMl)

    var phase by remember { mutableIntStateOf(0) }
    // Decided when the success phase starts, so the layout doesn't jump if an
    // ad finishes loading while it is on screen.
    var showAd by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Load now if none is ready, so one can arrive during the ~3s drinking animation.
    LaunchedEffect(Unit) { NativeAds.preload(context) }
    var drinkProgress by remember { mutableFloatStateOf(0f) }
    val saved = remember { booleanArrayOf(false) }
    val exited = remember { booleanArrayOf(false) }

    fun close() {
        if (exited[0]) return
        exited[0] = true
        onClose()
    }

    fun saveAndExit() {
        if (exited[0]) return
        exited[0] = true
        if (!saved[0]) {
            saved[0] = true
            store.addWater(amount)
        }
        onSavedAndExit()
    }

    BackHandler { if (phase == 2) saveAndExit() else close() }

    // Entrance
    val enter = remember { Animatable(0f) }
    val cardScale = remember { Animatable(0.95f) }
    val statsIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { enter.animateTo(1f, tween(300)) }
        cardScale.animateTo(1f, spring(dampingRatio = 0.5f))
    }

    LaunchedEffect(phase) {
        when (phase) {
            1 -> {
                var p = 0f
                while (p < 1f) {
                    delay(80)
                    p += 0.04f
                    drinkProgress = p.coerceAtMost(1f)
                }
                delay(400)
                phase = 2
            }
            2 -> {
                showAd = NativeAds.hasAd
                if (!saved[0]) {
                    saved[0] = true
                    store.addWater(amount)
                }
                launch {
                    delay(300)
                    statsIn.animateTo(1f, tween(600))
                }
                // Stay a little longer when an ad is on screen, so it isn't
                // yanked away the moment it appears.
                delay(if (showAd) 6000 else 2500)
                saveAndExit()
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.linearGradient(
                        listOf(HydroColors.background, HydroColors.backgroundGradientEnd, HydroColors.background),
                        Offset.Zero, Offset(size.width * 0.2f, size.height),
                    ),
                )
            },
    ) {
        val w = maxWidth
        val h = maxHeight
        // Floating bubbles
        listOf(
            Triple(0.15f, 0.10f, 12), Triple(0.90f, 0.20f, 8), Triple(0.08f, 0.35f, 16),
            Triple(0.75f, 0.15f, 10), Triple(0.05f, 0.50f, 8),
        ).forEach { (x, y, s) ->
            Box(
                Modifier
                    .offset(w * x, h * y)
                    .size(s.dp)
                    .background(HydroColors.primary.hexAlpha(0x20), CircleShape),
            )
        }

        if (phase == 2) {
            listOf("🎉", "✨", "🎊", "💧", "⭐", "🎈").forEachIndexed { i, emoji ->
                Text(
                    emoji,
                    fontSize = fs(18 + (i % 3) * 6),
                    modifier = Modifier
                        .offset(w * (0.05f + (i % 3) * 0.35f), h * (0.10f + i * 0.12f))
                        .alpha(0.7f),
                )
            }
        }

        ScreenColumn(
            modifier = Modifier
                .alpha(enter.value)
                .offset(y = (40 * (1 - enter.value)).dp),
            horizontalPadding = Spacing.lg,
            topExtra = Spacing.xxl,
            bottomExtra = Spacing.lg,
            includeNavBar = true,
            spacing = Spacing.md,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val mascot = Modifier.padding(vertical = Spacing.sm).size(imageDp(325), imageDp(375))
            when (phase) {
                0 -> {
                    PhaseTitle("Hydration Time 💧")
                    ProgressRing(currentPct, 100.dp, 8.dp) {
                        Text("$currentPct%", fontSize = fs(14), fontWeight = FontWeight.Bold, color = HydroColors.primary)
                    }
                    Image(painterResource(R.drawable.mascot_ready), null, mascot, contentScale = ContentScale.Fit)
                    HydroCard(Modifier.fillMaxWidth().scale(cardScale.value), padding = 20.dp) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            CenteredText("Ready to drink!", 18, HydroColors.textPrimary, FontWeight.Bold)
                            VSpace(6.dp)
                            CenteredText("Drink water and stay healthy 💙", 13, HydroColors.textSecondary)
                            VSpace(12.dp)
                            AmountChip(amount, withGlass = false)
                        }
                    }
                    HydroButton("1. Start Drinking 💧", { phase = 1 }, Modifier.padding(bottom = Spacing.lg))
                }
                1 -> {
                    PhaseTitle("Hydration Time 💧")
                    Image(painterResource(R.drawable.mascot_drinking), null, mascot, contentScale = ContentScale.Fit)
                    HydroCard(Modifier.fillMaxWidth(), padding = 20.dp) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            CenteredText("Drinking Water...", 18, HydroColors.textPrimary, FontWeight.Bold)
                            VSpace(4.dp)
                            CenteredText("Please wait a moment", 13, HydroColors.textSecondary)
                            VSpace(12.dp)
                            ProgressBar(drinkProgress, height = 10.dp, animated = false)
                            VSpace(12.dp)
                            AmountChip(amount, withGlass = true)
                        }
                    }
                    Text(
                        "\"Every sip you take, brings you closer to a healthier you! 💙\"",
                        fontSize = fs(13), color = HydroColors.textSecondary, fontStyle = FontStyle.Italic,
                        lineHeight = fs(20), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = Spacing.md),
                    )
                }
                else -> {
                    VSpace(Spacing.sm)
                    Text("Great Job! 🎉", fontSize = fs(24), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)
                    Text("Water Intake Added", fontSize = fs(14), color = HydroColors.textSecondary)
                    // Smaller here so the card, stats and button fit on one screen.
                    // With an ad ready, a compact native card takes the mascot's place.
                    if (showAd) {
                        NativeAdCard(Modifier.fillMaxWidth(), compact = true)
                    } else {
                        Image(
                            painterResource(R.drawable.mascot_ready), null,
                            Modifier.size(imageDp(200), imageDp(240)), contentScale = ContentScale.Fit,
                        )
                    }
                    HydroCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("💧", fontSize = fs(32))
                            Column {
                                Text("+${amount}ml Added!", fontSize = fs(18), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary)
                                Text("Keep it up, you're doing amazing! 💙", fontSize = fs(12), color = HydroColors.textSecondary)
                            }
                        }
                        VSpace(16.dp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            ProgressRing(newPct, 80.dp, 8.dp) {
                                Text("$newPct%", fontSize = fs(14), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Today's Progress", fontSize = fs(12), color = HydroColors.textSecondary)
                                Text("${vol(newTotal)} / ${vol(before.goalMl)}", fontSize = fs(18), fontWeight = FontWeight.Bold, color = HydroColors.primary)
                                Text("Remaining: ${vol(maxOf(0, before.goalMl - newTotal))}", fontSize = fs(12), color = HydroColors.textSecondary)
                            }
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .alpha(statsIn.value)
                            .offset(y = (20 * (1 - statsIn.value)).dp)
                            .background(HydroColors.surface, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatItem("🥛", "${before.entries.size + 1}", "Glasses Today", Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(40.dp).background(HydroColors.border))
                        StatItem("🔥", "${state.streak.currentStreak}", "Day Streak", Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(40.dp).background(HydroColors.border))
                        StatItem("⭐", "+${calculateXPForWater(amount)}", "XP Earned", Modifier.weight(1f))
                    }
                    HydroButton("Awesome! →", ::saveAndExit, Modifier.padding(bottom = Spacing.lg))
                }
            }
        }

        // Close button
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(
            Modifier
                .offset(20.dp, top + Spacing.sm)
                .size(36.dp)
                .background(HydroColors.textPrimary.hexAlpha(0x15), CircleShape)
                .clickable { if (phase == 2) saveAndExit() else close() },
            contentAlignment = Alignment.Center,
        ) {
            Text("✕", fontSize = fs(16), color = HydroColors.textSecondary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PhaseTitle(text: String) {
    Text(text, fontSize = fs(20), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.padding(top = Spacing.sm))
}

@Composable
private fun AmountChip(amount: Int, withGlass: Boolean) {
    Row(
        Modifier
            .background(HydroColors.primary.hexAlpha(0x15), RoundedCornerShape(100.dp))
            .padding(vertical = 6.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (withGlass) Text("🥛", fontSize = fs(18))
        Text("+${amount}ml", fontSize = fs(16), fontWeight = FontWeight.Bold, color = HydroColors.primary)
    }
}

@Composable
private fun StatItem(icon: String, value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(icon, fontSize = fs(22))
        Text(value, fontSize = fs(18), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)
        CenteredText(label, 10, HydroColors.textSecondary)
    }
}

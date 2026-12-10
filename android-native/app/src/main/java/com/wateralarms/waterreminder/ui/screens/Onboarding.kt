package com.wateralarms.waterreminder.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.wateralarms.waterreminder.notifications.Reminders
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.R
import com.wateralarms.waterreminder.data.HydrationStore
import com.wateralarms.waterreminder.data.goalFromWeightKg
import com.wateralarms.waterreminder.data.lbToKg
import com.wateralarms.waterreminder.ui.components.BackLink
import com.wateralarms.waterreminder.ui.components.CardShadow
import com.wateralarms.waterreminder.ui.components.CenteredText
import com.wateralarms.waterreminder.ui.components.DropletMascot
import com.wateralarms.waterreminder.ui.components.GradientBackground
import com.wateralarms.waterreminder.ui.components.HydroButton
import com.wateralarms.waterreminder.ui.components.HydroCard
import com.wateralarms.waterreminder.ui.components.InfoBox
import com.wateralarms.waterreminder.ui.components.NameField
import com.wateralarms.waterreminder.ui.components.ScreenColumn
import com.wateralarms.waterreminder.ui.components.SegmentedPills
import com.wateralarms.waterreminder.ui.components.StepIndicator
import com.wateralarms.waterreminder.ui.components.VSpace
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.Spacing
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha
import com.wateralarms.waterreminder.ui.theme.imageDp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    GradientBackground {
        ScreenColumn(
            horizontalPadding = Spacing.lg,
            includeNavBar = true,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("💧", fontSize = fs(32))
                Text("Hydro", fontSize = fs(28), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary)
            }
            VSpace(Spacing.md)
            CenteredText("Stay Hydrated,\nStay Healthy 💙", 28, HydroColors.textPrimary, FontWeight.ExtraBold, lineHeight = 36)
            VSpace(Spacing.sm)
            CenteredText(
                "Drink water, track your progress and feel your best every day.",
                15, HydroColors.textSecondary, lineHeight = 22,
            )
            VSpace(Spacing.lg)
            Image(
                painterResource(R.drawable.mascot_drinking), null,
                Modifier.size(imageDp(275), imageDp(325)), contentScale = ContentScale.Fit,
            )
            VSpace(Spacing.lg)
            // Equal-height cards, like the RN row's default stretch alignment.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FeatureCard("💧", "Track Intake", "Log daily water", Modifier.weight(1f).fillMaxHeight())
                FeatureCard("🔔", "Smart Reminders", "Never forget", Modifier.weight(1f).fillMaxHeight())
                FeatureCard("📊", "See Progress", "Build streaks", Modifier.weight(1f).fillMaxHeight())
            }
            VSpace(Spacing.xl)
            HydroButton("Get Started →", onGetStarted)
            VSpace(Spacing.lg)
            StepIndicator(1, 4)
        }
    }
}

@Composable
private fun FeatureCard(icon: String, title: String, subtitle: String, modifier: Modifier = Modifier) {
    HydroCard(modifier, padding = 12.dp, radius = 16.dp) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(40.dp).background(HydroColors.add250Bg, CircleShape), contentAlignment = Alignment.Center) {
                Text(icon, fontSize = fs(20))
            }
            CenteredText(title, 12, HydroColors.textPrimary, FontWeight.SemiBold)
            CenteredText(subtitle, 10, HydroColors.textSecondary)
        }
    }
}

@Composable
fun NameScreen(store: HydrationStore, onBack: () -> Unit, onContinue: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(store.state.value.user?.name ?: "") }
    val valid = name.trim().length >= 2
    val submit = {
        if (valid) {
            store.saveUser { it.copy(name = name.trim()) }
            onContinue()
        }
    }

    GradientBackground {
        ScreenColumn(
            modifier = Modifier.imePadding(),
            horizontalPadding = Spacing.lg,
            bottomExtra = Spacing.lg,
            includeNavBar = true,
        ) {
            BackLink(onBack)
            VSpace(Spacing.md)
            StepIndicator(2, 4)
            VSpace(Spacing.xl)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                DropletMascot(100.dp)
                VSpace(Spacing.lg)
                CenteredText("What should we\ncall you?", 26, HydroColors.textPrimary, FontWeight.ExtraBold, lineHeight = 34)
                VSpace(Spacing.sm)
                CenteredText(
                    "Enter your name to personalize your hydration journey.",
                    14, HydroColors.textSecondary, lineHeight = 21,
                )
                VSpace(Spacing.xl)
                NameField(name, { name = it }, onDone = submit)
                VSpace(Spacing.md)
                InfoBox {
                    Text(
                        "💙 We'll use your name to create personalized reminders and celebrate your progress!",
                        fontSize = fs(13), color = HydroColors.primaryDark, lineHeight = fs(20),
                    )
                }
            }
            VSpace(Spacing.xl)
            HydroButton("Continue →", submit, enabled = valid)
        }
    }
}

@Composable
fun WeightScreen(store: HydrationStore, onBack: () -> Unit, onContinue: () -> Unit) {
    var unit by rememberSaveable { mutableStateOf("kg") }
    var weight by rememberSaveable { mutableIntStateOf(70) }

    GradientBackground {
        ScreenColumn(
            horizontalPadding = Spacing.lg,
            bottomExtra = Spacing.lg,
            includeNavBar = true,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BackLink(onBack, Modifier.align(Alignment.Start))
            VSpace(Spacing.md)
            StepIndicator(3, 4)
            VSpace(Spacing.lg)
            DropletMascot(90.dp)
            VSpace(Spacing.md)
            CenteredText("What's your weight?", 26, HydroColors.textPrimary, FontWeight.ExtraBold)
            VSpace(Spacing.sm)
            CenteredText("This helps us calculate your perfect daily water goal.", 14, HydroColors.textSecondary)
            VSpace(Spacing.lg)
            SegmentedPills(
                listOf("kg" to "KG", "lb" to "LB"), unit,
                onSelect = {
                    unit = it
                    weight = if (it == "kg") 70 else 154
                },
            )
            VSpace(Spacing.lg)
            // Re-create on unit change so the wheel re-centres on the new value.
            key(unit) { WeightPicker(weight, { weight = it }, unit) }
            VSpace(Spacing.lg)
            InfoBox(alpha = 0x10) {
                Text("💡 Why we ask this?", fontSize = fs(13), fontWeight = FontWeight.Bold, color = HydroColors.primaryDark)
                VSpace(4.dp)
                Text(
                    "The general recommendation is to drink 33ml of water per kg of body weight daily.",
                    fontSize = fs(12), color = HydroColors.textSecondary, lineHeight = fs(18),
                )
            }
            VSpace(Spacing.lg)
            HydroButton("Continue →", {
                val kg = if (unit == "kg") weight.toDouble() else lbToKg(weight.toDouble())
                store.saveUser { it.copy(weightKg = kg, weightUnit = unit) }
                onContinue()
            })
        }
    }
}

/**
 * Snap-scrolling wheel of whole weights (30–200 kg or 66–440 lb). Reports the
 * centred value whenever scrolling settles.
 */
@Composable
fun WeightPicker(value: Int, onChange: (Int) -> Unit, unit: String) {
    val itemHeight = 52.dp
    val values = remember(unit) { if (unit == "kg") (30..200).toList() else (66..440).toList() }
    val startIndex = remember { values.indexOf(value).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }

    val centerIndex by remember {
        derivedStateOf {
            val idx = listState.firstVisibleItemIndex +
                (listState.firstVisibleItemScrollOffset / itemPx).roundToInt()
            idx.coerceIn(0, values.lastIndex)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect { onChange(values[centerIndex]) }
    }

    Box(Modifier.fillMaxWidth().height(itemHeight * 5)) {
        LazyColumn(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Center),
            contentPadding = PaddingValues(vertical = itemHeight * 2),
            modifier = Modifier.fillMaxWidth().height(itemHeight * 5),
        ) {
            itemsIndexed(values) { i, v ->
                val selected = i == centerIndex
                val diff = abs(i - centerIndex)
                Row(
                    Modifier.fillMaxWidth().height(itemHeight),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$v",
                        fontSize = if (selected) fs(28) else fs(20),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) HydroColors.primary else HydroColors.textSecondary,
                        modifier = Modifier.alpha(if (diff == 0) 1f else if (diff == 1) 0.5f else 0.25f),
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            unit, fontSize = fs(16), color = HydroColors.primary,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
        // Selection highlight
        Box(
            Modifier
                .padding(top = itemHeight * 2)
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(HydroColors.primary.hexAlpha(0x10))
                .border(2.dp, HydroColors.primary, RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
fun GoalScreen(
    store: HydrationStore,
    requestNotifications: (onResult: (Boolean) -> Unit) -> Unit,
    onStart: () -> Unit,
) {
    val context = LocalContext.current
    val user = store.state.value.user
    val weightKg = user?.weightKg ?: 70.0
    val weightUnit = user?.weightUnit ?: "kg"
    val goalMl = goalFromWeightKg(weightKg)

    GradientBackground {
        ScreenColumn(
            horizontalPadding = Spacing.lg,
            includeNavBar = true,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StepIndicator(4, 4)
            VSpace(Spacing.lg)
            Image(
                painterResource(R.drawable.mascot_drinking), null,
                Modifier.size(imageDp(250), imageDp(300)), contentScale = ContentScale.Fit,
            )
            VSpace(Spacing.md)
            CenteredText("Your Daily Water Goal", 26, HydroColors.textPrimary, FontWeight.ExtraBold)
            VSpace(Spacing.sm)
            CenteredText("Based on your weight, here's what we recommend:", 14, HydroColors.textSecondary)
            VSpace(Spacing.lg)
            GoalResultCard(weightKg, goalMl, weightUnit)
            VSpace(Spacing.xl)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                listOf("💧" to "Stay Hydrated", "🔔" to "Smart Reminders", "📊" to "Track Progress").forEach { (icon, label) ->
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(icon, fontSize = fs(28))
                        CenteredText(label, 12, HydroColors.textSecondary, FontWeight.SemiBold)
                    }
                }
            }
            VSpace(Spacing.xl)
            HydroButton("Let's Start Hydrating! 💧", {
                store.saveUser(goalChanged = true) { it.copy(dailyGoalMl = goalMl, onboardingComplete = true) }
                requestNotifications { granted ->
                    if (granted) Reminders.schedule(context, store.state.value.settings.notifications)
                    onStart()
                }
            })
            VSpace(Spacing.md)
            CenteredText("You can change these later in Settings", 12, HydroColors.textTertiary)
        }
    }
}

@Composable
private fun GoalResultCard(weightKg: Double, goalMl: Int, weightUnit: String) {
    val displayWeight = if (weightUnit == "kg") {
        "${com.wateralarms.waterreminder.data.formatNumber(weightKg)} KG"
    } else {
        "${(weightKg * 2.205).roundToInt()} LB"
    }
    val progress = remember { Animatable(0f) }
    val scale = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) {
        launch { progress.animateTo(1f, tween(600)) }
        scale.animateTo(1f, tween(600, easing = { t -> // Easing.out(Easing.back(1.5))
            val s = 1.5f
            val u = t - 1f
            u * u * ((s + 1) * u + s) + 1f
        }))
    }

    HydroCard(
        Modifier.fillMaxWidth().alpha(progress.value).scale(scale.value),
        padding = 20.dp,
        shadow = CardShadow.Md,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Your Weight", fontSize = fs(14), color = HydroColors.textSecondary, fontWeight = FontWeight.Medium)
            Text(displayWeight, fontSize = fs(16), color = HydroColors.textPrimary, fontWeight = FontWeight.Bold)
        }
        VSpace(12.dp)
        HorizontalDivider(color = HydroColors.border)
        VSpace(12.dp)
        Text("Recommended Daily Goal", fontSize = fs(14), color = HydroColors.textSecondary)
        VSpace(8.dp)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                String.format(java.util.Locale.US, "%.1f", goalMl / 1000.0),
                fontSize = fs(48), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                "L/Day", fontSize = fs(20), fontWeight = FontWeight.SemiBold, color = HydroColors.primary,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

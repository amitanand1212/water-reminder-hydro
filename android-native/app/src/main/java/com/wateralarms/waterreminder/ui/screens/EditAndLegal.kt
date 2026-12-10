package com.wateralarms.waterreminder.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.BuildConfig
import com.wateralarms.waterreminder.R
import com.wateralarms.waterreminder.data.HydrationStore
import com.wateralarms.waterreminder.data.goalFromWeightKg
import com.wateralarms.waterreminder.data.kgToLb
import com.wateralarms.waterreminder.data.lbToKg
import com.wateralarms.waterreminder.data.mlToLitres
import com.wateralarms.waterreminder.ui.components.BackLink
import com.wateralarms.waterreminder.ui.components.CenteredText
import com.wateralarms.waterreminder.ui.components.GradientBackground
import com.wateralarms.waterreminder.ui.components.HydroButton
import com.wateralarms.waterreminder.ui.components.HydroCard
import com.wateralarms.waterreminder.ui.components.InfoBox
import com.wateralarms.waterreminder.ui.components.NameField
import com.wateralarms.waterreminder.ui.components.ScreenColumn
import com.wateralarms.waterreminder.ui.components.SectionLabel
import com.wateralarms.waterreminder.ui.components.SegmentedPills
import com.wateralarms.waterreminder.ui.components.TabGradient
import com.wateralarms.waterreminder.ui.components.VSpace
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.Spacing
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha
import com.wateralarms.waterreminder.ui.theme.imageDp
import kotlin.math.roundToInt

private const val GOAL_STEP_ML = 100
private const val MIN_GOAL_ML = 500
private const val MAX_GOAL_ML = 6000

@Composable
fun EditProfileScreen(store: HydrationStore, onClose: () -> Unit) {
    val user = store.state.value.user
    var name by rememberSaveable { mutableStateOf(user?.name ?: "") }
    var unit by rememberSaveable { mutableStateOf(user?.weightUnit ?: "kg") }
    var weight by rememberSaveable {
        val kg = user?.weightKg ?: 70.0
        mutableIntStateOf(if (user?.weightUnit == "lb") kgToLb(kg).roundToInt() else kg.roundToInt())
    }
    var goalMl by rememberSaveable { mutableIntStateOf(user?.dailyGoalMl ?: goalFromWeightKg(70.0)) }
    // Once the goal is nudged by hand, stop recalculating it from weight.
    var goalOverridden by rememberSaveable { mutableStateOf(false) }

    val weightKg = if (unit == "kg") weight.toDouble() else lbToKg(weight.toDouble())
    val recommendedMl = goalFromWeightKg(weightKg)
    val canSave = name.trim().length >= 2

    fun applyWeight(next: Int) {
        weight = next
        if (!goalOverridden) {
            goalMl = goalFromWeightKg(if (unit == "kg") next.toDouble() else lbToKg(next.toDouble()))
        }
    }

    fun switchUnit(next: String) {
        if (next == unit) return
        // Convert so the displayed weight means the same thing.
        weight = if (next == "lb") kgToLb(weightKg).roundToInt() else weightKg.roundToInt()
        unit = next
    }

    fun nudge(delta: Int) {
        goalOverridden = true
        goalMl = (goalMl + delta).coerceIn(MIN_GOAL_ML, MAX_GOAL_ML)
    }

    GradientBackground(TabGradient) {
        ScreenColumn(
            modifier = Modifier.imePadding(),
            horizontalPadding = Spacing.lg,
            topExtra = Spacing.md,
            includeNavBar = true,
            spacing = Spacing.sm,
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onClose, label = "Cancel")
                Text(
                    "Edit Profile", fontSize = fs(18), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                Box(Modifier.width(56.dp))
            }

            SectionLabel("Your Name", Modifier.padding(top = Spacing.sm))
            NameField(name, { name = it })

            SectionLabel("Weight", Modifier.padding(top = Spacing.sm))
            SegmentedPills(
                listOf("kg" to "KG", "lb" to "LB"), unit, ::switchUnit,
                Modifier.align(Alignment.CenterHorizontally),
            )
            key(unit) { WeightPicker(weight, ::applyWeight, unit) }

            SectionLabel("Daily Goal", Modifier.padding(top = Spacing.sm))
            HydroCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StepButton("−", goalMl > MIN_GOAL_ML) { nudge(-GOAL_STEP_ML) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${mlToLitres(goalMl)}L", fontSize = fs(28), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary)
                            Text("$goalMl ml", fontSize = fs(12), color = HydroColors.textSecondary)
                        }
                        StepButton("+", goalMl < MAX_GOAL_ML) { nudge(GOAL_STEP_ML) }
                    }
                    CenteredText(
                        "Recommended for $weight $unit: ${mlToLitres(recommendedMl)}L",
                        12, HydroColors.textSecondary, modifier = Modifier.fillMaxWidth(),
                    )
                    if (goalMl != recommendedMl) {
                        CenteredText(
                            "Use recommended goal", 13, HydroColors.primary, FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    goalOverridden = false
                                    goalMl = recommendedMl
                                },
                        )
                    }
                }
            }

            InfoBox(Modifier.padding(top = Spacing.sm)) {
                Text(
                    "💙 Changing your goal updates today's progress too. Your history, streak and badges stay exactly as they are.",
                    fontSize = fs(13), color = HydroColors.primaryDark, lineHeight = fs(20),
                )
            }

            HydroButton(
                "Save Changes",
                {
                    if (canSave) {
                        store.saveUser(goalChanged = true) {
                            it.copy(name = name.trim(), weightKg = weightKg, weightUnit = unit, dailyGoalMl = goalMl)
                        }
                        onClose()
                    }
                },
                Modifier.padding(top = Spacing.md),
                enabled = canSave,
            )
        }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(HydroColors.primary.hexAlpha(0x15))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = fs(24), fontWeight = FontWeight.Bold, color = HydroColors.primary)
    }
}

// ───────────────────────────── About ─────────────────────────────

private val FEATURES = listOf(
    Triple("💧", "Track Intake", "Log every glass and watch your daily progress fill up."),
    Triple("🔔", "Smart Reminders", "Gentle nudges keep you hydrated throughout the day."),
    Triple("🔥", "Streaks & Badges", "Stay motivated by building streaks and earning rewards."),
    Triple("📊", "History & Stats", "Review your weekly trends and hydration habits."),
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    GradientBackground(TabGradient) {
        ScreenColumn(horizontalPadding = Spacing.lg, includeNavBar = true) {
            BackLink(onBack)
            VSpace(Spacing.sm)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painterResource(R.drawable.mascot_drinking), null,
                    Modifier.size(imageDp(188), imageDp(225)), contentScale = ContentScale.Fit,
                )
                Text("Hydro", fontSize = fs(28), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary, modifier = Modifier.padding(top = Spacing.xs))
                Text("Version ${BuildConfig.VERSION_NAME}", fontSize = fs(13), color = HydroColors.textTertiary, modifier = Modifier.padding(top = 2.dp))
                Text("Stay hydrated, stay healthy 💙", fontSize = fs(14), color = HydroColors.textSecondary, modifier = Modifier.padding(top = Spacing.xs))
            }
            VSpace(Spacing.lg)
            SectionLabel("What Hydro does", Modifier.padding(bottom = Spacing.sm))
            HydroCard(Modifier.fillMaxWidth(), shadow = com.wateralarms.waterreminder.ui.components.CardShadow.Sm) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    FEATURES.forEach { (icon, title, text) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(icon, fontSize = fs(24))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(title, fontSize = fs(15), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary)
                                Text(text, fontSize = fs(13), color = HydroColors.textSecondary, lineHeight = fs(19))
                            }
                        }
                    }
                }
            }
            VSpace(Spacing.xl)
            CenteredText("Made with 💙 to help you drink more water.", 14, HydroColors.textSecondary, modifier = Modifier.fillMaxWidth())
            VSpace(Spacing.xs)
            CenteredText("© 2026 Hydro. All rights reserved.", 12, HydroColors.textTertiary, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ───────────────────────────── Privacy ─────────────────────────────

private val PRIVACY = listOf(
    "Your Data Stays on Your Device" to
        "Hydro is built with your privacy in mind. All of the information you enter — your name, weight, daily water goal, intake history, streaks and badges — is stored only on your device. We do not have accounts or servers that collect or store your personal data, and the app works without an account.",
    "Advertising (Google AdMob)" to
        "Hydro shows ads through Google AdMob to keep the app free. To serve ads, Google may collect and process certain information such as your device's advertising ID, IP address, and ad-interaction data, in accordance with Google's own policies. Where required (for example in the EEA/UK), the app asks for your consent before ads are personalized; you can change this choice later from your device settings. Learn more at https://policies.google.com/technologies/ads.",
    "Notifications" to
        "Hydro uses local notifications to remind you to drink water. These reminders are scheduled on your device and are never sent through external services.",
    "Permissions" to
        "The app may ask for notification and exact-alarm permissions so reminders can arrive on time. You can disable reminders anytime from the Profile screen. The advertising ID used for ads is managed by Google Play services and can be reset or limited in your device settings.",
    "Children's Privacy" to
        "Hydro is intended for a general audience and is not directed at children under 13. We do not knowingly collect personal information from children.",
    "Deleting Your Data" to
        "You can erase everything at any moment using “Log Out” in the Profile screen, which clears all stored data. Uninstalling the app also removes all data permanently.",
    "Contact" to
        "If you have any questions about this policy, reach out to us at hello@lush-app.com.",
)

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    GradientBackground(TabGradient) {
        ScreenColumn(horizontalPadding = Spacing.lg, includeNavBar = true) {
            BackLink(onBack)
            VSpace(Spacing.md)
            Text("Privacy Policy", fontSize = fs(28), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)
            Text("Last updated: June 24, 2026", fontSize = fs(13), color = HydroColors.textTertiary, modifier = Modifier.padding(top = 4.dp, bottom = Spacing.lg))
            PRIVACY.forEach { (heading, body) ->
                Text(heading, fontSize = fs(16), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.xs))
                Text(body, fontSize = fs(14), color = HydroColors.textSecondary, lineHeight = fs(22))
            }
        }
    }
}

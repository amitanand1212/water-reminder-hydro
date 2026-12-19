package com.wateralarms.waterreminder.ui.screens

import androidx.compose.runtime.collectAsState
import android.app.Activity
import com.wateralarms.waterreminder.ads.Ads
import com.wateralarms.waterreminder.ads.AppOpenAds
import com.wateralarms.waterreminder.ads.NativeAdCard
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.provider.Settings
import android.os.Build
import com.wateralarms.waterreminder.ui.components.vol
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.BuildConfig
import com.wateralarms.waterreminder.R
import com.wateralarms.waterreminder.data.ALL_BADGES
import com.wateralarms.waterreminder.data.Badge
import com.wateralarms.waterreminder.data.HydrationStore
import com.wateralarms.waterreminder.data.HydroState
import com.wateralarms.waterreminder.data.NotificationSettings
import com.wateralarms.waterreminder.data.calculateLevel
import com.wateralarms.waterreminder.data.formatNumber
import com.wateralarms.waterreminder.data.mlToLitres
import com.wateralarms.waterreminder.data.xpToNextLevel
import com.wateralarms.waterreminder.notifications.Reminders
import com.wateralarms.waterreminder.ui.components.CardShadow
import com.wateralarms.waterreminder.ui.components.HydroCard
import com.wateralarms.waterreminder.ui.components.HydroToggle
import com.wateralarms.waterreminder.ui.components.ProgressBar
import com.wateralarms.waterreminder.ui.components.ScreenColumn
import com.wateralarms.waterreminder.ui.components.SectionLabel
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.Spacing
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha
import com.wateralarms.waterreminder.ui.theme.imageDp

// ───────────────────────────── Rewards ─────────────────────────────

@Composable
fun RewardsScreen(state: HydroState) {
    val unlockedIds = state.unlockedBadges.map { it.id }.toSet()
    val streak = state.streak

    ScreenColumn(spacing = Spacing.md) {
        Text("Rewards 🏆", fontSize = fs(24), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)

        HydroCard(Modifier.fillMaxWidth(), padding = 20.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("🔥", fontSize = fs(44))
                Column {
                    Text("${streak.currentStreak} Day Streak", fontSize = fs(22), fontWeight = FontWeight.ExtraBold, color = HydroColors.streakOrange)
                    Text("Best: ${streak.longestStreak} days", fontSize = fs(13), color = HydroColors.textSecondary)
                }
            }
        }

        XPBar(state.xp.totalXP)

        // In-feed native ad: between the progress cards and the badge grid.
        NativeAdCard(Modifier.fillMaxWidth())

        Column {
            Text("Your Badges", fontSize = fs(18), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.padding(top = 4.dp))
            Text("${state.unlockedBadges.size} / ${ALL_BADGES.size} unlocked", fontSize = fs(12), color = HydroColors.textSecondary)
        }

        ALL_BADGES.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { BadgeCard(it, it.id in unlockedIds, Modifier.weight(1f)) }
                if (row.size < 3) Spacer(Modifier.weight((3 - row.size).toFloat()))
            }
        }

        Text("Milestones", fontSize = fs(18), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.padding(top = 4.dp))
        listOf(
            Milestone("💧", "First Drop", "Log your first water intake", 1, if ("first_drop" in unlockedIds) 1 else 0),
            Milestone("🔥", "7-Day Streak", "Drink for 7 consecutive days", 7, minOf(streak.currentStreak, 7)),
            Milestone("👑", "30-Day Streak", "Drink for 30 consecutive days", 30, minOf(streak.currentStreak, 30)),
        ).forEach { m ->
            HydroCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(m.icon, fontSize = fs(28))
                    Column(Modifier.weight(1f)) {
                        Text(m.label, fontSize = fs(14), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary)
                        Text(m.desc, fontSize = fs(12), color = HydroColors.textSecondary)
                    }
                    Text("${m.current}/${m.target}", fontSize = fs(14), fontWeight = FontWeight.Bold, color = HydroColors.primary)
                }
            }
        }
    }
}

private data class Milestone(val icon: String, val label: String, val desc: String, val target: Int, val current: Int)

@Composable
private fun XPBar(totalXP: Int) {
    val level = calculateLevel(totalXP)
    val toNext = xpToNextLevel(totalXP)
    val progress = (500 - toNext) / 500f
    HydroCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.background(HydroColors.primary, RoundedCornerShape(100.dp)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("LVL $level", color = Color.White, fontSize = fs(12), fontWeight = FontWeight.ExtraBold)
                }
                Text("⭐ $totalXP XP", fontSize = fs(16), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary)
            }
            ProgressBar(progress, height = 10.dp, fillColor = HydroColors.xpGold)
            Text(
                "$toNext XP to Level ${level + 1}", fontSize = fs(11), color = HydroColors.textSecondary,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BadgeCard(badge: Badge, unlocked: Boolean, modifier: Modifier) {
    HydroCard(
        modifier.defaultMinSize(minHeight = 110.dp),
        padding = 12.dp,
        radius = 16.dp,
        shadow = if (unlocked) CardShadow.Md else CardShadow.None,
        background = if (unlocked) HydroColors.surface else Color(0xFFF5F5F5),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(48.dp).background(if (unlocked) HydroColors.primary.hexAlpha(0x15) else Color(0xFFE5E5E5), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (unlocked) badge.icon else "🔒", fontSize = fs(24), modifier = Modifier.alpha(if (unlocked) 1f else 0.5f))
            }
            Text(
                badge.name, fontSize = fs(11), fontWeight = FontWeight.SemiBold, lineHeight = fs(15),
                color = if (unlocked) HydroColors.textPrimary else HydroColors.textTertiary,
                textAlign = TextAlign.Center, maxLines = 2,
            )
            if (unlocked) {
                Box(Modifier.background(HydroColors.xpGold.hexAlpha(0x25), RoundedCornerShape(100.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("+${badge.xpReward} XP", fontSize = fs(10), fontWeight = FontWeight.Bold, color = HydroColors.xpGold)
                }
            }
        }
    }
}

// ───────────────────────────── Profile ─────────────────────────────

private const val SUPPORT_EMAIL = "hello@lush-app.com"
private const val SUPPORT_PHONE = "+917307247026"

private data class Confirm(val title: String, val message: String, val confirmLabel: String? = null, val onConfirm: (() -> Unit)? = null)

@Composable
fun ProfileScreen(
    state: HydroState,
    store: HydrationStore,
    requestNotifications: (onResult: (Boolean) -> Unit) -> Unit,
    onEditProfile: () -> Unit,
    onPrivacy: () -> Unit,
    onAbout: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<Confirm?>(null) }
    val user = state.user
    val notif = state.settings.notifications
    val today = state.todayRecord()
    val privacyOptionsRequired by Ads.privacyOptionsRequired.collectAsState()

    // Re-checked on every resume, since the user grants it in system Settings.
    var exactAllowed by remember { mutableStateOf(Reminders.canScheduleExact(context)) }
    LifecycleResumeEffect(Unit) {
        exactAllowed = Reminders.canScheduleExact(context)
        onPauseOrDispose {}
    }

    fun apply(n: NotificationSettings) {
        store.updateSettings { it.copy(notifications = n) }
        Reminders.schedule(context, n)
    }

    fun onToggle(value: Boolean) {
        if (!value) return apply(notif.copy(enabled = false))
        requestNotifications { granted ->
            if (granted) {
                apply(notif.copy(enabled = true))
            } else {
                dialog = Confirm(
                    "Notifications Disabled",
                    "Please enable notifications for Hydro in your device settings to receive reminders.",
                )
            }
        }
    }

    fun cycleInterval() {
        val options = listOf(1, 2, 3, 4)
        val next = options[(options.indexOf(notif.intervalHours) + 1) % options.size]
        apply(notif.copy(intervalHours = next))
    }

    fun cycleStart() {
        val options = listOf(5, 6, 7, 8, 9, 10)
        val next = options[(options.indexOf(notif.startHour) + 1) % options.size]
        apply(notif.copy(startHour = if (next >= notif.endHour) options.first() else next))
    }

    fun cycleEnd() {
        val options = listOf(18, 19, 20, 21, 22, 23)
        val next = options[(options.indexOf(notif.endHour) + 1) % options.size]
        apply(notif.copy(endHour = if (next <= notif.startHour) options.last() else next))
    }

    fun open(uri: String, fallback: String) {
        AppOpenAds.skipNextResume = true
        try {
            context.startActivity(Intent(if (uri.startsWith("tel:")) Intent.ACTION_DIAL else Intent.ACTION_SENDTO, Uri.parse(uri)))
        } catch (_: ActivityNotFoundException) {
            dialog = Confirm("Unavailable", fallback)
        }
    }

    fun hourLabel(h: Int) = "${if (h > 12) h - 12 else h}:00 ${if (h >= 12) "PM" else "AM"}"

    ScreenColumn(spacing = Spacing.md) {
        Text("Profile 👤", fontSize = fs(26), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)

        Box(Modifier.fillMaxWidth().offset(y = (-8).dp), contentAlignment = Alignment.Center) {
            Image(
                painterResource(R.drawable.mascot_drinking), null,
                Modifier.size(imageDp(212), imageDp(250)), contentScale = ContentScale.Fit,
            )
        }

        UserCard(user?.name ?: "Friend", state.streak.currentStreak, state.xp.totalXP, calculateLevel(state.xp.totalXP))

        val stats = listOf(
            Stat("⚖️", "${user?.weightKg?.let { formatNumber(it) } ?: "--"} ${user?.weightUnit?.uppercase() ?: "KG"}", "Weight"),
            Stat("🎯", vol(user?.dailyGoalMl ?: 2000), "Daily Goal", HydroColors.primary),
            Stat("💧", vol(today.totalMl), "Today Intake"),
            Stat("🏆", "${state.unlockedBadges.size}", "Badges Earned", HydroColors.xpGold),
        )
        stats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { s ->
                    HydroCard(Modifier.weight(1f), padding = 14.dp, radius = 16.dp) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(s.icon, fontSize = fs(24))
                            Text(s.value, fontSize = fs(20), fontWeight = FontWeight.ExtraBold, color = s.color)
                            Text(s.label, fontSize = fs(11), color = HydroColors.textSecondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SectionLabel("Reminders", Modifier.padding(top = Spacing.sm))
            SettingsGroup {
                SettingsRow(
                    "🔔", "Notifications",
                    description = if (notif.enabled) "Reminders are on" else "Reminders are off",
                    toggle = notif.enabled, onToggle = ::onToggle,
                )
                SettingsRow("⏱️", "Reminder Interval", value = "Every ${notif.intervalHours} Hour${if (notif.intervalHours > 1) "s" else ""}", onClick = ::cycleInterval)
                SettingsRow("🌅", "Start Time", value = hourLabel(notif.startHour), onClick = ::cycleStart)
                SettingsRow("🌙", "End Time", value = hourLabel(notif.endHour), onClick = ::cycleEnd)
                if (notif.enabled && !exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsRow(
                        "⏰", "On-time Reminders",
                        description = "Allow \"Alarms & reminders\" so reminders arrive exactly on the hour",
                        onClick = {
                            AppOpenAds.skipNextResume = true
                            try {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                                )
                            } catch (_: ActivityNotFoundException) {
                            }
                        },
                    )
                }
            }

            SectionLabel("Preferences", Modifier.padding(top = Spacing.sm))
            SettingsGroup {
                SettingsRow("✏️", "Edit Profile", description = "Name, weight and daily goal", onClick = onEditProfile)
                SettingsRow(
                    "📏", "Units",
                    value = if (state.settings.volumeUnit == "l") "Liters (L)" else "Milliliters (ml)",
                    onClick = { store.updateSettings { it.copy(volumeUnit = if (it.volumeUnit == "l") "ml" else "l") } },
                )
                SettingsRow("♻️", "Reset Settings", description = "Restore reminders & preferences to defaults", onClick = {
                    dialog = Confirm(
                        "Reset Settings",
                        "This will restore reminders and preferences to their defaults. Your intake history, streak and badges will not be affected.",
                        "Reset",
                    ) {
                        store.resetSettings()
                        Reminders.schedule(context, NotificationSettings())
                    }
                })
            }

            SectionLabel("About", Modifier.padding(top = Spacing.sm))
            SettingsGroup {
                SettingsRow("📄", "Privacy Policy", onClick = onPrivacy)
                SettingsRow("ℹ️", "About Hydro", value = "v${BuildConfig.VERSION_NAME}", onClick = onAbout)
                if (privacyOptionsRequired) {
                    SettingsRow("🛡️", "Ad Privacy Choices", description = "Review how ads are personalized", onClick = {
                        (context as? Activity)?.let { Ads.showPrivacyOptions(it) }
                    })
                }
            }

            SectionLabel("Support", Modifier.padding(top = Spacing.sm))
            SettingsGroup {
                SettingsRow("✉️", "Contact Support", description = SUPPORT_EMAIL, onClick = {
                    open("mailto:$SUPPORT_EMAIL?subject=${Uri.encode("Hydro Support")}", "Please email us at $SUPPORT_EMAIL")
                })
                SettingsRow("📞", "Call Us", description = "+91 7307247026", onClick = {
                    open("tel:$SUPPORT_PHONE", "Please call us at $SUPPORT_PHONE")
                })
            }

            SettingsGroup {
                SettingsRow("🚪", "Log Out", description = "Clear all data and start fresh", destructive = true, onClick = {
                    dialog = Confirm("Log Out", "This will clear all your data. Are you sure?", "Log Out") {
                        store.resetApp()
                        Reminders.schedule(context, NotificationSettings(enabled = false))
                        onLoggedOut()
                    }
                })
            }
        }
    }

    dialog?.let { d ->
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(d.title) },
            text = { Text(d.message) },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    d.onConfirm?.invoke()
                }) {
                    Text(d.confirmLabel ?: "OK", color = if (d.onConfirm != null) HydroColors.error else HydroColors.primary)
                }
            },
            dismissButton = if (d.onConfirm != null) {
                { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
            } else {
                null
            },
            containerColor = HydroColors.surface,
        )
    }
}

private data class Stat(val icon: String, val value: String, val label: String, val color: Color = HydroColors.primary)

@Composable
private fun UserCard(name: String, streak: Int, xp: Int, level: Int) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
    HydroCard(Modifier.fillMaxWidth(), padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier
                    .size(64.dp)
                    .shadow(4.dp, CircleShape, ambientColor = HydroColors.primary, spotColor = HydroColors.primary)
                    .background(Brush.linearGradient(listOf(HydroColors.primaryLight, HydroColors.primary)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(initial, fontSize = fs(28), fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(name, fontSize = fs(20), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Stay hydrated, stay healthy! 💧", fontSize = fs(12.5), color = HydroColors.textSecondary)
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("🔥", "$streak Day Streak", HydroColors.streakOrange)
                    Pill("⭐", "$xp XP · Lv.$level", HydroColors.xpGold)
                }
            }
        }
    }
}

@Composable
private fun Pill(icon: String, text: String, color: Color) {
    Row(
        Modifier.background(color.hexAlpha(0x18), RoundedCornerShape(100.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(icon, fontSize = fs(12))
        Text(text, fontSize = fs(11), fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().shadow(1.dp, shape).clip(shape).background(HydroColors.surface)) { content() }
}

@Composable
private fun SettingsRow(
    icon: String,
    title: String,
    description: String? = null,
    value: String? = null,
    toggle: Boolean? = null,
    onToggle: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    destructive: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(36.dp).background(HydroColors.primary.hexAlpha(0x15), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Text(icon, fontSize = fs(18))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = fs(14), fontWeight = FontWeight.SemiBold, color = if (destructive) HydroColors.error else HydroColors.textPrimary)
                if (description != null) Text(description, fontSize = fs(12), color = HydroColors.textSecondary)
            }
            if (toggle != null && onToggle != null) {
                HydroToggle(toggle, onToggle)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (value != null) Text(value, fontSize = fs(13), color = HydroColors.textSecondary)
                    if (onClick != null) Text("›", fontSize = fs(20), color = HydroColors.textTertiary)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(HydroColors.border))
    }
}

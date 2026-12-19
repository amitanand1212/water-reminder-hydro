package com.wateralarms.waterreminder.ui.screens

import com.wateralarms.waterreminder.ui.components.TourTarget
import com.wateralarms.waterreminder.ui.components.tourTarget

import androidx.compose.runtime.remember
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.wateralarms.waterreminder.data.HydrationEntry
import com.wateralarms.waterreminder.ui.components.LocalVolumeUnit
import com.wateralarms.waterreminder.ui.components.vol
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.R
import com.wateralarms.waterreminder.data.DailyRecord
import com.wateralarms.waterreminder.data.Dates
import com.wateralarms.waterreminder.data.HydroState
import com.wateralarms.waterreminder.data.formatHour
import com.wateralarms.waterreminder.data.getGreeting
import com.wateralarms.waterreminder.data.mlToLitres
import com.wateralarms.waterreminder.data.percentComplete
import com.wateralarms.waterreminder.notifications.Reminders
import com.wateralarms.waterreminder.ui.components.ClockIcon
import com.wateralarms.waterreminder.ui.components.DropletIcon
import com.wateralarms.waterreminder.ui.components.DropletMascot
import com.wateralarms.waterreminder.ui.components.FlameIcon
import com.wateralarms.waterreminder.ui.components.GlassIcon
import com.wateralarms.waterreminder.ui.components.HydroCard
import com.wateralarms.waterreminder.ui.components.ProgressBar
import com.wateralarms.waterreminder.ui.components.ProgressRing
import com.wateralarms.waterreminder.ui.components.ScreenColumn
import com.wateralarms.waterreminder.ui.components.SegmentedPills
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.Spacing
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ───────────────────────────── Home ─────────────────────────────

@Composable
fun HomeScreen(state: HydroState, onRemoveEntry: (String) -> Unit, onQuickAdd: (Int) -> Unit) {
    val today = state.todayRecord()
    val winW = LocalConfiguration.current.screenWidthDp

    // Ring + mascot sit side by side (~410dp at design size); shrink to fit
    // narrow phones, never grow past the design size.
    val heroFit = min(1f, (winW - 32f) / 410f)
    val ringSize = (210 * heroFit).roundToInt().dp
    val mascotW = (220 * heroFit).roundToInt()
    val mascotH = (mascotW * 314f / 220f).roundToInt()
    val overlap = (28 * heroFit).roundToInt().dp
    val drop = (10 * heroFit).roundToInt().dp

    val notif = state.settings.notifications
    val nextHour = Reminders.nextReminderHour(notif)

    ScreenColumn(spacing = Spacing.md) {
        GreetingHeader(state.user?.name ?: "Friend", state.streak.currentStreak)

        Box(Modifier.fillMaxWidth().heightIn(min = mascotH.dp).padding(vertical = Spacing.sm)) {
            Box(Modifier.offset(8.dp, 10.dp)) { DropletIcon(20.dp, HydroColors.primaryLight) }
            Box(Modifier.offset(30.dp, 34.dp)) { DropletIcon(14.dp, HydroColors.primaryLight) }
            Row(
                Modifier.fillMaxWidth().align(Alignment.Center),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.tourTarget(TourTarget.Ring)) { HydrationRing(today.totalMl, today.goalMl, ringSize) }
                Image(
                    painterResource(R.drawable.mascot_drinking), null,
                    Modifier
                        .negativeMargin(start = overlap, bottom = drop)
                        .size(mascotW.dp, mascotH.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }

        Column(Modifier.tourTarget(TourTarget.QuickAdd), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                QuickAddButton(250, Modifier.weight(1f), onQuickAdd)
                QuickAddButton(500, Modifier.weight(1f), onQuickAdd)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                QuickAddButton(750, Modifier.weight(1f), onQuickAdd)
                QuickAddButton(1000, Modifier.weight(1f), onQuickAdd)
            }
        }

        Box(Modifier.tourTarget(TourTarget.Reminder)) { ReminderTipCard(nextHour, notif.enabled) }

        if (today.entries.isNotEmpty()) TodayDrinks(today.entries, onRemoveEntry)
    }
}

/** Today's log, newest first, so a mistaken tap can be undone. */
@Composable
private fun TodayDrinks(entries: List<HydrationEntry>, onRemove: (String) -> Unit) {
    var pending by remember { mutableStateOf<HydrationEntry?>(null) }
    HydroCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today's Drinks", fontSize = fs(16), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.weight(1f))
            Text("${entries.size} logged", fontSize = fs(12), color = HydroColors.textSecondary)
        }
        entries.asReversed().forEachIndexed { i, e ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(HydroColors.border))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(36.dp).background(HydroColors.add250Bg, CircleShape), contentAlignment = Alignment.Center) {
                    GlassIcon(20.dp)
                }
                Column(Modifier.weight(1f)) {
                    Text("+${e.amountMl}ml", fontSize = fs(15), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary)
                    Text(Dates.formatTime(e.timestamp), fontSize = fs(12), color = HydroColors.textSecondary)
                }
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(HydroColors.textPrimary.hexAlpha(0x0D))
                        .clickable { pending = e },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", fontSize = fs(13), color = HydroColors.textSecondary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    pending?.let { e ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Remove this drink?") },
            text = { Text("+${e.amountMl}ml at ${Dates.formatTime(e.timestamp)} will be removed from today's total.") },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    onRemove(e.id)
                }) { Text("Remove", color = HydroColors.error) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
            containerColor = HydroColors.surface,
        )
    }
}

/** RN-style negative margin: shrink the laid-out size and shift the content. */
private fun Modifier.negativeMargin(start: Dp = 0.dp, bottom: Dp = 0.dp) = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val s = start.roundToPx()
    val b = bottom.roundToPx()
    layout(max(0, p.width - s), max(0, p.height - b)) { p.place(-s, 0) }
}

@Composable
private fun GreetingHeader(name: String, streak: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${getGreeting()}, 👋", fontSize = fs(24), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(name, fontSize = fs(24), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Stay Hydrated, Stay Healthy!", fontSize = fs(14), color = HydroColors.textSecondary, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
        Row(
            Modifier
                .shadow(2.dp, RoundedCornerShape(16.dp))
                .background(HydroColors.surface, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlameIcon(22.dp)
            Column {
                Text("$streak", fontSize = fs(20), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary, lineHeight = fs(22))
                Text("Day Streak", fontSize = fs(11), fontWeight = FontWeight.SemiBold, color = HydroColors.textPrimary)
            }
        }
    }
}

@Composable
private fun HydrationRing(totalMl: Int, goalMl: Int, size: Dp) {
    val pct = percentComplete(totalMl, goalMl)
    val goalText = vol(goalMl)
    ProgressRing(pct, size, 16.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DropletIcon(28.dp)
            Text(
                buildAnnotatedString {
                    append("$pct")
                    withStyle(SpanStyle(fontSize = fs(24), fontWeight = FontWeight.Bold)) { append("%") }
                },
                fontSize = fs(50), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary, lineHeight = fs(56),
            )
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = HydroColors.primary, fontWeight = FontWeight.ExtraBold, fontSize = fs(20))) {
                        append(vol(totalMl))
                    }
                    withStyle(SpanStyle(color = HydroColors.textTertiary, fontWeight = FontWeight.SemiBold, fontSize = fs(18))) {
                        append(" / $goalText")
                    }
                },
                modifier = Modifier.padding(top = 2.dp),
            )
            Text("Today's Goal", fontSize = fs(13), color = HydroColors.textSecondary, modifier = Modifier.padding(top = 6.dp))
            Text(if (LocalVolumeUnit.current == "ml") goalText else "${mlToLitres(goalMl)} Liters", fontSize = fs(13), color = HydroColors.primary, fontWeight = FontWeight.Bold)
        }
    }
}

private data class QuickAddStyle(val bg: androidx.compose.ui.graphics.Color, val icon: androidx.compose.ui.graphics.Color, val label: String)

private val QUICK_ADD = mapOf(
    250 to QuickAddStyle(HydroColors.add250Bg, HydroColors.add250Icon, "1 Glass"),
    500 to QuickAddStyle(HydroColors.add500Bg, HydroColors.add500Icon, "2 Glasses"),
    750 to QuickAddStyle(HydroColors.add750Bg, HydroColors.add750Icon, "3 Glasses"),
    1000 to QuickAddStyle(HydroColors.add1000Bg, HydroColors.add1000Icon, "4 Glasses"),
)

@Composable
private fun QuickAddButton(amount: Int, modifier: Modifier, onPress: (Int) -> Unit) {
    val style = QUICK_ADD.getValue(amount)
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .shadow(2.dp, shape)
            .clip(shape)
            .background(HydroColors.surface)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onPress(amount)
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val iconBox = fs(46).value.dp
        Box(Modifier.size(iconBox).background(style.bg, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            GlassIcon(26.dp, style.icon)
        }
        Column(Modifier.weight(1f)) {
            Text("+${amount}ml", fontSize = fs(17), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary, maxLines = 1)
            Text(style.label, fontSize = fs(12), color = HydroColors.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun ReminderTipCard(nextHour: Int, enabled: Boolean, tip: String = "Drink water now to boost your energy!") {
    HydroCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(44.dp).background(HydroColors.add250Bg, CircleShape), contentAlignment = Alignment.Center) {
                    ClockIcon(26.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Next Reminder", fontSize = fs(12), color = HydroColors.primary, fontWeight = FontWeight.SemiBold)
                    Text(if (enabled) formatHour(nextHour) else "Off", fontSize = fs(16), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary)
                    Text(if (enabled) "Stay on track!" else "Enable in Profile", fontSize = fs(12), color = HydroColors.textSecondary)
                }
            }
            Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(56.dp).background(HydroColors.border))
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DropletMascot(42.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Tip of the Day", fontSize = fs(12), color = HydroColors.primary, fontWeight = FontWeight.SemiBold)
                    Text(tip, fontSize = fs(12), color = HydroColors.textPrimary, lineHeight = fs(16))
                }
            }
        }
    }
}

// ───────────────────────────── History ─────────────────────────────

@Composable
fun HistoryScreen(state: HydroState) {
    var tab by rememberSaveable { mutableStateOf("overview") }
    val weekKeys = Dates.weekDateKeys()
    val weekRecords = state.weekRecords(weekKeys)
    // Drop days that haven't happened yet so Monday doesn't list Tue–Sun as 0 ml.
    val dailyRecords = weekRecords.filter { Dates.isTodayOrPast(it.dateKey) }.reversed()

    ScreenColumn(spacing = Spacing.md) {
        Text("History 📊", fontSize = fs(24), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)
        SegmentedPills(
            listOf("overview" to "Weekly Overview", "daily" to "Daily History"), tab, { tab = it },
            Modifier.fillMaxWidth(), fillWidth = true, fontSize = 13,
        )
        if (tab == "overview") {
            WeeklyStats(weekRecords)
            HydroCard(Modifier.fillMaxWidth()) {
                Text("This Week", fontSize = fs(16), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.padding(bottom = Spacing.sm))
                WeeklyBarChart(weekRecords)
            }
        } else {
            Column {
                Text("Daily Records", fontSize = fs(16), fontWeight = FontWeight.Bold, color = HydroColors.textPrimary, modifier = Modifier.padding(bottom = Spacing.sm))
                if (dailyRecords.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("💧", fontSize = fs(48))
                        Text("No records yet. Start drinking!", fontSize = fs(14), color = HydroColors.textSecondary)
                    }
                } else {
                    dailyRecords.forEach { DayRecordRow(it) }
                }
            }
        }
    }
}

@Composable
private fun WeeklyStats(records: List<DailyRecord>) {
    val active = records.filter { it.totalMl > 0 }
    val totalMl = records.sumOf { it.totalMl }
    val avgMl = if (active.isNotEmpty()) totalMl.toDouble() / active.size else 0.0
    val avgGoal = if (active.isNotEmpty()) active.sumOf { it.goalMl }.toDouble() / active.size else 2000.0
    val avgPct = if (avgGoal > 0) min((avgMl / avgGoal * 100).roundToInt(), 100) else 0
    // Only days that have happened — mid-week, "2/7" reads as failure.
    val elapsed = records.filter { Dates.isTodayOrPast(it.dateKey) }
    val met = elapsed.count { it.goalMet }

    HydroCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ProgressRing(avgPct, 90.dp, 10.dp) {
                    Text("$avgPct%", fontSize = fs(14), fontWeight = FontWeight.ExtraBold, color = HydroColors.primary)
                }
                Text("Weekly Average", fontSize = fs(10), color = HydroColors.textSecondary, fontWeight = FontWeight.SemiBold)
                Text("${vol(avgMl.roundToInt())} / day", fontSize = fs(12), color = HydroColors.primary, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(vol(totalMl), fontSize = fs(20), fontWeight = FontWeight.ExtraBold, color = HydroColors.textPrimary)
                    Text("Total This Week", fontSize = fs(11), color = HydroColors.textSecondary)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("$met/${elapsed.size}", fontSize = fs(20), fontWeight = FontWeight.ExtraBold, color = HydroColors.success)
                    Text("Goals Met", fontSize = fs(11), color = HydroColors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun WeeklyBarChart(records: List<DailyRecord>) {
    val maxMl = max(records.maxOfOrNull { it.totalMl } ?: 0, 500)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        records.forEach { r ->
            val barH = max(r.totalMl.toFloat() / maxMl * 120f, 4f)
            val pct = if (r.goalMl > 0) (r.totalMl.toDouble() / r.goalMl * 100).roundToInt() else 0
            val color = when {
                r.goalMet -> HydroColors.success
                pct >= 50 -> HydroColors.warning
                else -> HydroColors.primaryLight
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.height(14.dp)) {
                    if (pct > 0) Text("${min(pct, 100)}%", fontSize = fs(9), color = HydroColors.textSecondary, fontWeight = FontWeight.Medium)
                }
                Box(
                    Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(6.dp)).background(HydroColors.ringTrack),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(Modifier.fillMaxWidth().height(barH.dp).clip(RoundedCornerShape(6.dp)).background(color))
                }
                Text(Dates.formatShortDay(r.dateKey), fontSize = fs(10), color = HydroColors.textSecondary, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun DayRecordRow(record: DailyRecord) {
    val pct = if (record.goalMl > 0) min(record.totalMl.toFloat() / record.goalMl * 100f, 100f) else 0f
    val color = when {
        record.goalMet -> HydroColors.success
        pct >= 50 -> HydroColors.warning
        else -> HydroColors.error
    }
    HydroCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 0.dp, radius = 16.dp) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("💧", fontSize = fs(24))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (Dates.isToday(record.dateKey)) "Today" else Dates.formatDisplayDate(record.dateKey),
                        fontSize = fs(14), fontWeight = FontWeight.SemiBold, color = HydroColors.textPrimary,
                    )
                    Box(Modifier.background(color.hexAlpha(0x20), RoundedCornerShape(100.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("${pct.roundToInt()}%", fontSize = fs(12), fontWeight = FontWeight.Bold, color = color)
                    }
                }
                ProgressBar(pct / 100f, height = 6.dp, fillColor = color)
                Text("${vol(record.totalMl)} / ${vol(record.goalMl)}", fontSize = fs(12), color = HydroColors.textSecondary)
            }
        }
    }
}


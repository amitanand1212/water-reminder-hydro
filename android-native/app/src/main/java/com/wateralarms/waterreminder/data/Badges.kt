package com.wateralarms.waterreminder.data

import java.util.Calendar

val ALL_BADGES: List<Badge> = listOf(
    Badge("first_drop", "First Drop", "Log your first water intake", "💧", 50),
    Badge("hydration_hero", "Hydration Hero", "Complete your daily goal for the first time", "🏆", 100),
    Badge("three_day_streak", "Hat Trick", "Maintain a 3-day hydration streak", "🎯", 150),
    Badge("weekly_warrior", "Weekly Warrior", "Maintain a 7-day hydration streak", "⚡", 300),
    Badge("monthly_master", "Monthly Master", "Maintain a 30-day hydration streak", "👑", 1000),
    Badge("early_bird", "Early Bird", "Log water before 8:00 AM", "🌅", 75),
    Badge("night_owl", "Night Owl", "Log water after 9:00 PM", "🌙", 75),
    Badge("overachiever", "Overachiever", "Drink 150% of your daily goal", "🚀", 200),
    Badge("glass_half_full", "Glass Half Full", "Reach 50% of your goal for 7 consecutive days", "✨", 250),
)

fun checkBadgeConditions(
    streak: StreakData,
    todayRecord: DailyRecord,
    allRecords: Map<String, DailyRecord>,
    unlockedBadgeIds: Set<String>,
): List<Badge> {
    val newBadges = mutableListOf<Badge>()
    val now = Dates.isoNow()

    fun tryUnlock(id: String, condition: Boolean) {
        if (condition && id !in unlockedBadgeIds) {
            ALL_BADGES.firstOrNull { it.id == id }?.let { newBadges += it.copy(unlockedAt = now) }
        }
    }

    tryUnlock("first_drop", allRecords.values.any { it.entries.isNotEmpty() })
    tryUnlock("hydration_hero", todayRecord.goalMet)
    tryUnlock("three_day_streak", streak.currentStreak >= 3)
    tryUnlock("weekly_warrior", streak.currentStreak >= 7)
    tryUnlock("monthly_master", streak.currentStreak >= 30)

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    tryUnlock("early_bird", todayRecord.entries.isNotEmpty() && hour < 8)
    tryUnlock("night_owl", todayRecord.entries.isNotEmpty() && hour >= 21)

    tryUnlock("overachiever", todayRecord.goalMl > 0 && todayRecord.totalMl >= todayRecord.goalMl * 1.5)

    // The last seven *calendar* days, not the last seven that happen to have a record.
    val sevenDayHalf = Dates.lastNDateKeys(7).all { k ->
        val r = allRecords[k]
        r != null && r.goalMl > 0 && r.totalMl >= r.goalMl * 0.5
    }
    tryUnlock("glass_half_full", sevenDayHalf)

    return newBadges
}
